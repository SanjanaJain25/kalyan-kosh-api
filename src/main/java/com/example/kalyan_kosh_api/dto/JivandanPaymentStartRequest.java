package com.example.kalyan_kosh_api.dto.jivandan;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class JivandanPaymentStartRequest {

    @NotBlank(message = "Member ID is required")
    private String memberId;

    @NotBlank(message = "Registered mobile number is required")
    private String mobileNumber;
}
