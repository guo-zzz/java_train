package edu.csu.campusloop.service;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;

public interface FileStorageService {
    enum FileKind {
        ITEM_IMAGE, AVATAR, CERTIFICATE, EXPORT
    }

    record StoredFile(String relativePath, long size, String contentType) {
    }

    record Download(Resource resource, String filename, MediaType contentType, boolean inline) {
        public ResponseEntity<Resource> response() {
            var disposition = inline ? ContentDisposition.inline() : ContentDisposition.attachment();
            return ResponseEntity.ok().contentType(contentType).cacheControl(CacheControl.noStore())
                    .header(HttpHeaders.CONTENT_DISPOSITION, disposition.filename(filename, StandardCharsets.UTF_8)
                            .build().toString())
                    .header("X-Content-Type-Options", "nosniff")
                    .body(resource);
        }
    }

    @FunctionalInterface
    interface FileWriter {
        void write(OutputStream output) throws IOException;
    }

    StoredFile store(MultipartFile file, FileKind kind);
    List<StoredFile> storeItemImages(List<MultipartFile> files, int retained);
    StoredFile storeGenerated(FileWriter writer, FileKind kind);
    Resource load(String relativePath);
    void deleteQuietly(String relativePath);
    void buildDownload(HttpServletResponse response, Resource resource, String filename);

    default StoredFile storeGenerated(InputStream data, FileKind kind) {
        return storeGenerated(data::transferTo, kind);
    }
}
