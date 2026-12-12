package com.fincore.user.config;

import com.fincore.email.entity.EmailTemplate;
import com.fincore.email.repository.EmailTemplateRepository;
import com.fincore.email.service.EmailTemplateRenderer;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.mail.autoconfigure.MailProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.util.StringUtils;

import java.time.Clock;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "fincore.email-verification", name = "enabled", havingValue = "true")
@EnableConfigurationProperties(EmailVerificationProperties.class)
@EnableScheduling
public class EmailVerificationConfiguration {

    @Bean
    Clock emailVerificationClock() {
        return Clock.systemUTC();
    }

    @Bean
    InitializingBean emailVerificationStartupValidation(
            EmailVerificationProperties verification,
            MailProperties mail,
            EmailTemplateRepository templates,
            EmailTemplateRenderer renderer
    ) {
        return () -> {
            validateSmtp(mail);
            EmailTemplate template = templates.findById(verification.templateId())
                    .orElseThrow(() -> new IllegalStateException("Configured email OTP template does not exist"));
            renderer.validateSyntax(template);
        };
    }

    private void validateSmtp(MailProperties mail) {
        if (!StringUtils.hasText(mail.getHost()) || !StringUtils.hasText(mail.getUsername())
                || !StringUtils.hasText(mail.getPassword())) {
            throw new IllegalStateException("Email verification requires SMTP host, username and password");
        }
        Integer port = mail.getPort();
        if (port == null || port < 1 || port > 65535) {
            throw new IllegalStateException("Email verification requires a valid SMTP port");
        }
    }
}
