package com.example.drmayday.features.security;

import com.example.drmayday.common.controller.HealthController;
import com.example.drmayday.features.admin.config.DatabaseSeeder;
import com.example.drmayday.features.auth.controller.DevAuthController;
import com.example.drmayday.features.media.service.impl.AttachmentUrlSigner;
import com.example.drmayday.features.media.service.impl.LocalStorageService;
import com.example.drmayday.features.security.impl.JwtTokenProviderImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.filter.ForwardedHeaderFilter;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class ProductionHardeningTest {

    private static final String VALID_SECRET = "prod-hardening-test-jwt-secret-at-least-32-bytes";

    @TempDir
    Path tempDir;

    @Test
    @DisplayName("JwtTokenProviderImpl fail-fast khi JWT_SECRET null, rong hoac < 32 bytes")
    void jwtTokenProvider_rejectsMissingOrWeakSecret() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        assertThrows(IllegalStateException.class, () -> new JwtTokenProviderImpl(null, 3600000L, redis));
        assertThrows(IllegalStateException.class, () -> new JwtTokenProviderImpl("   ", 3600000L, redis));
        assertThrows(IllegalStateException.class, () -> new JwtTokenProviderImpl("short-secret-under-32-bytes", 3600000L, redis));
        assertDoesNotThrow(() -> new JwtTokenProviderImpl(VALID_SECRET, 3600000L, redis));
    }

    @Test
    @DisplayName("DevAuthController chi duoc dang ky khi active profile 'dev'")
    void devAuthController_onlyRegisteredInDevProfile() {
        Profile profileAnnotation = DevAuthController.class.getAnnotation(Profile.class);
        assertNotNull(profileAnnotation, "DevAuthController phai co @Profile(\"dev\")");
        assertTrue(Arrays.asList(profileAnnotation.value()).contains("dev"));

        ApplicationContextRunner baseRunner = new ApplicationContextRunner()
                .withBean(JwtTokenProvider.class, () -> mock(JwtTokenProvider.class))
                .withUserConfiguration(DevAuthController.class);

        baseRunner.run(ctx -> assertFalse(ctx.containsBean("devAuthController"),
                "Khong duoc dang ky DevAuthController khi khong bat profile dev"));

        baseRunner.withPropertyValues("spring.profiles.active=prod")
                .run(ctx -> assertFalse(ctx.containsBean("devAuthController"),
                        "Khong duoc dang ky DevAuthController tren profile prod"));

        baseRunner.withPropertyValues("spring.profiles.active=dev")
                .run(ctx -> assertTrue(ctx.containsBean("devAuthController"),
                        "Phai dang ky DevAuthController khi bat profile dev"));
    }

    @Test
    @DisplayName("DatabaseSeeder chi chay khi app.seed.enabled=true")
    void databaseSeeder_requiresAppSeedEnabledProperty() {
        ConditionalOnProperty annotation = DatabaseSeeder.class.getAnnotation(ConditionalOnProperty.class);
        assertNotNull(annotation, "DatabaseSeeder phai co @ConditionalOnProperty");
        assertArrayEquals(new String[]{"app.seed.enabled"}, annotation.name());
        assertEquals("true", annotation.havingValue());
        assertFalse(annotation.matchIfMissing());
    }

    @Test
    @DisplayName("ForwardedHeaderFilter giup LocalStorageService tra Signed URL https:// qua reverse proxy")
    void forwardedHeaders_produceHttpsSignedAttachmentUrl() throws Exception {
        AttachmentUrlSigner signer = new AttachmentUrlSigner(VALID_SECRET, 3600);
        LocalStorageService storageService = new LocalStorageService(
                tempDir.toString(), "http://localhost:9000/drmayday/attachments", signer);

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/medical-records/1");
        request.setScheme("http");
        request.setServerName("internal-container");
        request.setServerPort(8080);
        request.addHeader("X-Forwarded-Proto", "https");
        request.addHeader("X-Forwarded-Host", "drmayday-api.up.railway.app");
        request.addHeader("X-Forwarded-Port", "443");

        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> resolvedUrl = new AtomicReference<>();

        ForwardedHeaderFilter filter = new ForwardedHeaderFilter();
        filter.doFilter(request, response, (req, res) -> {
            RequestContextHolder.setRequestAttributes(new ServletRequestAttributes((jakarta.servlet.http.HttpServletRequest) req));
            try {
                resolvedUrl.set(storageService.resolvePublicUrl(
                        42L, "http://localhost:9000/drmayday/attachments/lesion.jpg", "attachments/lesion.jpg"));
            } finally {
                RequestContextHolder.resetRequestAttributes();
            }
        });

        assertNotNull(resolvedUrl.get());
        assertTrue(resolvedUrl.get().startsWith("https://drmayday-api.up.railway.app/api/v1/image-attachments/42/content?exp="),
                "Signed URL phai dung scheme https:// va host tu X-Forwarded-Host, nhan duoc: " + resolvedUrl.get());
        assertTrue(resolvedUrl.get().contains("&sig="));
    }

    @Test
    @DisplayName("HealthController tra 200 OK voi status UP")
    void healthController_returnsUp() {
        HealthController controller = new HealthController();
        var response = controller.health();
        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertEquals("UP", response.getBody().getData().get("status"));
    }
}
