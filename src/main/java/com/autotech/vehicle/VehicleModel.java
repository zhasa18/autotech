package com.autotech.vehicle;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * A model a make sold in the US in one model year, offered on the invoice form. The year
 * is null for models vPIC lists without one, which are mostly from before 1996.
 */
@Entity
@Table(name = "vehicle_model")
public class VehicleModel {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "make", nullable = false, length = 50)
	private String make;

	@Column(name = "name", nullable = false, length = 100)
	private String name;

	@Column(name = "model_year")
	private Integer modelYear;

	protected VehicleModel() {
	}

	public VehicleModel(String make, String name, Integer modelYear) {
		this.make = make;
		this.name = name;
		this.modelYear = modelYear;
	}

	public String getMake() {
		return make;
	}

	public String getName() {
		return name;
	}

	public Integer getModelYear() {
		return modelYear;
	}

}
