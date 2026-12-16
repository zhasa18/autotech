package com.autotech;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class DevLoginTests {

	private final MockMvc mockMvc;

	// Read from config rather than hard-coded: an environment variable such as
	// SPRING_SECURITY_USER_PASSWORD overrides the dev profile value on some machines.
	private final String username;

	private final String password;

	@Autowired
	DevLoginTests(MockMvc mockMvc, @Value("${spring.security.user.name}") String username,
			@Value("${spring.security.user.password}") String password) {
		this.mockMvc = mockMvc;
		this.username = username;
		this.password = password;
	}

	@Test
	void configuredDevUserCanLogIn() throws Exception {
		mockMvc.perform(formLogin("/api/login").user(username).password(password))
			.andExpect(status().isNoContent())
			.andExpect(authenticated().withUsername(username));
	}

	@Test
	void wrongPasswordIsRejectedWithUnauthorizedInsteadOfARedirect() throws Exception {
		mockMvc.perform(formLogin("/api/login").user(username).password(password + "-wrong"))
			.andExpect(status().isUnauthorized())
			.andExpect(unauthenticated());
	}

	@Test
	void apiRequestWithoutLoginIsUnauthorized() throws Exception {
		mockMvc.perform(get("/api/invoices")).andExpect(status().isUnauthorized());
	}

	@Test
	void signedInUserCanReachTheApi() throws Exception {
		mockMvc.perform(get("/api/invoices").with(user(username))).andExpect(status().isOk());
	}

}
