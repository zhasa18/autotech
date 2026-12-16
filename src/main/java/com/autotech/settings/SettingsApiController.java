package com.autotech.settings;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * JSON API behind the React settings page. There is only ever one settings row, so it is
 * read with GET and replaced with PUT.
 */
@RestController
@RequestMapping("/api/settings")
public class SettingsApiController {

	private final ShopSettingsService settingsService;

	public SettingsApiController(ShopSettingsService settingsService) {
		this.settingsService = settingsService;
	}

	@GetMapping
	ShopSettingsForm show() {
		return settingsService.currentForm();
	}

	@PutMapping
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void save(@Valid @RequestBody ShopSettingsForm form) {
		settingsService.save(form);
	}

}
