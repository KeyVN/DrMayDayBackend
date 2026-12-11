package com.example.drmayday.features.media.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.features.media.config.StorageProperties;
import com.example.drmayday.features.media.service.StorageService;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Cloudinary object storage adapter powered by Spring {@link RestClient}.
 */
@Service
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "cloudinary")
public class CloudinaryStorageService implements StorageService {

    private static final Logger log = LoggerFactory.getLogger(CloudinaryStorageService.class);
    private static final String CLOUDINARY_UPLOAD_URL = "https://api.cloudinary.com/v1_1/{cloudName}/image/upload";
    private static final String CLOUDINARY_DESTROY_URL = "https://api.cloudinary.com/v1_1/{cloudName}/image/destroy";
    private static final String CLOUDINARY_DELIVERY_URL_PREFIX = "https://res.cloudinary.com/";
    private static final String CLOUDINARY_PATH_PREFIX = "cloudinary:";
    private static final int MAX_FORMAT_LENGTH = 50;

    private final RestClient restClient;
    private final String cloudName;
    private final String apiKey;
    private final String apiSecret;
    private final @Nullable String folder;
    private final @Nullable AttachmentUrlSigner attachmentUrlSigner;
    private final Clock clock;

    @Autowired
    public CloudinaryStorageService(
            RestClient.Builder restClientBuilder,
            StorageProperties properties,
            @Nullable AttachmentUrlSigner attachmentUrlSigner) {
        this(configureTimeouts(restClientBuilder), properties, attachmentUrlSigner, Clock.systemUTC());
    }

