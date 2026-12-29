package com.garage.billing.shop;

import org.springframework.data.jpa.repository.JpaRepository;

interface ShopRepository extends JpaRepository<ShopDetails, Long> {
}
