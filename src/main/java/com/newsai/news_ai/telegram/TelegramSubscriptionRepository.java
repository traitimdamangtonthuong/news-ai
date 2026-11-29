package com.newsai.news_ai.telegram;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TelegramSubscriptionRepository extends JpaRepository<TelegramSubscription, Long> {

    Optional<TelegramSubscription> findByChatIdAndCategoryId(Long chatId, Long categoryId);

    @Query("""
        SELECT s FROM TelegramSubscription s
        JOIN FETCH s.category
        WHERE s.chatId = :chatId AND s.active = true
        ORDER BY s.category.name ASC
    """)
    List<TelegramSubscription> findActiveWithCategoryByChatId(@Param("chatId") Long chatId);

    List<TelegramSubscription> findByCategoryIdInAndActiveTrue(Collection<Long> categoryIds);

    @Modifying
    @Query("""
        UPDATE TelegramSubscription s
        SET s.active = false, s.updatedAt = :now
        WHERE s.chatId = :chatId AND s.active = true
    """)
    int deactivateAllByChatId(@Param("chatId") Long chatId, @Param("now") LocalDateTime now);

    @Modifying
    @Query("""
        UPDATE TelegramSubscription s
        SET s.active = false, s.updatedAt = :now
        WHERE s.chatId = :chatId AND s.category.id = :categoryId AND s.active = true
    """)
    int deactivateOne(@Param("chatId") Long chatId, @Param("categoryId") Long categoryId, @Param("now") LocalDateTime now);
}