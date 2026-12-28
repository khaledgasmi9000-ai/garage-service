package com.garage.workshop.offering;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

interface OfferingRepository extends JpaRepository<ServiceOffering, Long> {

	List<ServiceOffering> findByActiveTrueOrderById();

}
