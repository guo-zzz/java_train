package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.ImageValidator;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.service.FileStorageService;
import edu.csu.campusloop.util.IdGen;
import edu.csu.campusloop.util.TimeUtil;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

@Service
public class LocalFileStorageService implements FileStorageService {
    private static final Logger LOG = LoggerFactory.getLogger(LocalFileStorageService.class);
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("yyyyMM");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");
    private final Map<String, Path> roots;
    private final ImageValidator images;

    public LocalFileStorageService(@Value("${campus-loop.storage.upload}") Path upload,
                                   @Value("${campus-loop.storage.certificate}") Path certificate,
                                   @Value("${campus-loop.storage.backup}") Path backup, ImageValidator images) {
        this.roots = Map.of("upload", upload, "certificate", certificate, "backup", backup);
        this.images = images;
    }

    @Override
    public StoredFile store(MultipartFile file, FileKind kind) {
        String directory = switch (kind) {
            case ITEM_IMAGE -> "item";
            case AVATAR -> "avatar";
            default -> throw new BizException(ResultCode.PARAM_ERROR);
        };
        BizException.isTrue(file != null, ResultCode.INVALID_IMAGE);
        return saveImages(List.of(file), directory).getFirst();
    }

    @Override
    public List<StoredFile> storeItemImages(List<MultipartFile> uploads, int retained) {
        var files = uploads == null ? List.<MultipartFile>of() : uploads;
        images.validateCount(retained, files.size());
        return files.isEmpty() ? List.of() : saveImages(files, "item");
    }

