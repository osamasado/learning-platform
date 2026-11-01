package com.learningplatform.backend.article;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/public/articles")
@RequiredArgsConstructor
public class ArticleController {

    private final ArticleService articleService;

    @GetMapping
    public List<ArticleSummaryDto> listArticles() {
        return articleService.listPublishedArticles();
    }

    @GetMapping("/{slug}")
    public ArticleDetailDto getArticle(@PathVariable String slug) {
        return articleService.getBySlug(slug);
    }
}