    private static RestClient.Builder configureTimeouts(RestClient.Builder builder) {
        Objects.requireNonNull(builder, "restClientBuilder must not be null");
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(10));
        requestFactory.setReadTimeout(Duration.ofSeconds(30));
        return builder.clone().requestFactory(requestFactory);
    }

    CloudinaryStorageService(
            RestClient.Builder restClientBuilder,
            StorageProperties properties,
            @Nullable AttachmentUrlSigner attachmentUrlSigner,
            Clock clock) {
        Objects.requireNonNull(restClientBuilder, "restClientBuilder must not be null");
        Objects.requireNonNull(clock, "clock must not be null");

        StorageProperties.Cloudinary cloudinary = properties != null ? properties.cloudinary() : null;
        validateConfiguration(cloudinary);

        this.restClient = restClientBuilder.build();
        this.cloudName = cloudinary.cloudName();
        this.apiKey = cloudinary.apiKey();
        this.apiSecret = cloudinary.apiSecret();
        this.folder = cloudinary.folder();
        this.attachmentUrlSigner = attachmentUrlSigner;
        this.clock = clock;
    }

    @Override
    public StoredFile store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new AppException(ErrorCode.IMAGE_FILE_REQUIRED, "Tệp hình ảnh là bắt buộc");
        }

        byte[] fileBytes;
        try {
            fileBytes = file.getBytes();
        } catch (IOException ex) {
            log.error("Failed to read multipart file bytes: {}", ex.getMessage(), ex);
            throw new AppException(ErrorCode.INTERNAL_SERVER_ERROR, "Không thể đọc nội dung tệp tải lên");
        }

        String sanitizedName = LocalStorageService.sanitizeFilename(file.getOriginalFilename());
        String extension = LocalStorageService.extractExtension(sanitizedName, file.getContentType());
        long timestamp = clock.instant().getEpochSecond();

        TreeMap<String, String> signedParams = new TreeMap<>();
        if (hasText(folder)) {
            signedParams.put("folder", folder);
        }
        signedParams.put("timestamp", String.valueOf(timestamp));
        String signature = signParameters(signedParams);

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new NamedByteArrayResource(fileBytes, sanitizedName));
        body.add("api_key", apiKey);
        body.add("timestamp", String.valueOf(timestamp));
        if (hasText(folder)) {
            body.add("folder", folder);
        }
        body.add("signature", signature);

        CloudinaryUploadResponse response;
        try {
            response = restClient.post()
                    .uri(CLOUDINARY_UPLOAD_URL, cloudName)
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(body)
                    .retrieve()
                    .body(CloudinaryUploadResponse.class);
        } catch (RestClientException ex) {
            log.error("Cloudinary upload failed for file {}: {}", sanitizedName, ex.getMessage());
            throw new AppException(ErrorCode.INTERNAL_SERVER_ERROR, "Không thể tải tệp lên Cloudinary");
        }

        if (response == null || !hasText(response.secureUrl()) || !hasText(response.publicId())) {
            log.error("Cloudinary upload returned incomplete payload for file {}", sanitizedName);
            throw new AppException(ErrorCode.INTERNAL_SERVER_ERROR, "Phản hồi từ Cloudinary không hợp lệ");
        }

        String format = hasText(response.format())
                ? LocalStorageService.truncate(response.format().trim().toLowerCase(Locale.ROOT), MAX_FORMAT_LENGTH)
                : LocalStorageService.deriveFormat(extension, file.getContentType());
        String mediaType = mapMediaType(response.resourceType(), file.getContentType(), extension);
        long size = (response.bytes() != null && response.bytes() > 0) ? response.bytes() : file.getSize();

        return new StoredFile(
                sanitizedName,
                CLOUDINARY_PATH_PREFIX + response.publicId().trim(),
                response.secureUrl().trim(),
                format,
                mediaType,
                size
        );
    }

    @Override
    public void delete(String storagePath) {
        if (!hasText(storagePath)) {
            return;
        }
        String trimmed = storagePath.trim();
        if (!trimmed.startsWith(CLOUDINARY_PATH_PREFIX)) {
            // Legacy local paths (e.g. "attachments/...") are safely ignored under Cloudinary mode.
            return;
        }
        String publicId = trimmed.substring(CLOUDINARY_PATH_PREFIX.length()).trim();
        if (publicId.isEmpty()) {
            return;
        }

        long timestamp = clock.instant().getEpochSecond();
        TreeMap<String, String> signedParams = new TreeMap<>();
        signedParams.put("public_id", publicId);
        signedParams.put("timestamp", String.valueOf(timestamp));
        String signature = signParameters(signedParams);

        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("public_id", publicId);
        body.add("api_key", apiKey);
        body.add("timestamp", String.valueOf(timestamp));
        body.add("signature", signature);

        try {
            CloudinaryDestroyResponse response = restClient.post()
                    .uri(CLOUDINARY_DESTROY_URL, cloudName)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(body)
                    .retrieve()
                    .body(CloudinaryDestroyResponse.class);
            if (response == null || !"ok".equalsIgnoreCase(response.result())) {
                String result = response != null ? response.result() : "empty";
                log.warn("Cloudinary destroy returned non-ok result for publicId={}: {}", publicId, result);
            }
        } catch (Exception ex) {
            log.warn("Failed to delete Cloudinary asset {}: {}", publicId, ex.getMessage());
        }
    }

    @Override
    public Resource loadAsResource(String storagePath) {
        if (!hasText(storagePath)) {
            throw new AppException(ErrorCode.ATTACHMENT_NOT_FOUND, "Không tìm thấy tệp đính kèm");
        }
        String trimmed = storagePath.trim();
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            try {
                return new UrlResource(URI.create(trimmed));
            } catch (MalformedURLException | IllegalArgumentException ex) {
                throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Đường dẫn tệp đính kèm không hợp lệ");
            }
        }
        if (trimmed.startsWith(CLOUDINARY_PATH_PREFIX)) {
            throw new AppException(ErrorCode.BAD_REQUEST,
                    "Tệp đính kèm được lưu trên Cloudinary, vui lòng truy cập trực tiếp qua file_url");
        }
        throw new AppException(ErrorCode.ATTACHMENT_NOT_FOUND, "Không tìm thấy tệp đính kèm cục bộ");
    }

    @Override
    public String resolvePublicUrl(Long attachmentId, String storedUrl, String storagePath) {
        if (!hasText(storedUrl) && hasText(storagePath)) {
            String trimmedPath = storagePath.trim();
            if (trimmedPath.startsWith(CLOUDINARY_PATH_PREFIX)) {
                String publicId = trimmedPath.substring(CLOUDINARY_PATH_PREFIX.length()).trim();
                if (!publicId.isEmpty()) {
                    return CLOUDINARY_DELIVERY_URL_PREFIX + cloudName + "/image/upload/" + publicId;
                }
            }
        }
        return LocalStorageService.resolvePublicUrlInternal(attachmentId, storedUrl, attachmentUrlSigner);
    }

    private String signParameters(Map<String, String> sortedParams) {
        StringBuilder payload = new StringBuilder();
        for (Map.Entry<String, String> entry : sortedParams.entrySet()) {
            if (!payload.isEmpty()) {
                payload.append('&');
            }
            payload.append(entry.getKey()).append('=').append(entry.getValue());
        }
        payload.append(apiSecret);
        try {
            MessageDigest sha1 = MessageDigest.getInstance("SHA-1");
            byte[] digest = sha1.digest(payload.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-1 algorithm is unavailable", ex);
        }
    }

    private static void validateConfiguration(StorageProperties.@Nullable Cloudinary cloudinary) {
        List<String> missing = new ArrayList<>();
        if (cloudinary == null || !hasText(cloudinary.cloudName())) {
            missing.add("app.storage.cloudinary.cloud-name");
        }
        if (cloudinary == null || !hasText(cloudinary.apiKey())) {
            missing.add("app.storage.cloudinary.api-key");
        }
        if (cloudinary == null || !hasText(cloudinary.apiSecret())) {
            missing.add("app.storage.cloudinary.api-secret");
        }
        if (!missing.isEmpty()) {
            throw new IllegalStateException("Cấu hình Cloudinary chưa đầy đủ, thiếu: " + String.join(", ", missing));
        }
    }

    private static String mapMediaType(@Nullable String resourceType, @Nullable String contentType, String extension) {
        if (hasText(resourceType)) {
            return switch (resourceType.trim().toLowerCase(Locale.ROOT)) {
                case "image" -> "IMAGE";
                case "video" -> "VIDEO";
                case "audio" -> "AUDIO";
                case "raw" -> "DOCUMENT";
                default -> LocalStorageService.deriveMediaType(contentType, extension);
            };
        }
        return LocalStorageService.deriveMediaType(contentType, extension);
    }

    private static boolean hasText(@Nullable String value) {
        return value != null && !value.isBlank();
    }

    private static final class NamedByteArrayResource extends ByteArrayResource {

        private final String filename;

        private NamedByteArrayResource(byte[] byteArray, String filename) {
            super(byteArray);
            this.filename = filename;
        }

        @Override
        public String getFilename() {
            return filename;
        }
    }

    private record CloudinaryUploadResponse(
            @JsonProperty("public_id") String publicId,
            @JsonProperty("secure_url") String secureUrl,
            @JsonProperty("format") String format,
            @JsonProperty("resource_type") String resourceType,
            @JsonProperty("bytes") Long bytes
    ) {
    }

    private record CloudinaryDestroyResponse(
            @JsonProperty("result") String result
    ) {
    }
}
