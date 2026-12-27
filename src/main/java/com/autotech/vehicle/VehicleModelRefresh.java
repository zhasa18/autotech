package com.autotech.vehicle;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Remembers when the stored models were last brought up to date. There is only one row.
 */
@Entity
@Table(name = "vehicle_model_refresh")
public class VehicleModelRefresh {

	static final int ONLY_ID = 1;

	@Id
	private Integer id = ONLY_ID;

	@Column(name = "refreshed_at", nullable = false)
	private Instant refreshedAt;

	protected VehicleModelRefresh() {
	}

	public VehicleModelRefresh(Instant refreshedAt) {
		this.refreshedAt = refreshedAt;
	}

	public Instant getRefreshedAt() {
		return refreshedAt;
	}

}
