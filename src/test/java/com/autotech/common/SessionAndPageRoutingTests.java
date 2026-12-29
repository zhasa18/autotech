package com.autotech.common;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest({ SessionController.class, SpaController.class })
@Import({ SecurityConfig.class, ClockConfig.class })
class SessionAndPageRoutingTests {

	private final MockMvc mockMvc;

	@Autowired
	SessionAndPageRoutingTests(MockMvc mockMvc) {
		this.mockMvc = mockMvc;
	}

	@Test
	void sessionNamesTheSignedInUser() throws Exception {
		mockMvc.perform(get("/api/session").with(user("staff")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.username").value("staff"));
	}

	@Test
	void sessionWithoutLoginIsUnauthorized() throws Exception {
		mockMvc.perform(get("/api/session")).andExpect(status().isUnauthorized());
	}

	@Test
	void logoutAnswersNoContent() throws Exception {
		mockMvc.perform(post("/api/logout").with(user("staff")).with(csrf())).andExpect(status().isNoContent());
	}

	// The React app handles these routes itself, including showing the sign-in screen,
	// so they load index.html even without a session.
	@ParameterizedTest
	@ValueSource(strings = { "/", "/login", "/settings", "/invoices", "/invoices/new", "/invoices/42",
			"/invoices/42/edit", "/invoices/42/print" })
	void pageRoutesServeTheReactApp(String path) throws Exception {
		mockMvc.perform(get(path)).andExpect(status().isOk()).andExpect(forwardedUrl("/index.html"));
	}

}
