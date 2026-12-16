package com.autotech.settings;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Read-only shop details for the API. Any field may be null when nothing is saved yet.
 */
public record ShopSettingsView(String name, String tagline, String address, String phone) {

	public static ShopSettingsView empty() {
		return new ShopSettingsView(null, null, null, null);
	}

	@JsonProperty
	public boolean configured() {
		return name != null && !name.isBlank();
	}

}
