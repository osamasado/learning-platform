package com.learningplatform.backend.media;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.learningplatform.backend.security.User;

import lombok.RequiredArgsConstructor;

/**
 * Upload for teachers and admins. The path prefix decides the role (see SecurityConfig), so the
 * same handler serves both; the file is attached to lesson content in a separate call.
 */
@RestController
@RequestMapping({"/api/v1/teacher/media", "/api/v1/admin/media"})
@RequiredArgsConstructor
public class MediaUploadController {

    private final MediaService mediaService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<MediaAssetDto> upload(@AuthenticationPrincipal User uploader,
            @RequestParam("file") MultipartFile file) {
        return ResponseEntity.status(HttpStatus.CREATED).body(mediaService.upload(uploader, file));
    }
}
