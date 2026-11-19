package com.autotech.common;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(LoginController.class)
@Import(SecurityConfig.class)
class LoginPageTests {

	private final MockMvc mockMvc;

	@Autowired
	LoginPageTests(MockMvc mockMvc) {
		this.mockMvc = mockMvc;
	}

	@Test
	void loginPageIsShownWithoutAuthenticationAndHasCsrfTokenAndPasswordToggle() throws Exception {
		mockMvc.perform(get("/login"))
			.andExpect(status().isOk())
			.andExpect(view().name("login"))
			.andExpect(content().string(containsString("name=\"_csrf\"")))
			.andExpect(content().string(containsString("id=\"toggle-password\"")))
			.andExpect(content().string(containsString("type=\"password\"")));
	}

	@Test
	void errorParameterShowsIncorrectCredentialsMessage() throws Exception {
		mockMvc.perform(get("/login").param("error", ""))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Incorrect username or password.")));
	}

	@Test
	void logoutParameterShowsSignedOutMessage() throws Exception {
		mockMvc.perform(get("/login").param("logout", ""))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("You have been signed out.")));
	}

}
