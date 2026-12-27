package com.example.kalyan_kosh_api.controller;

import com.example.kalyan_kosh_api.dto.RegisterRequest;
import com.example.kalyan_kosh_api.exception.ApiException;
import com.example.kalyan_kosh_api.repository.UserRepository;
import com.example.kalyan_kosh_api.service.AuthService;
import com.example.kalyan_kosh_api.service.ExportMobilePermissionService;
import com.example.kalyan_kosh_api.service.ManagerScopeService;
import com.example.kalyan_kosh_api.service.OtpService;
import com.example.kalyan_kosh_api.service.SystemSettingService;
import com.example.kalyan_kosh_api.service.TurnstileVerificationService;
import com.example.kalyan_kosh_api.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class RegistrationCaptchaControllerTest {
    @Test
    void allRegistrationRoutesVerifyCaptchaBeforeCreatingAnyUser() {
        TurnstileVerificationService verifier = mock(TurnstileVerificationService.class);
        doThrow(new ApiException("CAPTCHA_VERIFICATION_FAILED", "Verification required", HttpStatus.BAD_REQUEST))
                .when(verifier).verifyRegistration(null);

        AuthService auth = mock(AuthService.class);
        UserService users = mock(UserService.class);
        OtpService otp = mock(OtpService.class);
        UserRepository repo = mock(UserRepository.class);

        AuthController authController = new AuthController(auth, repo, verifier);
        UserController userController = new UserController(users, mock(SystemSettingService.class),
                repo, mock(ExportMobilePermissionService.class), mock(ManagerScopeService.class), verifier);
        OtpAuthController otpController = new OtpAuthController(otp, auth, verifier);

        RegisterRequest request = new RegisterRequest();
        assertThrows(ApiException.class, () -> userController.register(request));
        assertThrows(ApiException.class, () -> authController.register(request));
        assertThrows(ApiException.class, () -> otpController.verifyOtpAndRegister(request));

        verify(verifier, times(3)).verifyRegistration(null);
        verifyNoInteractions(users, auth, otp, repo);
    }
}
