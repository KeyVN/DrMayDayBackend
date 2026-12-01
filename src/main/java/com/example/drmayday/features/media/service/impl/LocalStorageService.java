package com.example.drmayday.features.media.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.features.media.service.StorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

@Service
@ConditionalOnProperty(prefix = "app.storage", name = "provider", havingValue = "local", matchIfMissing = true)
public class LocalStorageService implements StorageService {

    private static final Logger log = LoggerFactory.getLogger(LocalStorageService.class);
    private final Path rootLocation;
    private final String urlPrefix;

    public LocalStorageService(
            @Value("${app.storage.upload-dir:${java.io.tmpdir}/drmayday-uploads/attachments}") String uploadDir,
            @Value("${app.storage.url-prefix:http://localhost:9000/drmayday/attachments}") String urlPrefix) {
        this.rootLocation = Paths.get(uploadDir).toAbsolutePath().normalize();
        this.urlPrefix = urlPrefix.endsWith("/") ? urlPrefix.substring(0, urlPrefix.length() - 1) : urlPrefix;
        try {
            Files.createDirectories(this.rootLocation);
        } catch (IOException e) {
            log.warn("Could not initialize storage directory {}: {}", this.rootLocation, e.getMessage());
        }
    }

    @Override
    public StoredFile store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new AppException(ErrorCode.IMAGE_FILE_REQUIRED, "Tệp hình ảnh là bắt buộc");
        }

        String sanitizedName = StoredFileMetadata.sanitizeFilename(file.getOriginalFilename());
        String extension = StoredFileMetadata.extension(sanitizedName, file.getContentType());

        String storedFileName = UUID.randomUUID() + (extension.isEmpty() ? "" : "." + extension);
        String relativeStoragePath = "attachments/" + storedFileName;
        String generatedUrl = urlPrefix + "/" + storedFileName;

        Path destinationFile = this.rootLocation.resolve(storedFileName).normalize();
        if (!destinationFile.startsWith(this.rootLocation)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Tên tệp không hợp lệ");
        }

        try {
            Files.createDirectories(this.rootLocation);
            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, destinationFile, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            log.error("Failed to store file {}: {}", destinationFile, e.getMessage(), e);
            throw new AppException(ErrorCode.INTERNAL_SERVER_ERROR, "Không thể lưu tệp lên hệ thống lưu trữ");
        }

        String contentType = file.getContentType();
        String format = StoredFileMetadata.format(extension, contentType);
        String mediaType = StoredFileMetadata.mediaType(contentType, extension);

        return new StoredFile(sanitizedName, relativeStoragePath, generatedUrl, format, mediaType, file.getSize());
    }

    @Override
    public void delete(String storagePath) {
        if (storagePath == null || storagePath.isBlank()) {
            return;
        }
        try {
            Path fileNamePath = Paths.get(storagePath).getFileName();
            if (fileNamePath == null) {
                throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Đường dẫn lưu trữ tệp không hợp lệ");
            }
            Path target = this.rootLocation.resolve(fileNamePath.toString()).normalize();
            if (!target.startsWith(this.rootLocation)) {
                throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Đường dẫn lưu trữ tệp không hợp lệ");
            }
            Files.deleteIfExists(target);
        } catch (IOException | InvalidPathException e) {
            log.error("Failed to delete physical file {}: {}", storagePath, e.getMessage(), e);
            throw new AppException(ErrorCode.INTERNAL_SERVER_ERROR, "Không thể xóa tệp khỏi hệ thống lưu trữ");
        }
    }

}
