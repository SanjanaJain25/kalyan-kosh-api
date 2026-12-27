package com.example.kalyan_kosh_api.config;

import com.example.kalyan_kosh_api.security.CustomUserDetailsService;
import com.example.kalyan_kosh_api.security.JwtAuthFilter;
import com.example.kalyan_kosh_api.security.JwtUtil;
import com.example.kalyan_kosh_api.security.RateLimitFilter;
import org.springframework.beans.factory.annotation.Value;
import com.example.kalyan_kosh_api.portal.PortalAvailabilityRegistry;
import com.example.kalyan_kosh_api.portal.PortalDatabaseProperties;
import com.example.kalyan_kosh_api.portal.PortalHeaderFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.http.HttpMethod;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import java.util.List;
import com.example.kalyan_kosh_api.service.SystemSettingService;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

   private final CustomUserDetailsService uds;
private final JwtUtil jwtUtil;
private final SystemSettingService systemSettingService;
private final PortalDatabaseProperties portalDatabaseProperties;
private final PortalAvailabilityRegistry portalAvailabilityRegistry;

   public SecurityConfig(
        CustomUserDetailsService uds,
        JwtUtil jwtUtil,
        SystemSettingService systemSettingService,
        PortalDatabaseProperties portalDatabaseProperties,
        PortalAvailabilityRegistry portalAvailabilityRegistry
) {
    this.uds = uds;
    this.jwtUtil = jwtUtil;
    this.systemSettingService = systemSettingService;
    this.portalDatabaseProperties = portalDatabaseProperties;
    this.portalAvailabilityRegistry = portalAvailabilityRegistry;
}

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(uds);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

   @Bean
