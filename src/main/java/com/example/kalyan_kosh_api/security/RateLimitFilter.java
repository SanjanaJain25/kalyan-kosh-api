package com.example.kalyan_kosh_api.security;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;

/**
 * Limits only selected authentication POST requests. Registration aliases,
 * portal selections and host names share the same registration budget.
 *
 * Nginx is the outer per-IP protection. This filter trusts X-Real-IP only when
 * explicitly enabled and the immediate peer is loopback. The proxy must
 * overwrite that header with its own trusted client address.
 */
public final class RateLimitFilter extends OncePerRequestFilter {
    private final boolean enabled;
    private final boolean trustLoopbackProxy;
    private final int registrationPerMinute;
    private final int registrationGlobalPerMinute;
    private final int loginPerMinute;
    private final int otpPerMinute;
    private final int passwordRecoveryPerMinute;
    private final SlidingRequestWindow registrationGlobal = new SlidingRequestWindow();
    private final Cache<String, SlidingRequestWindow> ipWindows;

    public RateLimitFilter(boolean enabled, boolean trustLoopbackProxy,
                           int registrationPerMinute, int registrationGlobalPerMinute,
                           int loginPerMinute, int otpPerMinute,
                           int passwordRecoveryPerMinute, long maxIpEntries) {
        this.enabled = enabled;
        this.trustLoopbackProxy = trustLoopbackProxy;
        this.registrationPerMinute = requirePositive(registrationPerMinute, "registration-per-minute");
        this.registrationGlobalPerMinute = requirePositive(registrationGlobalPerMinute, "registration-global-per-minute");
        this.loginPerMinute = requirePositive(loginPerMinute, "login-per-minute");
        this.otpPerMinute = requirePositive(otpPerMinute, "otp-per-minute");
        this.passwordRecoveryPerMinute = requirePositive(passwordRecoveryPerMinute, "password-recovery-per-minute");
        if (maxIpEntries <= 0) {
            throw new IllegalArgumentException("max-ip-entries must be positive");
        }
        this.ipWindows = Caffeine.newBuilder()
                .maximumSize(maxIpEntries)
                .expireAfterAccess(Duration.ofMinutes(2))
                .build();
    }

    private static int requirePositive(int value, String property) {
        if (value <= 0) {
            throw new IllegalArgumentException(property + " must be positive");
        }
        return value;
    }

    private enum Group {
        REGISTRATION, LOGIN, OTP, PASSWORD_RECOVERY
    }

    private static boolean matches(String path, String route) {
        return path.equals(route) || path.startsWith(route + "/") || path.startsWith(route + ";");
    }

    private static Group groupFor(HttpServletRequest request) {
        if (!"POST".equalsIgnoreCase(request.getMethod())) {
            return null;
        }
        // Prefer the container's mapped (decoded) servlet path over the raw URI.
        String path = request.getServletPath();
        if (request.getPathInfo() != null) {
            path = (path == null ? "" : path) + request.getPathInfo();
        }
        if (path == null || path.isEmpty()) {
            path = request.getRequestURI();
            if (path == null) {
                return null;
            }
            String context = request.getContextPath();
            if (context != null && !context.isEmpty() && path.startsWith(context)) {
                path = path.substring(context.length());
            }
        }
        path = path.toLowerCase(Locale.ROOT);

        if (matches(path, "/api/users/register")
                || matches(path, "/api/auth/register")
                || matches(path, "/api/auth/otp/verify")) {
            return Group.REGISTRATION;
        }
        if (matches(path, "/api/auth/login") || matches(path, "/api/auth/mobile/login")) {
            return Group.LOGIN;
        }
        if (matches(path, "/api/auth/otp/send")
                || matches(path, "/api/auth/email-otp/send")
                || matches(path, "/api/auth/email-otp/verify")) {
            return Group.OTP;
        }
        if (matches(path, "/api/auth/password/send-otp")
                || matches(path, "/api/auth/password/reset")) {
            return Group.PASSWORD_RECOVERY;
        }
        return null;
    }

    private int perMinute(Group group) {
        return switch (group) {
            case REGISTRATION -> registrationPerMinute;
            case LOGIN -> loginPerMinute;
            case OTP -> otpPerMinute;
            case PASSWORD_RECOVERY -> passwordRecoveryPerMinute;
        };
    }

    /**
     * No DNS lookups for header values: accept numeric IPv4 or IPv6 only.
     * Canonicalize the result so equivalent IPv6 spellings share one budget.
     */
    private static InetAddress literalAddress(String value) {
        if (value == null) {
            return null;
        }
        String candidate = value.trim();
        if (candidate.isEmpty() || candidate.length() > 45) {
            return null;
        }
        if (candidate.indexOf(':') >= 0) {
            if (!candidate.matches("[0-9a-fA-F:.]+")) {
                return null;
            }
        } else {
            String[] parts = candidate.split("\\.", -1);
            if (parts.length != 4) {
                return null;
            }
            for (String part : parts) {
                if (!part.matches("[0-9]{1,3}") || Integer.parseInt(part) > 255) {
                    return null;
                }
            }
        }
        try {
            return InetAddress.getByName(candidate);
        } catch (UnknownHostException invalid) {
            return null;
        }
    }

    private String clientKey(HttpServletRequest request) {
        InetAddress peer = literalAddress(request.getRemoteAddr());
        if (peer == null) {
            return null;
        }
        if (!peer.isLoopbackAddress()) {
            // Ignore all forwarded headers on direct/untrusted connections.
            return peer.getHostAddress();
        }
        if (!trustLoopbackProxy) {
            // Do not collapse all proxied users into a single IP budget.
            // The shared registration cap still applies, and Nginx must rate
            // limit clients until trusted header forwarding is configured.
            return null;
        }
        InetAddress client = literalAddress(request.getHeader("X-Real-IP"));
        // Missing or invalid proxy metadata falls back to a single conservative
        // budget for requests through the explicitly trusted proxy.
        return client == null ? "unknown-loopback-client" : client.getHostAddress();
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !enabled || groupFor(request) == null;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        Group group = groupFor(request);
        if (!enabled || group == null) {
            chain.doFilter(request, response);
            return;
        }

        String ip = clientKey(request);
        if (ip != null) {
            SlidingRequestWindow window = ipWindows.get(group.name() + "|" + ip,
                    ignored -> new SlidingRequestWindow());
            int retryAfter = window.acquire(perMinute(group));
            if (retryAfter > 0) {
                reject(response, retryAfter);
                return;
            }
        }

        if (group == Group.REGISTRATION) {
            int retryAfter = registrationGlobal.acquire(registrationGlobalPerMinute);
            if (retryAfter > 0) {
                reject(response, retryAfter);
                return;
            }
        }

        chain.doFilter(request, response);
    }

    private static void reject(HttpServletResponse response, int retryAfter) throws IOException {
        response.setStatus(429);
        response.setHeader("Retry-After", Integer.toString(retryAfter));
        response.setHeader("Cache-Control", "no-store");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("application/json");
        response.getWriter().write("{\"success\":false,\"errorCode\":\"RATE_LIMIT_EXCEEDED\","
                + "\"message\":\"Too many requests. Please wait before trying again.\"}");
    }
}
