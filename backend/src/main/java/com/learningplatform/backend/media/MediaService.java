package com.learningplatform.backend.media;

import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;

import com.learningplatform.backend.common.InvalidRequestException;
import com.learningplatform.backend.security.User;

import lombok.RequiredArgsConstructor;

/** Upload, signed-URL issuance, and verified download of private media. */
@Service
@RequiredArgsConstructor
public class MediaService {

    private static final int MAX_FILENAME_LENGTH = 200;

    private final MediaAssetRepository mediaAssetRepository;
    private final MediaStorage mediaStorage;
    private final MediaSigner mediaSigner;
    private final MediaUploadRateLimiter uploadRateLimiter;
    private final MediaAccessService mediaAccessService;

    @Value("${app.media.max-file-size-bytes:52428800}")
    private long maxFileSizeBytes;

    @Value("${app.media.signed-url-ttl-seconds:300}")
    private long signedUrlTtlSeconds;

    @Transactional
    public MediaAssetDto upload(User uploader, MultipartFile file) {
        return upload(uploader, file, null);
    }

    /**
     * Same checks as the plain upload (rate limit, size, extension allow-list, content type, magic
     * bytes), plus an optional narrower set of extensions the caller accepts, such as audio only.
     */
    @Transactional
    public MediaAssetDto upload(User uploader, MultipartFile file, Set<String> allowedExtensions) {
        uploadRateLimiter.checkAllowed(uploader.getId().toString());

        if (file == null || file.isEmpty()) {
            throw new InvalidRequestException("The uploaded file is empty.");
        }
        if (file.getSize() > maxFileSizeBytes) {
            throw new MaxUploadSizeExceededException(maxFileSizeBytes);
        }

        String filename = sanitizeFilename(file.getOriginalFilename());
        if (allowedExtensions != null && !allowedExtensions.contains(MediaTypeRules.extensionOf(filename))) {
            throw new InvalidRequestException("This question accepts only these file types: "
                    + String.join(", ", allowedExtensions.stream().sorted().toList()) + ".");
        }
        String contentType;
        try (InputStream in = file.getInputStream()) {
            contentType = MediaTypeRules.validate(filename, file.getContentType(),
                    in.readNBytes(MediaTypeRules.HEADER_BYTES));
        } catch (IOException e) {
            throw new IllegalStateException("Could not read the uploaded file.", e);
        }

        String storageKey = UUID.randomUUID().toString();
        try (InputStream in = file.getInputStream()) {
            mediaStorage.put(storageKey, in);
        } catch (IOException e) {
            throw new IllegalStateException("Could not store the uploaded file.", e);
        }

        MediaAsset asset = new MediaAsset();
        asset.setUploaderId(uploader.getId());
        asset.setOriginalFilename(filename);
        asset.setContentType(contentType);
        asset.setSizeBytes(file.getSize());
        asset.setStorageKey(storageKey);
        asset.setCreatedAt(Instant.now());
        try {
            asset = mediaAssetRepository.saveAndFlush(asset);
        } catch (RuntimeException e) {
            deleteQuietly(storageKey);
            throw e;
        }
        return toDto(asset);
    }

    @Transactional(readOnly = true)
    public SignedUrlDto issueSignedUrl(User user, UUID assetId) {
        mediaAccessService.requireCanDownload(user, assetId);
        Instant expiresAt = Instant.now().plusSeconds(signedUrlTtlSeconds);
        String signature = mediaSigner.sign(assetId, expiresAt.getEpochSecond());
        String url = "/media/" + assetId + "/content?expires=" + expiresAt.getEpochSecond() + "&signature="
                + signature;
        return new SignedUrlDto(url, expiresAt);
    }

    /** Verifies the signature and expiry, then returns the asset and its bytes. */
    @Transactional(readOnly = true)
    public MediaDownload openVerified(UUID assetId, long expires, String signature) {
        if (!mediaSigner.verify(assetId, expires, signature, Instant.now())) {
            throw new InvalidSignedUrlException();
        }
        MediaAsset asset = mediaAssetRepository.findById(assetId)
                .orElseThrow(() -> new NoSuchElementException("No media found with id '" + assetId + "'"));
        return new MediaDownload(asset, mediaStorage.load(asset.getStorageKey()));
    }

    public record MediaDownload(MediaAsset asset, Resource resource) {
    }

    /** Keeps only the last path segment and printable characters; this is metadata, never a path. */
    static String sanitizeFilename(String original) {
        String name = original == null ? "" : original.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}]", "").strip();
        if (name.length() > MAX_FILENAME_LENGTH) {
            int dot = name.lastIndexOf('.');
            String extension = dot < 0 ? "" : name.substring(dot);
            name = name.substring(0, MAX_FILENAME_LENGTH - extension.length()) + extension;
        }
        if (name.isEmpty()) {
            throw new InvalidRequestException("The uploaded file has no name.");
        }
        return name;
    }

    private void deleteQuietly(String storageKey) {
        try {
            mediaStorage.delete(storageKey);
        } catch (IOException ignored) {
            // The orphaned file is harmless and unreachable (no metadata row points at it).
        }
    }

    private MediaAssetDto toDto(MediaAsset asset) {
        return new MediaAssetDto(asset.getId(), asset.getOriginalFilename(), asset.getContentType(),
                asset.getSizeBytes(), asset.getCreatedAt());
    }
}
