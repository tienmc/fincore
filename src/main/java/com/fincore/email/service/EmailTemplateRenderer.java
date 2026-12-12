package com.fincore.email.service;

import com.fincore.email.entity.EmailTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class EmailTemplateRenderer {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{([A-Za-z_][A-Za-z0-9_]*)\\}\\}|\\{\\{|\\}\\}");

    public RenderedTemplate render(EmailTemplate template, Map<String, ?> bindings) {
        return new RenderedTemplate(
                renderText(template.getSubject(), bindings),
                renderText(template.getBody(), bindings)
        );
    }

    public void validateSyntax(EmailTemplate template) {
        validateText(template.getSubject());
        validateText(template.getBody());
    }

    private void validateText(String text) {
        Matcher placeholders = PLACEHOLDER.matcher(text);
        while (placeholders.find()) {
            bindingKey(placeholders);
        }
    }

    private String renderText(String text, Map<String, ?> bindings) {
        return PLACEHOLDER.matcher(text).replaceAll(placeholder -> {
            String key = bindingKey(placeholder);
            Object value = bindings.get(key);
            if (value == null) {
                throw new IllegalArgumentException("Missing email template binding: " + key);
            }
            return Matcher.quoteReplacement(value.toString());
        });
    }

    private String bindingKey(MatchResult placeholder) {
        String key = placeholder.group(1);
        if (key == null) {
            throw new IllegalArgumentException("Email template contains a malformed binding");
        }
        return key;
    }

    public record RenderedTemplate(String subject, String body) {
    }
}
