package com.garage.billing.invoice;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface InvoiceRepository extends JpaRepository<Invoice, Long> {

	/** @param total tax included */
	record Amount(Instant issuedAt, BigDecimal total) {
	}

	/**
	 * @param key prepared by Search.key, like the columns compared with it
	 * @param customerId null for every client
	 */
	@Query("""
			select i from Invoice i
			where i.issuedAt between :from and :to
			  and (:customerId is null or i.customerId = :customerId)
			  and (locate(:key, replace(lower(i.number), '-', '')) > 0
			       or locate(:key, replace(replace(replace(lower(i.customerName), ' ', ''), '-', ''), 'tu', '')) > 0
			       or exists (select r.id from BilledRepair r where r.invoice = i
			                  and (locate(:key, replace(lower(r.orderNumber), '-', '')) > 0
			                       or locate(:key, replace(replace(replace(lower(r.plateNumber), ' ', ''), '-', ''), 'tu', '')) > 0)))
			order by i.id desc""")
	Page<Invoice> search(Long customerId, String key, Instant from, Instant to, Pageable page);

	@Query("select i.issuedAt, i.total from Invoice i where i.issuedAt >= :from")
	List<Amount> amountsSince(Instant from);

}
