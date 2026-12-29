package com.garage.billing.client;

import org.springframework.data.jpa.repository.JpaRepository;

interface ClientRepository extends JpaRepository<BillingClient, Long> {
}
