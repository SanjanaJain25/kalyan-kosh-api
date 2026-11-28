package com.example.kalyan_kosh_api.controller;

import com.example.kalyan_kosh_api.config.RazorpayProperties;
import com.example.kalyan_kosh_api.dto.PageResponse;
import com.example.kalyan_kosh_api.dto.jivandan.*;
import com.example.kalyan_kosh_api.service.AnnualMembershipService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/api/public/jivandan")
public class PublicJivandanController {

    private final AnnualMembershipService annualMembershipService;
    private final RazorpayProperties razorpayProperties;

    public PublicJivandanController(
            AnnualMembershipService annualMembershipService,
            RazorpayProperties razorpayProperties
    ) {
        this.annualMembershipService = annualMembershipService;
        this.razorpayProperties = razorpayProperties;
    }

    @PostMapping("/member-lookup")
    public ResponseEntity<JivandanMemberLookupResponse> lookupMember(
            @Valid @RequestBody JivandanMemberLookupRequest request
    ) {
        return ResponseEntity.ok(annualMembershipService.lookupMember(request));
    }

    @PostMapping("/payment/start")
    public ResponseEntity<JivandanPaymentStartResponse> startPayment(
            @Valid @RequestBody JivandanPaymentStartRequest request
    ) {
        return ResponseEntity.ok(annualMembershipService.startPayment(request));
    }

    @GetMapping("/payment/{referenceId}/status")
    public ResponseEntity<JivandanPaymentStatusResponse> getPaymentStatus(
            @PathVariable String referenceId
    ) {
        return ResponseEntity.ok(
                annualMembershipService.getPaymentStatus(referenceId)
        );
    }

    @GetMapping("/members")
    public ResponseEntity<PageResponse<PublicJivandanMemberResponse>> getMembers(
            @RequestParam(required = false) String sambhagId,
            @RequestParam(required = false) String districtId,
            @RequestParam(required = false) String blockId,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String mobile,
            @RequestParam(required = false) String userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(
                annualMembershipService.getPublicMembers(
                        sambhagId,
                        districtId,
                        blockId,
                        name,
                        mobile,
                        userId,
                        page,
                        size
                )
        );
    }

    @GetMapping("/summary")
    public ResponseEntity<JivandanSummaryResponse> getSummary() {
        return ResponseEntity.ok(annualMembershipService.getSummary());
    }

    @GetMapping("/payment/callback")
    public ResponseEntity<?> paymentCallback(
            @RequestParam("razorpay_payment_link_id") String paymentLinkId,
            @RequestParam("razorpay_payment_link_reference_id") String referenceId,
            @RequestParam("razorpay_payment_link_status") String paymentLinkStatus,
            @RequestParam("razorpay_payment_id") String paymentId,
            @RequestParam("razorpay_signature") String signature
    ) {
        JivandanPaymentStatusResponse result =
                annualMembershipService.handlePaymentLinkCallback(
                        paymentLinkId,
                        referenceId,
                        paymentLinkStatus,
                        paymentId,
                        signature
                );

        String frontendResultUrl = razorpayProperties.getFrontendResultUrl();
        if (frontendResultUrl == null || frontendResultUrl.isBlank()) {
            return ResponseEntity.ok(result);
        }

        URI redirectUri = UriComponentsBuilder
                .fromUriString(frontendResultUrl.trim())
                .queryParam("referenceId", result.getReferenceId())
                .queryParam("status", result.getPaymentStatus())
                .build(true)
                .toUri();

        HttpHeaders headers = new HttpHeaders();
        headers.setLocation(redirectUri);
        return new ResponseEntity<>(headers, HttpStatus.FOUND);
    }
}
