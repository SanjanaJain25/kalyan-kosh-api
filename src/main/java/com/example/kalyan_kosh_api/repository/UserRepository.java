package com.example.kalyan_kosh_api.repository;

import com.example.kalyan_kosh_api.entity.Role;
import com.example.kalyan_kosh_api.entity.MemberStatus;
import com.example.kalyan_kosh_api.entity.User;
import com.example.kalyan_kosh_api.entity.UserStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import java.util.UUID;
import com.example.kalyan_kosh_api.dto.UserLookupResponse;

public interface UserRepository extends JpaRepository<User, String>, JpaSpecificationExecutor<User> {
    Optional<User> findByMobileNumber(String mobile);
    @Query("SELECT u FROM User u WHERE LOWER(u.id) = LOWER(:userId)")
    Optional<User> findByIdIgnoreCaseValue(@Param("userId") String userId);
    Optional<User> findByEmail(String email);
    Optional<User> findByDepartmentUniqueId(String departmentUniqueId);
@Query("SELECT u FROM User u WHERE u.role = :role AND (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) ORDER BY u.createdAt ASC")
List<User> findAllByRoleOrderByCreatedAtAsc(@Param("role") Role role);
    // ✅ Find users by role
    @Query("SELECT u FROM User u WHERE u.role = :role AND (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED)")
    List<User> findByRole(@Param("role") Role role);
    List<User> findByStatusOrderByUpdatedAtDesc(UserStatus status);

Optional<User> findByIdAndStatusNot(String id, UserStatus status);
@Query("SELECT DISTINCT u FROM User u " +
       "LEFT JOIN FETCH u.departmentState s " +
       "LEFT JOIN FETCH u.departmentSambhag sa " +
       "LEFT JOIN FETCH u.departmentDistrict d " +
       "LEFT JOIN FETCH u.departmentBlock b " +
       "WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND MONTH(u.createdAt) = :month " +
       "AND YEAR(u.createdAt) = :year")
List<User> findAllByCreatedMonthAndYear(
        @Param("month") int month,
        @Param("year") int year);
        @Query("SELECT u FROM User u " +
       "LEFT JOIN FETCH u.deletedBy db " +
       "WHERE u.status = :status " +
       "ORDER BY u.deletedAt DESC")
List<User> findDeletedUsers(@Param("status") UserStatus status);
    // ✅ Fetch all users with their location relationships
   @Query("SELECT DISTINCT u FROM User u " +
       "LEFT JOIN FETCH u.departmentState s " +
       "LEFT JOIN FETCH u.departmentSambhag sa " +
       "LEFT JOIN FETCH u.departmentDistrict d " +
       "LEFT JOIN FETCH u.departmentBlock b " +
       "LEFT JOIN FETCH u.assignedDeathCase adc " +
       "WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED)")
    List<User> findAllWithLocations();

@Query(
    value = "SELECT u FROM User u " +
            "LEFT JOIN FETCH u.departmentState s " +
            "LEFT JOIN FETCH u.departmentSambhag sa " +
            "LEFT JOIN FETCH u.departmentDistrict d " +
            "LEFT JOIN FETCH u.departmentBlock b " +
            "WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND NOT (u.id = :reservedSuperAdminId AND u.role = :reservedSuperAdminRole)",
    countQuery = "SELECT COUNT(u) FROM User u " +
            "WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND NOT (u.id = :reservedSuperAdminId AND u.role = :reservedSuperAdminRole)"
)
Page<User> findExportUsersPaged(
        @Param("reservedSuperAdminId") String reservedSuperAdminId,
        @Param("reservedSuperAdminRole") Role reservedSuperAdminRole,
        Pageable pageable
);
@Query("""
    SELECT u
    FROM User u
    LEFT JOIN FETCH u.departmentState s
    LEFT JOIN FETCH u.departmentSambhag sa
    LEFT JOIN FETCH u.departmentDistrict d
    LEFT JOIN FETCH u.departmentBlock b
    WHERE u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER
      AND u.status = com.example.kalyan_kosh_api.entity.UserStatus.ACTIVE
      AND (
            u.lastLoginAt < :cutoff
            OR (u.lastLoginAt IS NULL AND u.createdAt <= :cutoff)
      )
    AND (:sambhagId IS NULL OR sa.id = :sambhagId)
AND (:districtId IS NULL OR d.id = :districtId)
AND (:blockId IS NULL OR b.id = :blockId)
AND (
      :unrestricted = true
      OR sa.id IN :scopeSambhagIds
      OR d.id IN :scopeDistrictIds
      OR b.id IN :scopeBlockIds
)
    ORDER BY u.lastLoginAt ASC NULLS FIRST, u.createdAt ASC
""")
List<User> findUsersNotLoggedInSinceForExportScoped(
        @Param("cutoff") Instant cutoff,
@Param("sambhagId") UUID sambhagId,
@Param("districtId") UUID districtId,
@Param("blockId") UUID blockId,

        @Param("unrestricted") boolean unrestricted,
@Param("scopeSambhagIds") List<UUID> scopeSambhagIds,
@Param("scopeDistrictIds") List<UUID> scopeDistrictIds,
@Param("scopeBlockIds") List<UUID> scopeBlockIds
);
@Query("""
    SELECT u
    FROM User u
    LEFT JOIN FETCH u.departmentState s
    LEFT JOIN FETCH u.departmentSambhag sa
    LEFT JOIN FETCH u.departmentDistrict d
    LEFT JOIN FETCH u.departmentBlock b
    WHERE u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER
      AND u.status = com.example.kalyan_kosh_api.entity.UserStatus.ACTIVE
      AND NOT EXISTS (
            SELECT 1
            FROM Receipt r
            WHERE r.user.id = u.id
              AND r.amount > 0
              AND r.paymentDate >= :cutoffDate
      )
AND (:sambhagId IS NULL OR sa.id = :sambhagId)
AND (:districtId IS NULL OR d.id = :districtId)
AND (:blockId IS NULL OR b.id = :blockId)
AND (
      :unrestricted = true
      OR sa.id IN :scopeSambhagIds
      OR d.id IN :scopeDistrictIds
      OR b.id IN :scopeBlockIds
)
    ORDER BY u.createdAt DESC
""")
List<User> findUsersNotContributedSinceForExportScoped(
        @Param("cutoffDate") LocalDate cutoffDate,
       @Param("sambhagId") UUID sambhagId,
@Param("districtId") UUID districtId,
@Param("blockId") UUID blockId,

        @Param("unrestricted") boolean unrestricted,
@Param("scopeSambhagIds") List<UUID> scopeSambhagIds,
@Param("scopeDistrictIds") List<UUID> scopeDistrictIds,
@Param("scopeBlockIds") List<UUID> scopeBlockIds
);
@Modifying
@Query("UPDATE User u SET u.deletedBy = NULL WHERE u.deletedBy.id = :userId")
void clearDeletedByReference(@Param("userId") String userId);
@Query("""
    SELECT u
    FROM User u
    LEFT JOIN FETCH u.departmentState st
    LEFT JOIN FETCH u.departmentSambhag sa
    LEFT JOIN FETCH u.departmentDistrict d
    LEFT JOIN FETCH u.departmentBlock b
    WHERE u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER
      AND u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED
      AND u.joiningDate IS NOT NULL
      AND (:fromDate IS NULL OR u.joiningDate >= :fromDate)
      AND (:toDate IS NULL OR u.joiningDate <= :toDate)
      AND (:sambhagId IS NULL OR sa.id = :sambhagId)
AND (:districtId IS NULL OR d.id = :districtId)
AND (:blockId IS NULL OR b.id = :blockId)
AND (
      :unrestricted = true
      OR sa.id IN :scopeSambhagIds
      OR d.id IN :scopeDistrictIds
      OR b.id IN :scopeBlockIds
)
    ORDER BY u.joiningDate ASC, u.createdAt DESC
""")
List<User> findUsersForJoiningDateExportScoped(
        @Param("fromDate") LocalDate fromDate,
        @Param("toDate") LocalDate toDate,
@Param("sambhagId") UUID sambhagId,
@Param("districtId") UUID districtId,
@Param("blockId") UUID blockId,

        @Param("unrestricted") boolean unrestricted,
@Param("scopeSambhagIds") List<UUID> scopeSambhagIds,
@Param("scopeDistrictIds") List<UUID> scopeDistrictIds,
@Param("scopeBlockIds") List<UUID> scopeBlockIds
);

@Query(
        value = """
                SELECT u
                FROM User u
                LEFT JOIN FETCH u.departmentState s
                LEFT JOIN FETCH u.departmentSambhag sa
                LEFT JOIN FETCH u.departmentDistrict d
                LEFT JOIN FETCH u.departmentBlock b
                LEFT JOIN FETCH u.assignedDeathCase adc
                WHERE u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER
                  AND (
                        u.status IS NULL
                        OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED
                  )
                  AND (:sambhagId IS NULL OR sa.id = :sambhagId)
                  AND (:districtId IS NULL OR d.id = :districtId)
                  AND (:blockId IS NULL OR b.id = :blockId)
                  AND (
                        :name IS NULL
                        OR LOWER(CONCAT(COALESCE(u.name, ''), ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :name, '%'))
                        OR LOWER(COALESCE(u.name, '')) LIKE LOWER(CONCAT('%', :name, '%'))
                        OR LOWER(COALESCE(u.surname, '')) LIKE LOWER(CONCAT('%', :name, '%'))
                  )
                  AND (:mobile IS NULL OR COALESCE(u.mobileNumber, '') LIKE CONCAT('%', :mobile, '%'))
                  AND (:userId IS NULL OR LOWER(COALESCE(u.id, '')) LIKE LOWER(CONCAT('%', :userId, '%')))
                ORDER BY u.createdAt DESC
                """,
        countQuery = """
                SELECT COUNT(u)
                FROM User u
                LEFT JOIN u.departmentSambhag sa
                LEFT JOIN u.departmentDistrict d
                LEFT JOIN u.departmentBlock b
                WHERE u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER
                  AND (
                        u.status IS NULL
                        OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED
                  )
                  AND (:sambhagId IS NULL OR sa.id = :sambhagId)
                  AND (:districtId IS NULL OR d.id = :districtId)
                  AND (:blockId IS NULL OR b.id = :blockId)
                  AND (
                        :name IS NULL
                        OR LOWER(CONCAT(COALESCE(u.name, ''), ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :name, '%'))
                        OR LOWER(COALESCE(u.name, '')) LIKE LOWER(CONCAT('%', :name, '%'))
                        OR LOWER(COALESCE(u.surname, '')) LIKE LOWER(CONCAT('%', :name, '%'))
                  )
                  AND (:mobile IS NULL OR COALESCE(u.mobileNumber, '') LIKE CONCAT('%', :mobile, '%'))
                  AND (:userId IS NULL OR LOWER(COALESCE(u.id, '')) LIKE LOWER(CONCAT('%', :userId, '%')))
                """
)
Page<User> findUserLookupWithFilters(
        @Param("sambhagId") UUID sambhagId,
        @Param("districtId") UUID districtId,
        @Param("blockId") UUID blockId,
        @Param("name") String name,
        @Param("mobile") String mobile,
        @Param("userId") String userId,
        Pageable pageable
);

@Query("""
    SELECT u
    FROM User u
    LEFT JOIN FETCH u.departmentState st
    LEFT JOIN FETCH u.departmentSambhag sa
    LEFT JOIN FETCH u.departmentDistrict d
    LEFT JOIN FETCH u.departmentBlock b
    WHERE u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER
      AND u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED
      AND u.retirementDate IS NOT NULL
      AND (:fromDate IS NULL OR u.retirementDate >= :fromDate)
      AND (:toDate IS NULL OR u.retirementDate <= :toDate)
      AND (:sambhagId IS NULL OR sa.id = :sambhagId)
AND (:districtId IS NULL OR d.id = :districtId)
AND (:blockId IS NULL OR b.id = :blockId)
AND (
      :unrestricted = true
      OR sa.id IN :scopeSambhagIds
      OR d.id IN :scopeDistrictIds
      OR b.id IN :scopeBlockIds
)
    ORDER BY u.retirementDate ASC, u.createdAt DESC
""")
List<User> findUsersForRetirementDateExportScoped(
        @Param("fromDate") LocalDate fromDate,
        @Param("toDate") LocalDate toDate,
@Param("sambhagId") UUID sambhagId,
@Param("districtId") UUID districtId,
@Param("blockId") UUID blockId,

        @Param("unrestricted") boolean unrestricted,
@Param("scopeSambhagIds") List<UUID> scopeSambhagIds,
@Param("scopeDistrictIds") List<UUID> scopeDistrictIds,
@Param("scopeBlockIds") List<UUID> scopeBlockIds
);

@Query("""
    SELECT COUNT(u)
    FROM User u
    WHERE u.assignedDeathCase.id = :deathCaseId
      AND u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER
      AND (
            u.status IS NULL
            OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED
      )
""")
long countAssignedUsersByDeathCaseId(@Param("deathCaseId") Long deathCaseId);
@Query("""
    SELECT u
    FROM User u
    WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND LOWER(TRIM(CONCAT(COALESCE(u.name, ''), ' ', COALESCE(u.surname, ''))))
          = LOWER(TRIM(:fullName))
    ORDER BY u.createdAt DESC
""")
List<User> findByFullNameIgnoreCase(@Param("fullName") String fullName);
@Query("""
    SELECT u
    FROM User u
    LEFT JOIN FETCH u.departmentState s
    LEFT JOIN FETCH u.departmentSambhag sa
    LEFT JOIN FETCH u.departmentDistrict d
    LEFT JOIN FETCH u.departmentBlock b
    LEFT JOIN FETCH u.assignedDeathCase adc
    WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER
      AND (:sambhagId IS NULL OR sa.id = :sambhagId)
      AND (:districtId IS NULL OR d.id = :districtId)
      AND (:blockId IS NULL OR b.id = :blockId)
      AND (:name IS NULL OR
           LOWER(CONCAT(COALESCE(u.name, ''), ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :name, '%')) OR
           LOWER(COALESCE(u.name, '')) LIKE LOWER(CONCAT('%', :name, '%')) OR
           LOWER(COALESCE(u.surname, '')) LIKE LOWER(CONCAT('%', :name, '%')))
      AND (:mobile IS NULL OR COALESCE(u.mobileNumber, '') LIKE CONCAT('%', :mobile, '%'))
      AND (:userId IS NULL OR LOWER(COALESCE(u.id, '')) LIKE LOWER(CONCAT('%', :userId, '%')))
      AND (
            u.department IS NULL OR TRIM(u.department) = ''
            OR u.departmentState IS NULL
            OR u.departmentSambhag IS NULL
            OR u.departmentDistrict IS NULL
            OR u.departmentBlock IS NULL
            OR u.schoolOfficeName IS NULL OR TRIM(u.schoolOfficeName) = ''
      )
      AND (
            :unrestricted = true
            OR sa.id IN :scopeSambhagIds
            OR d.id IN :scopeDistrictIds
            OR b.id IN :scopeBlockIds
      )
    ORDER BY u.createdAt DESC
""")
List<User> findPendingProfileUsersForExportScoped(
        @Param("sambhagId") UUID sambhagId,
        @Param("districtId") UUID districtId,
        @Param("blockId") UUID blockId,
        @Param("name") String name,
        @Param("mobile") String mobile,
        @Param("userId") String userId,
        @Param("unrestricted") boolean unrestricted,
        @Param("scopeSambhagIds") List<UUID> scopeSambhagIds,
        @Param("scopeDistrictIds") List<UUID> scopeDistrictIds,
        @Param("scopeBlockIds") List<UUID> scopeBlockIds
);
@Query("""
    SELECT u
    FROM User u
    LEFT JOIN FETCH u.departmentState s
    LEFT JOIN FETCH u.departmentSambhag sa
    LEFT JOIN FETCH u.departmentDistrict d
    LEFT JOIN FETCH u.departmentBlock b
    LEFT JOIN FETCH u.assignedDeathCase adc
    WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER
AND (:sambhagId IS NULL OR sa.id = :sambhagId)
AND (:districtId IS NULL OR d.id = :districtId)
AND (:blockId IS NULL OR b.id = :blockId)
      AND (:name IS NULL OR
           LOWER(CONCAT(COALESCE(u.name, ''), ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :name, '%')) OR
           LOWER(COALESCE(u.name, '')) LIKE LOWER(CONCAT('%', :name, '%')) OR
           LOWER(COALESCE(u.surname, '')) LIKE LOWER(CONCAT('%', :name, '%')))
      AND (:mobile IS NULL OR COALESCE(u.mobileNumber, '') LIKE CONCAT('%', :mobile, '%'))
      AND (:userId IS NULL OR LOWER(COALESCE(u.id, '')) LIKE LOWER(CONCAT('%', :userId, '%')))
      AND u.id NOT IN (
            SELECT DISTINCT r.user.id
            FROM Receipt r
            WHERE MONTH(r.paymentDate) = :month
              AND YEAR(r.paymentDate) = :year
              AND r.amount > 0
      )
     AND (
      :unrestricted = true
      OR sa.id IN :scopeSambhagIds
      OR d.id IN :scopeDistrictIds
      OR b.id IN :scopeBlockIds
)
    ORDER BY u.createdAt DESC
""")
List<User> searchNonDonorsForExportScoped(
        @Param("month") int month,
        @Param("year") int year,
        @Param("name") String name,
        @Param("mobile") String mobile,
        @Param("userId") String userId,
@Param("sambhagId") UUID sambhagId,
@Param("districtId") UUID districtId,
@Param("blockId") UUID blockId,
        @Param("unrestricted") boolean unrestricted,
@Param("scopeSambhagIds") List<UUID> scopeSambhagIds,
@Param("scopeDistrictIds") List<UUID> scopeDistrictIds,
@Param("scopeBlockIds") List<UUID> scopeBlockIds
);
@Query("""
    SELECT u
    FROM User u
    LEFT JOIN FETCH u.departmentState s
    LEFT JOIN FETCH u.departmentSambhag sa
    LEFT JOIN FETCH u.departmentDistrict d
    LEFT JOIN FETCH u.departmentBlock b
    LEFT JOIN FETCH u.assignedDeathCase adc
    WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER
AND (:sambhagId IS NULL OR sa.id = :sambhagId)
AND (:districtId IS NULL OR d.id = :districtId)
AND (:blockId IS NULL OR b.id = :blockId)
      AND NOT EXISTS (
          SELECT 1
          FROM Receipt r
          WHERE r.user.id = u.id
            AND r.amount > 0
      )
      AND (
      :unrestricted = true
      OR sa.id IN :scopeSambhagIds
      OR d.id IN :scopeDistrictIds
      OR b.id IN :scopeBlockIds
)
    ORDER BY u.createdAt DESC
""")
List<User> searchAllNonDonorsForExportScoped(
@Param("sambhagId") UUID sambhagId,
@Param("districtId") UUID districtId,
@Param("blockId") UUID blockId,
        @Param("unrestricted") boolean unrestricted,
@Param("scopeSambhagIds") List<UUID> scopeSambhagIds,
@Param("scopeDistrictIds") List<UUID> scopeDistrictIds,
@Param("scopeBlockIds") List<UUID> scopeBlockIds
);
    // ✅ Paginated query - fetch users with locations
@Query(value = "SELECT u FROM User u " +
       "LEFT JOIN FETCH u.departmentState s " +
       "LEFT JOIN FETCH u.departmentSambhag sa " +
       "LEFT JOIN FETCH u.departmentDistrict d " +
       "LEFT JOIN FETCH u.departmentBlock b " +
       "LEFT JOIN FETCH u.assignedDeathCase adc " +
       "WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED)",
       countQuery = "SELECT COUNT(u) FROM User u WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED)")
       Page<User> findAllWithLocations(Pageable pageable);

