package com.fincore.email.service;

import com.fincore.email.entity.Email;
import com.fincore.email.entity.EmailTemplate;
import com.fincore.email.enums.EmailStatus;
import com.fincore.email.integration.SmtpEmailSender;
import com.fincore.email.repository.EmailRepository;
import com.fincore.email.repository.EmailTemplateRepository;
import com.fincore.email.service.EmailTemplateRenderer.RenderedTemplate;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class EmailService {

    private final EmailTemplateRepository templates;
    private final EmailRepository emails;
    private final EmailTemplateRenderer renderer;
    private final ObjectProvider<SmtpEmailSender> smtp;

    @Transactional
    public PreparedEmail prepare(UUID templateId, String from, String[] recipients,
                                 Map<String, Object> bindings, Map<String, ?> transientBindings) {
        validateRecipients(recipients);
        EmailTemplate template = templates.findById(templateId).orElseThrow(EmailDeliveryException::new);
        Map<String, Object> storedBindings = new HashMap<>(bindings);
        transientBindings.keySet().forEach(storedBindings::remove);
        Map<String, Object> renderBindings = new HashMap<>(storedBindings);
        renderBindings.putAll(transientBindings);

        RenderedTemplate rendered;
        try {
            rendered = renderer.render(template, renderBindings);
        } catch (IllegalArgumentException exception) {
            throw new EmailDeliveryException();
        }

        Email email = new Email();
        email.setTemplate(template);
        email.setRecipientEmails(recipients);
        email.setSubject(transientBindings.isEmpty() ? rendered.subject() : template.getSubject());
        email.setBindings(storedBindings);
        UUID id = emails.save(email).getId();
        return new PreparedEmail(id, from, recipients, rendered.subject(), rendered.body());
    }

    public void send(PreparedEmail prepared) {
        Email email = emails.findById(prepared.id()).orElseThrow(EmailDeliveryException::new);
        try {
            SmtpEmailSender sender = smtp.getIfAvailable();
            if (sender == null) {
                throw new EmailDeliveryException();
            }
            sender.send(prepared.from(), prepared.recipients(), prepared.subject(), prepared.body());
        } catch (MailException | EmailDeliveryException exception) {
            email.setStatus(EmailStatus.FAILED);
            emails.save(email);
            throw new EmailDeliveryException();
        }
        email.setStatus(EmailStatus.SENT);
        email.setSentAt(Instant.now());
        emails.save(email);
    }

    private void validateRecipients(String[] recipients) {
        if (recipients.length == 0) {
            throw new EmailDeliveryException();
        }
        for (String recipient : recipients) {
            try {
                InternetAddress address = new InternetAddress(recipient, true);
                address.validate();
                if (address.isGroup() || !recipient.equals(address.getAddress())) {
                    throw new EmailDeliveryException();
                }
            } catch (AddressException exception) {
                throw new EmailDeliveryException();
            }
        }
    }

    public record PreparedEmail(UUID id, String from, String[] recipients, String subject, String body) {
        @Override
        public String toString() {
            return "PreparedEmail[id=" + id + "]";
        }
    }
}
