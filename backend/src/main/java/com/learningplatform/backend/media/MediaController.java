package com.learningplatform.backend.media;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.learningplatform.backend.security.User;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/media")
@RequiredArgsConstructor
public class MediaController {

    private final MediaService mediaService;

    /** Authenticated and authorized: returns a short-lived link that carries its own proof of access. */
    @PostMapping("/{assetId}/signed-url")
    public SignedUrlDto signedUrl(@AuthenticationPrincipal User user, @PathVariable UUID assetId) {
        return mediaService.issueSignedUrl(user, assetId);
    }

    /**
     * Public by design (see SecurityConfig): media elements such as audio and video cannot send the
     * session cookie reliably, so the signature and expiry in the URL are the credential.
     */
    @GetMapping("/{assetId}/content")
    public ResponseEntity<Resource> content(@PathVariable UUID assetId, @RequestParam long expires,
            @RequestParam String signature) {
        MediaService.MediaDownload download = mediaService.openVerified(assetId, expires, signature);
        MediaAsset asset = download.asset();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(asset.getContentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(asset.getOriginalFilename(), StandardCharsets.UTF_8).build().toString())
                .cacheControl(CacheControl.noStore().cachePrivate())
                .body(download.resource());
    }
}
