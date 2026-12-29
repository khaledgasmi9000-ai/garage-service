package com.garage.workshop.customer;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface VehicleRepository extends JpaRepository<Vehicle, Long> {

	/** To recognise a company car before its check-in. */
	@Query("select v from Vehicle v where v.plateNumber in :plates and v.customer.companyName is not null")
	List<Vehicle> ofCompanies(Collection<String> plates);

	Optional<Vehicle> findByPlateNumber(String plateNumber);

}
