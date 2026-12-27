package com.example.kalyan_kosh_api.service;

import com.example.kalyan_kosh_api.exception.ApiException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.http.HttpStatus;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class TurnstileVerificationServiceTest {
    private final HttpClient client = mock(HttpClient.class);

    private TurnstileVerificationService verifier(String secret) {
        return new TurnstileVerificationService(new ObjectMapper(), secret, "pmums.in,pmums.com", client);
    }

    @SuppressWarnings("unchecked")
    private void reply(int status, String json) throws Exception {
        HttpResponse<String> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(status);
        when(response.body()).thenReturn(json);
        when(client.send(any(HttpRequest.class),
                ArgumentMatchers.<HttpResponse.BodyHandler<String>>any())).thenReturn(response);
    }

    @Test
    void missingSecretFailsClosedWithoutExternalRequest() {
        ApiException e = assertThrows(ApiException.class, () -> verifier("").verifyRegistration("token"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, e.getStatus());
        verifyNoInteractions(client);
    }

    @Test
    void missingOrOversizedTokenIsRejectedBeforeExternalRequest() {
        TurnstileVerificationService verifier = verifier("mock-secret");
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ApiException.class, () -> verifier.verifyRegistration(null)).getStatus());
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ApiException.class, () -> verifier.verifyRegistration("t".repeat(2049))).getStatus());
        verifyNoInteractions(client);
    }

    @Test
    void successfulResponseWithMatchingActionAndHostIsAccepted() throws Exception {
        reply(200, "{\"success\":true,\"hostname\":\"pmums.in\",\"action\":\"register\"}");
        assertDoesNotThrow(() -> verifier("mock-secret").verifyRegistration("token"));
    }

    @Test
    void incorrectHostnameOrActionIsRejected() throws Exception {
        reply(200, "{\"success\":true,\"hostname\":\"unexpected.example\",\"action\":\"register\"}");
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ApiException.class, () -> verifier("mock-secret").verifyRegistration("token")).getStatus());
        reply(200, "{\"success\":true,\"hostname\":\"pmums.in\",\"action\":\"login\"}");
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ApiException.class, () -> verifier("mock-secret").verifyRegistration("token")).getStatus());
    }

    @Test
    void invalidOrReplayedTokensAreRejected() throws Exception {
        reply(200, "{\"success\":false,\"error-codes\":[\"timeout-or-duplicate\"]}");
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ApiException.class, () -> verifier("mock-secret").verifyRegistration("token")).getStatus());
    }

    @Test
    void upstreamFailureDoesNotAllowRegistration() throws Exception {
        reply(503, "{}");
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,
                assertThrows(ApiException.class, () -> verifier("mock-secret").verifyRegistration("token")).getStatus());
        when(client.send(any(HttpRequest.class),
                ArgumentMatchers.<HttpResponse.BodyHandler<String>>any())).thenThrow(new IOException("mock network outage"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,
                assertThrows(ApiException.class, () -> verifier("mock-secret").verifyRegistration("token")).getStatus());
    }
}
