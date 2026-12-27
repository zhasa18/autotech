package com.autotech.vehicle;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface VehicleModelRepository extends JpaRepository<VehicleModel, Long> {

	@Query("select model.name from VehicleModel model where model.make = ?1 and model.modelYear = ?2")
	List<String> findNames(String make, int modelYear);

	@Query("select distinct model.name from VehicleModel model where model.make = ?1")
	List<String> findNames(String make);

}