    private List<StoredFile> saveImages(List<MultipartFile> files, String kind) {
        var staged = new ArrayList<Path>(files.size());
        var promoted = new ArrayList<Path>(files.size());
        var extensions = new ArrayList<String>(files.size());
        try {
            Path root = roots.get("upload").toRealPath();
            Path stageDir = confinedDirectory(root, Path.of(".staging"));
            for (var file : files) {
                String extension = images.validateMetadata(file);
                Path temporary = Files.createTempFile(stageDir, "image-", ".tmp");
                staged.add(temporary);
                try (var input = file.getInputStream()) {
                    byte[] bytes = input.readNBytes(ImageValidator.MAX_BYTES + 1);
                    BizException.isTrue(bytes.length > 0 && bytes.length <= ImageValidator.MAX_BYTES,
                            ResultCode.INVALID_IMAGE);
                    Files.write(temporary, bytes);
                }
                images.validateStaged(temporary, extension);
                extensions.add(extension);
            }
            String folder = kind + "/" + MONTH.format(TimeUtil.now());
            Path targetDir = confinedDirectory(root, Path.of(folder));
            var results = new ArrayList<StoredFile>(staged.size());
            for (int index = 0; index < staged.size(); index++) {
                String extension = extensions.get(index);
                String filename = IdGen.token() + "." + extension;
                Path target = targetDir.resolve(filename);
                Files.move(staged.get(index), target, StandardCopyOption.ATOMIC_MOVE);
                promoted.add(target);
                results.add(new StoredFile("upload/" + folder + "/" + filename, Files.size(target),
                        extension.equals("jpg") ? "image/jpeg" : "image/" + extension));
            }
            if (TransactionSynchronizationManager.isActualTransactionActive()) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCompletion(int status) {
                        if (status == STATUS_ROLLED_BACK) {
                            promoted.forEach(LocalFileStorageService::remove);
                        }
                    }
                });
            }
            return List.copyOf(results);
        } catch (IOException failure) {
            promoted.forEach(LocalFileStorageService::remove);
            throw new BizException(ResultCode.FILE_GEN_FAIL);
        } catch (RuntimeException failure) {
            promoted.forEach(LocalFileStorageService::remove);
            throw failure;
        } finally {
            staged.forEach(LocalFileStorageService::remove);
        }
    }

    @Override
    public StoredFile storeGenerated(FileWriter writer, FileKind kind) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("Generated files must be written outside business transactions");
        }
        return switch (kind) {
            case CERTIFICATE -> save(writer, "certificate/" + MONTH.format(TimeUtil.now()), "pdf", "application/pdf");
            case EXPORT -> save(writer, "backup/export/" + DAY.format(TimeUtil.now()), "xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            default -> throw new BizException(ResultCode.PARAM_ERROR);
        };
    }

    @Override
    public Resource load(String relativePath) {
        try {
            Path file = existing(relativePath);
            BizException.isTrue(Files.isRegularFile(file) && Files.isReadable(file), ResultCode.FILE_GEN_FAIL);
            return new FileSystemResource(file);
        } catch (IOException failure) {
            throw new BizException(ResultCode.FILE_GEN_FAIL);
        }
    }

    @Override
    public void deleteQuietly(String relativePath) {
        try {
            remove(existing(relativePath));
        } catch (IOException | BizException ignored) {
            // The file is absent or its path cannot be accessed through this storage.
        }
    }

    @Override
    public void buildDownload(HttpServletResponse response, Resource resource, String filename) {
        try (InputStream input = resource.getInputStream()) {
            response.setContentType(MediaTypeFactory.getMediaType(filename)
                    .orElse(MediaType.APPLICATION_OCTET_STREAM).toString());
            response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
            response.setHeader(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                    .filename(filename, StandardCharsets.UTF_8).build().toString());
            response.setHeader("X-Content-Type-Options", "nosniff");
            input.transferTo(response.getOutputStream());
        } catch (IOException unavailable) {
            if (response.isCommitted()) {
                throw new IllegalStateException("Download stream closed", unavailable);
            }
            response.reset();
            throw new BizException(ResultCode.FILE_GEN_FAIL);
        }
    }

    private StoredFile save(FileWriter writer, String directory, String extension, String contentType) {
        Path temporary = null;
        try {
            Path logical = logicalPath(directory);
            Path root = roots.get(logical.getName(0).toString()).toRealPath();
            Path targetDir = confinedDirectory(root, logical.subpath(1, logical.getNameCount()));
            temporary = Files.createTempFile(targetDir, ".generated-", ".tmp");
            try (var output = Files.newOutputStream(temporary)) {
                writer.write(output);
            }
            long size = Files.size(temporary);
            String filename = IdGen.token() + "." + extension;
            Files.move(temporary, targetDir.resolve(filename), StandardCopyOption.ATOMIC_MOVE);
            return new StoredFile(directory + "/" + filename, size, contentType);
        } catch (IOException failure) {
            throw new BizException(ResultCode.FILE_GEN_FAIL);
        } finally {
            remove(temporary);
        }
    }

    private Path confinedDirectory(Path root, Path relative) throws IOException {
        Path directory = root;
        for (Path segment : relative) {
            Path next = directory.resolve(segment);
            try {
                Files.createDirectory(next);
            } catch (FileAlreadyExistsException present) {
                // Resolve existing directory entries before accessing them.
            }
            directory = next.toRealPath();
            BizException.isTrue(directory.startsWith(root) && Files.isDirectory(directory), ResultCode.PARAM_ERROR);
        }
        return directory;
    }

    private Path existing(String relativePath) throws IOException {
        Path logical = logicalPath(relativePath);
        Path root = roots.get(logical.getName(0).toString()).toRealPath();
        Path actual = root.resolve(logical.subpath(1, logical.getNameCount())).toRealPath();
        BizException.isTrue(actual.startsWith(root), ResultCode.PARAM_ERROR);
        return actual;
    }

    private Path logicalPath(String path) {
        BizException.isTrue(path != null, ResultCode.PARAM_ERROR);
        try {
            Path logical = Path.of(path.replace('\\', '/'));
            BizException.isTrue(!logical.isAbsolute() && logical.getRoot() == null && logical.getNameCount() >= 2 &&
                    logical.equals(logical.normalize()) && roots.containsKey(logical.getName(0).toString()),
                    ResultCode.PARAM_ERROR);
            for (Path segment : logical) {
                BizException.isTrue(!segment.toString().startsWith("."), ResultCode.PARAM_ERROR);
            }
            return logical;
        } catch (InvalidPathException failure) {
            throw new BizException(ResultCode.PARAM_ERROR);
        }
    }

    private static void remove(Path file) {
        if (file == null) {
            return;
        }
        try {
            Files.deleteIfExists(file);
        } catch (IOException failure) {
            LOG.warn("Storage compensation could not remove a file: {}", failure.getClass().getSimpleName());
        }
    }
}
