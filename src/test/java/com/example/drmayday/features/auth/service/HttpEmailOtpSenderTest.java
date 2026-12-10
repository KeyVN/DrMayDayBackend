package com.example.drmayday.features.auth.service;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.features.auth.config.EmailOtpProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.net.URI;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class HttpEmailOtpSenderTest {

    @Test
    @DisplayName("[Config] isAvailable checks required properties per provider (brevo, resend, webhook)")
    void isAvailable_missingOrValidConfig_returnsExpected() {
        RestClient.Builder builder = RestClient.builder();

        assertFalse(new HttpEmailOtpSender(builder,
                new EmailOtpProperties("brevo", "", "noreply@drmayday.vn", "DrMayDay", null, null, null, null),
                null).isAvailable());
        assertFalse(new HttpEmailOtpSender(builder,
                new EmailOtpProperties("brevo", "key-1", "", "DrMayDay", null, null, null, null),
                null).isAvailable());
        assertFalse(new HttpEmailOtpSender(builder,
                new EmailOtpProperties("smtp-only", "key-1", "noreply@drmayday.vn", "DrMayDay", null, null, null, null),
                null).isAvailable());
        assertFalse(new HttpEmailOtpSender(builder,
                new EmailOtpProperties("webhook", "secret-1", "", "DrMayDay", null, null, "", null),
                null).isAvailable());
        assertFalse(new HttpEmailOtpSender(builder,
                new EmailOtpProperties("webhook", "", "", "DrMayDay", null, null, "https://script.google.com/macros/s/abc/exec", null),
                null).isAvailable());

        assertTrue(new HttpEmailOtpSender(builder,
                new EmailOtpProperties("brevo", "key-1", "noreply@drmayday.vn", "DrMayDay", null, null, null, null),
                null).isAvailable());
        assertTrue(new HttpEmailOtpSender(builder,
                new EmailOtpProperties("RESEND", "key-2", "noreply@drmayday.vn", "DrMayDay", null, null, null, null),
                null).isAvailable());
        assertTrue(new HttpEmailOtpSender(builder,
                new EmailOtpProperties("webhook", "secret-1", "", "DrMayDay", null, null, "https://script.google.com/macros/s/abc/exec", null),
                null).isAvailable());
    }

    @Test
    @DisplayName("[Happy Path] Sends OTP via Brevo HTTPS API with api-key header and expected JSON payload")
    void send_brevoProvider_postsExpectedRequest() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        HttpEmailOtpSender sender = new HttpEmailOtpSender(
                builder,
                new EmailOtpProperties(
                        "brevo",
                        "xkeysib-test-secret",
                        "sender@drmayday.vn",
                        "DrMayDay Clinic",
                        "https://api.brevo.com/v3/smtp/email",
                        null,
                        null,
                        "OTP Khoi Phuc"
                ),
                null
        );

        server.expect(once(), requestTo("https://api.brevo.com/v3/smtp/email"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("api-key", "xkeysib-test-secret"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().string(containsString("\"email\":\"sender@drmayday.vn\"")))
                .andExpect(content().string(containsString("\"email\":\"patient@gmail.com\"")))
                .andExpect(content().string(containsString("\"subject\":\"OTP Khoi Phuc\"")))
                .andExpect(content().string(containsString("654321")))
                .andRespond(withSuccess("{\"messageId\":\"<msg-1>\"}", MediaType.APPLICATION_JSON));

        sender.send("patient@gmail.com", "654321", 5L);
        server.verify();
    }

    @Test
    @DisplayName("[Happy Path] Sends OTP via Resend HTTPS API with Bearer token and expected JSON payload")
    void send_resendProvider_postsExpectedRequest() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        HttpEmailOtpSender sender = new HttpEmailOtpSender(
                builder,
                new EmailOtpProperties(
                        "resend",
                        "re_test_secret",
                        "otp@drmayday.vn",
                        "DrMayDay",
                        null,
                        "https://api.resend.com/emails",
                        null,
                        "DrMayDay OTP"
                ),
                null
        );

        server.expect(once(), requestTo("https://api.resend.com/emails"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer re_test_secret"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().string(containsString("\"from\":\"DrMayDay <otp@drmayday.vn>\"")))
                .andExpect(content().string(containsString("\"to\":[\"patient@gmail.com\"]")))
                .andExpect(content().string(containsString("123987")))
                .andRespond(withSuccess("{\"id\":\"email_123\"}", MediaType.APPLICATION_JSON));

        sender.send("patient@gmail.com", "123987", 5L);
        server.verify();
    }

    @Test
    @DisplayName("[Happy Path] Sends OTP via Google Apps Script webhook with secret and JSON payload")
    void send_webhookProvider_postsExpectedRequest() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        String webhookUrl = "https://script.google.com/macros/s/test-deploy/exec";

        HttpEmailOtpSender sender = new HttpEmailOtpSender(
                builder,
                new EmailOtpProperties("webhook", "gas-secret-123", "", "DrMayDay Clinic", null, null, webhookUrl, "DrMayDay OTP"),
                null
        );

        server.expect(once(), requestTo(webhookUrl))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().string(containsString("\"secret\":\"gas-secret-123\"")))
                .andExpect(content().string(containsString("\"to\":\"patient@gmail.com\"")))
                .andExpect(content().string(containsString("\"subject\":\"DrMayDay OTP\"")))
                .andExpect(content().string(containsString("\"fromName\":\"DrMayDay Clinic\"")))
                .andExpect(content().string(containsString("246810")))
                .andRespond(withSuccess("{\"ok\":true}", MediaType.APPLICATION_JSON));

        sender.send("patient@gmail.com", "246810", 5L);
        server.verify();
    }

    @Test
    @DisplayName("[Alternate Path] Follows Google Apps Script 302 redirect on webhook POST and verifies JSON result")
    void send_webhookProvider302Redirect_followsLocationAndSucceeds() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        String webhookUrl = "https://script.google.com/macros/s/test-deploy/exec";
        String redirectUrl = "https://script.googleusercontent.com/macros/echo?id=1";

        HttpEmailOtpSender sender = new HttpEmailOtpSender(
                builder,
                new EmailOtpProperties("webhook", "gas-secret-123", "", "DrMayDay", null, null, webhookUrl, null),
                null
        );

        server.expect(once(), requestTo(webhookUrl))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.FOUND).location(URI.create(redirectUrl)));
        server.expect(once(), requestTo(redirectUrl))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"ok\":true}", MediaType.APPLICATION_JSON));

        sender.send("patient@gmail.com", "135790", 5L);
        server.verify();
    }

    @Test
    @DisplayName("[Error Path] Throws AppException when webhook returns ok=false (direct or after 302 redirect)")
    void send_webhookProviderReturnsOkFalse_throwsAppException() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        String webhookUrl = "https://script.google.com/macros/s/test-deploy/exec";
        String redirectUrl = "https://script.googleusercontent.com/macros/echo?id=2";

        HttpEmailOtpSender sender = new HttpEmailOtpSender(
                builder,
                new EmailOtpProperties("webhook", "wrong-secret", "", "DrMayDay", null, null, webhookUrl, null),
                null
        );

        server.expect(once(), requestTo(webhookUrl))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.FOUND).location(URI.create(redirectUrl)));
        server.expect(once(), requestTo(redirectUrl))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"ok\": false, \"error\": \"unauthorized\"}", MediaType.APPLICATION_JSON));

        AppException ex = assertThrows(AppException.class,
                () -> sender.send("patient@gmail.com", "112233", 5L));
        assertEquals(ErrorCode.INTERNAL_SERVER_ERROR, ex.getErrorCode());
        server.verify();
    }

    @Test
    @DisplayName("[Error Path] Wraps HTTP 4xx/5xx errors from email provider into AppException(INTERNAL_SERVER_ERROR)")
    void send_providerReturnsError_throwsAppException() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        HttpEmailOtpSender sender = new HttpEmailOtpSender(
                builder,
                new EmailOtpProperties("brevo", "key-1", "sender@drmayday.vn", "DrMayDay", null, null, null, null),
                null
        );

        server.expect(once(), requestTo(EmailOtpProperties.DEFAULT_BREVO_API_URL))
                .andRespond(withBadRequest().body("{\"message\":\"invalid api key\"}"));

        AppException ex = assertThrows(AppException.class,
                () -> sender.send("patient@gmail.com", "112233", 5L));
        assertEquals(ErrorCode.INTERNAL_SERVER_ERROR, ex.getErrorCode());

        server.reset();
        server.expect(once(), requestTo(EmailOtpProperties.DEFAULT_BREVO_API_URL))
                .andRespond(withServerError());

        AppException ex5xx = assertThrows(AppException.class,
                () -> sender.send("patient@gmail.com", "112233", 5L));
        assertEquals(ErrorCode.INTERNAL_SERVER_ERROR, ex5xx.getErrorCode());
    }

    @Test
    @DisplayName("[Fallback Path] Delegates to SpringMailEmailOtpSender when HTTP config is missing but SMTP fallback is available")
    void send_httpMissingAndSpringMailAvailable_delegatesToSpringMail() {
        SpringMailEmailOtpSender mailFallback = mock(SpringMailEmailOtpSender.class);
        when(mailFallback.isAvailable()).thenReturn(true);

        HttpEmailOtpSender sender = new HttpEmailOtpSender(
                RestClient.builder(),
                new EmailOtpProperties("brevo", "", "", "DrMayDay", null, null, null, null),
                mailFallback
        );

        assertTrue(sender.isAvailable());
        sender.send("patient@gmail.com", "555666", 5L);
        verify(mailFallback).send("patient@gmail.com", "555666", 5L);
    }
}
