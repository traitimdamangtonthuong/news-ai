package com.newsai.news_ai.article;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface ArticleRepository
        extends JpaRepository<Article, Long>, JpaSpecificationExecutor<Article> {

    List<Article> findBySourceId(Long sourceId);

    List<Article> findByCategoryId(Long categoryId);

    Optional<Article> findByUrl(String url);

    Optional<Article> findByCanonicalUrl(String canonicalUrl);

    boolean existsByCanonicalUrl(String canonicalUrl);

    @Query("SELECT a FROM Article a WHERE a.content IS NULL OR TRIM(a.content) = ''")
    List<Article> findArticlesMissingContent();
}
