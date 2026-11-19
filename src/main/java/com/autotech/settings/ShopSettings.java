package com.autotech.settings;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * The shop's details for printed invoices. The table holds at most one row, so the id is
 * fixed rather than generated.
 */
@Entity
@Table(name = "shop_settings")
public class ShopSettings {

	static final short SINGLE_ROW_ID = 1;

	@Id
	private Short id;

	@Column(name = "name", length = 200)
	private String name;

	@Column(name = "tagline", length = 200)
	private String tagline;

	@Column(name = "address", length = 300)
	private String address;

	@Column(name = "phone", length = 30)
	private String phone;

	// Null until first insert, so Spring Data's save() persists a new row; a primitive
	// would make it merge the assigned id instead.
	@Version
	@Column(name = "version")
	private Long version;

	protected ShopSettings() {
	}

	public ShopSettings(String name, String tagline, String address, String phone) {
		this.id = SINGLE_ROW_ID;
		update(name, tagline, address, phone);
	}

	public void update(String name, String tagline, String address, String phone) {
		this.name = name;
		this.tagline = tagline;
		this.address = address;
		this.phone = phone;
	}

	public Short getId() {
		return id;
	}

	public String getName() {
		return name;
	}

	public String getTagline() {
		return tagline;
	}

	public String getAddress() {
		return address;
	}

	public String getPhone() {
		return phone;
	}

	public Long getVersion() {
		return version;
	}

}
