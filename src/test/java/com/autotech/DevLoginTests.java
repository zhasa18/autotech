package com.autotech;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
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
		mockMvc.perform(formLogin().user(username).password(password))
			.andExpect(authenticated().withUsername(username));
	}

	@Test
	void wrongPasswordIsRejected() throws Exception {
		mockMvc.perform(formLogin().user(username).password(password + "-wrong")).andExpect(unauthenticated());
	}

	@Test
	void wrongPasswordRedirectsBackToLoginPageWithError() throws Exception {
		mockMvc.perform(formLogin("/login").user(username).password(password + "-wrong"))
			.andExpect(redirectedUrl("/login?error"));
	}

	@Test
	void stylesheetIsReachableWithoutLogin() throws Exception {
		mockMvc.perform(get("/css/app.css")).andExpect(status().isOk());
	}

	@Test
	void browserRequestWithoutLoginIsRedirectedToLoginPage() throws Exception {
		mockMvc.perform(get("/invoices").accept(MediaType.TEXT_HTML)).andExpect(redirectedUrl("/login"));
	}

}
