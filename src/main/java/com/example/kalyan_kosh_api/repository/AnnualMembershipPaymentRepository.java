package com.example.kalyan_kosh_api.repository;

import com.example.kalyan_kosh_api.entity.AnnualMembershipPayment;
import com.example.kalyan_kosh_api.entity.AnnualMembershipPaymentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface AnnualMembershipPaymentRepository extends JpaRepository<AnnualMembershipPayment, Long> {

    Optional<AnnualMembershipPayment> findByReferenceId(String referenceId);

    Optional<AnnualMembershipPayment> findByRazorpayPaymentLinkId(String razorpayPaymentLinkId);

    Optional<AnnualMembershipPayment> findByRazorpayPaymentId(String razorpayPaymentId);

    Optional<AnnualMembershipPayment> findTopByUserIdAndStatusOrderByCreatedAtDesc(
            String userId,
            AnnualMembershipPaymentStatus status
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM AnnualMembershipPayment p WHERE p.referenceId = :referenceId")
    Optional<AnnualMembershipPayment> findForUpdateByReferenceId(@Param("referenceId") String referenceId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM AnnualMembershipPayment p WHERE p.razorpayPaymentLinkId = :paymentLinkId")
    Optional<AnnualMembershipPayment> findForUpdateByPaymentLinkId(@Param("paymentLinkId") String paymentLinkId);

    Page<AnnualMembershipPayment> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
