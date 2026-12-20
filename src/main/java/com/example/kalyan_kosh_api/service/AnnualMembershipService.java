package com.example.kalyan_kosh_api.service;

import com.example.kalyan_kosh_api.config.RazorpayProperties;
import com.example.kalyan_kosh_api.dto.PageResponse;
import com.example.kalyan_kosh_api.dto.jivandan.*;
import com.example.kalyan_kosh_api.entity.*;
import com.example.kalyan_kosh_api.exception.ApiException;
import com.example.kalyan_kosh_api.repository.AnnualMembershipPaymentRepository;
import com.example.kalyan_kosh_api.repository.AnnualMembershipRepository;
import com.example.kalyan_kosh_api.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

@Service
@Slf4j
public class AnnualMembershipService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");

    private final UserRepository userRepository;
    private final AnnualMembershipRepository membershipRepository;
    private final AnnualMembershipPaymentRepository paymentRepository;
    private final RazorpayPaymentLinkService razorpayPaymentLinkService;
    private final RazorpaySignatureService razorpaySignatureService;
    private final RazorpayProperties razorpayProperties;
    private final ObjectMapper objectMapper;

    public AnnualMembershipService(
            UserRepository userRepository,
            AnnualMembershipRepository membershipRepository,
            AnnualMembershipPaymentRepository paymentRepository,
            RazorpayPaymentLinkService razorpayPaymentLinkService,
            RazorpaySignatureService razorpaySignatureService,
            RazorpayProperties razorpayProperties,
            ObjectMapper objectMapper
    ) {
        this.userRepository = userRepository;
        this.membershipRepository = membershipRepository;
        this.paymentRepository = paymentRepository;
        this.razorpayPaymentLinkService = razorpayPaymentLinkService;
        this.razorpaySignatureService = razorpaySignatureService;
        this.razorpayProperties = razorpayProperties;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public JivandanMemberLookupResponse lookupMember(JivandanMemberLookupRequest request) {
        User user = validateMemberIdentity(request.getMemberId(), request.getMobileNumber());
        AnnualMembership latestMembership = membershipRepository
                .findTopByUserIdOrderByStartDateDescIdDesc(user.getId())
                .orElse(null);

        return toLookupResponse(user, latestMembership);
    }

    public JivandanPaymentStartResponse startPayment(JivandanPaymentStartRequest request) {
        User user = validateMemberIdentity(request.getMemberId(), request.getMobileNumber());
        LocalDate today = LocalDate.now(BUSINESS_ZONE);

        AnnualMembership latestMembership = membershipRepository
                .findTopByUserIdOrderByStartDateDescIdDesc(user.getId())
                .orElse(null);

        String currentState = currentMembershipState(latestMembership, today);
        if ("ACTIVE".equals(currentState) || "SCHEDULED".equals(currentState)) {
            throw new ApiException(
                    "ANNUAL_MEMBERSHIP_ALREADY_ACTIVE",
                    "Annual membership is already active for this member.",
                    HttpStatus.CONFLICT
            );
        }

        Optional<AnnualMembershipPayment> pendingOpt = paymentRepository
                .findTopByUserIdAndStatusOrderByCreatedAtDesc(
                        user.getId(),
                        AnnualMembershipPaymentStatus.PENDING
                );

        if (pendingOpt.isPresent()) {
            AnnualMembershipPayment pending = pendingOpt.get();
            if (pending.getExpiresAt() != null
                    && pending.getExpiresAt().isAfter(Instant.now())
                    && pending.getRazorpayShortUrl() != null
                    && !pending.getRazorpayShortUrl().isBlank()) {

                return toStartResponse(pending, true);
            }

            pending.setStatus(AnnualMembershipPaymentStatus.EXPIRED);
            pending.setRazorpayStatus("expired_local");
            paymentRepository.save(pending);
        }

        AnnualMembershipPayment payment = AnnualMembershipPayment.builder()
                .user(user)
                .referenceId(generateReferenceId())
                .amountPaise(razorpayProperties.getAnnualMembershipAmountPaise())
                .currency(normalizeCurrency(razorpayProperties.getCurrency()))
                .status(AnnualMembershipPaymentStatus.PENDING)
                .build();

        payment = paymentRepository.save(payment);

        try {
            RazorpayPaymentLinkService.PaymentLinkResult link =
                    razorpayPaymentLinkService.createAnnualMembershipPaymentLink(
                            user,
                            payment.getReferenceId()
                    );

            payment.setRazorpayPaymentLinkId(link.getPaymentLinkId());
            payment.setRazorpayShortUrl(link.getShortUrl());
            payment.setRazorpayStatus(link.getStatus());
            payment.setExpiresAt(link.getExpiresAt());
            payment = paymentRepository.save(payment);

            return toStartResponse(payment, false);
        } catch (ApiException ex) {
            payment.setStatus(AnnualMembershipPaymentStatus.FAILED);
            payment.setFailureCode(ex.getErrorCode());
            payment.setFailureMessage(limit(ex.getMessage(), 500));
            paymentRepository.save(payment);
            throw ex;
        }
    }

    @Transactional
    public JivandanPaymentStatusResponse getPaymentStatus(String referenceId) {
        String cleanReferenceId = normalizeRequired(referenceId, "Payment reference is required.");
        AnnualMembershipPayment payment = paymentRepository.findByReferenceId(cleanReferenceId)
                .orElseThrow(() -> ApiException.notFound("Jivandan payment", cleanReferenceId));

        if (payment.getStatus() == AnnualMembershipPaymentStatus.PENDING
                && payment.getExpiresAt() != null
                && !payment.getExpiresAt().isAfter(Instant.now())) {
            payment.setStatus(AnnualMembershipPaymentStatus.EXPIRED);
            payment.setRazorpayStatus("expired_local");
            paymentRepository.save(payment);
        }

        AnnualMembership membership = membershipRepository.findByPaymentId(payment.getId())
                .orElseGet(() -> membershipRepository
                        .findTopByUserIdOrderByStartDateDescIdDesc(payment.getUser().getId())
                        .orElse(null));

        return toStatusResponse(payment, membership);
    }

   @Transactional(readOnly = true)
public PageResponse<PublicJivandanMemberResponse> getPublicMembers(
        String sambhagId,
        String districtId,
        String blockId,
        String name,
        String mobile,
        String userId,
        int page,
        int size
) {
    int safePage = Math.max(page, 0);
    int safeSize = Math.min(Math.max(size, 1), 100);

    Pageable pageable = PageRequest.of(safePage, safeSize);
    LocalDate today = LocalDate.now(BUSINESS_ZONE);

    UUID cleanSambhagId = parseOptionalUuid(sambhagId, "sambhagId");
    UUID cleanDistrictId = parseOptionalUuid(districtId, "districtId");
    UUID cleanBlockId = parseOptionalUuid(blockId, "blockId");

    // Fetch Jivan Dan members with latest successful payments first
    Page<User> userPage = userRepository.findJivandanMembersWithFilters(
            cleanSambhagId,
            cleanDistrictId,
            cleanBlockId,
            normalizeOptional(name),
            normalizeOptional(mobile),
            normalizeOptional(userId),
            pageable
    );

    List<String> userIds = userPage.getContent().stream()
            .map(User::getId)
            .toList();

    Map<String, AnnualMembership> latestMembershipByUser = new HashMap<>();

    if (!userIds.isEmpty()) {
        membershipRepository.findForUsersOrdered(userIds)
                .forEach(membership ->
                        latestMembershipByUser.putIfAbsent(
                                membership.getUser().getId(),
                                membership
                        )
                );
    }

    List<PublicJivandanMemberResponse> rows = userPage.getContent()
            .stream()
            .map(user -> toPublicMemberResponse(
                    user,
                    latestMembershipByUser.get(user.getId()),
                    today
            ))
            .toList();

    long totalMembers = userPage.getTotalElements();
    long activeCount = userRepository.countActiveJivandanMembersWithFilters(
            cleanSambhagId,
            cleanDistrictId,
            cleanBlockId,
            normalizeOptional(name),
            normalizeOptional(mobile),
            normalizeOptional(userId),
            today
    );

    PageResponse<PublicJivandanMemberResponse> response = new PageResponse<>(
            rows,
            userPage.getNumber(),
            userPage.getSize(),
            totalMembers,
            userPage.getTotalPages(),
            userPage.isLast(),
            userPage.isFirst()
    );

    response.setActiveCount(activeCount);
    response.setInactiveCount(totalMembers - activeCount);
    return response;
}

    @Transactional(readOnly = true)
    public JivandanSummaryResponse getSummary() {
        Page<User> allMembers = userRepository.findAllWithFilters(
                null, null, null, null, null, null,
                PageRequest.of(0, 1)
        );

        long totalMembers = allMembers.getTotalElements();
        long completed = membershipRepository.countCurrentJivandanMembers(
                LocalDate.now(BUSINESS_ZONE)
        );
        long pending = Math.max(0, totalMembers - completed);

        double completionPercentage = totalMembers == 0
                ? 0.0
                : BigDecimal.valueOf(completed * 100.0 / totalMembers)
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();

        return JivandanSummaryResponse.builder()
                .totalMembers(totalMembers)
                .jivandanCompleted(completed)
                .jivandanPending(pending)
                .completionPercentage(completionPercentage)
                .annualMembershipAmountPaise(razorpayProperties.getAnnualMembershipAmountPaise())
                .currency(normalizeCurrency(razorpayProperties.getCurrency()))
                .build();
    }

    @Transactional
    public RazorpayWebhookResponse handleWebhook(
            String rawBody,
            String signature,
            String eventId
    ) {
        if (!razorpaySignatureService.verifyWebhookSignature(rawBody, signature)) {
            throw new ApiException(
                    "INVALID_RAZORPAY_WEBHOOK_SIGNATURE",
                    "Invalid Razorpay webhook signature.",
                    HttpStatus.UNAUTHORIZED
            );
        }

        try {
            JsonNode root = objectMapper.readTree(rawBody);
            String event = text(root, "event");

            if (event == null) {
                throw ApiException.badRequest("Razorpay webhook event is missing.");
            }

            if ("payment_link.paid".equals(event)) {
                JsonNode paymentLinkNode = root.path("payload").path("payment_link").path("entity");
                JsonNode paymentNode = root.path("payload").path("payment").path("entity");

                String paymentLinkId = text(paymentLinkNode, "id");
                String referenceId = text(paymentLinkNode, "reference_id");
                String paymentLinkStatus = text(paymentLinkNode, "status");
                String paymentId = text(paymentNode, "id");
                String currency = firstNonBlank(
                        text(paymentNode, "currency"),
                        text(paymentLinkNode, "currency")
                );
                Integer amountPaise = integerOrNull(paymentNode, "amount");
                if (amountPaise == null) {
                    amountPaise = integerOrNull(paymentLinkNode, "amount_paid");
                }

                if (!isJivandanPaymentLink(paymentLinkNode, referenceId)) {
                    return RazorpayWebhookResponse.builder()
                            .received(true)
                            .processed(false)
                            .event(event)
                            .message("Payment Link does not belong to the Jivandan module.")
                            .build();
                }

                if (paymentLinkId == null || referenceId == null || paymentId == null) {
                    throw ApiException.badRequest(
                            "Razorpay payment_link.paid payload is missing required identifiers."
                    );
                }

                AnnualMembershipPayment payment = findPaymentForUpdate(
                        paymentLinkId,
                        referenceId
                );

                if (eventId != null
                        && eventId.equals(payment.getLastEventId())
                        && payment.getStatus() == AnnualMembershipPaymentStatus.PAID) {
                    return RazorpayWebhookResponse.builder()
                            .received(true)
                            .processed(false)
                            .event(event)
                            .message("Duplicate webhook already processed.")
                            .build();
                }

                processSuccessfulPayment(
                        payment,
                        paymentLinkId,
                        referenceId,
                        paymentId,
                        amountPaise,
                        currency,
                        paymentLinkStatus,
                        event,
                        eventId,
                        Instant.now()
                );

                return RazorpayWebhookResponse.builder()
                        .received(true)
                        .processed(true)
                        .event(event)
                        .message("Jivandan payment processed successfully.")
                        .build();
            }

            if ("payment_link.expired".equals(event)
                    || "payment_link.cancelled".equals(event)) {
                JsonNode paymentLinkNode = root.path("payload").path("payment_link").path("entity");
                String paymentLinkId = text(paymentLinkNode, "id");
                String referenceId = text(paymentLinkNode, "reference_id");
                String linkStatus = text(paymentLinkNode, "status");

                if (!isJivandanPaymentLink(paymentLinkNode, referenceId)) {
                    return RazorpayWebhookResponse.builder()
                            .received(true)
                            .processed(false)
                            .event(event)
                            .message("Payment Link does not belong to the Jivandan module.")
                            .build();
                }

                AnnualMembershipPayment payment = findPaymentForUpdate(
                        paymentLinkId,
                        referenceId
                );

                if (payment.getStatus() != AnnualMembershipPaymentStatus.PAID) {
                    payment.setStatus(
                            "payment_link.cancelled".equals(event)
                                    ? AnnualMembershipPaymentStatus.CANCELLED
                                    : AnnualMembershipPaymentStatus.EXPIRED
                    );
                    payment.setRazorpayStatus(linkStatus);
                    payment.setLastEventId(eventId);
                    payment.setLastEventType(event);
                    payment.setLastEventAt(Instant.now());
                    paymentRepository.save(payment);
                }

                return RazorpayWebhookResponse.builder()
                        .received(true)
                        .processed(true)
                        .event(event)
                        .message("Payment Link status updated.")
                        .build();
            }

            return RazorpayWebhookResponse.builder()
                    .received(true)
                    .processed(false)
                    .event(event)
                    .message("Event is not used by the Jivandan flow.")
                    .build();

        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("Unable to process Razorpay webhook", ex);
            throw new ApiException(
                    "RAZORPAY_WEBHOOK_PROCESSING_FAILED",
                    "Unable to process Razorpay webhook.",
                    HttpStatus.BAD_REQUEST
            );
        }
    }

    @Transactional
    public JivandanPaymentStatusResponse handlePaymentLinkCallback(
            String paymentLinkId,
            String referenceId,
            String paymentLinkStatus,
            String paymentId,
            String signature
    ) {
        if (!razorpaySignatureService.verifyPaymentLinkCallback(
                paymentLinkId,
                referenceId,
                paymentLinkStatus,
                paymentId,
                signature
        )) {
            throw new ApiException(
                    "INVALID_RAZORPAY_CALLBACK_SIGNATURE",
                    "Invalid Razorpay payment callback signature.",
                    HttpStatus.UNAUTHORIZED
            );
        }

        AnnualMembershipPayment payment = findPaymentForUpdate(paymentLinkId, referenceId);

        if ("paid".equalsIgnoreCase(paymentLinkStatus)) {
            processSuccessfulPayment(
                    payment,
                    paymentLinkId,
                    referenceId,
                    paymentId,
                    payment.getAmountPaise(),
                    payment.getCurrency(),
                    paymentLinkStatus,
                    "payment_link.callback",
                    null,
                    Instant.now()
            );
        }

        AnnualMembership membership = membershipRepository.findByPaymentId(payment.getId())
                .orElse(null);

        return toStatusResponse(payment, membership);
    }

    private AnnualMembershipPayment findPaymentForUpdate(
            String paymentLinkId,
            String referenceId
    ) {
        Optional<AnnualMembershipPayment> byLink = Optional.empty();
        if (paymentLinkId != null && !paymentLinkId.isBlank()) {
            byLink = paymentRepository.findForUpdateByPaymentLinkId(paymentLinkId);
        }

        AnnualMembershipPayment payment = byLink.orElseGet(() -> {
            if (referenceId == null || referenceId.isBlank()) {
                throw ApiException.notFound("Jivandan payment mapping was not found.");
            }
            return paymentRepository.findForUpdateByReferenceId(referenceId)
                    .orElseThrow(() -> ApiException.notFound(
                            "Jivandan payment",
                            referenceId
                    ));
        });

        if (paymentLinkId != null
                && payment.getRazorpayPaymentLinkId() != null
                && !paymentLinkId.equals(payment.getRazorpayPaymentLinkId())) {
            throw ApiException.conflict("Razorpay Payment Link ID does not match the stored payment.");
        }

        if (referenceId != null
                && !referenceId.isBlank()
                && !referenceId.equals(payment.getReferenceId())) {
            throw ApiException.conflict("Razorpay reference ID does not match the stored payment.");
        }

        return payment;
    }

    private void processSuccessfulPayment(
            AnnualMembershipPayment payment,
            String paymentLinkId,
            String referenceId,
            String razorpayPaymentId,
            Integer receivedAmountPaise,
            String receivedCurrency,
            String razorpayStatus,
            String eventType,
            String eventId,
            Instant paidAt
    ) {
        if (payment.getStatus() == AnnualMembershipPaymentStatus.PAID) {
            if (razorpayPaymentId != null
                    && payment.getRazorpayPaymentId() != null
                    && !razorpayPaymentId.equals(payment.getRazorpayPaymentId())) {
                throw ApiException.conflict(
                        "This membership payment is already linked to a different Razorpay payment."
                );
            }
            return;
        }

        if (razorpayStatus != null
                && !razorpayStatus.isBlank()
                && !"paid".equalsIgnoreCase(razorpayStatus)
                && !"captured".equalsIgnoreCase(razorpayStatus)) {
            throw new ApiException(
                    "RAZORPAY_PAYMENT_NOT_PAID",
                    "Razorpay payment is not in a successful paid state.",
                    HttpStatus.CONFLICT
            );
        }

        if (receivedAmountPaise == null
                || receivedAmountPaise.intValue() != payment.getAmountPaise().intValue()) {
            throw new ApiException(
                    "RAZORPAY_AMOUNT_MISMATCH",
                    "Razorpay payment amount does not match the expected annual membership amount.",
                    HttpStatus.CONFLICT
            );
        }

        if (receivedCurrency != null
                && !normalizeCurrency(receivedCurrency).equalsIgnoreCase(payment.getCurrency())) {
            throw new ApiException(
                    "RAZORPAY_CURRENCY_MISMATCH",
                    "Razorpay payment currency does not match the expected currency.",
                    HttpStatus.CONFLICT
            );
        }

        if (razorpayPaymentId == null || razorpayPaymentId.isBlank()) {
            throw ApiException.badRequest("Razorpay payment ID is missing.");
        }

        paymentRepository.findByRazorpayPaymentId(razorpayPaymentId)
                .filter(existing -> !Objects.equals(existing.getId(), payment.getId()))
                .ifPresent(existing -> {
                    throw ApiException.conflict(
                            "Razorpay payment ID is already linked to another membership payment."
                    );
                });

        payment.setRazorpayPaymentLinkId(paymentLinkId);
        payment.setRazorpayPaymentId(razorpayPaymentId);
        payment.setRazorpayStatus(
                razorpayStatus == null || razorpayStatus.isBlank()
                        ? "paid"
                        : razorpayStatus
        );
        payment.setStatus(AnnualMembershipPaymentStatus.PAID);
        payment.setPaidAt(paidAt == null ? Instant.now() : paidAt);
        payment.setLastEventType(eventType);
        payment.setLastEventId(eventId);
        payment.setLastEventAt(Instant.now());
        payment.setFailureCode(null);
        payment.setFailureMessage(null);
        paymentRepository.save(payment);

        createMembershipIfRequired(payment);
    }

    private AnnualMembership createMembershipIfRequired(AnnualMembershipPayment payment) {
        Optional<AnnualMembership> existing = membershipRepository.findByPaymentId(payment.getId());
        if (existing.isPresent()) {
            return existing.get();
        }

        LocalDate paidDate = (payment.getPaidAt() == null ? Instant.now() : payment.getPaidAt())
                .atZone(BUSINESS_ZONE)
                .toLocalDate();

        AnnualMembership previous = membershipRepository
                .findTopByUserIdOrderByStartDateDescIdDesc(payment.getUser().getId())
                .orElse(null);

        LocalDate startDate = paidDate;
        int continuityNumber = 1;
        AnnualMembership previousForLink = null;

        if (previous != null) {
            boolean continuousRenewal = !paidDate.isAfter(previous.getGraceEndDate());

            if (continuousRenewal) {
                startDate = previous.getEndDate().plusDays(1);
                continuityNumber = Math.max(1, previous.getContinuityNumber() == null ? 1 : previous.getContinuityNumber()) + 1;
                previousForLink = previous;
                previous.setStatus(AnnualMembershipStatus.RENEWED);
                membershipRepository.save(previous);
            } else {
                if (previous.getStatus() == AnnualMembershipStatus.ACTIVE) {
                    previous.setStatus(AnnualMembershipStatus.LAPSED);
                    membershipRepository.save(previous);
                }
            }
        }

        LocalDate endDate = startDate.plusYears(1).minusDays(1);
        LocalDate graceEndDate = endDate.plusDays(15);

        AnnualMembership membership = AnnualMembership.builder()
                .user(payment.getUser())
                .payment(payment)
                .startDate(startDate)
                .endDate(endDate)
                .graceEndDate(graceEndDate)
                .continuityNumber(continuityNumber)
                .previousMembership(previousForLink)
                .status(AnnualMembershipStatus.ACTIVE)
                .build();

        return membershipRepository.save(membership);
    }

    private User validateMemberIdentity(String memberId, String mobileNumber) {
        String cleanMemberId = normalizeOptional(memberId);
        String cleanMobile = digitsOnly(mobileNumber);

        boolean hasMemberId = cleanMemberId != null && !cleanMemberId.isBlank();
        boolean hasMobile = cleanMobile != null && !cleanMobile.isBlank();

        if (!hasMemberId && !hasMobile) {
            throw ApiException.validationError(
                    "Please enter either Member ID or registered mobile number."
            );
        }

        if (hasMobile && cleanMobile.length() < 10) {
            throw ApiException.validationError(
                    "Please enter a valid registered mobile number."
            );
        }

        User user;

        if (hasMemberId) {
            user = userRepository.findByIdIgnoreCaseValue(cleanMemberId)
                    .orElseThrow(() -> ApiException.notFound(
                            "No member found with the provided Member ID."
                    ));

            // When both values are supplied, keep the extra safety check.
            if (hasMobile) {
                String storedMobile = digitsOnly(user.getMobileNumber());
                if (!lastTenDigits(storedMobile).equals(lastTenDigits(cleanMobile))) {
                    throw ApiException.notFound(
                            "Member ID and registered mobile number do not belong to the same member."
                    );
                }
            }
        } else {
            String lastTen = lastTenDigits(cleanMobile);

            // User mobile numbers are normally stored as 10 digits. The +91 fallbacks
            // keep lookup tolerant of older records without changing existing data.
            user = userRepository.findByMobileNumber(lastTen)
                    .or(() -> userRepository.findByMobileNumber("91" + lastTen))
                    .or(() -> userRepository.findByMobileNumber("+91" + lastTen))
                    .orElseThrow(() -> ApiException.notFound(
                            "No member found with the provided registered mobile number."
                    ));
        }

        if (user.getStatus() == UserStatus.DELETED
                || user.getMemberStatus() == MemberStatus.DECEASED) {
            throw ApiException.notFound("Member is not eligible for Jivandan payment.");
        }

        return user;
    }

    private JivandanMemberLookupResponse toLookupResponse(
            User user,
            AnnualMembership membership
    ) {
        String state = currentMembershipState(
                membership,
                LocalDate.now(BUSINESS_ZONE)
        );

        return JivandanMemberLookupResponse.builder()
                .memberId(user.getId())
                .name(fullName(user))
                .maskedMobileNumber(maskMobile(user.getMobileNumber()))
                .department(user.getDepartment())
                .sambhag(locationName(user.getDepartmentSambhag()))
                .district(locationName(user.getDepartmentDistrict()))
                .block(locationName(user.getDepartmentBlock()))
                .jivandanDone(isCurrentMembershipState(state))
                .membershipState(state)
                .membershipStartDate(membership == null ? null : membership.getStartDate())
                .membershipEndDate(membership == null ? null : membership.getEndDate())
                .graceEndDate(membership == null ? null : membership.getGraceEndDate())
                .continuityNumber(membership == null ? null : membership.getContinuityNumber())
                .amountPaise(razorpayProperties.getAnnualMembershipAmountPaise())
                .currency(normalizeCurrency(razorpayProperties.getCurrency()))
                .build();
    }

    private PublicJivandanMemberResponse toPublicMemberResponse(
            User user,
            AnnualMembership membership,
            LocalDate today
    ) {
        String state = currentMembershipState(membership, today);

        return PublicJivandanMemberResponse.builder()
                .id(user.getId())
                .registrationNumber(user.getId())
                .name(user.getName())
                .surname(user.getSurname())
                .department(user.getDepartment())
                .state(locationName(user.getDepartmentState()))
                .sambhag(locationName(user.getDepartmentSambhag()))
                .district(locationName(user.getDepartmentDistrict()))
                .block(locationName(user.getDepartmentBlock()))
                .schoolOfficeName(user.getSchoolOfficeName())
                .jivandanDone(isCurrentMembershipState(state))
                .membershipState(state)
                .membershipStartDate(membership == null ? null : membership.getStartDate())
                .membershipEndDate(membership == null ? null : membership.getEndDate())
                .graceEndDate(membership == null ? null : membership.getGraceEndDate())
                .continuityNumber(membership == null ? null : membership.getContinuityNumber())
                .paidAt(membership == null || membership.getPayment() == null
                        ? null
                        : membership.getPayment().getPaidAt())
                .build();
    }

    private JivandanPaymentStartResponse toStartResponse(
            AnnualMembershipPayment payment,
            boolean reused
    ) {
        return JivandanPaymentStartResponse.builder()
                .referenceId(payment.getReferenceId())
                .paymentUrl(payment.getRazorpayShortUrl())
                .amountPaise(payment.getAmountPaise())
                .currency(payment.getCurrency())
                .status(payment.getStatus().name())
                .expiresAt(payment.getExpiresAt())
                .reusedPendingPayment(reused)
                .build();
    }

    private JivandanPaymentStatusResponse toStatusResponse(
            AnnualMembershipPayment payment,
            AnnualMembership membership
    ) {
        String state = currentMembershipState(
                membership,
                LocalDate.now(BUSINESS_ZONE)
        );

        return JivandanPaymentStatusResponse.builder()
                .referenceId(payment.getReferenceId())
                .paymentStatus(payment.getStatus().name())
                .paymentUrl(payment.getRazorpayShortUrl())
                .razorpayPaymentId(payment.getRazorpayPaymentId())
                .paidAt(payment.getPaidAt())
                .expiresAt(payment.getExpiresAt())
                .paid(payment.getStatus() == AnnualMembershipPaymentStatus.PAID)
                .jivandanDone(isCurrentMembershipState(state))
                .membershipState(state)
                .membershipStartDate(membership == null ? null : membership.getStartDate())
                .membershipEndDate(membership == null ? null : membership.getEndDate())
                .graceEndDate(membership == null ? null : membership.getGraceEndDate())
                .continuityNumber(membership == null ? null : membership.getContinuityNumber())
                .build();
    }

    private boolean isJivandanPaymentLink(JsonNode paymentLinkNode, String referenceId) {
        if (referenceId != null && referenceId.startsWith("JD-")) {
            return true;
        }
        if (paymentLinkNode == null || paymentLinkNode.isMissingNode() || paymentLinkNode.isNull()) {
            return false;
        }
        String purpose = paymentLinkNode.path("notes").path("purpose").asText("");
        return "JIVANDAN".equalsIgnoreCase(purpose);
    }

    private String currentMembershipState(AnnualMembership membership, LocalDate today) {
        if (membership == null || membership.getStatus() == AnnualMembershipStatus.CANCELLED) {
            return "NOT_DONE";
        }
        if (today.isBefore(membership.getStartDate())) {
            return "SCHEDULED";
        }
        if (!today.isAfter(membership.getEndDate())) {
            return "ACTIVE";
        }
        if (!today.isAfter(membership.getGraceEndDate())) {
            return "GRACE";
        }
        return "LAPSED";
    }

    private boolean isCurrentMembershipState(String state) {
        return "ACTIVE".equals(state)
                || "GRACE".equals(state)
                || "SCHEDULED".equals(state);
    }

    private String generateReferenceId() {
        return "JD-" + UUID.randomUUID().toString().replace("-", "");
    }

    private String normalizeRequired(String value, String message) {
        if (value == null || value.trim().isEmpty()) {
            throw ApiException.validationError(message);
        }
        return value.trim();
    }

    private String normalizeOptional(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private UUID parseOptionalUuid(String value, String fieldName) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        try {
            return UUID.fromString(value.trim());
        } catch (IllegalArgumentException ex) {
            throw ApiException.validationError("Invalid " + fieldName + ".");
        }
    }

    private String digitsOnly(String value) {
        return value == null ? "" : value.replaceAll("\\D", "");
    }

    private String lastTenDigits(String value) {
        if (value == null) {
            return "";
        }
        return value.length() <= 10
                ? value
                : value.substring(value.length() - 10);
    }

    private String maskMobile(String mobile) {
        String digits = digitsOnly(mobile);
        if (digits.length() < 4) {
            return "****";
        }
        String last4 = digits.substring(digits.length() - 4);
        return "******" + last4;
    }

    private String fullName(User user) {
        String name = user.getName() == null ? "" : user.getName().trim();
        String surname = user.getSurname() == null ? "" : user.getSurname().trim();
        return (name + " " + surname).trim();
    }

    private String locationName(Object location) {
        if (location == null) {
            return null;
        }
        if (location instanceof State state) {
            return state.getName();
        }
        if (location instanceof Sambhag sambhag) {
            return sambhag.getName();
        }
        if (location instanceof District district) {
            return district.getName();
        }
        if (location instanceof Block block) {
            return block.getName();
        }
        return null;
    }

    private String normalizeCurrency(String currency) {
        return currency == null || currency.isBlank()
                ? "INR"
                : currency.trim().toUpperCase();
    }

    private String text(JsonNode node, String fieldName) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }
        JsonNode value = node.path(fieldName);
        if (value.isMissingNode() || value.isNull()) {
            return null;
        }
        String result = value.asText();
        return result == null || result.isBlank() ? null : result;
    }

    private Integer integerOrNull(JsonNode node, String fieldName) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }
        JsonNode value = node.path(fieldName);
        return value.isNumber() ? value.asInt() : null;
    }

    private String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private String limit(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }
}
