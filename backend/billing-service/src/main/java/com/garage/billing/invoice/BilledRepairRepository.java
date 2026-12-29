package com.garage.billing.invoice;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface BilledRepairRepository extends JpaRepository<BilledRepair, Long> {

	Optional<BilledRepair> findByRepairOrderId(long repairOrderId);

	@Query("""
			select r from BilledRepair r where r.invoice is null and r.completedAt < :end
			order by r.customerId, r.completedAt, r.id""")
	List<BilledRepair> waitingBefore(Instant end);

}
