package com.example.kalyan_kosh_api.config;

import lombok.Getter;
import org.springframework.stereotype.Component;

@Component
@Getter
public class RazorpayProperties {

    // Razorpay credentials
    // Paste your Razorpay Key ID here
    private final String keyId = "rzp_live_U5dPkGxoC0MQKw";

    // Paste your Razorpay Key Secret here
    private final String keySecret = "hFo7eRSbK0VYkoL1cRMGUpWA";

    // Create a separate webhook secret and use the SAME value
    // in Razorpay Dashboard webhook configuration.
    private final String webhookSecret = "2288352ef273b17fa6294629f4aad9e2b619c4970c8e845b49e1a254bd50139d";

    // ₹255 = 25500 paise
     private final int annualMembershipAmountPaise = 25500;

    private final String currency = "INR";

    // Payment link validity
    private final long paymentLinkExpiryMinutes = 60;

    // Razorpay will return the browser here after payment
    private final String paymentCallbackUrl =
            "https://backend.pmums.in/api/public/jivandan/payment/callback";

    // Backend callback will redirect the user here
    private final String frontendResultUrl =
            "https://pmums.in/portal/tab1/jivandan-payment-result";

    public boolean hasApiCredentials() {
        return keyId != null && !keyId.isBlank()
                && keySecret != null && !keySecret.isBlank();
    }

    public boolean hasWebhookSecret() {
        return webhookSecret != null && !webhookSecret.isBlank();
    }
}