package com.example.kalyan_kosh_api.service;

import com.example.kalyan_kosh_api.exception.ApiException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/** Verifies a single-use registration challenge before any user is created. */
@Service
public class TurnstileVerificationService {
    private static final URI VERIFY_URI =
            URI.create("https://challenges.cloudflare.com/turnstile/v0/siteverify");
    private static final String EXPECTED_ACTION = "register";
    private final ObjectMapper mapper;
    private final HttpClient httpClient;
    private final String secret;
    private final Set<String> allowedHostnames;

    @Autowired
    public TurnstileVerificationService(
            ObjectMapper mapper,
            @Value("${app.turnstile.secret:}") String secret,
            @Value("${app.turnstile.allowed-hostnames:pmums.in,www.pmums.in,pmums.com,www.pmums.com}") String hostnames) {
        this(mapper, secret, hostnames, HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build());
    }

    // Allows the verification boundary to be tested without contacting Cloudflare.
    TurnstileVerificationService(ObjectMapper mapper, String secret, String hostnames, HttpClient httpClient) {
        this.mapper = mapper;
        this.httpClient = httpClient;
        this.secret = secret == null ? "" : secret.trim();
        this.allowedHostnames = Arrays.stream(hostnames == null ? new String[0] : hostnames.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .map(value -> value.toLowerCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
    }

    public void verifyRegistration(String token) {
        // Missing configuration must NOT bypass verification. Other APIs remain available.
        if (secret.isBlank() || allowedHostnames.isEmpty()) {
            throw unavailable();
        }
        if (token == null || token.isBlank() || token.length() > 2048) {
            throw invalid();
        }

        String body = "secret=" + encode(secret) + "&response=" + encode(token);
        HttpRequest request = HttpRequest.newBuilder(VERIFY_URI)
                .timeout(Duration.ofSeconds(8))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        final JsonNode result;
        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw unavailable();
            }
            result = mapper.readTree(response.body());
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw unavailable();
        } catch (IOException transportOrInvalidResponse) {
            // Do not log the token, secret, or response body.
            throw unavailable();
        }

        if (result == null || !result.isObject() || !result.path("success").isBoolean()) {
            throw unavailable();
        }
        if (!result.path("success").asBoolean(false)) {
            for (JsonNode error : result.path("error-codes")) {
                String code = error.asText();
                if ("internal-error".equals(code) || "invalid-input-secret".equals(code)
                        || "missing-input-secret".equals(code)) {
                    throw unavailable();
                }
            }
            throw invalid();
        }

        String hostname = result.path("hostname").asText("").toLowerCase(Locale.ROOT);
        String action = result.path("action").asText("");
        if (!allowedHostnames.contains(hostname) || !EXPECTED_ACTION.equals(action)) {
            throw invalid();
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static ApiException invalid() {
        return new ApiException("CAPTCHA_VERIFICATION_FAILED",
                "Security verification failed or expired. Please complete it again.",
                HttpStatus.BAD_REQUEST);
    }

    private static ApiException unavailable() {
        return new ApiException("CAPTCHA_UNAVAILABLE",
                "Registration security verification is temporarily unavailable. Please try again later.",
                HttpStatus.SERVICE_UNAVAILABLE);
    }
}
