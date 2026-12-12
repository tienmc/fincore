package com.fincore.auth;

import com.fincore.email.entity.Email;
import com.fincore.email.entity.EmailTemplate;
import com.fincore.email.enums.EmailStatus;
import com.fincore.email.integration.SmtpEmailSender;
import com.fincore.email.repository.EmailRepository;
import com.fincore.email.repository.EmailTemplateRepository;
import com.fincore.email.service.EmailService;
import com.fincore.email.service.EmailService.PreparedEmail;
import com.fincore.user.entity.User;
import com.fincore.user.enums.Role;
import com.fincore.user.repository.UserRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mail.MailSendException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "fincore.email-verification.enabled=true",
        "fincore.email-verification.from=from@example.com",
        "fincore.email-verification.ttl-seconds=600",
        "fincore.email-verification.rate-limit=5",
        "fincore.email-verification.rate-window-seconds=300",
        "fincore.email-verification.template-id=f5483332-3847-4b5c-9c1d-b040182b7036",
        "spring.mail.host=smtp.example.com",
        "spring.mail.username=test-user",
        "spring.mail.password=test-password",
        "spring.mail.port=587"
})
@AutoConfigureMockMvc
class EmailVerificationLoginTests {

    private static final String PASSWORD = "fincore-test-password";
    private static final String PASSWORD_HASH = new BCryptPasswordEncoder().encode(PASSWORD);
    private static final Instant START = Instant.parse("2026-12-13T09:00:00Z");
    private static final AtomicReference<Instant> NOW = new AtomicReference<>(START);
    private static final Pattern OTP = Pattern.compile("\\b[0-9]{6}\\b");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private EmailRepository emails;

    @Autowired
    private EmailTemplateRepository templates;

    @Autowired
    private EmailService emailService;

    @MockitoBean
    private SmtpEmailSender smtp;

    @TestBean(methodName = "mutableClock")
    private Clock emailVerificationClock;

    private final List<SentEmail> sent = new CopyOnWriteArrayList<>();

    @BeforeEach
    void setUp() {
        NOW.set(START);
        doAnswer(invocation -> {
            sent.add(new SentEmail(Arrays.asList(invocation.getArgument(1, String[].class)),
                    invocation.getArgument(2), invocation.getArgument(3)));
            return null;
        }).when(smtp).send(anyString(), any(String[].class), anyString(), anyString());
    }

    @Test
    void issuesJwtOnlyAfterCorrectOtpThenAllowsPasswordLogin() throws Exception {
        User user = createUser();
        login(user, PASSWORD, null)
                .andExpect(status().isAccepted())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.status").value("OTP_REQUIRED"))
                .andExpect(jsonPath("$.accessToken").doesNotExist());
        mvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized());
        assertThat(users.findById(user.getId()).orElseThrow().isVerified()).isFalse();

        String code = sentCode(0);
        Email email = emailHistory(user).getFirst();
        assertThat(email.getStatus()).isEqualTo(EmailStatus.SENT);
        assertThat(email.getSentAt()).isNotNull();
        assertThat(email.getBindings()).containsOnlyKeys("expires_in_seconds");
        assertThat(email.getSubject()).doesNotContain(code);
        assertThat(sent.getFirst().recipients()).containsExactly(user.getEmail());

