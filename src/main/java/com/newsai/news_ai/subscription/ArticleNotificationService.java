package com.newsai.news_ai.subscription;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.newsai.news_ai.article.Article;
import com.newsai.news_ai.article.ArticleRepository;
import com.newsai.news_ai.category.Category;
import com.newsai.news_ai.category.CategoryRepository;
import com.newsai.news_ai.subscription.SubscriptionMailService.DigestArticleItem;

@Service
public class ArticleNotificationService {

    private final ArticleRepository articleRepository;
    private final CategoryRepository categoryRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionTokenService tokenService;
    private final SubscriptionMailService mailService;

    public ArticleNotificationService(
            ArticleRepository articleRepository,
            CategoryRepository categoryRepository,
            SubscriptionRepository subscriptionRepository,
            SubscriptionTokenService tokenService,
            SubscriptionMailService mailService) {
        this.articleRepository = articleRepository;
        this.categoryRepository = categoryRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.tokenService = tokenService;
        this.mailService = mailService;
    }

    @Transactional(readOnly = true)
    public void processNewArticles(List<Long> articleIds) {
        if (articleIds == null || articleIds.isEmpty()) {
            return;
        }

        List<Article> articles = articleRepository.findAllById(articleIds);
        if (articles.isEmpty()) {
            return;
        }

        // Nạp toàn bộ cây chuyên mục vào Map để duyệt cha-con an toàn, tránh N+1 và LazyInitializationException
        Map<Long, Category> categoryMap = categoryRepository.findAll().stream()
                .collect(Collectors.toMap(Category::getId, Function.identity()));

        record RecipientDigest(Long subscriptionId, List<DigestArticleItem> items, Set<Long> seenArticleIds) {}
        Map<String, RecipientDigest> digestByEmail = new LinkedHashMap<>();

        for (Article article : articles) {
            if (article.getCategory() == null || article.getCategory().getId() == null) {
                continue;
            }

            List<Long> hierarchyIds = collectCategoryAndAncestorIds(article.getCategory().getId(), categoryMap);
            if (hierarchyIds.isEmpty()) {
                continue;
            }

            List<Subscription> activeSubs = subscriptionRepository
                    .findByCategoryIdInAndStatusWithCategory(hierarchyIds, SubscriptionStatus.ACTIVE);
            if (activeSubs.isEmpty()) {
                continue;
            }

            Category articleCat = categoryMap.get(article.getCategory().getId());
            String catName = articleCat != null ? articleCat.getName() : "Tin tức";
            DigestArticleItem item = new DigestArticleItem(article.getId(), article.getTitle(), catName);

            for (Subscription sub : activeSubs) {
                RecipientDigest digest = digestByEmail.computeIfAbsent(
                        sub.getEmail(),
                        k -> new RecipientDigest(sub.getId(), new ArrayList<>(), new HashSet<>())
                );
                if (digest.seenArticleIds().add(article.getId())) {
                    digest.items().add(item);
                }
            }
        }

        for (Map.Entry<String, RecipientDigest> entry : digestByEmail.entrySet()) {
            String email = entry.getKey();
            RecipientDigest digest = entry.getValue();
            String signedUnsubToken = tokenService.generateSignedUnsubscribeToken(digest.subscriptionId());
            mailService.sendNewArticlesDigestSync(email, signedUnsubToken, digest.items());
        }
    }

    private List<Long> collectCategoryAndAncestorIds(Long startCategoryId, Map<Long, Category> categoryMap) {
        List<Long> ids = new ArrayList<>();
        Set<Long> visited = new HashSet<>();
        Long currentId = startCategoryId;

        while (currentId != null && visited.add(currentId)) {
            ids.add(currentId);
            Category current = categoryMap.get(currentId);
            currentId = (current != null && current.getParent() != null)
                    ? current.getParent().getId()
                    : null;
        }
        return ids;
    }
}