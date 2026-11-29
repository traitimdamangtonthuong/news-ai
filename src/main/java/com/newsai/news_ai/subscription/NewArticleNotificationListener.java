package com.newsai.news_ai.subscription;
import com.newsai.news_ai.crawler.ArticlesCrawledEvent;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class NewArticleNotificationListener {

    private final ArticleNotificationService notificationService;

    public NewArticleNotificationListener(ArticleNotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @Async("mailExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onArticlesCrawled(ArticlesCrawledEvent event) {
        notificationService.processNewArticles(event.articleIds());
    }
}