public JwtAuthFilter jwtAuthFilter() {
    return new JwtAuthFilter(jwtUtil, uds, systemSettingService);
}

    @Bean
    public PortalHeaderFilter portalHeaderFilter() {
        return new PortalHeaderFilter(portalDatabaseProperties, portalAvailabilityRegistry);
    }

    // These filters are managed by Spring Security; disable separate servlet registration.
    @Bean
    public FilterRegistrationBean<PortalHeaderFilter> portalHeaderFilterRegistration(
            PortalHeaderFilter filter
    ) {
        FilterRegistrationBean<PortalHeaderFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public FilterRegistrationBean<JwtAuthFilter> jwtAuthFilterRegistration(
            JwtAuthFilter filter
    ) {
        FilterRegistrationBean<JwtAuthFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public RateLimitFilter rateLimitFilter(
            @Value("${app.rate-limit.enabled:true}") boolean enabled,
            @Value("${app.rate-limit.trust-loopback-proxy:false}") boolean trustLoopbackProxy,
            @Value("${app.rate-limit.registration-per-minute:5}") int registrationPerMinute,
            @Value("${app.rate-limit.registration-global-per-minute:30}") int registrationGlobalPerMinute,
            @Value("${app.rate-limit.login-per-minute:12}") int loginPerMinute,
            @Value("${app.rate-limit.otp-per-minute:5}") int otpPerMinute,
            @Value("${app.rate-limit.password-recovery-per-minute:5}") int recoveryPerMinute,
            @Value("${app.rate-limit.max-ip-entries:50000}") long maxIpEntries) {
        return new RateLimitFilter(enabled, trustLoopbackProxy, registrationPerMinute,
                registrationGlobalPerMinute, loginPerMinute, otpPerMinute, recoveryPerMinute,
                maxIpEntries);
    }

    // Run the filter once inside Spring Security instead of as a second servlet filter.
    @Bean
    public FilterRegistrationBean<RateLimitFilter> rateLimitFilterRegistration(RateLimitFilter filter) {
        FilterRegistrationBean<RateLimitFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, RateLimitFilter rateLimitFilter)
            throws Exception {

        return http
                // Enable CORS (uses corsConfigurationSource bean)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))

                // Disable CSRF (JWT based)
                .csrf(csrf -> csrf.disable())

                // Stateless session
                .sessionManagement(sm ->
                        sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                // Set authentication provider
                .authenticationProvider(authenticationProvider())

                // Authorization rules
                .authorizeHttpRequests(auth -> auth
                      .requestMatchers(
                "/swagger-ui/**",
                "/swagger-ui.html",
                "/v3/api-docs/**",
                "/v3/api-docs"
            ).permitAll()
                        // Allow preflight OPTIONS for any endpoint (CORS)
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()

                        // Public endpoints - Authentication & Registration
                        .requestMatchers("/api/auth/**").permitAll()
.requestMatchers("/uploads/**").permitAll()
.requestMatchers("/api/security/**").authenticated()
                        // Public endpoints - Email OTP
                        .requestMatchers("/api/auth/email-otp/**").permitAll()
.requestMatchers("/api/public/jivandan/**").permitAll()
.requestMatchers(HttpMethod.POST, "/api/payments/razorpay/webhook").permitAll()
.requestMatchers(HttpMethod.GET, "/api/public/**").permitAll()
                        // Public endpoints - Locations
                        .requestMatchers("/api/locations/**").permitAll()
.requestMatchers(HttpMethod.GET, "/api/users/pending-profiles/filter").permitAll()
                        // Public endpoint - Get all users
                        .requestMatchers(HttpMethod.GET, "/api/users", "/api/users/").permitAll()
.requestMatchers(HttpMethod.GET, "/api/live-export/pending-profiles.csv").permitAll()
                        // Public endpoint - Get users with pagination
                        .requestMatchers(HttpMethod.GET, "/api/users/paginated").permitAll()

                        // Public endpoint - Get users with filters
// Public endpoint - Get users with filters
.requestMatchers(HttpMethod.GET, "/api/users/filter").permitAll()
.requestMatchers(HttpMethod.GET, "/api/auth/me").authenticated()
// Public endpoint - Lightweight user lookup for frontend
.requestMatchers(HttpMethod.GET, "/api/users/lookup/filter").permitAll()
                        // Public endpoint - User registration
                        .requestMatchers(HttpMethod.POST, "/api/users/register").permitAll()

                        // Public endpoint - Error handling
                        .requestMatchers("/error").permitAll()
                        .requestMatchers("/api/auth/email-otp/send").permitAll()
                        .requestMatchers("/api/auth/otp/verify").permitAll()
.requestMatchers("/api/auth/check-unique").permitAll()
                        // Public endpoint - Admin Utils (for development/fixing data)
                        .requestMatchers("/api/admin/utils/**").permitAll()

                        // Public admin endpoints (must be before /api/admin/** rule)
                        .requestMatchers(HttpMethod.GET, "/api/admin/non-donors/paginated").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/admin/monthly-sahyog/non-donors").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/admin/monthly-sahyog/non-donors/search").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/admin/monthly-sahyog/donors").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/admin/monthly-sahyog/donors/search").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/admin/monthly-sahyog/donors/beneficiaries").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/admin/dashboard/summary").permitAll()
.requestMatchers(HttpMethod.POST, "/api/public/insurance-inquiries").permitAll()
.requestMatchers(HttpMethod.GET, "/api/admin/monthly-sahyog/donors/beneficiaries-all").permitAll()
.requestMatchers(HttpMethod.GET, "/api/admin/monthly-sahyog/donors/search-by-beneficiary").permitAll()
.requestMatchers(HttpMethod.GET, "/api/admin/monthly-sahyog/non-donors/beneficiaries-all").permitAll()
.requestMatchers(HttpMethod.GET, "/api/admin/monthly-sahyog/non-donors/search-by-beneficiary").permitAll()
.requestMatchers(HttpMethod.GET, "/api/admin/monthly-sahyog/no-utr-ever").permitAll()
.requestMatchers(HttpMethod.GET, "/api/admin/monthly-sahyog/no-utr-ever/search").permitAll()
.requestMatchers(HttpMethod.GET, "/api/users/export")
.hasAnyRole("SUPERADMIN", "ADMIN", "SAMBHAG_MANAGER", "DISTRICT_MANAGER", "BLOCK_MANAGER")

.requestMatchers(HttpMethod.GET, "/api/users/pending-profiles/export")
.hasAnyRole("SUPERADMIN", "ADMIN", "SAMBHAG_MANAGER", "DISTRICT_MANAGER", "BLOCK_MANAGER")

.requestMatchers(HttpMethod.GET, "/api/admin/monthly-sahyog/no-utr-ever/export")
.hasAnyRole("SUPERADMIN", "ADMIN", "SAMBHAG_MANAGER", "DISTRICT_MANAGER", "BLOCK_MANAGER")
.requestMatchers(HttpMethod.GET, "/api/admin/monthly-sahyog/donors/beneficiaries-open").permitAll()
.requestMatchers(HttpMethod.GET, "/api/admin/monthly-sahyog/non-donors/beneficiaries-open").permitAll()
.requestMatchers(HttpMethod.GET, "/api/admin/monthly-sahyog/donors/export")
.hasAnyRole("SUPERADMIN", "ADMIN", "SAMBHAG_MANAGER", "DISTRICT_MANAGER", "BLOCK_MANAGER")

.requestMatchers(HttpMethod.GET, "/api/admin/monthly-sahyog/non-donors/export")
.hasAnyRole("SUPERADMIN", "ADMIN", "SAMBHAG_MANAGER", "DISTRICT_MANAGER", "BLOCK_MANAGER")
                       .requestMatchers(HttpMethod.GET, "/api/public/export/sahyog/by-beneficiary").permitAll()
.requestMatchers(HttpMethod.GET, "/api/public/export/asahyog/by-beneficiary").permitAll()
              .requestMatchers("/api/delete-approval/**").authenticated()
.requestMatchers(HttpMethod.GET, "/api/public/home-display-content").permitAll()
.requestMatchers(HttpMethod.GET, "/api/public/home-stats").permitAll()                        // Admin APIs - requires ADMIN role (general rule - must come after specific permitAll rules)
                       .requestMatchers("/api/admin/**").hasAnyRole(
    "SUPERADMIN",
    "ADMIN",
    "SAMBHAG_MANAGER",
    "DISTRICT_MANAGER",
    "BLOCK_MANAGER"
)
                        .requestMatchers("/api/auth/login").permitAll()
// .requestMatchers("/api/superadmin/**").hasRole("SUPERADMIN")
                        // Manager APIs - requires SAMBHAG_MANAGER or DISTRICT_MANAGER or BLOCK_MANAGER or ADMIN role
                        .requestMatchers("/api/manager/**").hasAnyRole("SUPERADMIN", "SAMBHAG_MANAGER", "DISTRICT_MANAGER", "BLOCK_MANAGER", "ADMIN")
.requestMatchers(HttpMethod.POST, "/api/receipts/public-upload").permitAll()
                        // User APIs - requires USER or ADMIN role
                        .requestMatchers("/api/receipts/**").hasAnyRole("USER", "SAMBHAG_MANAGER", "DISTRICT_MANAGER", "BLOCK_MANAGER", "ADMIN", "SUPERADMIN")
                        // public list only
.requestMatchers(HttpMethod.GET, "/api/death-cases/public").permitAll()

// everything else under death-cases requires ADMIN
.requestMatchers("/api/death-cases/**").hasAnyRole(
    "SUPERADMIN",
    "USER",
    "ADMIN",
    "SAMBHAG_MANAGER",
    "DISTRICT_MANAGER",
    "BLOCK_MANAGER"
)
.requestMatchers(HttpMethod.GET, "/api/public/self-donation-settings").permitAll()
                        // Any other request needs authentication
                        .anyRequest().authenticated()
                )

                // Portal must be resolved before authentication and repository access.
                .addFilterBefore(jwtAuthFilter(),
                        UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(portalHeaderFilter(),
                        JwtAuthFilter.class)
                .addFilterBefore(rateLimitFilter, PortalHeaderFilter.class)

                .build();
    }

//    @Bean
//    public CorsConfigurationSource corsConfigurationSource() {
//        CorsConfiguration configuration = new CorsConfiguration();
//
//        // Allow development and production origins
//        configuration.setAllowedOriginPatterns(List.of(
//                "http://localhost:*",           // Local development
//                "http://127.0.0.1:*",           // Local IP
//                "https://pmums.in",            // Production domain (frontend)
//                "https://www.pmums.in",        // Production www
//                "https://backend.pmums.in",    // Production backend
//                "http://pmums.in",             // HTTP version
//                "http://www.pmums.in"          // HTTP www
//        ));
//
//        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));
//        configuration.setAllowedHeaders(List.of("*"));
//        configuration.setExposedHeaders(List.of("Authorization", "Content-Type", "X-Requested-With"));
//        configuration.setAllowCredentials(true);   // ✅ Allow credentials (cookies, auth headers)
//        configuration.setMaxAge(3600L);
//
//        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
//        source.registerCorsConfiguration("/**", configuration);
//        return source;
//    }
@Bean
public CorsConfigurationSource corsConfigurationSource() {
    CorsConfiguration configuration = new CorsConfiguration();

    // ✅ Exact origins only (IMPORTANT)
    configuration.setAllowedOrigins(List.of(
            "https://pmums.in",
            "https://www.pmums.in",
            "http://localhost:3000",
            "http://127.0.0.1:3000"
    ));

    configuration.setAllowedMethods(List.of(
            "GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"
    ));

    configuration.setAllowedHeaders(List.of("*"));
    configuration.setExposedHeaders(List.of("Authorization", "X-Portal-Code", "Retry-After"));
    configuration.setAllowCredentials(true); // works now
    configuration.setMaxAge(3600L);

    UrlBasedCorsConfigurationSource source =
            new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", configuration);
    return source;
}

}
