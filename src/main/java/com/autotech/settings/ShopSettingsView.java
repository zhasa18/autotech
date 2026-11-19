package com.autotech.settings;

/**
 * Read-only shop details for templates. Any field may be null when nothing is saved yet.
 */
public record ShopSettingsView(String name, String tagline, String address, String phone) {

	public static ShopSettingsView empty() {
		return new ShopSettingsView(null, null, null, null);
	}

	public boolean configured() {
		return name != null && !name.isBlank();
	}

}
