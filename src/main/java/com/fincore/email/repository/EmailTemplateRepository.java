package com.fincore.email.repository;

import com.fincore.email.entity.EmailTemplate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface EmailTemplateRepository extends JpaRepository<EmailTemplate, UUID> {
}
