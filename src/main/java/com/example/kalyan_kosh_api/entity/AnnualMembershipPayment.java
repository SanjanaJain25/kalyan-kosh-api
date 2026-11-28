package com.example.kalyan_kosh_api.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(
        name = "annual_membership_payment",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_annual_membership_payment_reference", columnNames = "reference_id"),
                @UniqueConstraint(name = "uk_annual_membership_payment_link", columnNames = "razorpay_payment_link_id"),
                @UniqueConstraint(name = "uk_annual_membership_payment_payment", columnNames = "razorpay_payment_id")
        },
        indexes = {
                @Index(name = "idx_annual_membership_payment_user_status", columnList = "user_id,status"),
                @Index(name = "idx_annual_membership_payment_created", columnList = "created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnnualMembershipPayment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "reference_id", nullable = false, length = 40)
    private String referenceId;

    @Column(name = "amount_paise", nullable = false)
    private Integer amountPaise;

    @Column(nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AnnualMembershipPaymentStatus status;

    @Column(name = "razorpay_payment_link_id", length = 100)
    private String razorpayPaymentLinkId;

    @Column(name = "razorpay_payment_id", length = 100)
    private String razorpayPaymentId;

    @Column(name = "razorpay_status", length = 40)
    private String razorpayStatus;

    @Column(name = "razorpay_short_url", length = 512)
    private String razorpayShortUrl;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "paid_at")
    private Instant paidAt;

    @Column(name = "last_event_id", length = 150)
    private String lastEventId;

    @Column(name = "last_event_type", length = 80)
    private String lastEventType;

    @Column(name = "last_event_at")
    private Instant lastEventAt;

    @Column(name = "failure_code", length = 100)
    private String failureCode;

    @Column(name = "failure_message", length = 500)
    private String failureMessage;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void prePersist() {
        Instant now = Instant.now();
        if (createdAt == null) {
            createdAt = now;
        }
        updatedAt = now;
        if (status == null) {
            status = AnnualMembershipPaymentStatus.PENDING;
        }
        if (currency == null || currency.isBlank()) {
            currency = "INR";
        }
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = Instant.now();
    }
}
