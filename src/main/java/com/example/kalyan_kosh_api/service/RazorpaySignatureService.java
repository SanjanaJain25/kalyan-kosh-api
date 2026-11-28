package com.example.kalyan_kosh_api.service;

import com.example.kalyan_kosh_api.config.RazorpayProperties;
import com.example.kalyan_kosh_api.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

@Service
public class RazorpaySignatureService {

    private final RazorpayProperties properties;

    public RazorpaySignatureService(RazorpayProperties properties) {
        this.properties = properties;
    }

    public boolean verifyWebhookSignature(String rawBody, String signature) {
        if (!properties.hasWebhookSecret()) {
            throw new ApiException(
                    "RAZORPAY_WEBHOOK_NOT_CONFIGURED",
                    "Razorpay webhook secret is not configured on the server.",
                    HttpStatus.SERVICE_UNAVAILABLE
            );
        }
        return verify(rawBody, signature, properties.getWebhookSecret());
    }

    public boolean verifyPaymentLinkCallback(
            String paymentLinkId,
            String referenceId,
            String paymentLinkStatus,
            String paymentId,
            String signature
    ) {
        if (!properties.hasApiCredentials()) {
            throw new ApiException(
                    "RAZORPAY_NOT_CONFIGURED",
                    "Razorpay API credentials are not configured on the server.",
                    HttpStatus.SERVICE_UNAVAILABLE
            );
        }

        String payload = safe(paymentLinkId)
                + "|" + safe(referenceId)
                + "|" + safe(paymentLinkStatus)
                + "|" + safe(paymentId);

        return verify(payload, signature, properties.getKeySecret());
    }

    private boolean verify(String payload, String expectedSignature, String secret) {
        if (payload == null || expectedSignature == null || expectedSignature.isBlank()) {
            return false;
        }

        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            String actualSignature = HexFormat.of().formatHex(digest);

            return MessageDigest.isEqual(
                    actualSignature.getBytes(StandardCharsets.UTF_8),
                    expectedSignature.trim().toLowerCase().getBytes(StandardCharsets.UTF_8)
            );
        } catch (Exception ex) {
            throw ApiException.internalError("Unable to verify Razorpay signature.");
        }
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }
}
