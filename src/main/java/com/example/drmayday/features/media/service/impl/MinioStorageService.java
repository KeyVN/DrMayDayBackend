package com.example.drmayday.features.media.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.features.media.service.StorageService;
import io.minio.MinioClient;
import io.minio.BucketExistsArgs;
import io.minio.MakeBucketArgs;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.errors.ErrorResponseException;
import io.minio.errors.MinioException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.UUID;

@Service
@ConditionalOnProperty(prefix = "app.storage", name = "provider", havingValue = "minio")
public class MinioStorageService implements StorageService {

    private static final Logger log = LoggerFactory.getLogger(MinioStorageService.class);

    private final MinioClient minioClient;
    private final String bucket;
    private final String publicUrlPrefix;

    public MinioStorageService(
            MinioClient minioClient,
            @Value("${app.storage.minio.bucket}") String bucket,
            @Value("${app.storage.minio.public-url-prefix}") String publicUrlPrefix) {
        this.minioClient = minioClient;
        this.bucket = bucket;
        this.publicUrlPrefix = publicUrlPrefix.endsWith("/")
                ? publicUrlPrefix.substring(0, publicUrlPrefix.length() - 1)
                : publicUrlPrefix;
    }

    @Override
    public StoredFile store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new AppException(ErrorCode.IMAGE_FILE_REQUIRED, "Tệp đính kèm là bắt buộc");
        }

        String originalName = StoredFileMetadata.sanitizeFilename(file.getOriginalFilename());
        String extension = StoredFileMetadata.extension(originalName, file.getContentType());
        String objectName = "attachments/" + UUID.randomUUID()
                + (extension.isEmpty() ? "" : "." + extension);
        String contentType = file.getContentType() == null ? "application/octet-stream" : file.getContentType();

        try (var stream = file.getInputStream()) {
            ensureBucket();
            minioClient.putObject(PutObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectName)
                    .stream(stream, file.getSize(), -1)
                    .contentType(contentType)
                    .build());
        } catch (MinioException | IOException | InvalidKeyException | NoSuchAlgorithmException ex) {
            log.error("Failed to store media object in MinIO bucket {}", bucket, ex);
            throw new AppException(ErrorCode.INTERNAL_SERVER_ERROR, "Không thể lưu tệp lên MinIO");
        }

        return new StoredFile(
                originalName,
                objectName,
                publicUrlPrefix + "/" + objectName,
                StoredFileMetadata.format(extension, file.getContentType()),
                StoredFileMetadata.mediaType(file.getContentType(), extension),
                file.getSize());
    }

    private void ensureBucket() throws MinioException, IOException, InvalidKeyException, NoSuchAlgorithmException {
        if (minioClient.bucketExists(BucketExistsArgs.builder().bucket(bucket).build())) {
            return;
        }
        try {
            minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
        } catch (ErrorResponseException ex) {
            String code = ex.errorResponse() == null ? null : ex.errorResponse().code();
            if (!"BucketAlreadyExists".equals(code) && !"BucketAlreadyOwnedByYou".equals(code)) {
                throw ex;
            }
        }
    }

    @Override
    public void delete(String storagePath) {
        if (storagePath == null || storagePath.isBlank()) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Đường dẫn lưu trữ tệp không hợp lệ");
        }
        try {
            minioClient.removeObject(RemoveObjectArgs.builder()
                    .bucket(bucket)
                    .object(storagePath)
                    .build());
        } catch (MinioException | IOException | InvalidKeyException | NoSuchAlgorithmException ex) {
            log.error("Failed to delete media object {} from MinIO bucket {}", storagePath, bucket, ex);
            throw new AppException(ErrorCode.INTERNAL_SERVER_ERROR, "Không thể xóa tệp khỏi MinIO");
        }
    }
}
