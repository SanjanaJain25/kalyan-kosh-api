package com.example.kalyan_kosh_api.repository;

import com.example.kalyan_kosh_api.entity.AnnualMembership;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AnnualMembershipRepository extends JpaRepository<AnnualMembership, Long> {

    Optional<AnnualMembership> findByPaymentId(Long paymentId);

    Optional<AnnualMembership> findTopByUserIdOrderByStartDateDescIdDesc(String userId);

    List<AnnualMembership> findByUserIdOrderByStartDateDescIdDesc(String userId);

    @Query("""
        SELECT m
        FROM AnnualMembership m
        WHERE m.user.id IN :userIds
        ORDER BY m.user.id ASC, m.startDate DESC, m.id DESC
    """)
    List<AnnualMembership> findForUsersOrdered(@Param("userIds") Collection<String> userIds);

    @Query("""
        SELECT COUNT(DISTINCT m.user.id)
        FROM AnnualMembership m
        WHERE m.startDate <= :today
          AND m.graceEndDate >= :today
          AND m.status <> com.example.kalyan_kosh_api.entity.AnnualMembershipStatus.CANCELLED
    """)
    long countCurrentJivandanMembers(@Param("today") LocalDate today);
}
