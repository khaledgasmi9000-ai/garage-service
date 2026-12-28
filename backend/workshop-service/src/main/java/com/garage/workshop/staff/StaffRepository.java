package com.garage.workshop.staff;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

interface StaffRepository extends JpaRepository<StaffMember, Long> {

	Optional<StaffMember> findByKeycloakId(String keycloakId);

	Optional<StaffMember> findByUsername(String username);

	List<StaffMember> findByRoleOrderByFullName(StaffRole role);

}
