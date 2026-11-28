package com.example.kalyan_kosh_api.controller;

import com.example.kalyan_kosh_api.dto.jivandan.RazorpayWebhookResponse;
import com.example.kalyan_kosh_api.service.AnnualMembershipService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payments/razorpay")
public class RazorpayWebhookController {

    private final AnnualMembershipService annualMembershipService;

    public RazorpayWebhookController(AnnualMembershipService annualMembershipService) {
        this.annualMembershipService = annualMembershipService;
    }

    @PostMapping("/webhook")
    public ResponseEntity<RazorpayWebhookResponse> handleWebhook(
            @RequestBody String rawBody,
            @RequestHeader(value = "X-Razorpay-Signature", required = false) String signature,
            @RequestHeader(value = "X-Razorpay-Event-Id", required = false) String eventId
    ) {
        return ResponseEntity.ok(
                annualMembershipService.handleWebhook(rawBody, signature, eventId)
        );
    }
}
