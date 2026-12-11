CREATE TABLE email_templates (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    subject TEXT NOT NULL,
    body TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE emails (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    template_id UUID NOT NULL REFERENCES email_templates (id),
    recipient_emails TEXT[] NOT NULL,
    subject TEXT NOT NULL,
    bindings JSONB NOT NULL DEFAULT '{}'::jsonb,
    status TEXT NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    sent_at TIMESTAMPTZ,
    CONSTRAINT emails_recipient_emails_check CHECK (cardinality(recipient_emails) > 0),
    CONSTRAINT emails_bindings_check CHECK (jsonb_typeof(bindings) = 'object'),
    CONSTRAINT emails_status_check CHECK (status IN ('PENDING', 'SENT', 'FAILED')),
    CONSTRAINT emails_sent_at_check CHECK ((status = 'SENT') = (sent_at IS NOT NULL))
);

INSERT INTO email_templates (id, subject, body)
VALUES (
    'f5483332-3847-4b5c-9c1d-b040182b7036',
    'Xác minh địa chỉ email',
    'Mã xác minh của bạn là {{otp}}. Mã có hiệu lực trong {{expires_in_seconds}} giây.'
);

ALTER TABLE users ADD COLUMN is_verified BOOLEAN NOT NULL DEFAULT FALSE;