    // ✅ Filtered + Paginated query with Sambhag, District, Block, Name, Mobile, UserId filters
    @Query(
        value = """
                SELECT u
                FROM User u
                LEFT JOIN FETCH u.departmentState s
                LEFT JOIN FETCH u.departmentSambhag sa
                LEFT JOIN FETCH u.departmentDistrict d
                LEFT JOIN FETCH u.departmentBlock b
                LEFT JOIN FETCH u.assignedDeathCase adc
                WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND (:sambhagId IS NULL OR sa.id = :sambhagId)
                  AND (:districtId IS NULL OR d.id = :districtId)
                  AND (:blockId IS NULL OR b.id = :blockId)
                  AND (
                        :name IS NULL
                        OR LOWER(CONCAT(COALESCE(u.name, ''), ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :name, '%'))
                        OR LOWER(COALESCE(u.name, '')) LIKE LOWER(CONCAT('%', :name, '%'))
                        OR LOWER(COALESCE(u.surname, '')) LIKE LOWER(CONCAT('%', :name, '%'))
                  )
                  AND (:mobile IS NULL OR COALESCE(u.mobileNumber, '') LIKE CONCAT('%', :mobile, '%'))
                  AND (:userId IS NULL OR LOWER(COALESCE(u.id, '')) LIKE LOWER(CONCAT('%', :userId, '%')))
                """,
        countQuery = """
                SELECT COUNT(u)
                FROM User u
                LEFT JOIN u.departmentSambhag sa
                LEFT JOIN u.departmentDistrict d
                LEFT JOIN u.departmentBlock b
                WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND (:sambhagId IS NULL OR sa.id = :sambhagId)
                  AND (:districtId IS NULL OR d.id = :districtId)
                  AND (:blockId IS NULL OR b.id = :blockId)
                  AND (
                        :name IS NULL
                        OR LOWER(CONCAT(COALESCE(u.name, ''), ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :name, '%'))
                        OR LOWER(COALESCE(u.name, '')) LIKE LOWER(CONCAT('%', :name, '%'))
                        OR LOWER(COALESCE(u.surname, '')) LIKE LOWER(CONCAT('%', :name, '%'))
                  )
                  AND (:mobile IS NULL OR COALESCE(u.mobileNumber, '') LIKE CONCAT('%', :mobile, '%'))
                  AND (:userId IS NULL OR LOWER(COALESCE(u.id, '')) LIKE LOWER(CONCAT('%', :userId, '%')))
                """
)

Page<User> findAllWithFilters(
        @Param("sambhagId") UUID sambhagId,
        @Param("districtId") UUID districtId,
        @Param("blockId") UUID blockId,
        @Param("name") String name,
        @Param("mobile") String mobile,
        @Param("userId") String userId,
        Pageable pageable
);

// Jivan Dan members - latest successful payments first
@Query(
    value = """
            SELECT u
            FROM User u
            LEFT JOIN FETCH u.departmentState s
            LEFT JOIN FETCH u.departmentSambhag sa
            LEFT JOIN FETCH u.departmentDistrict d
            LEFT JOIN FETCH u.departmentBlock b
            LEFT JOIN FETCH u.assignedDeathCase adc
            WHERE (
                u.status IS NULL
                OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED
            )
              AND (:sambhagId IS NULL OR sa.id = :sambhagId)
              AND (:districtId IS NULL OR d.id = :districtId)
              AND (:blockId IS NULL OR b.id = :blockId)
              AND (
                    :name IS NULL
                    OR LOWER(CONCAT(COALESCE(u.name, ''), ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :name, '%'))
                    OR LOWER(COALESCE(u.name, '')) LIKE LOWER(CONCAT('%', :name, '%'))
                    OR LOWER(COALESCE(u.surname, '')) LIKE LOWER(CONCAT('%', :name, '%'))
              )
              AND (:mobile IS NULL OR COALESCE(u.mobileNumber, '') LIKE CONCAT('%', :mobile, '%'))
              AND (:userId IS NULL OR LOWER(COALESCE(u.id, '')) LIKE LOWER(CONCAT('%', :userId, '%')))
            ORDER BY (
                SELECT MAX(p.paidAt)
                FROM AnnualMembershipPayment p
                WHERE p.user.id = u.id
                  AND p.status = com.example.kalyan_kosh_api.entity.AnnualMembershipPaymentStatus.PAID
            ) DESC NULLS LAST,
            u.createdAt DESC,
            u.id ASC
            """,
    countQuery = """
            SELECT COUNT(u)
            FROM User u
            LEFT JOIN u.departmentSambhag sa
            LEFT JOIN u.departmentDistrict d
            LEFT JOIN u.departmentBlock b
            WHERE (
                u.status IS NULL
                OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED
            )
              AND (:sambhagId IS NULL OR sa.id = :sambhagId)
              AND (:districtId IS NULL OR d.id = :districtId)
              AND (:blockId IS NULL OR b.id = :blockId)
              AND (
                    :name IS NULL
                    OR LOWER(CONCAT(COALESCE(u.name, ''), ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :name, '%'))
                    OR LOWER(COALESCE(u.name, '')) LIKE LOWER(CONCAT('%', :name, '%'))
                    OR LOWER(COALESCE(u.surname, '')) LIKE LOWER(CONCAT('%', :name, '%'))
              )
              AND (:mobile IS NULL OR COALESCE(u.mobileNumber, '') LIKE CONCAT('%', :mobile, '%'))
              AND (:userId IS NULL OR LOWER(COALESCE(u.id, '')) LIKE LOWER(CONCAT('%', :userId, '%')))
            """
)
Page<User> findJivandanMembersWithFilters(
        @Param("sambhagId") UUID sambhagId,
        @Param("districtId") UUID districtId,
        @Param("blockId") UUID blockId,
        @Param("name") String name,
        @Param("mobile") String mobile,
        @Param("userId") String userId,
        Pageable pageable
);

// Count active annual memberships across all records matching the public list filters.
@Query("""
            SELECT COUNT(u)
            FROM User u
            LEFT JOIN u.departmentSambhag sa
            LEFT JOIN u.departmentDistrict d
            LEFT JOIN u.departmentBlock b
            WHERE (
                u.status IS NULL
                OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED
            )
              AND (:sambhagId IS NULL OR sa.id = :sambhagId)
              AND (:districtId IS NULL OR d.id = :districtId)
              AND (:blockId IS NULL OR b.id = :blockId)
              AND (
                    :name IS NULL
                    OR LOWER(CONCAT(COALESCE(u.name, ''), ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :name, '%'))
                    OR LOWER(COALESCE(u.name, '')) LIKE LOWER(CONCAT('%', :name, '%'))
                    OR LOWER(COALESCE(u.surname, '')) LIKE LOWER(CONCAT('%', :name, '%'))
              )
              AND (:mobile IS NULL OR COALESCE(u.mobileNumber, '') LIKE CONCAT('%', :mobile, '%'))
              AND (:userId IS NULL OR LOWER(COALESCE(u.id, '')) LIKE LOWER(CONCAT('%', :userId, '%')))
              AND EXISTS (
                  SELECT m.id
                  FROM AnnualMembership m
                  WHERE m.user.id = u.id
                    AND m.startDate <= :today
                    AND m.endDate >= :today
                    AND m.status <> com.example.kalyan_kosh_api.entity.AnnualMembershipStatus.CANCELLED
                    AND NOT EXISTS (
                        SELECT newer.id
                        FROM AnnualMembership newer
                        WHERE newer.user.id = u.id
                          AND (
                              newer.startDate > m.startDate
                              OR (newer.startDate = m.startDate AND newer.id > m.id)
                          )
                    )
              )
            """)
long countActiveJivandanMembersWithFilters(
        @Param("sambhagId") UUID sambhagId,
        @Param("districtId") UUID districtId,
        @Param("blockId") UUID blockId,
        @Param("name") String name,
        @Param("mobile") String mobile,
        @Param("userId") String userId,
        @Param("today") LocalDate today
);


@Query("""
    SELECT u
    FROM User u
    LEFT JOIN FETCH u.departmentState s
    LEFT JOIN FETCH u.departmentSambhag sa
    LEFT JOIN FETCH u.departmentDistrict d
    LEFT JOIN FETCH u.departmentBlock b
    WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER
      AND (
            u.department IS NULL OR TRIM(u.department) = ''
            OR u.departmentState IS NULL
            OR u.departmentSambhag IS NULL
            OR u.departmentDistrict IS NULL
            OR u.departmentBlock IS NULL
            OR u.schoolOfficeName IS NULL OR TRIM(u.schoolOfficeName) = ''
      )
    ORDER BY u.createdAt DESC
""")
List<User> findLivePendingProfileUsers();
@Query(
    value = "SELECT u FROM User u " +
            "LEFT JOIN FETCH u.departmentState s " +
            "LEFT JOIN FETCH u.departmentSambhag sa " +
            "LEFT JOIN FETCH u.departmentDistrict d " +
            "LEFT JOIN FETCH u.departmentBlock b " +
            "WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND NOT (u.id = :reservedSuperAdminId AND u.role = :reservedSuperAdminRole) " +
            "AND (:userId IS NULL OR LOWER(u.id) LIKE LOWER(CONCAT('%', :userId, '%'))) " +
            "AND (:name IS NULL OR LOWER(CONCAT(COALESCE(u.name, ''), ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :name, '%')) " +
            "     OR LOWER(COALESCE(u.name, '')) LIKE LOWER(CONCAT('%', :name, '%')) " +
            "     OR LOWER(COALESCE(u.surname, '')) LIKE LOWER(CONCAT('%', :name, '%'))) " +
            "AND (:email IS NULL OR LOWER(COALESCE(u.email, '')) LIKE LOWER(CONCAT('%', :email, '%'))) " +
            "AND (:mobileNumber IS NULL OR COALESCE(u.mobileNumber, '') LIKE CONCAT('%', :mobileNumber, '%')) " +
            "AND (:role IS NULL OR u.role = :role) " +
            "AND (:status IS NULL OR u.status = :status) " +
            "AND (:sambhag IS NULL OR LOWER(COALESCE(sa.name, '')) LIKE LOWER(CONCAT('%', :sambhag, '%'))) " +
            "AND (:district IS NULL OR LOWER(COALESCE(d.name, '')) LIKE LOWER(CONCAT('%', :district, '%'))) " +
            "AND (:block IS NULL OR LOWER(COALESCE(b.name, '')) LIKE LOWER(CONCAT('%', :block, '%')))",
    countQuery = "SELECT COUNT(u) FROM User u " +
            "LEFT JOIN u.departmentSambhag sa " +
            "LEFT JOIN u.departmentDistrict d " +
            "LEFT JOIN u.departmentBlock b " +
            "WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND NOT (u.id = :reservedSuperAdminId AND u.role = :reservedSuperAdminRole) " +
            "AND (:userId IS NULL OR LOWER(u.id) LIKE LOWER(CONCAT('%', :userId, '%'))) " +
            "AND (:name IS NULL OR LOWER(CONCAT(COALESCE(u.name, ''), ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :name, '%')) " +
            "     OR LOWER(COALESCE(u.name, '')) LIKE LOWER(CONCAT('%', :name, '%')) " +
            "     OR LOWER(COALESCE(u.surname, '')) LIKE LOWER(CONCAT('%', :name, '%'))) " +
            "AND (:email IS NULL OR LOWER(COALESCE(u.email, '')) LIKE LOWER(CONCAT('%', :email, '%'))) " +
            "AND (:mobileNumber IS NULL OR COALESCE(u.mobileNumber, '') LIKE CONCAT('%', :mobileNumber, '%')) " +
            "AND (:role IS NULL OR u.role = :role) " +
            "AND (:status IS NULL OR u.status = :status) " +
            "AND (:sambhag IS NULL OR LOWER(COALESCE(sa.name, '')) LIKE LOWER(CONCAT('%', :sambhag, '%'))) " +
            "AND (:district IS NULL OR LOWER(COALESCE(d.name, '')) LIKE LOWER(CONCAT('%', :district, '%'))) " +
            "AND (:block IS NULL OR LOWER(COALESCE(b.name, '')) LIKE LOWER(CONCAT('%', :block, '%')))"
)
Page<User> searchAdminUsers(
        @Param("userId") String userId,
        @Param("name") String name,
        @Param("email") String email,
        @Param("mobileNumber") String mobileNumber,
        @Param("role") Role role,
        @Param("status") UserStatus status,
        @Param("sambhag") String sambhag,
        @Param("district") String district,
        @Param("block") String block,
        @Param("reservedSuperAdminId") String reservedSuperAdminId,
        @Param("reservedSuperAdminRole") Role reservedSuperAdminRole,
        Pageable pageable
);
    // ✅ Fetch single user with location relationships
    @Query("SELECT u FROM User u " +
           "LEFT JOIN FETCH u.departmentState s " +
           "LEFT JOIN FETCH u.departmentSambhag sa " +
           "LEFT JOIN FETCH u.departmentDistrict d " +
           "LEFT JOIN FETCH u.departmentBlock b " +
            "LEFT JOIN FETCH u.assignedDeathCase adc " +
           "WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND u.id = :id")
    Optional<User> findByIdWithLocations(String id);

