package com.fincore.email;

import com.fincore.email.entity.Email;
import com.fincore.email.entity.EmailTemplate;
import com.fincore.email.enums.EmailStatus;
import com.fincore.email.repository.EmailRepository;
import com.fincore.email.repository.EmailTemplateRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
class EmailPersistenceTests {

    @Autowired
    private EmailTemplateRepository templateRepository;

    @Autowired
    private EmailRepository emailRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void savesMultipleRecipientsAndBindingsForTheSeededTemplate() {
        UUID templateId = UUID.fromString("f5483332-3847-4b5c-9c1d-b040182b7036");
        EmailTemplate template = templateRepository.findById(templateId).orElseThrow();
        assertTrue(template.getBody().contains("{{otp}}"));

        String[] recipients = {"first@example.com", "second@example.com"};
        Map<String, Object> bindings = Map.of("expires_in_seconds", 600);
        Email email = new Email();
        email.setTemplate(template);
        email.setRecipientEmails(recipients);
        email.setSubject(template.getSubject());
        email.getBindings().putAll(bindings);
        UUID emailId = emailRepository.saveAndFlush(email).getId();
        entityManager.clear();

        Email saved = emailRepository.findById(emailId).orElseThrow();
        assertArrayEquals(recipients, saved.getRecipientEmails());
        assertEquals(bindings, saved.getBindings());
        assertEquals(templateId, saved.getTemplate().getId());
        assertEquals(EmailStatus.PENDING, saved.getStatus());
        assertNotNull(saved.getCreatedAt());
        assertNull(saved.getSentAt());

        Instant sentAt = Instant.parse("2026-12-12T10:15:30Z");
        saved.setStatus(EmailStatus.SENT);
        saved.setSentAt(sentAt);
        emailRepository.flush();
        entityManager.clear();

        Email sent = emailRepository.findById(emailId).orElseThrow();
        assertEquals(EmailStatus.SENT, sent.getStatus());
        assertEquals(sentAt, sent.getSentAt());
    }
}
