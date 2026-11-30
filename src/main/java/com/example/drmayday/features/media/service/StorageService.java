package com.example.drmayday.features.media.service;

import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

/**
 * Abstraction for storing, resolving URLs, loading, and removing physical attachment objects (e.g. MinIO/local disk).
 */
public interface StorageService {

    StoredFile store(MultipartFile file);

    void delete(String storagePath);

    Resource loadAsResource(String storagePath);

    String resolvePublicUrl(Long attachmentId, String storedUrl, String storagePath);

    record StoredFile(
            String sanitizedOriginalName,
            String storagePath,
            String url,
            String format,
            String mediaType,
            long size
    ) {}
}
