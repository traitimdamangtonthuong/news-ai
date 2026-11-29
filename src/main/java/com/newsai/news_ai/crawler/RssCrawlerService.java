package com.newsai.news_ai.crawler;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;
import org.springframework.context.ApplicationEventPublisher;

import com.newsai.news_ai.subscription.ArticlesCrawledEvent;
import com.newsai.news_ai.article.Article;
import com.newsai.news_ai.article.ArticleCrawlOutcome;
import com.newsai.news_ai.article.ArticleCrawlStatus;
import com.newsai.news_ai.article.ArticleService;
import com.newsai.news_ai.category.Category;
import com.newsai.news_ai.category.CategoryRepository;
import com.newsai.news_ai.error.ResourceNotFoundException;
import com.newsai.news_ai.source.Source;
import com.newsai.news_ai.source.SourceRepository;

/**
 * Orchestrates one crawl: fetch feed → parse → create/update/unchanged.
 * Per-item failures are collected and reported instead of aborting the run.
 * Identity and refresh semantics live in {@link ArticleService#upsertFromCrawl}.
 *
 * <p>For genuinely NEW articles, also fires {@link ArticlePageScraper} to read
 * the breadcrumb and assign a subcategory (e.g. "AI" under "Khoa học công nghệ").
 * This extra HTTP call is skipped for already-existing articles to avoid
 * performance impact.
 */

@Service
public class RssCrawlerService {

    private static final Logger log = LoggerFactory.getLogger(RssCrawlerService.class);
    private final ApplicationEventPublisher eventPublisher;
    private final SourceRepository sourceRepository;
    private final ArticleService articleService;
    private final CategoryRepository categoryRepository;
    private final RssFeedFetcher feedFetcher;
    private final FeedItemMapper feedItemMapper;
    private final CrawlerProperties properties;
    private final RssCategoryResolver rssCategoryResolver;
    private final ArticlePageScraper articlePageScraper;
    @org.springframework.beans.factory.annotation.Autowired
    public RssCrawlerService(
            SourceRepository sourceRepository,
            ArticleService articleService,
            CategoryRepository categoryRepository,
            RssFeedFetcher feedFetcher,
            FeedItemMapper feedItemMapper,
            CrawlerProperties properties,
            RssCategoryResolver rssCategoryResolver,
            ArticlePageScraper articlePageScraper,
            ApplicationEventPublisher eventPublisher) {
        this.sourceRepository = sourceRepository;
        this.articleService = articleService;
        this.categoryRepository = categoryRepository;
        this.feedFetcher = feedFetcher;
        this.feedItemMapper = feedItemMapper;
        this.properties = properties;
        this.rssCategoryResolver = rssCategoryResolver;
        this.articlePageScraper = articlePageScraper;
        this.eventPublisher = eventPublisher;
    }

    /** Backward-compat constructor (for tests that don't need scraper). */
    public RssCrawlerService(
            SourceRepository sourceRepository,
            ArticleService articleService,
            CategoryRepository categoryRepository,
            RssFeedFetcher feedFetcher,
            FeedItemMapper feedItemMapper,
            CrawlerProperties properties,
            RssCategoryResolver rssCategoryResolver) {
        this(sourceRepository, articleService, categoryRepository,
             feedFetcher, feedItemMapper, properties,
             rssCategoryResolver, new ArticlePageScraper(), null);
    }

    /**
     * Crawls every configured source. NOT wrapped in one big transaction:
     * each item is saved in its own transaction (via ArticleService.upsertFromCrawl)
     * so a failing item rolls back only itself instead of poisoning the whole
     * run (which would otherwise make the commit throw UnexpectedRollbackException).
     */
    public List<CrawlResult> crawlAll() {
        return sourceRepository.findAll().stream()
                .map(this::crawlSource)
                .toList();
    }

    public CrawlResult crawlSource(Long sourceId) {
        Source source = sourceRepository.findById(sourceId)
                .orElseThrow(() -> new ResourceNotFoundException("Source", sourceId));
        return crawlSource(source);
    }

    /**
     * Cào bù nội dung HTML cho các bài viết đã có trong DB nhưng đang bị rỗng content.
     */
    public BackfillResult backfillMissingContent() {
        List<Article> missing = articleService.findArticlesMissingContent();
        int updated = 0;
        int skipped = 0;
        int failed = 0;

        for (Article article : missing) {
            try {
                ArticleScrapeResult scrapeResult = articlePageScraper.scrape(article.getUrl());
                String rawHtmlContent = scrapeResult.content();
                if (rawHtmlContent == null || rawHtmlContent.isBlank()) {
                    skipped++;
                    continue;
                }
                if (articleService.updateScrapedContent(article.getId(), rawHtmlContent)) {
                    updated++;
                } else {
                    skipped++;
                }
                Thread.sleep(150);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                failed++;
                break;
            } catch (Exception e) {
                failed++;
                log.warn("Backfill content failed for articleId={} url={}: {}",
                        article.getId(), article.getUrl(), e.getMessage());
            }
        }

        log.info("Backfill missing content finished: totalMissing={} updated={} skipped={} failed={}",
                missing.size(), updated, skipped, failed);
        return new BackfillResult(missing.size(), updated, skipped, failed);
    }

