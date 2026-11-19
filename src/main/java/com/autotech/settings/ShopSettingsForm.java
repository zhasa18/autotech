package com.autotech.settings;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Form-backing object for the settings page. Mutable so a rejected submission can be
 * redisplayed with what the user typed.
 */
public class ShopSettingsForm {

	@NotBlank
	@Size(max = 200)
	private String name;

	@Size(max = 200)
	private String tagline;

	@Size(max = 300)
	private String address;

	@Size(max = 30)
	private String phone;

	public ShopSettingsForm() {
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public String getTagline() {
		return tagline;
	}

	public void setTagline(String tagline) {
		this.tagline = tagline;
	}

	public String getAddress() {
		return address;
	}

	public void setAddress(String address) {
		this.address = address;
	}

	public String getPhone() {
		return phone;
	}

	public void setPhone(String phone) {
		this.phone = phone;
	}

}
