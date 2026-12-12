package com.fincore.user.service;

import com.fincore.email.service.EmailService;
import com.fincore.email.service.EmailService.PreparedEmail;
import com.fincore.user.config.EmailVerificationProperties;
import com.fincore.user.entity.User;
import com.fincore.user.exception.InvalidOtpException;
import com.fincore.user.exception.OtpRateLimitException;
import com.fincore.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
@ConditionalOnProperty(prefix = "fincore.email-verification", name = "enabled", havingValue = "true")
public class EmailVerificationService {

    private static final String HMAC_ALGORITHM = "HmacSHA256";

    private final EmailVerificationProperties settings;
    private final UserRepository users;
    private final EmailService emails;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();
    private final SecretKeySpec hmacKey;
    private final Map<UUID, OtpState> states = new ConcurrentHashMap<>();
    private final Object[] locks = new Object[64];

    public EmailVerificationService(EmailVerificationProperties settings, UserRepository users, EmailService emails,
                                    @Qualifier("emailVerificationClock") Clock clock) {
        this.settings = settings;
        this.users = users;
        this.emails = emails;
        this.clock = clock;
        byte[] key = new byte[32];
        random.nextBytes(key);
        hmacKey = new SecretKeySpec(key, HMAC_ALGORITHM);
        Arrays.setAll(locks, index -> new Object());
    }

    public boolean sendCode(UUID userId) {
        PreparedEmail prepared;
        synchronized (lockFor(userId)) {
            User user = findUser(userId);
            if (user.isVerified()) {
                return false;
            }
            Instant now = clock.instant();
            OtpState state = availableWindow(userId, now);
            String code;
            byte[] digest;
            do {
                code = String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));
                digest = digest(user, code);
            } while (state.code() != null && MessageDigest.isEqual(state.code().digest(), digest));

            prepared = emails.prepare(settings.templateId(), settings.from(), new String[]{user.getEmail()},
                    Map.of("expires_in_seconds", settings.ttlSeconds()), Map.of("otp", code));
            OtpCode issued = new OtpCode(digest, clock.instant().plusSeconds(settings.ttlSeconds()));
            states.put(userId, state.countAttempt(issued));
        }
        emails.send(prepared);
        return true;
    }

    public void verifyCode(UUID userId, String submittedCode) {
        synchronized (lockFor(userId)) {
            User user = findUser(userId);
            if (user.isVerified()) {
                return;
            }
            Instant now = clock.instant();
            OtpState state = availableWindow(userId, now);
            OtpCode code = state.code();
            states.put(userId, state.countAttempt(code));
            if (code == null || !now.isBefore(code.expiresAt())
                    || !MessageDigest.isEqual(code.digest(), digest(user, submittedCode))) {
                throw new InvalidOtpException();
            }

            user.setVerified(true);
            users.saveAndFlush(user);
            states.remove(userId);
        }
    }

    @Scheduled(fixedDelay = 60_000)
    void removeExpiredStates() {
        Instant now = clock.instant();
        states.forEach((id, state) -> {
            if (!now.isBefore(state.windowEndsAt())
                    && (state.code() == null || !now.isBefore(state.code().expiresAt()))) {
                states.remove(id, state);
            }
        });
    }

    private User findUser(UUID id) {
        return users.findById(id).orElseThrow(() -> new IllegalStateException("Authenticated user no longer exists"));
    }

    private Object lockFor(UUID userId) {
        return locks[Math.floorMod(userId.hashCode(), locks.length)];
    }

    private OtpState availableWindow(UUID userId, Instant now) {
        OtpState existing = states.get(userId);
        if (existing == null || !now.isBefore(existing.windowEndsAt())) {
            return new OtpState(now.plusSeconds(settings.rateWindowSeconds()), 0,
                    existing == null ? null : existing.code());
        }
        if (existing.attempts() >= settings.rateLimit()) {
            Duration remaining = Duration.between(now, existing.windowEndsAt());
            throw new OtpRateLimitException(remaining.toSeconds() + (remaining.getNano() == 0 ? 0 : 1));
        }
        return existing;
    }

    private byte[] digest(User user, String code) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(hmacKey);
            String value = user.getId() + "\n" + user.getEmail() + "\n" + code;
            return mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Unable to calculate OTP digest", exception);
        }
    }

    private record OtpState(Instant windowEndsAt, int attempts, OtpCode code) {
        OtpState countAttempt(OtpCode latestCode) {
            return new OtpState(windowEndsAt, attempts + 1, latestCode);
        }
    }

    private record OtpCode(byte[] digest, Instant expiresAt) {
    }
}
