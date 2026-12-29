package com.autotech.settings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.autotech.common.ClockConfig;
import com.autotech.common.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(SettingsApiController.class)
@Import({ SecurityConfig.class, ClockConfig.class })
class SettingsApiControllerTests {

	private final MockMvc mockMvc;

	@MockitoBean
	private ShopSettingsService settingsService;

	@Autowired
	SettingsApiControllerTests(MockMvc mockMvc) {
		this.mockMvc = mockMvc;
	}

	@Test
	void getReturnsTheSavedValues() throws Exception {
		var form = new ShopSettingsForm();
		form.setName("Sample Body Shop");
		given(settingsService.currentForm()).willReturn(form);

		mockMvc.perform(get("/api/settings").with(user("staff")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.name").value("Sample Body Shop"))
			.andExpect(jsonPath("$.tagline").doesNotExist());
	}

	@Test
	void validPutSavesAndAnswersNoContent() throws Exception {
		mockMvc
			.perform(put("/api/settings").with(user("staff"))
				.with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"name": "Sample Body Shop", "tagline": "Fixing things", "address": "", "phone": ""}"""))
			.andExpect(status().isNoContent());

		var captor = ArgumentCaptor.forClass(ShopSettingsForm.class);
		verify(settingsService).save(captor.capture());
		assertThat(captor.getValue().getName()).isEqualTo("Sample Body Shop");
		assertThat(captor.getValue().getTagline()).isEqualTo("Fixing things");
	}

	@Test
	void blankNameIsReportedAndNothingIsSaved() throws Exception {
		mockMvc
			.perform(put("/api/settings").with(user("staff"))
				.with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\": \"  \"}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.name").exists());
		verifyNoInteractions(settingsService);
	}

	@Test
	void unauthenticatedRequestIsUnauthorized() throws Exception {
		mockMvc.perform(get("/api/settings")).andExpect(status().isUnauthorized());
	}

	@Test
	void putWithoutCsrfTokenIsForbidden() throws Exception {
		mockMvc
			.perform(put("/api/settings").with(user("staff"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\": \"Sample Body Shop\"}"))
			.andExpect(status().isForbidden());
		verifyNoInteractions(settingsService);
	}

}
