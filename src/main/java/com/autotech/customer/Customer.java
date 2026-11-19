package com.autotech.customer;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.Generated;

@Entity
@Table(name = "customer")
public class Customer {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "name", nullable = false, length = 200)
	private String name;

	@Column(name = "phone", length = 30)
	private String phone;

	@Column(name = "email", length = 254)
	private String email;

	@Column(name = "address", length = 300)
	private String address;

	@Generated
	@Column(name = "created_at", insertable = false, updatable = false)
	private Instant createdAt;

	@Version
	@Column(name = "version")
	private long version;

	protected Customer() {
	}

	public Customer(String name, String phone, String email, String address) {
		requireName(name);
		this.name = name;
		this.phone = phone;
		this.email = email;
		this.address = address;
	}

	// Validates before assigning, so a failed update leaves the customer unchanged.
	public void update(String name, String phone, String email, String address) {
		requireName(name);
		this.name = name;
		this.phone = phone;
		this.email = email;
		this.address = address;
	}

	private static void requireName(String name) {
		if (name == null || name.isBlank()) {
			throw new IllegalArgumentException("Customer name must not be blank");
		}
	}

	public Long getId() {
		return id;
	}

	public String getName() {
		return name;
	}

	public String getPhone() {
		return phone;
	}

	public String getEmail() {
		return email;
	}

	public String getAddress() {
		return address;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public long getVersion() {
		return version;
	}

}
