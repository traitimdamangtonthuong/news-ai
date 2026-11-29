package com.newsai.news_ai.subscription;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.newsai.news_ai.category.Category;
import com.newsai.news_ai.category.CategoryRepository;

@Service
public class SubscriptionService {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final int MAX_SUBSCRIPTIONS_PER_EMAIL = 5;
    private static final int RESEND_COOLDOWN_MINUTES = 10;
    private static final int CONFIRM_TOKEN_TTL_HOURS = 24;

    private final SubscriptionRepository subscriptionRepository;
    private final CategoryRepository categoryRepository;
    private final SubscriptionTokenService tokenService;
    private final SubscriptionMailService mailService;

    public SubscriptionService(
            SubscriptionRepository subscriptionRepository,
            CategoryRepository categoryRepository,
            SubscriptionTokenService tokenService,
            SubscriptionMailService mailService) {
        this.subscriptionRepository = subscriptionRepository;
        this.categoryRepository = categoryRepository;
        this.tokenService = tokenService;
        this.mailService = mailService;
    }

    @Transactional
    public void requestSubscription(String rawEmail, Long categoryId, Boolean consent) {
        if (!Boolean.TRUE.equals(consent)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Bạn cần đồng ý nhận thông báo trước khi đăng ký.");
        }
        if (rawEmail == null || rawEmail.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vui lòng nhập địa chỉ email.");
        }
        String email = rawEmail.trim().toLowerCase(Locale.ROOT);
        if (email.length() > 320 || !EMAIL_PATTERN.matcher(email).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Định dạng email không hợp lệ.");
        }
        if (categoryId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu mã chuyên mục.");
        }

        Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy chuyên mục."));

        LocalDateTime now = LocalDateTime.now();
        Subscription existing = subscriptionRepository.findByEmailAndCategoryId(email, categoryId).orElse(null);

        if (existing != null) {
            if (existing.getStatus() == SubscriptionStatus.ACTIVE) {
                return;
            }
            if (existing.getStatus() == SubscriptionStatus.PENDING
                    && existing.getUpdatedAt() != null
                    && existing.getUpdatedAt().isAfter(now.minusMinutes(RESEND_COOLDOWN_MINUTES))) {
                return;
            }

            String rawToken = tokenService.generateRawToken();
            existing.setStatus(SubscriptionStatus.PENDING);
            existing.setConfirmTokenHash(tokenService.sha256(rawToken));
            existing.setConfirmTokenExpiresAt(now.plusHours(CONFIRM_TOKEN_TTL_HOURS));
            existing.setUnsubscribeTokenHash(null);
            existing.setConsentedAt(now);
            subscriptionRepository.save(existing);

            mailService.sendConfirmationEmail(email, category.getName(), rawToken);
            return;
        }

        long activeOrPendingCount = subscriptionRepository.countByEmailAndStatusIn(
                email, List.of(SubscriptionStatus.PENDING, SubscriptionStatus.ACTIVE));
        if (activeOrPendingCount >= MAX_SUBSCRIPTIONS_PER_EMAIL) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Mỗi email chỉ được theo dõi tối đa " + MAX_SUBSCRIPTIONS_PER_EMAIL + " chuyên mục.");
        }

        String rawToken = tokenService.generateRawToken();
        Subscription sub = new Subscription();
        sub.setEmail(email);
        sub.setCategory(category);
        sub.setStatus(SubscriptionStatus.PENDING);
        sub.setConfirmTokenHash(tokenService.sha256(rawToken));
        sub.setConfirmTokenExpiresAt(now.plusHours(CONFIRM_TOKEN_TTL_HOURS));
        sub.setConsentedAt(now);
        subscriptionRepository.save(sub);

        mailService.sendConfirmationEmail(email, category.getName(), rawToken);
    }

    @Transactional
    public String confirmSubscription(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu mã xác nhận.");
        }
        String hash = tokenService.sha256(rawToken.trim());
        Subscription sub = subscriptionRepository.findByConfirmTokenHashWithCategory(hash)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Liên kết xác nhận không hợp lệ hoặc đã được sử dụng."));

        LocalDateTime now = LocalDateTime.now();
        if (sub.getConfirmTokenExpiresAt() == null || sub.getConfirmTokenExpiresAt().isBefore(now)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Liên kết xác nhận đã hết hạn. Vui lòng đăng ký lại.");
        }

        String rawUnsubscribeToken = tokenService.generateRawToken();
        sub.setStatus(SubscriptionStatus.ACTIVE);
        sub.setVerifiedAt(now);
        sub.setConfirmTokenHash(null);
        sub.setConfirmTokenExpiresAt(null);
        sub.setUnsubscribeTokenHash(tokenService.sha256(rawUnsubscribeToken));
        subscriptionRepository.save(sub);

        return sub.getCategory().getName();
    }

    @Transactional
    public String unsubscribe(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu mã hủy đăng ký.");
        }
        String trimmed = rawToken.trim();
        Long signedSubId = tokenService.parseVerifiedSubscriptionId(trimmed);

        Subscription sub;
        if (signedSubId != null) {
            sub = subscriptionRepository.findById(signedSubId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đăng ký."));
        } else {
            String hash = tokenService.sha256(trimmed);
            sub = subscriptionRepository.findByUnsubscribeTokenHashWithCategory(hash)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Liên kết hủy đăng ký không hợp lệ."));
        }

        if (sub.getStatus() != SubscriptionStatus.UNSUBSCRIBED) {
            sub.setStatus(SubscriptionStatus.UNSUBSCRIBED);
            sub.setUnsubscribedAt(LocalDateTime.now());
            subscriptionRepository.save(sub);
        }
        return sub.getCategory().getName();
    }
}