package com.example.kalyan_kosh_api.dto.jivandan;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.time.LocalDate;

@Data
@Builder
public class JivandanPaymentStatusResponse {
    private String referenceId;
    private String paymentStatus;
    private String paymentUrl;
    private String razorpayPaymentId;
    private Instant paidAt;
    private Instant expiresAt;

    private boolean paid;
    private boolean jivandanDone;
    private String membershipState;
    private LocalDate membershipStartDate;
    private LocalDate membershipEndDate;
    private LocalDate graceEndDate;
    private Integer continuityNumber;
}