    public record BackfillResult(int totalMissing, int updated, int skipped, int failed) {
    }

    private CrawlResult crawlSource(Source source) {
        String sourceName = source.getName();

        if (source.getRssUrl() == null || source.getRssUrl().isBlank()) {
            return new CrawlResult(source.getId(), sourceName, 0, 0, 0, 0, 0,
                    List.of("Source '" + sourceName + "' has no RSS URL configured."));
        }

        FeedParseResult parsed;
        try (InputStream input = feedFetcher.fetch(source.getRssUrl())) {
            parsed = feedItemMapper.parse(input, source);
        } catch (RssCrawlException e) {
            return new CrawlResult(source.getId(), sourceName, 0, 0, 0, 0, 0,
                    List.of(e.getMessage()));
        } catch (IOException e) {
            return new CrawlResult(source.getId(), sourceName, 0, 0, 0, 0, 0,
                    List.of("Failed to read feed '" + source.getRssUrl() + "': " + e.getMessage()));
        }

        List<RssFeedItem> items = parsed.items();
        if (items.size() > properties.getMaxItemsPerFeed()) {
            items = items.subList(0, properties.getMaxItemsPerFeed());
        }

        Counters counters = new Counters();
        List<String> errors = new ArrayList<>();

        if (parsed.skippedMalformed() > 0) {
            errors.add("Skipped " + parsed.skippedMalformed()
                    + " entries missing required title/link.");
        }

        // In-run guard only: the persistent canonicalUrl lookup in
        // ArticleService is the cross-run duplicate mechanism. This set stops
        // the same canonical URL from being written twice within one run.
        Set<String> seenCanonical = new HashSet<>();
        List<Long> createdArticleIds = new ArrayList<>();

        for (RssFeedItem item : items) {
            String canonical = ArticleUrlNormalizer.normalize(item.url());
            if (!seenCanonical.add(canonical)) {
                counters.unchanged++;
                continue;
            }
            upsertItem(item, source, counters, errors, createdArticleIds);
        }

        if (!createdArticleIds.isEmpty() && eventPublisher != null) {
            eventPublisher.publishEvent(new ArticlesCrawledEvent(List.copyOf(createdArticleIds)));
        }

        return new CrawlResult(source.getId(), sourceName, items.size(),
                counters.created, counters.updated, counters.unchanged, counters.failed, errors);
    }

    private void upsertItem(
            RssFeedItem item,
            Source source,
            Counters counters,
            List<String> errors,
            List<Long> createdArticleIds) {
        try {
            Article article = toArticle(item, source);
            if (article == null) {
                counters.failed++;
                errors.add("Filtered out malformed article: " + item.url());
                return;
            }
            applyOutcome(articleService.upsertFromCrawl(article), counters, createdArticleIds);
        } catch (DataIntegrityViolationException e) {
            try {
                Article retryArticle = toArticle(item, source);
                if (retryArticle == null) {
                    counters.failed++;
                    return;
                }
                applyOutcome(articleService.upsertFromCrawl(retryArticle), counters, createdArticleIds);
            } catch (Exception e2) {
                counters.failed++;
                errors.add("Failed to save item '" + item.title() + "' (" + item.url() + "): "
                        + e2.getMessage());
            }
        } catch (Exception e) {
            counters.failed++;
            errors.add("Failed to save item '" + item.title() + "' (" + item.url() + "): "
                    + e.getMessage());
        }
    }

    private void applyOutcome(
            ArticleCrawlOutcome outcome,
            Counters counters,
            List<Long> createdArticleIds) {
        switch (outcome.status()) {
            case CREATED -> {
                counters.created++;
                if (outcome.article() != null && outcome.article().getId() != null) {
                    createdArticleIds.add(outcome.article().getId());
                }
            }
            case UPDATED -> counters.updated++;
            case UNCHANGED -> counters.unchanged++;
        }
    }

