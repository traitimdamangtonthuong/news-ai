package com.newsai.news_ai.telegram;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.util.HtmlUtils;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import com.newsai.news_ai.article.Article;
import com.newsai.news_ai.article.ArticleRepository;
import com.newsai.news_ai.category.Category;
import com.newsai.news_ai.category.CategoryRepository;
import com.newsai.news_ai.crawler.ArticlesCrawledEvent;

@Component
public class TelegramArticleNotifier {

    private static final Logger log = LoggerFactory.getLogger(TelegramArticleNotifier.class);
    private static final int MAX_ARTICLES_PER_MESSAGE = 10;

    private final ArticleRepository articleRepository;
    private final CategoryRepository categoryRepository;
    private final TelegramSubscriptionRepository subscriptionRepository;
    private final TelegramApiClient telegramApiClient;
    private final TelegramCommandService commandService;
    private final String frontendBaseUrl;

    public TelegramArticleNotifier(
            ArticleRepository articleRepository,
            CategoryRepository categoryRepository,
            TelegramSubscriptionRepository subscriptionRepository,
            TelegramApiClient telegramApiClient,
            TelegramCommandService commandService,
            @Value("${app.frontend.base-url:http://localhost:5173}") String frontendBaseUrl) {
        this.articleRepository = articleRepository;
        this.categoryRepository = categoryRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.telegramApiClient = telegramApiClient;
        this.commandService = commandService;
        this.frontendBaseUrl = frontendBaseUrl.replaceAll("/+$", "");
    }

    @Async("telegramExecutor")
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onArticlesCrawled(ArticlesCrawledEvent event) {
        if (!telegramApiClient.isConfigured() || event == null || event.articleIds().isEmpty()) {
            return;
        }

        List<Article> newArticles = articleRepository.findAllById(event.articleIds());
        if (newArticles.isEmpty()) {
            return;
        }

        // Nạp toàn bộ cây chuyên mục vào Map để duyệt parent_id an toàn trong 1 query
        Map<Long, Category> categoryMap = categoryRepository.findAll().stream()
                .collect(Collectors.toMap(Category::getId, Function.identity()));

        // Map<articleId, Set<categoryId gồm chính nó và các chuyên mục cha>>
        Map<Long, Set<Long>> articleAncestors = new HashMap<>();
        Set<Long> allRelevantCategoryIds = new HashSet<>();

        for (Article article : newArticles) {
            if (article.getCategory() == null || article.getCategory().getId() == null) {
                continue;
            }
            Set<Long> ancestors = collectAncestorIds(article.getCategory().getId(), categoryMap);
            articleAncestors.put(article.getId(), ancestors);
            allRelevantCategoryIds.addAll(ancestors);
        }

        if (allRelevantCategoryIds.isEmpty()) {
            return;
        }

        List<TelegramSubscription> activeSubs =
                subscriptionRepository.findByCategoryIdInAndActiveTrue(allRelevantCategoryIds);
        if (activeSubs.isEmpty()) {
            return;
        }

        // Gom các categoryId mà mỗi chatId đang đăng ký
        Map<Long, Set<Long>> chatSubscriptions = new HashMap<>();
        for (TelegramSubscription sub : activeSubs) {
            chatSubscriptions
                    .computeIfAbsent(sub.getChatId(), k -> new HashSet<>())
                    .add(sub.getCategory().getId());
        }

        // Khớp bài viết phù hợp cho từng chatId (khử trùng lặp bài viết)
        Map<Long, LinkedHashSet<Article>> articlesByChat = new LinkedHashMap<>();
        for (Article article : newArticles) {
            Set<Long> ancestors = articleAncestors.get(article.getId());
            if (ancestors == null) {
                continue;
            }
            for (Map.Entry<Long, Set<Long>> entry : chatSubscriptions.entrySet()) {
                boolean matched = entry.getValue().stream().anyMatch(ancestors::contains);
                if (matched) {
                    articlesByChat
                            .computeIfAbsent(entry.getKey(), k -> new LinkedHashSet<>())
                            .add(article);
                }
            }
        }

        for (Map.Entry<Long, LinkedHashSet<Article>> entry : articlesByChat.entrySet()) {
            Long chatId = entry.getKey();
            List<Article> matchedArticles = new ArrayList<>(entry.getValue());
            String message = formatDigestMessage(matchedArticles);
            try {
                telegramApiClient.sendHtmlMessage(chatId, message);
            } catch (TelegramApiClient.BotBlockedException blocked) {
                log.info("Người dùng chatId={} đã chặn bot, tự động tắt thông báo.", chatId);
                commandService.disableBlockedChat(chatId);
            }
        }
    }

    private Set<Long> collectAncestorIds(Long startCategoryId, Map<Long, Category> categoryMap) {
        Set<Long> result = new HashSet<>();
        Long currentId = startCategoryId;
        while (currentId != null && result.add(currentId)) {
            Category current = categoryMap.get(currentId);
            if (current == null || current.getParent() == null) {
                break;
            }
            currentId = current.getParent().getId();
        }
        return result;
    }

    private String formatDigestMessage(List<Article> articles) {
        int total = articles.size();
        int shown = Math.min(total, MAX_ARTICLES_PER_MESSAGE);

        StringBuilder sb = new StringBuilder();
        sb.append("📰 <b>News AI có ").append(total).append(" bài viết mới:</b>\n\n");

        boolean isLocalFrontend = frontendBaseUrl.contains("localhost") || frontendBaseUrl.contains("127.0.0.1");

        for (int i = 0; i < shown; i++) {
            Article a = articles.get(i);
            String title = escapeTelegramHtml(a.getTitle() != null ? a.getTitle() : "Bài viết mới");
            String categoryName = a.getCategory() != null
                    ? escapeTelegramHtml(a.getCategory().getName())
                    : "Tin tức";

            // Dùng URL frontend nếu đã public (domain/ngrok), ngược lại dùng URL bài gốc để Telegram không chặn link
            String targetUrl = (!isLocalFrontend || a.getUrl() == null || a.getUrl().isBlank())
                    ? frontendBaseUrl + "/articles/" + a.getId()
                    : a.getUrl().trim();

            sb.append(i + 1).append(". <a href=\"").append(escapeTelegramHtml(targetUrl)).append("\">")
              .append(title).append("</a>\n")
              .append("   <i>Chuyên mục: ").append(categoryName).append("</i>\n\n");
        }

        if (total > shown) {
            sb.append("...và <b>").append(total - shown).append("</b> bài viết khác trên website.\n\n");
        }
        sb.append("Quản lý theo dõi: /list");
        return sb.toString();
    }

    private String escapeTelegramHtml(String text) {
        if (text == null) {
            return "";
        }
        // Giải mã trước nếu tiêu đề RSS đã có sẵn mã HTML entity (như &amp;, &quot;, &#39;)
        String unescaped = HtmlUtils.htmlUnescape(text);
        return unescaped
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}