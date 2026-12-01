package com.example.drmayday.features.media.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.features.media.service.StorageService;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class MinioStorageServiceTest {

    private static final String BUCKET = "drmayday";
    private static final String URL_PREFIX = "https://media.example.test/drmayday";

    private MinioStorageService service(MinioClient client) {
        return new MinioStorageService(client, BUCKET, URL_PREFIX);
    }

    @Nested
    @DisplayName("MinIO file storage")
    class StoreFile {

        @Test
        @DisplayName("[Happy Path] Stores file and returns attachment metadata")
        void store_validFile_uploadsObjectAndReturnsMetadata() throws Exception {
            MinioClient client = mock(MinioClient.class);
            MockMultipartFile file = new MockMultipartFile(
                    "file", "../../lesion.jpg", "image/jpeg", new byte[]{1, 2, 3});

            StorageService.StoredFile result = service(client).store(file);

            ArgumentCaptor<PutObjectArgs> args = ArgumentCaptor.forClass(PutObjectArgs.class);
            verify(client).makeBucket(any(MakeBucketArgs.class));
            verify(client).putObject(args.capture());
            assertEquals("lesion.jpg", result.sanitizedOriginalName());
            assertTrue(result.storagePath().startsWith("attachments/"));
            assertEquals(BUCKET, args.getValue().bucket());
            assertEquals(result.storagePath(), args.getValue().object());
            assertEquals(URL_PREFIX + "/" + result.storagePath(), result.url());
            assertEquals("jpg", result.format());
            assertEquals("IMAGE", result.mediaType());
            assertEquals(3L, result.size());
        }

        @Test
        @DisplayName("[Unhappy Path] Rejects an empty upload")
        void store_emptyFile_throwsRequiredFileError() {
            MockMultipartFile file = new MockMultipartFile("file", "empty.jpg", "image/jpeg", new byte[0]);

            AppException error = assertThrows(AppException.class, () -> service(mock(MinioClient.class)).store(file));

            assertEquals(ErrorCode.IMAGE_FILE_REQUIRED, error.getErrorCode());
        }

        @Test
        @DisplayName("[Exception Path] Reports an upload failure")
        void store_minioFailure_throwsInternalError() throws Exception {
            MinioClient client = mock(MinioClient.class);
            doThrow(new IOException("storage unavailable")).when(client).putObject(any(PutObjectArgs.class));
            MockMultipartFile file = new MockMultipartFile("file", "lesion.jpg", "image/jpeg", new byte[]{1});

            AppException error = assertThrows(AppException.class, () -> service(client).store(file));

            assertEquals(ErrorCode.INTERNAL_SERVER_ERROR, error.getErrorCode());
        }
    }

    @Nested
    @DisplayName("MinIO file deletion")
    class DeleteFile {

        @Test
        @DisplayName("[Happy Path] Removes object using its stored key")
        void delete_validObject_removesObject() throws Exception {
            MinioClient client = mock(MinioClient.class);

            service(client).delete("attachments/lesion.jpg");

            verify(client).removeObject(any(RemoveObjectArgs.class));
        }

        @Test
        @DisplayName("[Exception Path] Reports a deletion failure")
        void delete_minioFailure_throwsInternalError() throws Exception {
            MinioClient client = mock(MinioClient.class);
            doThrow(new IOException("storage unavailable")).when(client).removeObject(any(RemoveObjectArgs.class));

            AppException error = assertThrows(AppException.class,
                    () -> service(client).delete("attachments/lesion.jpg"));

            assertEquals(ErrorCode.INTERNAL_SERVER_ERROR, error.getErrorCode());
        }
    }
}