    private Article toArticle(RssFeedItem item, Source source) {
        Article article = new Article();

        String canonical = ArticleUrlNormalizer.normalize(item.url());
        Article existing = articleService.findByCanonicalUrl(canonical).orElse(null);
        boolean isNew = (existing == null);
        boolean needsScrape = isNew
                || (existing.getContent() == null || existing.getContent().isBlank());
                
        Category feedRootCategory = null;
        if (source.getRssUrl() != null) {
            String resolvedCategoryName = rssCategoryResolver.resolveCategoryName(source.getRssUrl());
            if (resolvedCategoryName != null) {
                feedRootCategory = categoryRepository
                        .findByName(resolvedCategoryName)
                        .orElseGet(() -> categoryRepository.save(new Category(null, resolvedCategoryName)));
            }
        }

        Category resolvedCategory = null;
        String fullContent = item.content();

        if (needsScrape) {
            ArticleScrapeResult scrapeResult = articlePageScraper.scrape(item.url());
            String rawHtmlContent = scrapeResult.content();

            if (rawHtmlContent == null || rawHtmlContent.isBlank()) {
                log.warn("Không cào được nội dung HTML, fallback về dữ liệu RSS: {}", item.url());
            } else {
                org.jsoup.nodes.Document doc = org.jsoup.Jsoup.parse(rawHtmlContent);
                int paragraphCount = doc.select("p").size();
                int interviewQuestionsCount = doc.select("p > i").size();

                if (isNew && (paragraphCount < 2 || interviewQuestionsCount >= 4)) {
                    log.warn("Đã chặn bài viết dị hợm/phỏng vấn ({} thẻ <p>, {} câu hỏi Q&A): {}",
                            paragraphCount, interviewQuestionsCount, item.url());
                    return null;
                }

                BreadcrumbResult breadcrumb = scrapeResult.breadcrumb();
                if (breadcrumb.hasData()) {
                    List<BreadcrumbResult.BreadcrumbNode> chain = breadcrumb.chain();
                    Category currentParent = null;

                    // Kiểm tra nút đầu tiên của breadcrumb (ví dụ: "Tư vấn")
                    if (feedRootCategory != null && !chain.isEmpty()) {
                        String firstCrumbName = chain.get(0).name();
                        boolean matchesFeedRoot = firstCrumbName != null
                                && firstCrumbName.equalsIgnoreCase(feedRootCategory.getName());

                        // Tránh lồng nhầm nếu bài viết được đăng chéo từ một chuyên mục gốc khác đã có sẵn (vd: "Sức khỏe")
                        boolean isExistingRootCategory = firstCrumbName != null
                                && categoryRepository.findByName(firstCrumbName)
                                        .map(c -> c.getParent() == null)
                                        .orElse(false);

                        // Nếu breadcrumb không khớp feed gốc và chưa phải chuyên mục gốc -> neo vào feedRootCategory ("Đời sống")
                        if (!matchesFeedRoot && !isExistingRootCategory) {
                            currentParent = feedRootCategory;
                        }
                    }

                    for (BreadcrumbResult.BreadcrumbNode node : chain) {
                        Category cat = findOrCreateCategory(node.name(), node.slug(), currentParent);
                        if (cat != null) {
                            currentParent = cat;
                        }
                    }
                    if (currentParent != null) {
                        resolvedCategory = currentParent;
                    }
                }

                fullContent = rawHtmlContent;
            }
        }

        // Fallback 1: Thử lấy category từ XML <category> tags nếu chưa có từ breadcrumb
        if (resolvedCategory == null && item.categories() != null) {
            for (String categoryName : item.categories()) {
                resolvedCategory = categoryRepository.findByName(categoryName).orElse(null);
                if (resolvedCategory != null) {
                    break;
                }
            }
        }

        // Fallback 2: Dùng chuyên mục gốc của RSS URL nếu không bóc tách được breadcrumb
        if (resolvedCategory == null) {
            resolvedCategory = feedRootCategory;
        }

        String cleanTitle = item.title() == null ? null : HtmlUtils.htmlUnescape(item.title());
        String cleanDescription = item.description() == null ? null : HtmlUtils.htmlUnescape(item.description());

        article.setTitle(cleanTitle);
        article.setDescription(cleanDescription);
        article.setContent(fullContent);
        article.setSource(source);
        article.setCategory(resolvedCategory);
        article.setUrl(item.url());
        article.setCanonicalUrl(canonical);
        article.setImageUrl(item.imageUrl());
        article.setPublishedAt(item.publishedAt());
        return article;
    }

    /**
     * Tìm category theo tên (và parent nếu là subcategory), tự tạo nếu chưa có.
     * Thread-safe: nếu race condition xảy ra, findByName sẽ tìm lại.
     */
    private Category findOrCreateCategory(String name, String slug, Category parent) {
        if (name == null || name.isBlank()) return null;

        // 1. Tìm đúng cặp (name, parent)
        if (parent != null) {
            var exactMatch = categoryRepository.findByNameAndParent(name, parent);
            if (exactMatch.isPresent()) {
                return exactMatch.get();
            }
        }

        // 2. Kiểm tra xem tên chuyên mục đã tồn tại trong DB chưa (do UNIQUE constraint trên name)
        var existingByName = categoryRepository.findByName(name);
        if (existingByName.isPresent()) {
            Category existing = existingByName.get();
            // Nếu bản ghi cũ chưa có parent và hiện tại tìm được parent hợp lệ (tránh tự trỏ vào chính mình)
            if (parent != null && existing.getParent() == null && !existing.getId().equals(parent.getId())) {
                existing.setParent(parent);
                if ((existing.getSlug() == null || existing.getSlug().isBlank()) && slug != null) {
                    existing.setSlug(slug);
                }
                return categoryRepository.save(existing);
            }
            return existing;
        }

        // 3. Chưa tồn tại -> tạo mới
        Category newCat = new Category(null, name, slug, parent);
        try {
            return categoryRepository.save(newCat);
        } catch (DataIntegrityViolationException e) {
            return categoryRepository.findByName(name).orElse(null);
        }
    }

    /** Per-item outcome counters for one crawled source. */
    private static final class Counters {
        int created;
        int updated;
        int unchanged;
        int failed;
    }
}
