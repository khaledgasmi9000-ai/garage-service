package com.garage.workshop.invoice;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface InvoiceRepository extends JpaRepository<Invoice, Long> {

	/** @param key prepared by Search.key, like the columns compared with it */
	@Query("""
			select i from Invoice i
			where i.issuedAt between :from and :to
			  and (locate(:key, replace(lower(i.number), '-', '')) > 0
			       or locate(:key, replace(replace(replace(lower(i.customerName), ' ', ''), '-', ''), 'tu', '')) > 0
			       or locate(:key, replace(replace(replace(lower(i.plateNumber), ' ', ''), '-', ''), 'tu', '')) > 0)
			order by i.id desc""")
	Page<Invoice> search(String key, Instant from, Instant to, Pageable page);

	@Query("select i.issuedAt, i.total from Invoice i where i.issuedAt >= :from")
	List<InvoiceService.Amount> amountsSince(Instant from);

	Optional<Invoice> findByRepairOrderId(long repairOrderId);

}
