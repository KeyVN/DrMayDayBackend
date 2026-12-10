package com.example.drmayday.features.media.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.features.media.config.StorageProperties;
import com.example.drmayday.features.media.service.StorageService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class CloudinaryStorageServiceTest {

    private static final String CLOUD_NAME = "demo-cloud";
    private static final String API_KEY = "test-api-key";
    private static final String API_SECRET = "test-api-secret";
    private static final String FOLDER = "drmayday/attachments";
    private static final Instant FIXED_NOW = Instant.ofEpochSecond(1_700_000_000L);
    private static final Clock FIXED_CLOCK = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);

    @AfterEach
    void tearDownRequestContext() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    @DisplayName("Tu choi khoi tao khi thieu cau hinh Cloudinary bat buoc")
    void constructor_missingRequiredCredentials_throwsIllegalState() {
        RestClient.Builder builder = RestClient.builder();

        IllegalStateException missingAll = assertThrows(IllegalStateException.class, () ->
                new CloudinaryStorageService(builder, StorageProperties.forCloudinary("", "", "", FOLDER), null, FIXED_CLOCK));
        assertTrue(missingAll.getMessage().contains("cloud-name"));
        assertTrue(missingAll.getMessage().contains("api-key"));
        assertTrue(missingAll.getMessage().contains("api-secret"));

        IllegalStateException missingSecret = assertThrows(IllegalStateException.class, () ->
                new CloudinaryStorageService(builder, StorageProperties.forCloudinary(CLOUD_NAME, API_KEY, "  ", FOLDER), null, FIXED_CLOCK));
        assertTrue(missingSecret.getMessage().contains("api-secret"));
    }

    @Test
    @DisplayName("Upload anh qua RestClient kem chu ky SHA-1 dung chuan Cloudinary va tra StoredFile")
    void store_validImage_signsSha1AndReturnsCloudinaryStoredFile() throws Exception {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        CloudinaryStorageService service = new CloudinaryStorageService(
                builder,
                StorageProperties.forCloudinary(CLOUD_NAME, API_KEY, API_SECRET, FOLDER),
                null,
                FIXED_CLOCK
        );

        String expectedSignature = sha1Hex("folder=" + FOLDER + "&timestamp=1700000000" + API_SECRET);
        String responseJson = """
                {
                  "public_id": "drmayday/attachments/lesion_001",
                  "secure_url": "https://res.cloudinary.com/demo-cloud/image/upload/v1700000000/drmayday/attachments/lesion_001.png",
                  "format": "png",
                  "resource_type": "image",
                  "bytes": 4
                }
                """;

        server.expect(once(), requestTo("https://api.cloudinary.com/v1_1/demo-cloud/image/upload"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentTypeCompatibleWith(MediaType.MULTIPART_FORM_DATA))
                .andExpect(request -> {
                    String body = ((MockClientHttpRequest) request).getBodyAsString();
                    assertTrue(body.contains("name=\"api_key\""), "Missing api_key part");
                    assertTrue(body.contains(API_KEY));
                    assertTrue(body.contains("name=\"timestamp\""));
                    assertTrue(body.contains("1700000000"));
                    assertTrue(body.contains("name=\"folder\""));
                    assertTrue(body.contains(FOLDER));
                    assertTrue(body.contains("name=\"signature\""));
                    assertTrue(body.contains(expectedSignature));
                    assertTrue(body.contains("filename=\"urticaria.png\""));
                })
                .andRespond(withSuccess(responseJson, MediaType.APPLICATION_JSON));

        MockMultipartFile file = new MockMultipartFile(
                "file", "../../urticaria.png", "image/png", new byte[]{1, 2, 3, 4});

        StorageService.StoredFile stored = service.store(file);

        server.verify();
        assertEquals("urticaria.png", stored.sanitizedOriginalName());
        assertEquals("cloudinary:drmayday/attachments/lesion_001", stored.storagePath());
        assertEquals("https://res.cloudinary.com/demo-cloud/image/upload/v1700000000/drmayday/attachments/lesion_001.png",
                stored.url());
        assertEquals("png", stored.format());
        assertEquals("IMAGE", stored.mediaType());
        assertEquals(4L, stored.size());
    }

    @Test
    @DisplayName("Upload khong co folder thi chi ky SHA-1 voi timestamp")
    void store_blankFolder_omitsFolderFromSignatureAndRequest() throws Exception {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        CloudinaryStorageService service = new CloudinaryStorageService(
                builder,
                StorageProperties.forCloudinary(CLOUD_NAME, API_KEY, API_SECRET, "  "),
                null,
                FIXED_CLOCK
        );

        String expectedSignature = sha1Hex("timestamp=1700000000" + API_SECRET);
        String responseJson = """
                {
                  "public_id": "sample_id",
                  "secure_url": "https://res.cloudinary.com/demo-cloud/image/upload/v1700000000/sample_id.jpg",
                  "format": "jpg",
                  "resource_type": "image",
                  "bytes": 3
                }
                """;

        server.expect(once(), requestTo("https://api.cloudinary.com/v1_1/demo-cloud/image/upload"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(request -> {
                    String body = ((MockClientHttpRequest) request).getBodyAsString();
                    assertFalse(body.contains("name=\"folder\""));
                    assertTrue(body.contains(expectedSignature));
                })
                .andRespond(withSuccess(responseJson, MediaType.APPLICATION_JSON));

        MockMultipartFile file = new MockMultipartFile("file", "photo.jpg", "image/jpeg", new byte[]{9, 8, 7});
        StorageService.StoredFile stored = service.store(file);

        server.verify();
        assertEquals("cloudinary:sample_id", stored.storagePath());
        assertEquals("IMAGE", stored.mediaType());
    }

    @Test
    @DisplayName("Tu choi file null hoac rong va boc loi mang/Cloudinary thanh AppException")
    void store_invalidFileOrCloudinaryFailure_throwsAppException() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        CloudinaryStorageService service = new CloudinaryStorageService(
                builder,
                StorageProperties.forCloudinary(CLOUD_NAME, API_KEY, API_SECRET, FOLDER),
                null,
                FIXED_CLOCK
        );

        MockMultipartFile empty = new MockMultipartFile("file", "empty.jpg", "image/jpeg", new byte[0]);
        assertEquals(ErrorCode.IMAGE_FILE_REQUIRED,
                assertThrows(AppException.class, () -> service.store(empty)).getErrorCode());
        assertEquals(ErrorCode.IMAGE_FILE_REQUIRED,
                assertThrows(AppException.class, () -> service.store(null)).getErrorCode());

        server.expect(once(), requestTo("https://api.cloudinary.com/v1_1/demo-cloud/image/upload"))
                .andRespond(withServerError());
        MockMultipartFile validFile = new MockMultipartFile("file", "lesion.jpg", "image/jpeg", new byte[]{1, 2});
        AppException networkEx = assertThrows(AppException.class, () -> service.store(validFile));
        assertEquals(ErrorCode.INTERNAL_SERVER_ERROR, networkEx.getErrorCode());

        server.reset();
        server.expect(once(), requestTo("https://api.cloudinary.com/v1_1/demo-cloud/image/upload"))
                .andRespond(withSuccess("{\"format\":\"png\"}", MediaType.APPLICATION_JSON));
        AppException invalidPayloadEx = assertThrows(AppException.class, () -> service.store(validFile));
        assertEquals(ErrorCode.INTERNAL_SERVER_ERROR, invalidPayloadEx.getErrorCode());
    }

    @Test
    @DisplayName("Xoa anh cloudinary goi API destroy co chu ky SHA-1 va bo qua an toan path local hoac loi")
    void delete_handlesCloudinaryAndLegacyLocalPathsSafely() throws Exception {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        CloudinaryStorageService service = new CloudinaryStorageService(
                builder,
                StorageProperties.forCloudinary(CLOUD_NAME, API_KEY, API_SECRET, FOLDER),
                null,
                FIXED_CLOCK
        );

        String publicId = "drmayday/attachments/lesion_001";
        String expectedSignature = sha1Hex("public_id=" + publicId + "&timestamp=1700000000" + API_SECRET);

        server.expect(once(), requestTo("https://api.cloudinary.com/v1_1/demo-cloud/image/destroy"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(request -> {
                    String body = ((MockClientHttpRequest) request).getBodyAsString();
                    assertTrue(body.contains("public_id=drmayday%2Fattachments%2Flesion_001")
                            || body.contains("public_id=" + publicId));
                    assertTrue(body.contains("api_key=" + API_KEY));
                    assertTrue(body.contains("timestamp=1700000000"));
                    assertTrue(body.contains("signature=" + expectedSignature));
                })
                .andRespond(withSuccess("{\"result\":\"ok\"}", MediaType.APPLICATION_JSON));

        assertDoesNotThrow(() -> service.delete("cloudinary:" + publicId));
        server.verify();

        // Legacy local / blank / invalid paths must be ignored without calling Cloudinary
        server.reset();
        assertDoesNotThrow(() -> service.delete(null));
        assertDoesNotThrow(() -> service.delete("   "));
        assertDoesNotThrow(() -> service.delete("cloudinary:   "));
        assertDoesNotThrow(() -> service.delete("attachments/old-local-photo.jpg"));
        server.verify();

        // Cloudinary error on destroy logs warning without crashing the caller
        server.reset();
        server.expect(once(), requestTo("https://api.cloudinary.com/v1_1/demo-cloud/image/destroy"))
                .andRespond(withBadRequest());
        assertDoesNotThrow(() -> service.delete("cloudinary:" + publicId));
        server.verify();
    }

    @Test
    @DisplayName("resolvePublicUrl tra thang secure_url HTTPS va fallback endpoint local cho ban ghi cu")
    void resolvePublicUrl_prefersCloudinaryUrlAndFallsBackForLegacyLocalRecords() {
        RestClient.Builder builder = RestClient.builder();
        AttachmentUrlSigner signer = new AttachmentUrlSigner("cloudinary-test-secret-2026-32bytes", 3600);
        CloudinaryStorageService service = new CloudinaryStorageService(
                builder,
                StorageProperties.forCloudinary(CLOUD_NAME, API_KEY, API_SECRET, FOLDER),
                signer,
                FIXED_CLOCK
        );

        String cloudUrl = "https://res.cloudinary.com/demo-cloud/image/upload/v1/drmayday/attachments/abc.png";
        assertEquals(cloudUrl, service.resolvePublicUrl(15L, cloudUrl, "cloudinary:drmayday/attachments/abc"));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setScheme("https");
        request.setServerName("api.drmayday.vn");
        request.setServerPort(443);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        String legacyFallback = service.resolvePublicUrl(
                15L, "http://localhost:9000/drmayday/attachments/old.jpg", "attachments/old.jpg");
        assertTrue(legacyFallback.startsWith("https://api.drmayday.vn/api/v1/image-attachments/15/content?exp="));
        assertTrue(legacyFallback.contains("&sig="));

        String reconstructed = service.resolvePublicUrl(15L, null, "cloudinary:drmayday/attachments/abc");
        assertEquals("https://res.cloudinary.com/demo-cloud/image/upload/drmayday/attachments/abc", reconstructed);
    }

    @Test
    @DisplayName("loadAsResource ho tro UrlResource cho URL ngoai va bao loi ro rang cho cloudinary/local path")
    void loadAsResource_handlesExternalUrlsAndClearErrors() {
        CloudinaryStorageService service = new CloudinaryStorageService(
                RestClient.builder(),
                StorageProperties.forCloudinary(CLOUD_NAME, API_KEY, API_SECRET, FOLDER),
                null,
                FIXED_CLOCK
        );

        Resource resource = service.loadAsResource("https://res.cloudinary.com/demo-cloud/image/upload/v1/abc.png");
        assertInstanceOf(UrlResource.class, resource);

        AppException cloudinaryPathEx = assertThrows(AppException.class,
                () -> service.loadAsResource("cloudinary:drmayday/attachments/abc"));
        assertEquals(ErrorCode.BAD_REQUEST, cloudinaryPathEx.getErrorCode());

        AppException missingEx = assertThrows(AppException.class,
                () -> service.loadAsResource("attachments/legacy.png"));
        assertEquals(ErrorCode.ATTACHMENT_NOT_FOUND, missingEx.getErrorCode());

        AppException blankEx = assertThrows(AppException.class,
                () -> service.loadAsResource("  "));
        assertEquals(ErrorCode.ATTACHMENT_NOT_FOUND, blankEx.getErrorCode());
    }

    @Test
    @DisplayName("Chon bean StorageService theo app.storage.provider=cloudinary")
    void contextLoadsCloudinaryStorageServiceWhenConfigured() {
        new ApplicationContextRunner()
                .withUserConfiguration(StorageBeanSelectionConfig.class)
                .withPropertyValues(
                        "app.storage.provider=cloudinary",
                        "app.storage.cloudinary.cloud-name=" + CLOUD_NAME,
                        "app.storage.cloudinary.api-key=" + API_KEY,
                        "app.storage.cloudinary.api-secret=" + API_SECRET,
                        "app.storage.cloudinary.folder=" + FOLDER
                )
                .run(context -> {
                    assertNotNull(context.getBean(CloudinaryStorageService.class));
                    assertFalse(context.containsBean("localStorageService"));
                    StorageService storageService = context.getBean(StorageService.class);
                    assertInstanceOf(CloudinaryStorageService.class, storageService);
                });
    }

    private static String sha1Hex(String input) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-1");
        byte[] bytes = digest.digest(input.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(bytes);
    }

    @Configuration
    @EnableConfigurationProperties(StorageProperties.class)
    @Import({LocalStorageService.class, CloudinaryStorageService.class})
    static class StorageBeanSelectionConfig {

        @Bean
        RestClient.Builder restClientBuilder() {
            return RestClient.builder();
        }

        @Bean
        AttachmentUrlSigner attachmentUrlSigner() {
            return new AttachmentUrlSigner("cloudinary-context-test-secret-2026-32b", 3600);
        }
    }
}
