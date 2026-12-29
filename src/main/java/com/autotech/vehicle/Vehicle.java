package com.autotech.vehicle;

import java.time.Instant;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.autotech.customer.Customer;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.Generated;

@Entity
@Table(name = "vehicle")
public class Vehicle {

	private static final int VIN_LENGTH = 17;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "customer_id", nullable = false)
	private Customer customer;

	@Column(name = "model_year")
	private Integer modelYear;

	@Column(name = "make", length = 50)
	private String make;

	@Column(name = "model", length = 50)
	private String model;

	@Column(name = "trim_level", length = 50)
	private String trim;

	@Column(name = "plate", length = 15)
	private String plate;

	@Column(name = "vin", length = 17)
	private String vin;

	@Generated
	@Column(name = "created_at", insertable = false, updatable = false)
	private Instant createdAt;

	@Version
	@Column(name = "version")
	private long version;

	protected Vehicle() {
	}

	public Vehicle(Customer customer, Integer modelYear, String make, String model, String trim, String plate,
			String vin) {
		this.customer = Objects.requireNonNull(customer, "customer");
		requireValidVin(vin);
		this.modelYear = modelYear;
		this.make = make;
		this.model = model;
		this.trim = trim;
		this.plate = plate;
		this.vin = vin;
	}

	// Validates before assigning, so a failed update leaves the vehicle unchanged.
	public void update(Integer modelYear, String make, String model, String trim, String plate, String vin) {
		requireValidVin(vin);
		this.modelYear = modelYear;
		this.make = make;
		this.model = model;
		this.trim = trim;
		this.plate = plate;
		this.vin = vin;
	}

	private static void requireValidVin(String vin) {
		if (vin != null && vin.length() != VIN_LENGTH) {
			throw new IllegalArgumentException("VIN must be exactly " + VIN_LENGTH + " characters");
		}
	}

	/**
	 * A short name such as "2015 Honda Accord EX", or null when all parts are unknown.
	 */
	public static String describe(Integer modelYear, String make, String model, String trim) {
		var description = Stream.of(modelYear, make, model, trim)
			.filter(Objects::nonNull)
			.map(Object::toString)
			.collect(Collectors.joining(" "));
		return description.isEmpty() ? null : description;
	}

	public Long getId() {
		return id;
	}

	public Customer getCustomer() {
		return customer;
	}

	public Integer getModelYear() {
		return modelYear;
	}

	public String getMake() {
		return make;
	}

	public String getModel() {
		return model;
	}

	public String getTrim() {
		return trim;
	}

	public String getPlate() {
		return plate;
	}

	public String getVin() {
		return vin;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public long getVersion() {
		return version;
	}

}
