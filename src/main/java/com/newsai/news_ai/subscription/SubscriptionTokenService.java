package com.newsai.news_ai.subscription;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class SubscriptionTokenService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private final byte[] hmacSecret;

    public SubscriptionTokenService(
            @Value("${app.mail.unsubscribe-secret:${spring.mail.password:news-ai-default-secret}}") String secret) {
        this.hmacSecret = secret.getBytes(StandardCharsets.UTF_8);
    }

    public String generateRawToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public String sha256(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm not available", e);
        }
    }

    public String generateSignedUnsubscribeToken(Long subscriptionId) {
        String payload = String.valueOf(subscriptionId);
        return payload + "." + sign(payload);
    }

    public Long parseVerifiedSubscriptionId(String token) {
        int dotIndex = token.indexOf('.');
        if (dotIndex <= 0 || dotIndex == token.length() - 1) {
            return null;
        }
        String payload = token.substring(0, dotIndex);
        String providedSig = token.substring(dotIndex + 1);
        String expectedSig = sign(payload);

        boolean valid = MessageDigest.isEqual(
                providedSig.getBytes(StandardCharsets.UTF_8),
                expectedSig.getBytes(StandardCharsets.UTF_8)
        );
        if (!valid) {
            return null;
        }
        try {
            return Long.parseLong(payload);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String sign(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(hmacSecret, "HmacSHA256"));
            byte[] rawHmac = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(rawHmac);
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException("Cannot compute HMAC-SHA256", e);
        }
    }
}