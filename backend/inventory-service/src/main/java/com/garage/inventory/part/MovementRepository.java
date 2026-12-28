package com.garage.inventory.part;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

interface MovementRepository extends JpaRepository<StockMovement, Long> {

	Page<StockMovement> findByPartIdOrderByIdDesc(long partId, Pageable page);

}
