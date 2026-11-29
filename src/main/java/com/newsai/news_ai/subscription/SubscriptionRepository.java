package com.newsai.news_ai.subscription;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SubscriptionRepository extends JpaRepository<Subscription, Long> {

    Optional<Subscription> findByEmailAndCategoryId(String email, Long categoryId);

    @Query("SELECT s FROM Subscription s JOIN FETCH s.category WHERE s.confirmTokenHash = :hash")
    Optional<Subscription> findByConfirmTokenHashWithCategory(@Param("hash") String hash);

    @Query("SELECT s FROM Subscription s JOIN FETCH s.category WHERE s.unsubscribeTokenHash = :hash")
    Optional<Subscription> findByUnsubscribeTokenHashWithCategory(@Param("hash") String hash);

    long countByEmailAndStatusIn(String email, Collection<SubscriptionStatus> statuses);

    @Query("SELECT s FROM Subscription s JOIN FETCH s.category WHERE s.category.id IN :categoryIds AND s.status = :status")
    List<Subscription> findByCategoryIdInAndStatusWithCategory(
            @Param("categoryIds") Collection<Long> categoryIds,
            @Param("status") SubscriptionStatus status
    );
}