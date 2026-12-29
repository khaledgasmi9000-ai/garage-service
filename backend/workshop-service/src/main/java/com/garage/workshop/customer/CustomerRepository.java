package com.garage.workshop.customer;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

	@Query("""
			select c from Customer c
			where locate(:text, lower(concat(c.fullName, ' ', c.email, ' ', c.phone, ' ',
			                             coalesce(c.companyName, ''), ' ', coalesce(c.taxNumber, '')))) > 0
			   or exists (select v from Vehicle v
			              where v.customer = c and locate(:text, lower(v.plateNumber)) > 0)
			order by coalesce(c.companyName, c.fullName), c.id""")
	Page<Customer> search(String text, Pageable page);

}
