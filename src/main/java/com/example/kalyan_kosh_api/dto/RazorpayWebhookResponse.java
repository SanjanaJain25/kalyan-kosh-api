package com.example.kalyan_kosh_api.dto.jivandan;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class RazorpayWebhookResponse {
    private boolean received;
    private boolean processed;
    private String event;
    private String message;
}
