package com.autotech.settings;

import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/settings")
public class SettingsController {

	private static final String FORM_VIEW = "settings/form";

	private final ShopSettingsService settingsService;

	public SettingsController(ShopSettingsService settingsService) {
		this.settingsService = settingsService;
	}

	@GetMapping
	String show(Model model) {
		model.addAttribute("shopSettingsForm", settingsService.currentForm());
		return FORM_VIEW;
	}

	@PostMapping
	String save(@Valid @ModelAttribute("shopSettingsForm") ShopSettingsForm form, BindingResult result) {
		if (result.hasErrors()) {
			return FORM_VIEW;
		}
		settingsService.save(form);
		return "redirect:/settings?saved";
	}

}