    // ✅ Find non-donors (users who haven't donated in a specific month/year)
    @Query("SELECT u FROM User u " +
           "LEFT JOIN FETCH u.departmentState s " +
           "LEFT JOIN FETCH u.departmentSambhag sa " +
           "LEFT JOIN FETCH u.departmentDistrict d " +
           "LEFT JOIN FETCH u.departmentBlock b " +
           "WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND u.id NOT IN (" +
           "    SELECT DISTINCT r.user.id FROM Receipt r " +
           "    WHERE MONTH(r.paymentDate) = :month " +
           "    AND YEAR(r.paymentDate) = :year" +
           ")")
    List<User> findNonDonors(@Param("month") int month, @Param("year") int year);

    // ✅ Find non-donors with pagination
    @Query(value = "SELECT u FROM User u " +
           "LEFT JOIN FETCH u.departmentState s " +
           "LEFT JOIN FETCH u.departmentSambhag sa " +
           "LEFT JOIN FETCH u.departmentDistrict d " +
           "LEFT JOIN FETCH u.departmentBlock b " +
           "WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND u.id NOT IN (" +
           "    SELECT DISTINCT r.user.id FROM Receipt r " +
           "    WHERE MONTH(r.paymentDate) = :month " +
           "    AND YEAR(r.paymentDate) = :year" +
           ")",
           countQuery = "SELECT COUNT(u) FROM User u " +
           "WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND u.id NOT IN (" +
           "    SELECT DISTINCT r.user.id FROM Receipt r " +
           "    WHERE MONTH(r.paymentDate) = :month " +
           "    AND YEAR(r.paymentDate) = :year" +
           ")")
    Page<User> findNonDonorsPaginated(@Param("month") int month, @Param("year") int year, Pageable pageable);

//no utr

// ✅ Users who never uploaded even a single UTR ever
@Query(
    value = """
        SELECT u
        FROM User u
        LEFT JOIN FETCH u.departmentState s
        LEFT JOIN FETCH u.departmentSambhag sa
        LEFT JOIN FETCH u.departmentDistrict d
        LEFT JOIN FETCH u.departmentBlock b
        LEFT JOIN FETCH u.assignedDeathCase adc
        WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER
          AND NOT EXISTS (
              SELECT 1
              FROM Receipt r
              WHERE r.user.id = u.id
                AND r.utrNumber IS NOT NULL
                AND TRIM(r.utrNumber) <> ''
          )
        """,
    countQuery = """
        SELECT COUNT(u)
        FROM User u
        WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER
          AND NOT EXISTS (
              SELECT 1
              FROM Receipt r
              WHERE r.user.id = u.id
                AND r.utrNumber IS NOT NULL
                AND TRIM(r.utrNumber) <> ''
          )
        """
)
Page<User> findNoUtrEverUsersPaginated(Pageable pageable);

@Query(
    value = """
        SELECT u
        FROM User u
        LEFT JOIN FETCH u.departmentState s
        LEFT JOIN FETCH u.departmentSambhag sa
        LEFT JOIN FETCH u.departmentDistrict d
        LEFT JOIN FETCH u.departmentBlock b
        LEFT JOIN FETCH u.assignedDeathCase adc
        WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER
          AND (:name IS NULL OR
               LOWER(CONCAT(COALESCE(u.name, ''), ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :name, '%')) OR
               LOWER(COALESCE(u.name, '')) LIKE LOWER(CONCAT('%', :name, '%')) OR
               LOWER(COALESCE(u.surname, '')) LIKE LOWER(CONCAT('%', :name, '%')))
          AND (:mobile IS NULL OR COALESCE(u.mobileNumber, '') LIKE CONCAT('%', :mobile, '%'))
          AND (:userId IS NULL OR COALESCE(u.id, '') LIKE CONCAT('%', :userId, '%'))
          AND (:sambhag IS NULL OR LOWER(COALESCE(sa.name, '')) LIKE LOWER(CONCAT('%', :sambhag, '%')))
          AND (:district IS NULL OR LOWER(COALESCE(d.name, '')) LIKE LOWER(CONCAT('%', :district, '%')))
          AND (:block IS NULL OR LOWER(COALESCE(b.name, '')) LIKE LOWER(CONCAT('%', :block, '%')))
          AND NOT EXISTS (
              SELECT 1
              FROM Receipt r
              WHERE r.user.id = u.id
                AND r.utrNumber IS NOT NULL
                AND TRIM(r.utrNumber) <> ''
          )
        """,
    countQuery = """
        SELECT COUNT(u)
        FROM User u
        LEFT JOIN u.departmentSambhag sa
        LEFT JOIN u.departmentDistrict d
        LEFT JOIN u.departmentBlock b
        WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER
          AND (:name IS NULL OR
               LOWER(CONCAT(COALESCE(u.name, ''), ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :name, '%')) OR
               LOWER(COALESCE(u.name, '')) LIKE LOWER(CONCAT('%', :name, '%')) OR
               LOWER(COALESCE(u.surname, '')) LIKE LOWER(CONCAT('%', :name, '%')))
          AND (:mobile IS NULL OR COALESCE(u.mobileNumber, '') LIKE CONCAT('%', :mobile, '%'))
          AND (:userId IS NULL OR COALESCE(u.id, '') LIKE CONCAT('%', :userId, '%'))
          AND (:sambhag IS NULL OR LOWER(COALESCE(sa.name, '')) LIKE LOWER(CONCAT('%', :sambhag, '%')))
          AND (:district IS NULL OR LOWER(COALESCE(d.name, '')) LIKE LOWER(CONCAT('%', :district, '%')))
          AND (:block IS NULL OR LOWER(COALESCE(b.name, '')) LIKE LOWER(CONCAT('%', :block, '%')))
          AND NOT EXISTS (
              SELECT 1
              FROM Receipt r
              WHERE r.user.id = u.id
                AND r.utrNumber IS NOT NULL
                AND TRIM(r.utrNumber) <> ''
          )
        """
)
Page<User> searchNoUtrEverUsersPaginated(
        @Param("name") String name,
        @Param("mobile") String mobile,
        @Param("userId") String userId,
        @Param("sambhag") String sambhag,
        @Param("district") String district,
        @Param("block") String block,
        Pageable pageable
);
//zero export
@Query("""
    SELECT u
    FROM User u
    LEFT JOIN FETCH u.departmentState s
    LEFT JOIN FETCH u.departmentSambhag sa
    LEFT JOIN FETCH u.departmentDistrict d
    LEFT JOIN FETCH u.departmentBlock b
    LEFT JOIN FETCH u.assignedDeathCase adc
    WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER
      AND (:name IS NULL OR
           LOWER(CONCAT(COALESCE(u.name, ''), ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :name, '%')) OR
           LOWER(COALESCE(u.name, '')) LIKE LOWER(CONCAT('%', :name, '%')) OR
           LOWER(COALESCE(u.surname, '')) LIKE LOWER(CONCAT('%', :name, '%')))
      AND (:mobile IS NULL OR COALESCE(u.mobileNumber, '') LIKE CONCAT('%', :mobile, '%'))
      AND (:userId IS NULL OR COALESCE(u.id, '') LIKE CONCAT('%', :userId, '%'))
      AND (:sambhag IS NULL OR LOWER(COALESCE(sa.name, '')) LIKE LOWER(CONCAT('%', :sambhag, '%')))
      AND (:district IS NULL OR LOWER(COALESCE(d.name, '')) LIKE LOWER(CONCAT('%', :district, '%')))
      AND (:block IS NULL OR LOWER(COALESCE(b.name, '')) LIKE LOWER(CONCAT('%', :block, '%')))
      AND NOT EXISTS (
          SELECT 1
          FROM Receipt r
          WHERE r.user.id = u.id
            AND r.utrNumber IS NOT NULL
            AND TRIM(r.utrNumber) <> ''
      )
    ORDER BY u.createdAt DESC
""")
List<User> searchNoUtrEverUsersForExport(
        @Param("name") String name,
        @Param("mobile") String mobile,
        @Param("userId") String userId,
        @Param("sambhag") String sambhag,
        @Param("district") String district,
        @Param("block") String block
);
//filter users
@Query("""
    SELECT u
    FROM User u
    LEFT JOIN FETCH u.departmentState s
    LEFT JOIN FETCH u.departmentSambhag sa
    LEFT JOIN FETCH u.departmentDistrict d
    LEFT JOIN FETCH u.departmentBlock b
    LEFT JOIN FETCH u.assignedDeathCase adc
    WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER
    AND (:sambhagId IS NULL OR sa.id = :sambhagId)
      AND (:districtId IS NULL OR d.id = :districtId)
      AND (:blockId IS NULL OR b.id = :blockId)
      AND (:name IS NULL OR
           LOWER(CONCAT(COALESCE(u.name, ''), ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :name, '%')) OR
           LOWER(COALESCE(u.name, '')) LIKE LOWER(CONCAT('%', :name, '%')) OR
           LOWER(COALESCE(u.surname, '')) LIKE LOWER(CONCAT('%', :name, '%')))
      AND (:mobile IS NULL OR COALESCE(u.mobileNumber, '') LIKE CONCAT('%', :mobile, '%'))
      AND (:userId IS NULL OR LOWER(COALESCE(u.id, '')) LIKE LOWER(CONCAT('%', :userId, '%')))
    ORDER BY u.createdAt DESC
""")
List<User> findAllUsersForExport(
        @Param("sambhagId") String sambhagId,
        @Param("districtId") String districtId,
        @Param("blockId") String blockId,
        @Param("name") String name,
        @Param("mobile") String mobile,
        @Param("userId") String userId
);
// ✅ Filtered + Paginated query for pending-profile users only
@Query(
    value = """
        SELECT u
        FROM User u
        LEFT JOIN FETCH u.departmentState s
        LEFT JOIN FETCH u.departmentSambhag sa
        LEFT JOIN FETCH u.departmentDistrict d
        LEFT JOIN FETCH u.departmentBlock b
        LEFT JOIN u.assignedDeathCase adc
        WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER
          AND (:name IS NULL OR
               LOWER(CONCAT(COALESCE(u.name, ''), ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :name, '%')) OR
               LOWER(COALESCE(u.name, '')) LIKE LOWER(CONCAT('%', :name, '%')) OR
               LOWER(COALESCE(u.surname, '')) LIKE LOWER(CONCAT('%', :name, '%')))
          AND (:mobile IS NULL OR COALESCE(u.mobileNumber, '') LIKE CONCAT('%', :mobile, '%'))
          AND (:userId IS NULL OR COALESCE(u.id, '') LIKE CONCAT('%', :userId, '%'))
          AND (:sambhag IS NULL OR LOWER(COALESCE(sa.name, '')) LIKE LOWER(CONCAT('%', :sambhag, '%')))
          AND (:district IS NULL OR LOWER(COALESCE(d.name, '')) LIKE LOWER(CONCAT('%', :district, '%')))
          AND (:block IS NULL OR LOWER(COALESCE(b.name, '')) LIKE LOWER(CONCAT('%', :block, '%')))
          AND (
                (
                  :beneficiaryId IS NULL
                  AND :openOnly = false
                  AND NOT EXISTS (
                      SELECT 1
                      FROM Receipt r
                      WHERE r.user.id = u.id
                        AND r.amount > 0
                  )
                )
                OR
                (
                  :beneficiaryId IS NULL
                  AND :openOnly = true
                  AND adc IS NOT NULL
                  AND adc.status = com.example.kalyan_kosh_api.entity.DeathCaseStatus.OPEN
                  AND NOT EXISTS (
                      SELECT 1
                      FROM Receipt r
                      WHERE r.user.id = u.id
                        AND r.deathCase IS NOT NULL
                        AND r.deathCase.id = adc.id
                        AND r.amount > 0
                  )
                )
                OR
                (
                  :beneficiaryId IS NOT NULL
                  AND adc.id = :beneficiaryId
                  AND NOT EXISTS (
                      SELECT 1
                      FROM Receipt r
                      WHERE r.user.id = u.id
                        AND r.deathCase IS NOT NULL
                        AND r.deathCase.id = :beneficiaryId
                        AND r.amount > 0
                  )
                )
          )
        """,
    countQuery = """
        SELECT COUNT(u)
        FROM User u
        LEFT JOIN u.departmentState s
        LEFT JOIN u.departmentSambhag sa
        LEFT JOIN u.departmentDistrict d
        LEFT JOIN u.departmentBlock b
        LEFT JOIN u.assignedDeathCase adc
        WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER
          AND (:name IS NULL OR
               LOWER(CONCAT(COALESCE(u.name, ''), ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :name, '%')) OR
               LOWER(COALESCE(u.name, '')) LIKE LOWER(CONCAT('%', :name, '%')) OR
               LOWER(COALESCE(u.surname, '')) LIKE LOWER(CONCAT('%', :name, '%')))
          AND (:mobile IS NULL OR COALESCE(u.mobileNumber, '') LIKE CONCAT('%', :mobile, '%'))
          AND (:userId IS NULL OR COALESCE(u.id, '') LIKE CONCAT('%', :userId, '%'))
          AND (:sambhag IS NULL OR LOWER(COALESCE(sa.name, '')) LIKE LOWER(CONCAT('%', :sambhag, '%')))
          AND (:district IS NULL OR LOWER(COALESCE(d.name, '')) LIKE LOWER(CONCAT('%', :district, '%')))
          AND (:block IS NULL OR LOWER(COALESCE(b.name, '')) LIKE LOWER(CONCAT('%', :block, '%')))
          AND (
                (
                  :beneficiaryId IS NULL
                  AND :openOnly = false
                  AND NOT EXISTS (
                      SELECT 1
                      FROM Receipt r
                      WHERE r.user.id = u.id
                        AND r.amount > 0
                  )
                )
                OR
                (
                  :beneficiaryId IS NULL
                  AND :openOnly = true
                  AND adc IS NOT NULL
                  AND adc.status = com.example.kalyan_kosh_api.entity.DeathCaseStatus.OPEN
                  AND NOT EXISTS (
                      SELECT 1
                      FROM Receipt r
                      WHERE r.user.id = u.id
                        AND r.deathCase IS NOT NULL
                        AND r.deathCase.id = adc.id
                        AND r.amount > 0
                  )
                )
                OR
                (
                  :beneficiaryId IS NOT NULL
                  AND adc.id = :beneficiaryId
                  AND NOT EXISTS (
                      SELECT 1
                      FROM Receipt r
                      WHERE r.user.id = u.id
                        AND r.deathCase IS NOT NULL
                        AND r.deathCase.id = :beneficiaryId
                        AND r.amount > 0
                  )
                )
          )
        """
)
Page<User> searchNonDonorsByBeneficiaryPaginated(
        @Param("beneficiaryId") Long beneficiaryId,
        @Param("openOnly") boolean openOnly,
        @Param("name") String name,
        @Param("mobile") String mobile,
        @Param("userId") String userId,
        @Param("sambhag") String sambhag,
        @Param("district") String district,
        @Param("block") String block,
        Pageable pageable
);

@Query(value = "SELECT u FROM User u " +
       "LEFT JOIN FETCH u.departmentState s " +
       "LEFT JOIN FETCH u.departmentSambhag sa " +
       "LEFT JOIN FETCH u.departmentDistrict d " +
       "LEFT JOIN FETCH u.departmentBlock b " +
       "WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND (" +
       "   u.department IS NULL OR TRIM(u.department) = '' " +
       "   OR u.departmentState IS NULL " +
       "   OR u.departmentSambhag IS NULL " +
       "   OR u.departmentDistrict IS NULL " +
       "   OR u.departmentBlock IS NULL " +
       "   OR u.schoolOfficeName IS NULL OR TRIM(u.schoolOfficeName) = ''" +
       ") " +
       "AND (:sambhagId IS NULL OR sa.id = :sambhagId) " +
       "AND (:districtId IS NULL OR d.id = :districtId) " +
       "AND (:blockId IS NULL OR b.id = :blockId) " +
       "AND (:name IS NULL OR LOWER(CONCAT(u.name, ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :name, '%')) " +
       "     OR LOWER(u.name) LIKE LOWER(CONCAT('%', :name, '%')) " +
       "     OR LOWER(u.surname) LIKE LOWER(CONCAT('%', :name, '%'))) " +
       "AND (:mobile IS NULL OR u.mobileNumber LIKE CONCAT('%', :mobile, '%')) " +
       "AND (:userId IS NULL OR LOWER(u.id) LIKE LOWER(CONCAT('%', :userId, '%')))",
       countQuery = "SELECT COUNT(u) FROM User u " +
       "LEFT JOIN u.departmentSambhag sa " +
       "LEFT JOIN u.departmentDistrict d " +
       "LEFT JOIN u.departmentBlock b " +
       "WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND (" +
       "   u.department IS NULL OR TRIM(u.department) = '' " +
       "   OR u.departmentState IS NULL " +
       "   OR u.departmentSambhag IS NULL " +
       "   OR u.departmentDistrict IS NULL " +
       "   OR u.departmentBlock IS NULL " +
       "   OR u.schoolOfficeName IS NULL OR TRIM(u.schoolOfficeName) = ''" +
       ") " +
       "AND (:sambhagId IS NULL OR sa.id = :sambhagId) " +
       "AND (:districtId IS NULL OR d.id = :districtId) " +
       "AND (:blockId IS NULL OR b.id = :blockId) " +
       "AND (:name IS NULL OR LOWER(CONCAT(u.name, ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :name, '%')) " +
       "     OR LOWER(u.name) LIKE LOWER(CONCAT('%', :name, '%')) " +
       "     OR LOWER(u.surname) LIKE LOWER(CONCAT('%', :name, '%'))) " +
       "AND (:mobile IS NULL OR u.mobileNumber LIKE CONCAT('%', :mobile, '%')) " +
       "AND (:userId IS NULL OR LOWER(u.id) LIKE LOWER(CONCAT('%', :userId, '%')))")
Page<User> findPendingProfileUsersWithFilters(
        @Param("sambhagId") String sambhagId,
        @Param("districtId") String districtId,
        @Param("blockId") String blockId,
        @Param("name") String name,
        @Param("mobile") String mobile,
        @Param("userId") String userId,
        Pageable pageable
);

@Query("SELECT u FROM User u " +
       "LEFT JOIN FETCH u.departmentState s " +
       "LEFT JOIN FETCH u.departmentSambhag sa " +
       "LEFT JOIN FETCH u.departmentDistrict d " +
       "LEFT JOIN FETCH u.departmentBlock b " +
       "WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND u.id NOT IN (" +
       "    SELECT DISTINCT r.user.id FROM Receipt r " +
       "    WHERE MONTH(r.paymentDate) = :month " +
       "    AND YEAR(r.paymentDate) = :year" +
       ") " +
       "AND (:name IS NULL OR LOWER(CONCAT(u.name, ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :name, '%')) " +
       "     OR LOWER(u.name) LIKE LOWER(CONCAT('%', :name, '%')) " +
       "     OR LOWER(u.surname) LIKE LOWER(CONCAT('%', :name, '%'))) " +
       "AND (:mobile IS NULL OR u.mobileNumber LIKE CONCAT('%', :mobile, '%')) " +
       "AND (:userId IS NULL OR u.id LIKE CONCAT('%', :userId, '%')) " +
       "AND (:sambhag IS NULL OR LOWER(COALESCE(sa.name, '')) LIKE LOWER(CONCAT('%', :sambhag, '%'))) " +
       "AND (:district IS NULL OR LOWER(COALESCE(d.name, '')) LIKE LOWER(CONCAT('%', :district, '%'))) " +
       "AND (:block IS NULL OR LOWER(COALESCE(b.name, '')) LIKE LOWER(CONCAT('%', :block, '%')))")
List<User> searchNonDonorsForExport(
        @Param("month") int month,
        @Param("year") int year,
        @Param("name") String name,
        @Param("mobile") String mobile,
        @Param("userId") String userId,
        @Param("sambhag") String sambhag,
        @Param("district") String district,
        @Param("block") String block
);

@Query("SELECT u FROM User u " +
       "LEFT JOIN FETCH u.departmentState s " +
       "LEFT JOIN FETCH u.departmentSambhag sa " +
       "LEFT JOIN FETCH u.departmentDistrict d " +
       "LEFT JOIN FETCH u.departmentBlock b " +
       "WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER " +
       "AND (" +
       "   u.department IS NULL OR TRIM(u.department) = '' " +
       "   OR u.departmentState IS NULL " +
       "   OR u.departmentSambhag IS NULL " +
       "   OR u.departmentDistrict IS NULL " +
       "   OR u.departmentBlock IS NULL " +
       "   OR u.schoolOfficeName IS NULL OR TRIM(u.schoolOfficeName) = ''" +
       ") " +
       "AND (:sambhagId IS NULL OR sa.id = :sambhagId) " +
       "AND (:districtId IS NULL OR d.id = :districtId) " +
       "AND (:blockId IS NULL OR b.id = :blockId) " +
       "AND (:name IS NULL OR LOWER(CONCAT(u.name, ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :name, '%')) " +
       "     OR LOWER(u.name) LIKE LOWER(CONCAT('%', :name, '%')) " +
       "     OR LOWER(u.surname) LIKE LOWER(CONCAT('%', :name, '%'))) " +
       "AND (:mobile IS NULL OR u.mobileNumber LIKE CONCAT('%', :mobile, '%')) " +
       "AND (:userId IS NULL OR LOWER(u.id) LIKE LOWER(CONCAT('%', :userId, '%')))")
List<User> findPendingProfileUsersForExport(
        @Param("sambhagId") String sambhagId,
        @Param("districtId") String districtId,
        @Param("blockId") String blockId,
        @Param("name") String name,
        @Param("mobile") String mobile,
        @Param("userId") String userId
);
@Query(
    value = """
        SELECT u
        FROM User u
        LEFT JOIN FETCH u.departmentState st
        LEFT JOIN FETCH u.departmentSambhag sa
        LEFT JOIN FETCH u.departmentDistrict d
        LEFT JOIN FETCH u.departmentBlock b
        WHERE u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER
          AND u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED
          AND u.joiningDate IS NOT NULL
          AND (:fromDate IS NULL OR u.joiningDate >= :fromDate)
          AND (:toDate IS NULL OR u.joiningDate <= :toDate)
          AND (:sambhagId IS NULL OR sa.id = :sambhagId)
          AND (:districtId IS NULL OR d.id = :districtId)
          AND (:blockId IS NULL OR b.id = :blockId)
          AND (
                :search IS NULL
                OR LOWER(COALESCE(u.id, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(CONCAT(COALESCE(u.name, ''), ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(COALESCE(u.email, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                OR COALESCE(u.mobileNumber, '') LIKE CONCAT('%', :search, '%')
                OR LOWER(COALESCE(u.departmentUniqueId, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(COALESCE(u.schoolOfficeName, '')) LIKE LOWER(CONCAT('%', :search, '%'))
          )
          AND (
                :unrestricted = true
                OR sa.id IN :scopeSambhagIds
                OR d.id IN :scopeDistrictIds
                OR b.id IN :scopeBlockIds
          )
        ORDER BY u.joiningDate ASC, u.createdAt DESC
    """,
    countQuery = """
        SELECT COUNT(u)
        FROM User u
        LEFT JOIN u.departmentSambhag sa
        LEFT JOIN u.departmentDistrict d
        LEFT JOIN u.departmentBlock b
        WHERE u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER
          AND u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED
          AND u.joiningDate IS NOT NULL
          AND (:fromDate IS NULL OR u.joiningDate >= :fromDate)
          AND (:toDate IS NULL OR u.joiningDate <= :toDate)
AND (:sambhagId IS NULL OR sa.id = :sambhagId)
AND (:districtId IS NULL OR d.id = :districtId)
AND (:blockId IS NULL OR b.id = :blockId)
          AND (
                :search IS NULL
                OR LOWER(COALESCE(u.id, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(CONCAT(COALESCE(u.name, ''), ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(COALESCE(u.email, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                OR COALESCE(u.mobileNumber, '') LIKE CONCAT('%', :search, '%')
                OR LOWER(COALESCE(u.departmentUniqueId, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(COALESCE(u.schoolOfficeName, '')) LIKE LOWER(CONCAT('%', :search, '%'))
          )
         AND (
      :unrestricted = true
      OR sa.id IN :scopeSambhagIds
      OR d.id IN :scopeDistrictIds
      OR b.id IN :scopeBlockIds
)

    """
)
Page<User> findUsersForJoiningDateReport(
        @Param("fromDate") LocalDate fromDate,
        @Param("toDate") LocalDate toDate,
@Param("sambhagId") UUID sambhagId,
@Param("districtId") UUID districtId,
@Param("blockId") UUID blockId,
        @Param("search") String search,
        @Param("unrestricted") boolean unrestricted,
@Param("scopeSambhagIds") List<UUID> scopeSambhagIds,
@Param("scopeDistrictIds") List<UUID> scopeDistrictIds,
@Param("scopeBlockIds") List<UUID> scopeBlockIds,
        Pageable pageable
);

@Query(
    value = """
        SELECT u
        FROM User u
        LEFT JOIN FETCH u.departmentState st
        LEFT JOIN FETCH u.departmentSambhag sa
        LEFT JOIN FETCH u.departmentDistrict d
        LEFT JOIN FETCH u.departmentBlock b
        WHERE u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER
          AND u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED
          AND u.retirementDate IS NOT NULL
          AND (:fromDate IS NULL OR u.retirementDate >= :fromDate)
          AND (:toDate IS NULL OR u.retirementDate <= :toDate)
          AND (:sambhagId IS NULL OR sa.id = :sambhagId)
          AND (:districtId IS NULL OR d.id = :districtId)
          AND (:blockId IS NULL OR b.id = :blockId)
          AND (
                :search IS NULL
                OR LOWER(COALESCE(u.id, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(CONCAT(COALESCE(u.name, ''), ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(COALESCE(u.email, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                OR COALESCE(u.mobileNumber, '') LIKE CONCAT('%', :search, '%')
                OR LOWER(COALESCE(u.departmentUniqueId, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(COALESCE(u.schoolOfficeName, '')) LIKE LOWER(CONCAT('%', :search, '%'))
          )
          AND (
                :unrestricted = true
                OR sa.id IN :scopeSambhagIds
                OR d.id IN :scopeDistrictIds
                OR b.id IN :scopeBlockIds
          )
        ORDER BY u.retirementDate ASC, u.createdAt DESC
    """,
    countQuery = """
        SELECT COUNT(u)
        FROM User u
        LEFT JOIN u.departmentSambhag sa
        LEFT JOIN u.departmentDistrict d
        LEFT JOIN u.departmentBlock b
        WHERE u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER
          AND u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED
          AND u.retirementDate IS NOT NULL
          AND (:fromDate IS NULL OR u.retirementDate >= :fromDate)
          AND (:toDate IS NULL OR u.retirementDate <= :toDate)
AND (:sambhagId IS NULL OR sa.id = :sambhagId)
AND (:districtId IS NULL OR d.id = :districtId)
AND (:blockId IS NULL OR b.id = :blockId)
          AND (
                :search IS NULL
                OR LOWER(COALESCE(u.id, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(CONCAT(COALESCE(u.name, ''), ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(COALESCE(u.email, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                OR COALESCE(u.mobileNumber, '') LIKE CONCAT('%', :search, '%')
                OR LOWER(COALESCE(u.departmentUniqueId, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(COALESCE(u.schoolOfficeName, '')) LIKE LOWER(CONCAT('%', :search, '%'))
          )
          AND (
      :unrestricted = true
      OR sa.id IN :scopeSambhagIds
      OR d.id IN :scopeDistrictIds
      OR b.id IN :scopeBlockIds
)
    """
)
Page<User> findUsersForRetirementDateReport(
        @Param("fromDate") LocalDate fromDate,
        @Param("toDate") LocalDate toDate,
@Param("sambhagId") UUID sambhagId,
@Param("districtId") UUID districtId,
@Param("blockId") UUID blockId,
        @Param("search") String search,
        @Param("unrestricted") boolean unrestricted,
@Param("scopeSambhagIds") List<UUID> scopeSambhagIds,
@Param("scopeDistrictIds") List<UUID> scopeDistrictIds,
@Param("scopeBlockIds") List<UUID> scopeBlockIds,
        Pageable pageable
);

@Query(
    value = """
        SELECT u
        FROM User u
        LEFT JOIN FETCH u.departmentState st
        LEFT JOIN FETCH u.departmentSambhag sa
        LEFT JOIN FETCH u.departmentDistrict d
        LEFT JOIN FETCH u.departmentBlock b
        WHERE u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER
          AND u.status = com.example.kalyan_kosh_api.entity.UserStatus.ACTIVE
          AND (
                u.lastLoginAt < :cutoff
                OR (u.lastLoginAt IS NULL AND u.createdAt <= :cutoff)
          )
          AND (:sambhagId IS NULL OR sa.id = :sambhagId)
          AND (:districtId IS NULL OR d.id = :districtId)
          AND (:blockId IS NULL OR b.id = :blockId)
          AND (
                :search IS NULL
                OR LOWER(COALESCE(u.id, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(CONCAT(COALESCE(u.name, ''), ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(COALESCE(u.email, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                OR COALESCE(u.mobileNumber, '') LIKE CONCAT('%', :search, '%')
                OR LOWER(COALESCE(u.departmentUniqueId, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(COALESCE(u.schoolOfficeName, '')) LIKE LOWER(CONCAT('%', :search, '%'))
          )
          AND (
                :unrestricted = true
                OR sa.id IN :scopeSambhagIds
                OR d.id IN :scopeDistrictIds
                OR b.id IN :scopeBlockIds
          )
        ORDER BY
          CASE WHEN u.lastLoginAt IS NULL THEN 0 ELSE 1 END ASC,
          u.lastLoginAt ASC,
          u.createdAt ASC
    """,
    countQuery = """
        SELECT COUNT(u)
        FROM User u
        LEFT JOIN u.departmentSambhag sa
        LEFT JOIN u.departmentDistrict d
        LEFT JOIN u.departmentBlock b
        WHERE u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER
          AND u.status = com.example.kalyan_kosh_api.entity.UserStatus.ACTIVE
          AND (
                u.lastLoginAt < :cutoff
                OR (u.lastLoginAt IS NULL AND u.createdAt <= :cutoff)
          )
AND (:sambhagId IS NULL OR sa.id = :sambhagId)
AND (:districtId IS NULL OR d.id = :districtId)
AND (:blockId IS NULL OR b.id = :blockId)
          AND (
                :search IS NULL
                OR LOWER(COALESCE(u.id, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(CONCAT(COALESCE(u.name, ''), ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(COALESCE(u.email, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                OR COALESCE(u.mobileNumber, '') LIKE CONCAT('%', :search, '%')
                OR LOWER(COALESCE(u.departmentUniqueId, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(COALESCE(u.schoolOfficeName, '')) LIKE LOWER(CONCAT('%', :search, '%'))
          )
          AND (
      :unrestricted = true
      OR sa.id IN :scopeSambhagIds
      OR d.id IN :scopeDistrictIds
      OR b.id IN :scopeBlockIds
)

    """
)
Page<User> findUsersNotLoggedInSinceReport(
        @Param("cutoff") Instant cutoff,
@Param("sambhagId") UUID sambhagId,
@Param("districtId") UUID districtId,
@Param("blockId") UUID blockId,
        @Param("search") String search,
        @Param("unrestricted") boolean unrestricted,
@Param("scopeSambhagIds") List<UUID> scopeSambhagIds,
@Param("scopeDistrictIds") List<UUID> scopeDistrictIds,
@Param("scopeBlockIds") List<UUID> scopeBlockIds,
        Pageable pageable
);

@Query(
    value = """
        SELECT u
        FROM User u
        LEFT JOIN FETCH u.departmentState st
        LEFT JOIN FETCH u.departmentSambhag sa
        LEFT JOIN FETCH u.departmentDistrict d
        LEFT JOIN FETCH u.departmentBlock b
        WHERE u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER
          AND u.status = com.example.kalyan_kosh_api.entity.UserStatus.ACTIVE
          AND NOT EXISTS (
                SELECT 1
                FROM Receipt r
                WHERE r.user.id = u.id
                  AND r.amount > 0
                  AND r.paymentDate >= :cutoffDate
          )
          AND (:sambhagId IS NULL OR sa.id = :sambhagId)
          AND (:districtId IS NULL OR d.id = :districtId)
          AND (:blockId IS NULL OR b.id = :blockId)
          AND (
                :search IS NULL
                OR LOWER(COALESCE(u.id, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(CONCAT(COALESCE(u.name, ''), ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(COALESCE(u.email, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                OR COALESCE(u.mobileNumber, '') LIKE CONCAT('%', :search, '%')
                OR LOWER(COALESCE(u.departmentUniqueId, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(COALESCE(u.schoolOfficeName, '')) LIKE LOWER(CONCAT('%', :search, '%'))
          )
          AND (
                :unrestricted = true
                OR sa.id IN :scopeSambhagIds
                OR d.id IN :scopeDistrictIds
                OR b.id IN :scopeBlockIds
          )
        ORDER BY u.createdAt DESC
    """,
    countQuery = """
        SELECT COUNT(u)
        FROM User u
        LEFT JOIN u.departmentSambhag sa
        LEFT JOIN u.departmentDistrict d
        LEFT JOIN u.departmentBlock b
        WHERE u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER
          AND u.status = com.example.kalyan_kosh_api.entity.UserStatus.ACTIVE
          AND NOT EXISTS (
                SELECT 1
                FROM Receipt r
                WHERE r.user.id = u.id
                  AND r.amount > 0
                  AND r.paymentDate >= :cutoffDate
          )
AND (:sambhagId IS NULL OR sa.id = :sambhagId)
AND (:districtId IS NULL OR d.id = :districtId)
AND (:blockId IS NULL OR b.id = :blockId)
          AND (
                :search IS NULL
                OR LOWER(COALESCE(u.id, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(CONCAT(COALESCE(u.name, ''), ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(COALESCE(u.email, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                OR COALESCE(u.mobileNumber, '') LIKE CONCAT('%', :search, '%')
                OR LOWER(COALESCE(u.departmentUniqueId, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                OR LOWER(COALESCE(u.schoolOfficeName, '')) LIKE LOWER(CONCAT('%', :search, '%'))
          )
          AND (
      :unrestricted = true
      OR sa.id IN :scopeSambhagIds
      OR d.id IN :scopeDistrictIds
      OR b.id IN :scopeBlockIds
)
    """
)
Page<User> findUsersNotContributedSinceReport(
        @Param("cutoffDate") LocalDate cutoffDate,
@Param("sambhagId") UUID sambhagId,
@Param("districtId") UUID districtId,
@Param("blockId") UUID blockId,
        @Param("search") String search,
        @Param("unrestricted") boolean unrestricted,
@Param("scopeSambhagIds") List<UUID> scopeSambhagIds,
@Param("scopeDistrictIds") List<UUID> scopeDistrictIds,
@Param("scopeBlockIds") List<UUID> scopeBlockIds,
        Pageable pageable
);
@Modifying
@Query("UPDATE User u SET u.assignedDeathCase = NULL WHERE u.assignedDeathCase.id = :deathCaseId")
void clearAssignedDeathCaseReference(@Param("deathCaseId") Long deathCaseId);
@Query("""
    SELECT u
    FROM User u
    LEFT JOIN FETCH u.departmentState s
    LEFT JOIN FETCH u.departmentSambhag sa
    LEFT JOIN FETCH u.departmentDistrict d
    LEFT JOIN FETCH u.departmentBlock b
    LEFT JOIN u.assignedDeathCase adc
    WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER
      AND (:name IS NULL OR
           LOWER(CONCAT(COALESCE(u.name, ''), ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :name, '%')) OR
           LOWER(COALESCE(u.name, '')) LIKE LOWER(CONCAT('%', :name, '%')) OR
           LOWER(COALESCE(u.surname, '')) LIKE LOWER(CONCAT('%', :name, '%')))
      AND (:mobile IS NULL OR COALESCE(u.mobileNumber, '') LIKE CONCAT('%', :mobile, '%'))
      AND (:userId IS NULL OR COALESCE(u.id, '') LIKE CONCAT('%', :userId, '%'))
      AND (:sambhag IS NULL OR LOWER(COALESCE(sa.name, '')) LIKE LOWER(CONCAT('%', :sambhag, '%')))
      AND (:district IS NULL OR LOWER(COALESCE(d.name, '')) LIKE LOWER(CONCAT('%', :district, '%')))
      AND (:block IS NULL OR LOWER(COALESCE(b.name, '')) LIKE LOWER(CONCAT('%', :block, '%')))
      AND (
      (
        :beneficiaryId IS NULL
        AND :openOnly = false
        AND NOT EXISTS (
            SELECT 1
            FROM Receipt r
            WHERE r.user.id = u.id
              AND r.amount > 0
        )
      )
      OR
      (
        :beneficiaryId IS NULL
        AND :openOnly = true
        AND adc IS NOT NULL
        AND adc.status = com.example.kalyan_kosh_api.entity.DeathCaseStatus.OPEN
        AND NOT EXISTS (
            SELECT 1
            FROM Receipt r
            WHERE r.user.id = u.id
              AND r.deathCase IS NOT NULL
              AND r.deathCase.id = adc.id
              AND r.amount > 0
        )
      )
      OR
      (
        :beneficiaryId IS NOT NULL
        AND adc.id = :beneficiaryId
        AND NOT EXISTS (
            SELECT 1
            FROM Receipt r
            WHERE r.user.id = u.id
              AND r.deathCase IS NOT NULL
              AND r.deathCase.id = :beneficiaryId
              AND r.amount > 0
        )
      )
)
    """)
List<User> searchNonDonorsByBeneficiaryForExport(
        @Param("beneficiaryId") Long beneficiaryId,
        @Param("openOnly") boolean openOnly,
        @Param("name") String name,
        @Param("mobile") String mobile,
        @Param("userId") String userId,
        @Param("sambhag") String sambhag,
        @Param("district") String district,
        @Param("block") String block
);

@Query("""
    SELECT u
    FROM User u
    LEFT JOIN FETCH u.departmentState s
    LEFT JOIN FETCH u.departmentSambhag sa
    LEFT JOIN FETCH u.departmentDistrict d
    LEFT JOIN FETCH u.departmentBlock b
    WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER
      AND NOT EXISTS (
          SELECT 1
          FROM Receipt r
          WHERE r.user.id = u.id
            AND r.amount > 0
      )
    ORDER BY u.createdAt DESC
    """)
List<User> searchAllNonDonorsForExport();
@Query("""
    SELECT u
    FROM User u
    LEFT JOIN FETCH u.departmentState s
    LEFT JOIN FETCH u.departmentSambhag sa
    LEFT JOIN FETCH u.departmentDistrict d
    LEFT JOIN FETCH u.departmentBlock b
    LEFT JOIN FETCH u.assignedDeathCase adc
    WHERE u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER
      AND u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED
      AND (:sambhagId IS NULL OR sa.id = :sambhagId)
      AND (:districtId IS NULL OR d.id = :districtId)
      AND (:blockId IS NULL OR b.id = :blockId)
      AND (:name IS NULL OR
           LOWER(CONCAT(COALESCE(u.name, ''), ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :name, '%'))
           OR LOWER(COALESCE(u.name, '')) LIKE LOWER(CONCAT('%', :name, '%'))
           OR LOWER(COALESCE(u.surname, '')) LIKE LOWER(CONCAT('%', :name, '%')))
      AND (:mobile IS NULL OR COALESCE(u.mobileNumber, '') LIKE CONCAT('%', :mobile, '%'))
      AND (:userId IS NULL OR LOWER(COALESCE(u.id, '')) LIKE LOWER(CONCAT('%', :userId, '%')))
      AND (
            :unrestricted = true
            OR sa.id IN :scopeSambhagIds
            OR d.id IN :scopeDistrictIds
            OR b.id IN :scopeBlockIds
      )
    ORDER BY u.createdAt DESC
""")
List<User> findAllUsersForExportScoped(
        @Param("sambhagId") UUID sambhagId,
        @Param("districtId") UUID districtId,
        @Param("blockId") UUID blockId,
        @Param("name") String name,
        @Param("mobile") String mobile,
        @Param("userId") String userId,
        @Param("unrestricted") boolean unrestricted,
        @Param("scopeSambhagIds") List<UUID> scopeSambhagIds,
        @Param("scopeDistrictIds") List<UUID> scopeDistrictIds,
        @Param("scopeBlockIds") List<UUID> scopeBlockIds
);
@Query("""
    SELECT u
    FROM User u
    LEFT JOIN FETCH u.departmentState s
    LEFT JOIN FETCH u.departmentSambhag sa
    LEFT JOIN FETCH u.departmentDistrict d
    LEFT JOIN FETCH u.departmentBlock b
    LEFT JOIN FETCH u.assignedDeathCase adc
    WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER

      AND (:name IS NULL OR
           LOWER(CONCAT(COALESCE(u.name, ''), ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :name, '%')) OR
           LOWER(COALESCE(u.name, '')) LIKE LOWER(CONCAT('%', :name, '%')) OR
           LOWER(COALESCE(u.surname, '')) LIKE LOWER(CONCAT('%', :name, '%')))

      AND (:mobile IS NULL OR COALESCE(u.mobileNumber, '') LIKE CONCAT('%', :mobile, '%'))
      AND (:userId IS NULL OR LOWER(COALESCE(u.id, '')) LIKE LOWER(CONCAT('%', :userId, '%')))

      AND (:sambhag IS NULL OR LOWER(COALESCE(sa.name, '')) LIKE LOWER(CONCAT('%', :sambhag, '%')))
      AND (:district IS NULL OR LOWER(COALESCE(d.name, '')) LIKE LOWER(CONCAT('%', :district, '%')))
      AND (:block IS NULL OR LOWER(COALESCE(b.name, '')) LIKE LOWER(CONCAT('%', :block, '%')))

      AND (:sambhagId IS NULL OR sa.id = :sambhagId)
      AND (:districtId IS NULL OR d.id = :districtId)
      AND (:blockId IS NULL OR b.id = :blockId)

      AND (
            :unrestricted = true
            OR sa.id IN :scopeSambhagIds
            OR d.id IN :scopeDistrictIds
            OR b.id IN :scopeBlockIds
      )

      AND NOT EXISTS (
          SELECT 1
          FROM Receipt r
          WHERE r.user.id = u.id
            AND r.utrNumber IS NOT NULL
            AND TRIM(r.utrNumber) <> ''
      )

    ORDER BY u.createdAt DESC
""")
List<User> searchNoUtrEverUsersForExportScoped(
        @Param("name") String name,
        @Param("mobile") String mobile,
        @Param("userId") String userId,
        @Param("sambhag") String sambhag,
        @Param("district") String district,
        @Param("block") String block,
        @Param("sambhagId") UUID sambhagId,
        @Param("districtId") UUID districtId,
        @Param("blockId") UUID blockId,
        @Param("unrestricted") boolean unrestricted,
        @Param("scopeSambhagIds") List<UUID> scopeSambhagIds,
        @Param("scopeDistrictIds") List<UUID> scopeDistrictIds,
        @Param("scopeBlockIds") List<UUID> scopeBlockIds
);
// ✅ Search non-donors by name and/or mobile and/or userId with pagination
  @Query(value = "SELECT u FROM User u " +
       "LEFT JOIN FETCH u.departmentState s " +
       "LEFT JOIN FETCH u.departmentSambhag sa " +
       "LEFT JOIN FETCH u.departmentDistrict d " +
       "LEFT JOIN FETCH u.departmentBlock b " +
       "WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND u.id NOT IN (" +
       "    SELECT DISTINCT r.user.id FROM Receipt r " +
       "    WHERE MONTH(r.paymentDate) = :month " +
       "    AND YEAR(r.paymentDate) = :year" +
       ") " +
       "AND (:name IS NULL OR LOWER(CONCAT(u.name, ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :name, '%')) " +
       "     OR LOWER(u.name) LIKE LOWER(CONCAT('%', :name, '%')) " +
       "     OR LOWER(u.surname) LIKE LOWER(CONCAT('%', :name, '%'))) " +
       "AND (:mobile IS NULL OR u.mobileNumber LIKE CONCAT('%', :mobile, '%')) " +
       "AND (:userId IS NULL OR u.id LIKE CONCAT('%', :userId, '%')) " +
       "AND (:sambhag IS NULL OR LOWER(COALESCE(sa.name, '')) LIKE LOWER(CONCAT('%', :sambhag, '%'))) " +
       "AND (:district IS NULL OR LOWER(COALESCE(d.name, '')) LIKE LOWER(CONCAT('%', :district, '%'))) " +
       "AND (:block IS NULL OR LOWER(COALESCE(b.name, '')) LIKE LOWER(CONCAT('%', :block, '%')))",
       countQuery = "SELECT COUNT(u) FROM User u " +
       "LEFT JOIN u.departmentSambhag sa " +
       "LEFT JOIN u.departmentDistrict d " +
       "LEFT JOIN u.departmentBlock b " +
       "WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND u.id NOT IN (" +
       "    SELECT DISTINCT r.user.id FROM Receipt r " +
       "    WHERE MONTH(r.paymentDate) = :month " +
       "    AND YEAR(r.paymentDate) = :year" +
       ") " +
       "AND (:name IS NULL OR LOWER(CONCAT(u.name, ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :name, '%')) " +
       "     OR LOWER(u.name) LIKE LOWER(CONCAT('%', :name, '%')) " +
       "     OR LOWER(u.surname) LIKE LOWER(CONCAT('%', :name, '%'))) " +
       "AND (:mobile IS NULL OR u.mobileNumber LIKE CONCAT('%', :mobile, '%')) " +
       "AND (:userId IS NULL OR u.id LIKE CONCAT('%', :userId, '%')) " +
       "AND (:sambhag IS NULL OR LOWER(COALESCE(sa.name, '')) LIKE LOWER(CONCAT('%', :sambhag, '%'))) " +
       "AND (:district IS NULL OR LOWER(COALESCE(d.name, '')) LIKE LOWER(CONCAT('%', :district, '%'))) " +
       "AND (:block IS NULL OR LOWER(COALESCE(b.name, '')) LIKE LOWER(CONCAT('%', :block, '%')))")
Page<User> searchNonDonorsPaginated(
        @Param("month") int month,
        @Param("year") int year,
        @Param("name") String name,
        @Param("mobile") String mobile,
        @Param("userId") String userId,
        @Param("sambhag") String sambhag,
        @Param("district") String district,
        @Param("block") String block,
        Pageable pageable
);
@Query("SELECT COUNT(u) FROM User u WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED)")
long countNonDeletedUsers();
long countByStatus(UserStatus status);
long countByRoleAndStatusNot(Role role, UserStatus status);


@Query(
        value = """
                SELECT u
                FROM User u
                LEFT JOIN FETCH u.departmentState st
                LEFT JOIN FETCH u.departmentSambhag sa
                LEFT JOIN FETCH u.departmentDistrict d
                LEFT JOIN FETCH u.departmentBlock b
                WHERE u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER
                  AND u.status = com.example.kalyan_kosh_api.entity.UserStatus.DELETED
                  AND (:sambhagId IS NULL OR sa.id = :sambhagId)
                  AND (:districtId IS NULL OR d.id = :districtId)
                  AND (:blockId IS NULL OR b.id = :blockId)
                  AND (
                        :name IS NULL
                        OR LOWER(CONCAT(COALESCE(u.name, ''), ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :name, '%'))
                        OR LOWER(COALESCE(u.name, '')) LIKE LOWER(CONCAT('%', :name, '%'))
                        OR LOWER(COALESCE(u.surname, '')) LIKE LOWER(CONCAT('%', :name, '%'))
                  )
                  AND (:userId IS NULL OR LOWER(COALESCE(u.id, '')) LIKE LOWER(CONCAT('%', :userId, '%')))
                """,
        countQuery = """
                SELECT COUNT(u)
                FROM User u
                LEFT JOIN u.departmentSambhag sa
                LEFT JOIN u.departmentDistrict d
                LEFT JOIN u.departmentBlock b
                WHERE u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER
                  AND u.status = com.example.kalyan_kosh_api.entity.UserStatus.DELETED
                  AND (:sambhagId IS NULL OR sa.id = :sambhagId)
                  AND (:districtId IS NULL OR d.id = :districtId)
                  AND (:blockId IS NULL OR b.id = :blockId)
                  AND (
                        :name IS NULL
                        OR LOWER(CONCAT(COALESCE(u.name, ''), ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :name, '%'))
                        OR LOWER(COALESCE(u.name, '')) LIKE LOWER(CONCAT('%', :name, '%'))
                        OR LOWER(COALESCE(u.surname, '')) LIKE LOWER(CONCAT('%', :name, '%'))
                  )
                  AND (:userId IS NULL OR LOWER(COALESCE(u.id, '')) LIKE LOWER(CONCAT('%', :userId, '%')))
                """
)
Page<User> searchPublicBinUsers(
        @Param("sambhagId") UUID sambhagId,
        @Param("districtId") UUID districtId,
        @Param("blockId") UUID blockId,
        @Param("name") String name,
        @Param("userId") String userId,
        Pageable pageable
);


@Query(
        value = """
                SELECT u
                FROM User u
                LEFT JOIN FETCH u.departmentState st
                LEFT JOIN FETCH u.departmentSambhag sa
                LEFT JOIN FETCH u.departmentDistrict d
                LEFT JOIN FETCH u.departmentBlock b
                WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER
                  AND u.memberStatus = :memberStatus
                  AND (:sambhagId IS NULL OR sa.id = :sambhagId)
                  AND (:districtId IS NULL OR d.id = :districtId)
                  AND (:blockId IS NULL OR b.id = :blockId)
                  AND (
                        :name IS NULL
                        OR LOWER(CONCAT(COALESCE(u.name, ''), ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :name, '%'))
                        OR LOWER(COALESCE(u.name, '')) LIKE LOWER(CONCAT('%', :name, '%'))
                        OR LOWER(COALESCE(u.surname, '')) LIKE LOWER(CONCAT('%', :name, '%'))
                  )
                  AND (:userId IS NULL OR LOWER(COALESCE(u.id, '')) LIKE LOWER(CONCAT('%', :userId, '%')))
                """,
        countQuery = """
                SELECT COUNT(u)
                FROM User u
                LEFT JOIN u.departmentSambhag sa
                LEFT JOIN u.departmentDistrict d
                LEFT JOIN u.departmentBlock b
                WHERE (u.status IS NULL OR u.status <> com.example.kalyan_kosh_api.entity.UserStatus.DELETED) AND u.role = com.example.kalyan_kosh_api.entity.Role.ROLE_USER
                  AND u.memberStatus = :memberStatus
                  AND (:sambhagId IS NULL OR sa.id = :sambhagId)
                  AND (:districtId IS NULL OR d.id = :districtId)
                  AND (:blockId IS NULL OR b.id = :blockId)
                  AND (
                        :name IS NULL
                        OR LOWER(CONCAT(COALESCE(u.name, ''), ' ', COALESCE(u.surname, ''))) LIKE LOWER(CONCAT('%', :name, '%'))
                        OR LOWER(COALESCE(u.name, '')) LIKE LOWER(CONCAT('%', :name, '%'))
                        OR LOWER(COALESCE(u.surname, '')) LIKE LOWER(CONCAT('%', :name, '%'))
                  )
                  AND (:userId IS NULL OR LOWER(COALESCE(u.id, '')) LIKE LOWER(CONCAT('%', :userId, '%')))
                """
)
Page<User> searchPublicUsersByMemberStatus(
        @Param("memberStatus") MemberStatus memberStatus,
        @Param("sambhagId") UUID sambhagId,
        @Param("districtId") UUID districtId,
        @Param("blockId") UUID blockId,
        @Param("name") String name,
        @Param("userId") String userId,
        Pageable pageable
);

}
