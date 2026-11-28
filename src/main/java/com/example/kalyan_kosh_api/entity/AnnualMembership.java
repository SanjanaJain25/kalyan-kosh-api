package com.example.kalyan_kosh_api.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(
        name = "annual_membership",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_annual_membership_payment", columnNames = "payment_id")
        },
        indexes = {
                @Index(name = "idx_annual_membership_user_dates", columnList = "user_id,start_date,end_date"),
                @Index(name = "idx_annual_membership_grace", columnList = "grace_end_date"),
                @Index(name = "idx_annual_membership_status", columnList = "status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnnualMembership {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id", nullable = false, unique = true)
    private AnnualMembershipPayment payment;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(name = "grace_end_date", nullable = false)
    private LocalDate graceEndDate;

    @Column(name = "continuity_number", nullable = false)
    private Integer continuityNumber;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "previous_membership_id")
    private AnnualMembership previousMembership;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AnnualMembershipStatus status;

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
        if (continuityNumber == null || continuityNumber < 1) {
            continuityNumber = 1;
        }
        if (status == null) {
            status = AnnualMembershipStatus.ACTIVE;
        }
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = Instant.now();
    }
}
