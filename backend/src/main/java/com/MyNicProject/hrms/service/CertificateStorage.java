package com.MyNicProject.hrms.service;

import com.MyNicProject.hrms.config.AppProperties;
import com.MyNicProject.hrms.exception.ApiException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.UUID;

/**
 * Certificate files on disk. Files get random names, their type is decided by
 * their first bytes (not by what the browser claims), and nothing outside the
 * upload folder can be read or deleted.
 */
@Slf4j
@Component
public class CertificateStorage {

    private final Path root;

    public CertificateStorage(AppProperties properties) {
        this.root = Path.of(properties.upload().dir()).toAbsolutePath().normalize();
    }

    /** Saves the file. If the surrounding transaction fails, the file is removed again. */
    public StoredFile store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("Attach the certificate file");
        }
        String originalName = cleanName(file.getOriginalFilename());
        FileKind kind = detect(file);
        if (!kind.accepts(originalName)) {
            throw ApiException.badRequest("The file extension does not match its content");
        }
        String storedName = UUID.randomUUID() + kind.extensions[0];
        try (InputStream content = file.getInputStream()) {
            Files.createDirectories(root);
            Files.copy(content, root.resolve(storedName));
        } catch (IOException e) {
            throw new UncheckedIOException("Could not store the certificate", e);
        }
        afterRollback(() -> delete(storedName));
        return new StoredFile(storedName, originalName, kind.contentType);
    }

    public Resource load(String storedPath) {
        Path path = resolve(storedPath);
        if (path == null || !Files.isRegularFile(path)) {
            throw ApiException.notFound("The certificate file is not available");
        }
        return new FileSystemResource(path);
    }

    /** Removes a file only once the database change that orphans it is committed. */
    public void deleteAfterCommit(String storedPath) {
        if (storedPath == null) {
            return;
        }
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            delete(storedPath);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                delete(storedPath);
            }
        });
    }

    private void afterRollback(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) {
                        action.run();
                    }
                }
            });
        }
    }

    private void delete(String storedPath) {
        Path path = resolve(storedPath);
        if (path == null) {
            return;
        }
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            log.warn("Could not delete certificate file {}", path.getFileName());
        }
    }

    /**
     * New rows store a bare file name. Older rows store an absolute path, which
     * is honoured only inside the upload folder; otherwise the same file name is
     * looked up there, so moving the folder does not break old records.
     */
    private Path resolve(String storedPath) {
        try {
            Path stored = Path.of(storedPath);
            Path candidate = (stored.isAbsolute() ? stored : root.resolve(stored)).normalize();
            if (!candidate.startsWith(root) && stored.getFileName() != null) {
                candidate = root.resolve(stored.getFileName()).normalize();
            }
            return candidate.startsWith(root) && !candidate.equals(root) ? candidate : null;
        } catch (InvalidPathException e) {
            return null;
        }
    }

    private static String cleanName(String name) {
        if (name == null) {
            return "certificate";
        }
        String base = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1);
        base = base.replaceAll("[\\p{Cntrl}\"]", "_").trim();
        if (base.isEmpty()) {
            return "certificate";
        }
        return base.length() > 150 ? base.substring(base.length() - 150) : base;
    }

    private static FileKind detect(MultipartFile file) {
        try (InputStream content = file.getInputStream()) {
            byte[] header = content.readNBytes(8);
            for (FileKind kind : FileKind.values()) {
                if (header.length >= kind.signature.length
                        && Arrays.equals(header, 0, kind.signature.length, kind.signature, 0, kind.signature.length)) {
                    return kind;
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read the certificate", e);
        }
        throw ApiException.badRequest("Only PDF, PNG and JPEG certificates are accepted");
    }

    private enum FileKind {
        PDF("application/pdf", new byte[]{'%', 'P', 'D', 'F', '-'}, ".pdf"),
        PNG("image/png", new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A}, ".png"),
        JPEG("image/jpeg", new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}, ".jpg", ".jpeg");

        private final String contentType;
        private final byte[] signature;
        private final String[] extensions;

        FileKind(String contentType, byte[] signature, String... extensions) {
            this.contentType = contentType;
            this.signature = signature;
            this.extensions = extensions;
        }

        private boolean accepts(String name) {
            String lower = name.toLowerCase(Locale.ROOT);
            return Arrays.stream(extensions).anyMatch(lower::endsWith);
        }
    }

    public record StoredFile(String storedName, String originalName, String contentType) {
    }
}
