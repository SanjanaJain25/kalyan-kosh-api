package com.example.kalyan_kosh_api.dto.jivandan;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class JivandanPaymentStartResponse {
    private String referenceId;
    private String paymentUrl;
    private int amountPaise;
    private String currency;
    private String status;
    private Instant expiresAt;
    private boolean reusedPendingPayment;
}
