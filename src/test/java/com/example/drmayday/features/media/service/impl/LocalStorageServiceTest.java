package com.example.drmayday.features.media.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.features.media.service.StorageService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.Resource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.client.RestClient;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class LocalStorageServiceTest {

    @TempDir
    Path tempDir;

    @AfterEach
    void tearDownRequestContext() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    @DisplayName("Luu anh hop le, sinh URL va xoa thanh cong")
    void storeAndDeleteImage() {
        LocalStorageService service = new LocalStorageService(tempDir.toString(), "http://localhost:9000/drmayday/attachments/");
        MockMultipartFile file = new MockMultipartFile("file", "urticaria.png", "image/png", new byte[]{1, 2, 3, 4});

        StorageService.StoredFile stored = service.store(file);

        assertEquals("urticaria.png", stored.sanitizedOriginalName());
        assertTrue(stored.storagePath().startsWith("attachments/"));
        assertTrue(stored.storagePath().endsWith(".png"));
        assertTrue(stored.url().startsWith("http://localhost:9000/drmayday/attachments/"));
        assertEquals("png", stored.format());
        assertEquals("IMAGE", stored.mediaType());
        assertEquals(4L, stored.size());

        Path storedFileOnDisk = tempDir.resolve(Path.of(stored.storagePath()).getFileName());
        assertTrue(Files.exists(storedFileOnDisk));

        service.delete(stored.storagePath());
        assertFalse(Files.exists(storedFileOnDisk));
    }

    @Test
    @DisplayName("Chong path traversal va cat ngan ten tep / dinh dang dai an toan")
    void sanitizesPathTraversalAndLongNames() {
        LocalStorageService service = new LocalStorageService(tempDir.toString(), "http://localhost:9000/drmayday/attachments");
        String longDocName = "../../" + "a".repeat(300) + ".docx";
        String longMime = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";

        MockMultipartFile docFile = new MockMultipartFile("file", longDocName, longMime, new byte[]{10, 20});
        StorageService.StoredFile storedDoc = service.store(docFile);

        assertFalse(storedDoc.sanitizedOriginalName().contains(".."));
        assertFalse(storedDoc.sanitizedOriginalName().contains("/"));
        assertTrue(storedDoc.sanitizedOriginalName().length() <= 255);
        assertTrue(storedDoc.sanitizedOriginalName().endsWith(".docx"));
        assertTrue(storedDoc.format().length() <= 50);
        assertEquals("DOCUMENT", storedDoc.mediaType());
        service.delete(storedDoc.storagePath());

        MockMultipartFile fallbackImg = new MockMultipartFile("file", "..\\..\\photo.jpeg", "application/octet-stream", new byte[]{1});
        StorageService.StoredFile storedImg = service.store(fallbackImg);
        assertEquals("photo.jpeg", storedImg.sanitizedOriginalName());
        assertEquals("IMAGE", storedImg.mediaType());
        service.delete(storedImg.storagePath());
    }

    @Test
    @DisplayName("Tu choi file null hoac 0 byte voi ma 6001")
    void rejectsEmptyOrNullFile() {
        LocalStorageService service = new LocalStorageService(tempDir.toString(), "http://localhost:9000/drmayday/attachments");
        MockMultipartFile empty = new MockMultipartFile("file", "empty.jpg", "image/jpeg", new byte[0]);

        AppException ex1 = assertThrows(AppException.class, () -> service.store(empty));
        assertEquals(ErrorCode.IMAGE_FILE_REQUIRED, ex1.getErrorCode());

        AppException ex2 = assertThrows(AppException.class, () -> service.store(null));
        assertEquals(ErrorCode.IMAGE_FILE_REQUIRED, ex2.getErrorCode());
    }

    @Test
    @DisplayName("Delete bo qua duong dan null/rong/path-traversal an toan")
    void deleteIgnoresUnsafeOrBlankPaths() {
        LocalStorageService service = new LocalStorageService(tempDir.toString(), "http://localhost:9000/drmayday/attachments");
        assertDoesNotThrow(() -> service.delete(null));
        assertDoesNotThrow(() -> service.delete("   "));
        assertDoesNotThrow(() -> service.delete("attachments/does-not-exist.png"));
    }

    @Test
    @DisplayName("Doc resource da luu hop le va chan path traversal/file khong ton tai")
    void loadAsResource_readsStoredFileAndRejectsUnsafeOrMissingPaths() throws Exception {
        LocalStorageService service = new LocalStorageService(tempDir.toString(), "http://localhost:9000/drmayday/attachments");
        MockMultipartFile file = new MockMultipartFile("file", "lesion.webp", "image/webp", new byte[]{9, 8, 7});
        StorageService.StoredFile stored = service.store(file);

        Resource resource = service.loadAsResource(stored.storagePath());
        assertTrue(resource.exists());
        assertArrayEquals(new byte[]{9, 8, 7}, resource.getInputStream().readAllBytes());

        assertEquals(ErrorCode.ATTACHMENT_NOT_FOUND, assertThrows(AppException.class,
                () -> service.loadAsResource("attachments/missing.webp")).getErrorCode());
        assertEquals(ErrorCode.ATTACHMENT_NOT_FOUND, assertThrows(AppException.class,
                () -> service.loadAsResource("../../secret.txt")).getErrorCode());
        assertEquals(ErrorCode.ATTACHMENT_NOT_FOUND, assertThrows(AppException.class,
                () -> service.loadAsResource("   ")).getErrorCode());

        service.delete(stored.storagePath());
    }

    @Test
    @DisplayName("Chuan hoa file_url sang endpoint local khi dung prefix mac dinh hoac giu nguyen CDN custom")
    void resolvePublicUrl_resolvesLocalPlaceholderAndPreservesCustomCdn() {
        LocalStorageService localDefaultService = new LocalStorageService(
                tempDir.toString(), "http://localhost:9000/drmayday/attachments");
        assertEquals("/api/v1/image-attachments/12/content",
                localDefaultService.resolvePublicUrl(12L, "http://localhost:9000/drmayday/attachments/abc.jpg", "attachments/abc.jpg"));

        MockHttpServletRequest androidEmulatorRequest = new MockHttpServletRequest();
        androidEmulatorRequest.setScheme("http");
        androidEmulatorRequest.setServerName("10.0.2.2");
        androidEmulatorRequest.setServerPort(8080);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(androidEmulatorRequest));

        assertEquals("http://10.0.2.2:8080/api/v1/image-attachments/12/content",
                localDefaultService.resolvePublicUrl(12L, "http://localhost:9000/drmayday/attachments/abc.jpg", "attachments/abc.jpg"));

        LocalStorageService customCdnService = new LocalStorageService(
                tempDir.toString(), "https://cdn.drmayday.vn/attachments");
        assertEquals("https://cdn.drmayday.vn/attachments/abc.jpg",
                customCdnService.resolvePublicUrl(12L, "https://cdn.drmayday.vn/attachments/abc.jpg", "attachments/abc.jpg"));
    }

    @Test
    @DisplayName("Gan chu ky HMAC vao endpoint content khi co AttachmentUrlSigner va giu nguyen CDN custom")
    void resolvePublicUrl_withSigner_appendsValidSignatureForLocalContentEndpoint() {
        AttachmentUrlSigner signer = new AttachmentUrlSigner("local-storage-test-secret-2026-32b", 3600);
        LocalStorageService signedLocalService = new LocalStorageService(
                tempDir.toString(), "http://localhost:9000/drmayday/attachments", signer);

        String relativeSigned = signedLocalService.resolvePublicUrl(
                12L, "http://localhost:9000/drmayday/attachments/abc.jpg", "attachments/abc.jpg");
        assertTrue(relativeSigned.startsWith("/api/v1/image-attachments/12/content?exp="));
        Map<String, String> relParams = parseQueryParams(relativeSigned);
        assertDoesNotThrow(() -> signer.verify(12L, Long.parseLong(relParams.get("exp")), relParams.get("sig")));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setScheme("http");
        request.setServerName("10.0.2.2");
        request.setServerPort(8080);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        String absoluteSigned = signedLocalService.resolvePublicUrl(
                12L, "http://localhost:9000/drmayday/attachments/abc.jpg", "attachments/abc.jpg");
        assertTrue(absoluteSigned.startsWith("http://10.0.2.2:8080/api/v1/image-attachments/12/content?exp="));
        Map<String, String> absParams = parseQueryParams(absoluteSigned);
        assertDoesNotThrow(() -> signer.verify(12L, Long.parseLong(absParams.get("exp")), absParams.get("sig")));

        assertEquals("https://cdn.drmayday.vn/attachments/abc.jpg",
                signedLocalService.resolvePublicUrl(12L, "https://cdn.drmayday.vn/attachments/abc.jpg", "attachments/abc.jpg"));
    }

    @Test
    @DisplayName("Chon LocalStorageService mac dinh khi khong cau hinh hoac dat app.storage.provider=local")
    void contextLoadsLocalStorageServiceByDefaultAndWhenProviderLocal() {
        ApplicationContextRunner runner = new ApplicationContextRunner()
                .withUserConfiguration(LocalBeanSelectionConfig.class);

        runner.run(context -> {
            assertInstanceOf(LocalStorageService.class, context.getBean(StorageService.class));
            assertFalse(context.containsBean("cloudinaryStorageService"));
        });

        runner.withPropertyValues("app.storage.provider=local")
                .run(context -> {
                    assertInstanceOf(LocalStorageService.class, context.getBean(StorageService.class));
                    assertFalse(context.containsBean("cloudinaryStorageService"));
                });
    }

    @Configuration
    @EnableConfigurationProperties(com.example.drmayday.features.media.config.StorageProperties.class)
    @Import({LocalStorageService.class, CloudinaryStorageService.class})
    static class LocalBeanSelectionConfig {

        @Bean
        RestClient.Builder restClientBuilder() {
            return RestClient.builder();
        }

        @Bean
        AttachmentUrlSigner attachmentUrlSigner() {
            return new AttachmentUrlSigner("local-context-test-secret-2026-32bytes", 3600);
        }
    }

    private Map<String, String> parseQueryParams(String url) {
        String query = URI.create(url).getRawQuery();
        Map<String, String> map = new HashMap<>();
        for (String pair : query.split("&")) {
            int idx = pair.indexOf('=');
            if (idx > 0) {
                map.put(pair.substring(0, idx), pair.substring(idx + 1));
            }
        }
        return map;
    }
}
