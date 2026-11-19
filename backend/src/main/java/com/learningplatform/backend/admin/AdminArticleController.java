package com.learningplatform.backend.admin;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/admin/articles")
@RequiredArgsConstructor
public class AdminArticleController {

    private final AdminArticleService adminArticleService;

    @GetMapping
    public List<AdminArticleDto> listArticles() {
        return adminArticleService.listArticles();
    }

    @GetMapping("/{id}")
    public AdminArticleDto getArticle(@PathVariable UUID id) {
        return adminArticleService.getArticle(id);
    }

    @PostMapping
    public ResponseEntity<AdminArticleDto> createArticle(@Valid @RequestBody SaveArticleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminArticleService.createArticle(request));
    }

    @PatchMapping("/{id}")
    public AdminArticleDto updateArticle(@PathVariable UUID id, @Valid @RequestBody SaveArticleRequest request) {
        return adminArticleService.updateArticle(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteArticle(@PathVariable UUID id) {
        adminArticleService.deleteArticle(id);
        return ResponseEntity.noContent().build();
    }
}
