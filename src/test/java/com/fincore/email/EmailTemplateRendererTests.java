package com.fincore.email;

import com.fincore.email.entity.EmailTemplate;
import com.fincore.email.service.EmailTemplateRenderer;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class EmailTemplateRendererTests {

    private final EmailTemplateRenderer renderer = new EmailTemplateRenderer();

    @Test
    void rendersSubjectAndBodyFromTheSameBindings() {
        EmailTemplate template = template(
                "Invoice {{invoice_id}} for {{customer_name}}",
                "Hello {{customer_name}}, your balance is {{balance}}. {{note}}"
        );
        Map<String, Object> bindings = Map.of(
                "invoice_id", "INV-42",
                "customer_name", "An",
                "balance", 600,
                "note", "$5\\unit {{literal}}"
        );

        EmailTemplateRenderer.RenderedTemplate rendered = renderer.render(template, bindings);

        assertThat(rendered.subject()).isEqualTo("Invoice INV-42 for An");
        assertThat(rendered.body()).isEqualTo("Hello An, your balance is 600. $5\\unit {{literal}}");
    }

    @Test
    void reportsMissingBindingsWhenRendering() {
        EmailTemplate template = template("Invoice {{invoice_id}}", "Hello {{customer_name}}");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> renderer.render(template, Map.of("invoice_id", "INV-42")))
                .withMessage("Missing email template binding: customer_name");
    }

    @Test
    void rejectsMalformedPlaceholders() {
        EmailTemplate template = template("Invoice {{ invoice_id }}", "Thank you");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> renderer.render(template, Map.of("invoice_id", "INV-42")))
                .withMessage("Email template contains a malformed binding");
    }

    private EmailTemplate template(String subject, String body) {
        EmailTemplate template = new EmailTemplate();
        template.setSubject(subject);
        template.setBody(body);
        return template;
    }
}
