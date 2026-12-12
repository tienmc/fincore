package com.fincore.user.config;

import com.fincore.email.config.EmailAutoConfiguration;
import com.fincore.email.entity.EmailTemplate;
import com.fincore.email.integration.SmtpEmailSender;
import com.fincore.email.repository.EmailTemplateRepository;
import com.fincore.email.service.EmailTemplateRenderer;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.mail.autoconfigure.MailSenderAutoConfiguration;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class EmailVerificationConfigurationTests {

    private static final UUID TEMPLATE_ID = UUID.fromString("f5483332-3847-4b5c-9c1d-b040182b7036");

    private final EmailTemplateRepository templates = mock(EmailTemplateRepository.class);
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withConfiguration(AutoConfigurations.of(MailSenderAutoConfiguration.class, EmailAutoConfiguration.class))
            .withUserConfiguration(EmailVerificationConfiguration.class, EmailTemplateRenderer.class)
            .withBean(EmailTemplateRepository.class, () -> templates);

    @Test
    void disabledOtpDoesNotValidateMailOrReadTheTemplate() {
        contextRunner.withPropertyValues("EMAIL_VERIFICATION_ENABLED=false", "EMAIL_SMTP_HOST=", "EMAIL_OTP_RATE_LIMIT=0")
                .run(context -> {
                    assertThat(context).hasNotFailed().doesNotHaveBean(EmailVerificationProperties.class);
                    verifyNoInteractions(templates);
                });
    }

    @Test
    void bindsTheSharedLimitAndSecureSmtpSettingsWhenEnabled() {
        when(templates.findById(TEMPLATE_ID)).thenReturn(Optional.of(template("{{customer_name}}, your verification code")));

        enabledOtp().run(context -> {
            assertThat(context).hasSingleBean(SmtpEmailSender.class);
            EmailVerificationProperties otp = context.getBean(EmailVerificationProperties.class);
            assertThat(otp.templateId()).isEqualTo(TEMPLATE_ID);
            assertThat(otp.ttlSeconds()).isEqualTo(600);
            assertThat(otp.rateLimit()).isEqualTo(5);
            assertThat(otp.rateWindowSeconds()).isEqualTo(300);

            JavaMailSenderImpl sender = context.getBean(JavaMailSenderImpl.class);
            assertThat(sender.getPort()).isEqualTo(587);
            assertThat(sender.getJavaMailProperties())
                    .containsEntry("mail.smtp.auth", "true")
                    .containsEntry("mail.smtp.starttls.enable", "true")
                    .containsEntry("mail.smtp.starttls.required", "true")
                    .containsEntry("mail.smtp.ssl.checkserveridentity", "true")
                    .containsEntry("mail.smtp.sendpartial", "false")
                    .containsEntry("mail.smtp.connectiontimeout", "5000")
                    .containsEntry("mail.smtp.timeout", "3000")
                    .containsEntry("mail.smtp.writetimeout", "5000");
        });
    }

    @Test
    void acceptsAnyWellFormedBindingInSubjectAndBody() {
        EmailTemplate template = template("Code {{otp}}");
        template.setBody("Hello {{customer_name}}.");
        when(templates.findById(TEMPLATE_ID)).thenReturn(Optional.of(template));

        enabledOtp().run(context -> assertThat(context).hasNotFailed());
    }

    @Test
    void rejectsMissingSmtpSettings() {
        enabledOtp().withPropertyValues("EMAIL_SMTP_PASSWORD=").run(context ->
                assertThat(context).hasFailed().getFailure()
                        .hasRootCauseMessage("Email verification requires SMTP host, username and password"));
    }

    @Test
    void rejectsANonPositiveRateLimit() {
        enabledOtp().withPropertyValues("EMAIL_OTP_RATE_LIMIT=0").run(context ->
                assertThat(context).hasFailed().getFailure()
                        .hasStackTraceContaining("must be greater than 0"));
    }

    @Test
    void rejectsAMissingOrInvalidOtpTemplate() {
        enabledOtp().run(context -> assertThat(context).hasFailed().getFailure()
                .hasRootCauseMessage("Configured email OTP template does not exist"));

        when(templates.findById(TEMPLATE_ID)).thenReturn(Optional.of(template("Code {{ some_key }}")));
        enabledOtp().run(context -> assertThat(context).hasFailed().getFailure()
                .hasRootCauseMessage("Email template contains a malformed binding"));
    }

    @Test
    void passesAllRecipientsAndThePlainTextContentToJavaMail() {
        JavaMailSender javaMailSender = mock(JavaMailSender.class);
        SmtpEmailSender sender = new SmtpEmailSender(javaMailSender);
        String[] recipients = {"first@example.com", "second@example.com"};

        sender.send("from@example.com", recipients, "Thông báo", "Nội dung thư");

        ArgumentCaptor<SimpleMailMessage> message = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(javaMailSender).send(message.capture());
        assertThat(message.getValue().getFrom()).isEqualTo("from@example.com");
        assertThat(message.getValue().getTo()).containsExactly(recipients);
        assertThat(message.getValue().getSubject()).isEqualTo("Thông báo");
        assertThat(message.getValue().getText()).isEqualTo("Nội dung thư");
    }

    private ApplicationContextRunner enabledOtp() {
        return contextRunner.withPropertyValues(
                "EMAIL_VERIFICATION_ENABLED=true",
                "EMAIL_OTP_FROM=from@example.com",
                "EMAIL_OTP_TTL_SECONDS=600",
                "EMAIL_OTP_RATE_LIMIT=5",
                "EMAIL_OTP_RATE_WINDOW_SECONDS=300",
                "EMAIL_OTP_TEMPLATE_ID=" + TEMPLATE_ID,
                "EMAIL_SMTP_HOST=smtp.example.com",
                "EMAIL_SMTP_PORT=587",
                "EMAIL_SMTP_USERNAME=username",
                "EMAIL_SMTP_PASSWORD=test-password"
        );
    }

    private EmailTemplate template(String subject) {
        EmailTemplate template = new EmailTemplate();
        template.setSubject(subject);
        template.setBody("Code {{otp}} expires in {{expires_in_seconds}} seconds.");
        return template;
    }
}
