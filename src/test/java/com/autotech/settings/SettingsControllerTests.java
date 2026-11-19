package com.autotech.settings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import com.autotech.common.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(SettingsController.class)
@Import(SecurityConfig.class)
class SettingsControllerTests {

	private final MockMvc mockMvc;

	@MockitoBean
	private ShopSettingsService settingsService;

	@Autowired
	SettingsControllerTests(MockMvc mockMvc) {
		this.mockMvc = mockMvc;
	}

	@Test
	void getRendersTheFormWithSavedValues() throws Exception {
		var form = new ShopSettingsForm();
		form.setName("Sample Body Shop");
		given(settingsService.currentForm()).willReturn(form);

		mockMvc.perform(get("/settings").with(user("staff")))
			.andExpect(status().isOk())
			.andExpect(view().name("settings/form"))
			.andExpect(content().string(containsString("Shop settings")))
			.andExpect(content().string(containsString("value=\"Sample Body Shop\"")))
			.andExpect(content().string(not(containsString("Settings saved."))));
	}

	@Test
	void validPostSavesAndRedirectsToSavedPage() throws Exception {
		mockMvc
			.perform(post("/settings").with(user("staff"))
				.with(csrf())
				.param("name", "Sample Body Shop")
				.param("phone", "(555) 555-0100"))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/settings?saved"));

		var captor = ArgumentCaptor.forClass(ShopSettingsForm.class);
		verify(settingsService).save(captor.capture());
		assertThat(captor.getValue().getName()).isEqualTo("Sample Body Shop");
		assertThat(captor.getValue().getPhone()).isEqualTo("(555) 555-0100");
	}

	@Test
	void blankNameShowsFieldErrorAndSavesNothing() throws Exception {
		mockMvc.perform(post("/settings").with(user("staff")).with(csrf()).param("name", " "))
			.andExpect(status().isOk())
			.andExpect(view().name("settings/form"))
			.andExpect(model().attributeHasFieldErrors("shopSettingsForm", "name"))
			.andExpect(content().string(containsString("aria-invalid=\"true\"")))
			.andExpect(content().string(containsString("role=\"alert\"")));

		verifyNoMoreInteractions(settingsService);
	}

	@Test
	void savedParameterShowsConfirmationBanner() throws Exception {
		given(settingsService.currentForm()).willReturn(new ShopSettingsForm());

		mockMvc.perform(get("/settings?saved").with(user("staff")))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Settings saved.")));
	}

	@Test
	void unauthenticatedRequestRedirectsToLogin() throws Exception {
		mockMvc.perform(get("/settings").accept(MediaType.TEXT_HTML))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/login"));
	}

	@Test
	void postWithoutCsrfTokenIsForbidden() throws Exception {
		mockMvc.perform(post("/settings").with(user("staff")).param("name", "Sample Body Shop"))
			.andExpect(status().isForbidden());

		verifyNoMoreInteractions(settingsService);
	}

}
