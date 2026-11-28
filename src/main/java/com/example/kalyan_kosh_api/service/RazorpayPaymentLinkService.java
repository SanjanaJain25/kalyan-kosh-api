package com.example.kalyan_kosh_api.service;

import com.example.kalyan_kosh_api.config.RazorpayProperties;
import com.example.kalyan_kosh_api.entity.User;
import com.example.kalyan_kosh_api.exception.ApiException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Builder;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
@Slf4j
public class RazorpayPaymentLinkService {

    private static final URI CREATE_PAYMENT_LINK_URI =
            URI.create("https://api.razorpay.com/v1/payment_links");

    private final RazorpayProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public RazorpayPaymentLinkService(
            RazorpayProperties properties,
            ObjectMapper objectMapper
    ) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    public PaymentLinkResult createAnnualMembershipPaymentLink(
            User user,
            String referenceId
    ) {
        ensureConfigured();

        long expiryMinutes = Math.max(16L, properties.getPaymentLinkExpiryMinutes());
        Instant expiresAt = Instant.now().plus(Duration.ofMinutes(expiryMinutes));

        try {
            Map<String, Object> requestBody = new LinkedHashMap<>();
            requestBody.put("amount", properties.getAnnualMembershipAmountPaise());
            requestBody.put("currency", normalizeCurrency(properties.getCurrency()));
            requestBody.put("accept_partial", false);
            requestBody.put("description", "PMUMS Annual Membership - Jivandan");
            requestBody.put("reference_id", referenceId);
            requestBody.put("expire_by", expiresAt.getEpochSecond());
            requestBody.put("notify", Map.of("sms", false, "email", false));
            requestBody.put("reminder_enable", false);
            requestBody.put("notes", Map.of(
                    "purpose", "JIVANDAN",
                    "member_id", user.getId()
            ));

            String callbackUrl = properties.getPaymentCallbackUrl();
            if (callbackUrl != null && !callbackUrl.isBlank()) {
                requestBody.put("callback_url", callbackUrl.trim());
                requestBody.put("callback_method", "get");
            }

            String jsonBody = objectMapper.writeValueAsString(requestBody);

            HttpRequest request = HttpRequest.newBuilder(CREATE_PAYMENT_LINK_URI)
                    .timeout(Duration.ofSeconds(25))
                    .header("Authorization", basicAuthHeader())
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
            );

            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                String razorpayMessage = extractErrorMessage(response.body());
                log.warn(
                        "Razorpay Payment Link creation failed. status={}, referenceId={}, message={}",
                        response.statusCode(),
                        referenceId,
                        razorpayMessage
                );
                throw new ApiException(
                        "RAZORPAY_PAYMENT_LINK_FAILED",
                        "Unable to create Razorpay payment link: " + razorpayMessage,
                        HttpStatus.BAD_GATEWAY
                );
            }

            JsonNode root = objectMapper.readTree(response.body());
            String paymentLinkId = text(root, "id");
            String shortUrl = text(root, "short_url");
            String status = text(root, "status");
            long expireBy = root.path("expire_by").asLong(expiresAt.getEpochSecond());

            if (paymentLinkId == null || shortUrl == null) {
                throw new ApiException(
                        "RAZORPAY_INVALID_RESPONSE",
                        "Razorpay returned an incomplete Payment Link response.",
                        HttpStatus.BAD_GATEWAY
                );
            }

            return PaymentLinkResult.builder()
                    .paymentLinkId(paymentLinkId)
                    .shortUrl(shortUrl)
                    .status(status)
                    .expiresAt(Instant.ofEpochSecond(expireBy))
                    .build();

        } catch (ApiException ex) {
            throw ex;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ApiException(
                    "RAZORPAY_REQUEST_INTERRUPTED",
                    "Razorpay request was interrupted.",
                    HttpStatus.BAD_GATEWAY
            );
        } catch (Exception ex) {
            log.error("Unexpected Razorpay Payment Link error for referenceId={}", referenceId, ex);
            throw new ApiException(
                    "RAZORPAY_PAYMENT_LINK_FAILED",
                    "Unable to create Razorpay payment link.",
                    HttpStatus.BAD_GATEWAY
            );
        }
    }

    private void ensureConfigured() {
        if (!properties.hasApiCredentials()) {
            throw new ApiException(
                    "RAZORPAY_NOT_CONFIGURED",
                    "Razorpay API credentials are not configured on the server.",
                    HttpStatus.SERVICE_UNAVAILABLE
            );
        }
    }

    private String basicAuthHeader() {
        String raw = properties.getKeyId().trim() + ":" + properties.getKeySecret().trim();
        return "Basic " + Base64.getEncoder()
                .encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    private String normalizeCurrency(String currency) {
        if (currency == null || currency.isBlank()) {
            return "INR";
        }
        return currency.trim().toUpperCase();
    }

    private String extractErrorMessage(String body) {
        try {
            JsonNode root = objectMapper.readTree(body == null ? "{}" : body);
            String description = root.path("error").path("description").asText(null);
            return description == null || description.isBlank()
                    ? "Razorpay rejected the request."
                    : description;
        } catch (Exception ignored) {
            return "Razorpay rejected the request.";
        }
    }

    private String text(JsonNode node, String fieldName) {
        JsonNode value = node.path(fieldName);
        if (value.isMissingNode() || value.isNull()) {
            return null;
        }
        String result = value.asText();
        return result == null || result.isBlank() ? null : result;
    }

    @Data
    @Builder
    public static class PaymentLinkResult {
        private String paymentLinkId;
        private String shortUrl;
        private String status;
        private Instant expiresAt;
    }
}
