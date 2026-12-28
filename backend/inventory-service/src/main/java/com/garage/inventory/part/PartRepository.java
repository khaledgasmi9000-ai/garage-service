package com.garage.inventory.part;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

public interface PartRepository extends JpaRepository<Part, Long> {

	/** @param low only the parts to order, with the same rule as Part.isLow */
	@Query("""
			select p from Part p
			where locate(:text, lower(concat(p.reference, ' ', p.name))) > 0
			  and (:low = false
			       or (p.active = true and p.quantityOnHand - p.quantityReserved <= p.lowStockThreshold))
			order by p.name, p.id""")
	Page<Part> search(String text, boolean low, Pageable page);

	/** Always in id order, so that two simultaneous requests cannot block each other. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select p from Part p where p.id in :ids order by p.id")
	List<Part> lock(Collection<Long> ids);

	Optional<Part> findByReference(String reference);

}
