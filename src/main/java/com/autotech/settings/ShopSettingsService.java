package com.autotech.settings;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ShopSettingsService {

	private final ShopSettingsRepository repository;

	public ShopSettingsService(ShopSettingsRepository repository) {
		this.repository = repository;
	}

	@Transactional(readOnly = true)
	public ShopSettingsView current() {
		return repository.findById(ShopSettings.SINGLE_ROW_ID)
			.map(row -> new ShopSettingsView(row.getName(), row.getTagline(), row.getAddress(), row.getPhone()))
			.orElseGet(ShopSettingsView::empty);
	}

	@Transactional(readOnly = true)
	public ShopSettingsForm currentForm() {
		var view = current();
		var form = new ShopSettingsForm();
		form.setName(view.name());
		form.setTagline(view.tagline());
		form.setAddress(view.address());
		form.setPhone(view.phone());
		return form;
	}

	@Transactional
	public void save(ShopSettingsForm form) {
		var name = blankToNull(form.getName());
		var tagline = blankToNull(form.getTagline());
		var address = blankToNull(form.getAddress());
		var phone = blankToNull(form.getPhone());
		repository.findById(ShopSettings.SINGLE_ROW_ID)
			.ifPresentOrElse(row -> row.update(name, tagline, address, phone),
					() -> repository.save(new ShopSettings(name, tagline, address, phone)));
	}

	private static String blankToNull(String value) {
		if (value == null || value.isBlank()) {
			return null;
		}
		return value.strip();
	}

}
