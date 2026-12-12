package com.fincore.user.config;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.UUID;

@Validated
@ConfigurationProperties("fincore.email-verification")
public record EmailVerificationProperties(
        @Positive int ttlSeconds,
        @Positive int rateLimit,
        @Positive int rateWindowSeconds,
        @NotBlank @Email String from,
        @NotNull UUID templateId
) {
}