        String response = login(user, PASSWORD, code)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andReturn().getResponse().getContentAsString();
        String accessToken = JsonPath.read(response, "$.accessToken");
        mvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value(user.getEmail()));
        assertThat(users.findById(user.getId()).orElseThrow().isVerified()).isTrue();
        login(user, PASSWORD, null).andExpect(status().isOk());
        assertThat(sent).hasSize(1);
    }

    @Test
    void rejectsWrongPasswordAndMalformedOtpWithoutSendingMail() throws Exception {
        User user = createUser();
        login(user, "wrong-password", null).andExpect(status().isUnauthorized());
        login(user, PASSWORD, "12a").andExpect(status().isBadRequest());
        assertThat(sent).isEmpty();
        assertThat(emailHistory(user)).isEmpty();
    }

    @Test
    void sharesQuotaBetweenSendingAndVerifyingAndReopensAtFiveMinutes() throws Exception {
        User user = createUser();
        login(user, PASSWORD, null).andExpect(status().isAccepted());
        String code = sentCode(0);
        String incorrect = differentCode(code);
        for (int attempt = 0; attempt < 4; attempt++) {
            login(user, PASSWORD, incorrect).andExpect(status().isBadRequest());
        }
        login(user, PASSWORD, null).andExpect(status().isTooManyRequests())
                .andExpect(header().string(HttpHeaders.RETRY_AFTER, "300"))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"));
        login(user, PASSWORD, code).andExpect(status().isTooManyRequests());
        assertThat(emailHistory(user)).hasSize(1);
        assertThat(sent).hasSize(1);

        NOW.set(START.plusSeconds(300));
        login(user, PASSWORD, code).andExpect(status().isOk());
    }

    @Test
    void resendingInvalidatesTheOldCodeAndTheNewCodeExpiresOnTime() throws Exception {
        User user = createUser();
        login(user, PASSWORD, null).andExpect(status().isAccepted());
        login(user, PASSWORD, null).andExpect(status().isAccepted());
        String first = sentCode(0);
        String second = sentCode(1);
        assertThat(first).isNotEqualTo(second);
        login(user, PASSWORD, first).andExpect(status().isBadRequest());

        NOW.set(START.plusSeconds(600));
        login(user, PASSWORD, second).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Verification code is invalid or expired."));
        assertThat(users.findById(user.getId()).orElseThrow().isVerified()).isFalse();
    }

    @Test
    void recordsSmtpFailureAndStillCountsTheAttempt() throws Exception {
        User user = createUser();
        doThrow(new MailSendException("test failure")).when(smtp)
                .send(anyString(), any(String[].class), anyString(), anyString());
        login(user, PASSWORD, null).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value("Email delivery is temporarily unavailable."));

        Email email = emailHistory(user).getFirst();
        assertThat(email.getStatus()).isEqualTo(EmailStatus.FAILED);
        assertThat(email.getSentAt()).isNull();
        for (int attempt = 0; attempt < 4; attempt++) {
            login(user, PASSWORD, null).andExpect(status().isServiceUnavailable());
        }
        login(user, PASSWORD, null).andExpect(status().isTooManyRequests());
        assertThat(emailHistory(user)).hasSize(5);
    }

    @Test
    void onlyOneConcurrentSendCanUseTheFinalAttempt() throws Exception {
        User user = createUser();
        for (int attempt = 0; attempt < 4; attempt++) {
            login(user, PASSWORD, "000000").andExpect(status().isBadRequest());
        }
        try (var requests = Executors.newFixedThreadPool(2)) {
            var first = requests.submit(() -> login(user, PASSWORD, null).andReturn().getResponse().getStatus());
            var second = requests.submit(() -> login(user, PASSWORD, null).andReturn().getResponse().getStatus());
            assertThat(List.of(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(202, 429);
        }
        assertThat(sent).hasSize(1);
        assertThat(emailHistory(user)).hasSize(1);
    }

    @Test
    void sendsTemporaryBindingsInSubjectButKeepsThemOutOfHistory() {
        EmailTemplate template = new EmailTemplate();
        template.setSubject("Verification code {{verification_code}}");
        template.setBody("Hello {{name}}");
        templates.saveAndFlush(template);
        PreparedEmail prepared = emailService.prepare(template.getId(), "from@example.com",
                new String[]{"first@example.com", "second@example.com"}, Map.of("name", "An"),
                Map.of("verification_code", "045821"));
        emailService.send(prepared);

        assertThat(sent.getFirst().recipients()).containsExactly("first@example.com", "second@example.com");
        assertThat(sent.getFirst().subject()).isEqualTo("Verification code 045821");
        assertThat(sent.getFirst().body()).isEqualTo("Hello An");
        Email stored = emails.findById(prepared.id()).orElseThrow();
        assertThat(stored.getSubject()).isEqualTo("Verification code {{verification_code}}");
        assertThat(stored.getBindings()).containsOnlyKeys("name");
    }

    private User createUser() {
        User user = new User();
        user.setEmail("otp-" + UUID.randomUUID() + "@example.com");
        user.setRole(Role.USER);
        user.setPasswordHash(PASSWORD_HASH);
        return users.saveAndFlush(user);
    }

    private ResultActions login(User user, String password, String code) throws Exception {
        String otpField = code == null ? "" : ",\"otp\":\"" + code + "\"";
        String body = "{\"email\":\"" + user.getEmail() + "\",\"password\":\"" + password + "\"" + otpField + "}";
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private String sentCode(int index) {
        Matcher matcher = OTP.matcher(sent.get(index).body());
        assertThat(matcher.find()).isTrue();
        return matcher.group();
    }

    private String differentCode(String code) {
        return code.equals("000000") ? "000001" : "000000";
    }

    private List<Email> emailHistory(User user) {
        return emails.findAll().stream()
                .filter(email -> Arrays.asList(email.getRecipientEmails()).contains(user.getEmail()))
                .toList();
    }

    private static Clock mutableClock() {
        return new Clock() {
            @Override
            public ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(ZoneId zone) {
                return Clock.fixed(instant(), zone);
            }

            @Override
            public Instant instant() {
                return NOW.get();
            }
        };
    }

    private record SentEmail(List<String> recipients, String subject, String body) {
    }
}
