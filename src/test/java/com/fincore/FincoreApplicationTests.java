package com.fincore;

import com.fincore.user.entity.User;
import com.fincore.user.enums.Role;
import com.fincore.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "fincore.email-verification.enabled=false")
@AutoConfigureMockMvc
class FincoreApplicationTests {

	@Autowired
	private MockMvc mvc;

	@Autowired
	private UserRepository users;

	@Test
	@Transactional
	void allowsPasswordLoginWhenEmailVerificationIsDisabled() throws Exception {
		User user = new User();
		user.setEmail("login-" + UUID.randomUUID() + "@example.com");
		user.setRole(Role.USER);
		user.setPasswordHash(new BCryptPasswordEncoder().encode("test-password"));
		users.saveAndFlush(user);

		mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"%s","password":"test-password"}
								""".formatted(user.getEmail())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.accessToken").isString());
	}

}
