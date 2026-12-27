package com.example.kalyan_kosh_api.controller;

import com.example.kalyan_kosh_api.dto.RegisterRequest;
import com.example.kalyan_kosh_api.dto.SendOtpRequest;
import com.example.kalyan_kosh_api.entity.User;
import com.example.kalyan_kosh_api.service.AuthService;
import com.example.kalyan_kosh_api.service.OtpService;
import com.example.kalyan_kosh_api.service.TurnstileVerificationService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth/otp")
@CrossOrigin(origins = "*")
public class OtpAuthController {

    private final OtpService otpService;
    private final AuthService authService;
    private final TurnstileVerificationService turnstileVerificationService;

    public OtpAuthController(OtpService otpService,
                             AuthService authService,
                             TurnstileVerificationService turnstileVerificationService) {
        this.otpService = otpService;
        this.authService = authService;
        this.turnstileVerificationService = turnstileVerificationService;
    }

    // 1️⃣ SEND OTP
    @PostMapping("/send")
    public ResponseEntity<String> sendOtp(
            @Valid @RequestBody SendOtpRequest request) {

       otpService.sendOtp(request.getMobileNumber());
        return ResponseEntity.ok("OTP sent successfully");
    }

    // 2️⃣ VERIFY OTP + REGISTER USER
    @PostMapping("/verify")
    public ResponseEntity<String> verifyOtpAndRegister(
            @Valid @RequestBody RegisterRequest request) {
        turnstileVerificationService.verifyRegistration(request.getCaptchaToken());

//        // verify OTP
//        otpService.verifyOtp(
//                request.getOtp().getMobile(),
//                request.getOtp().getOtp()
//        );

        // register user
        User user = authService.registerAfterOtp(request);

        return ResponseEntity.ok(
                "User registered successfully with ID: "
                        + user.getId()
        );
    }
}
