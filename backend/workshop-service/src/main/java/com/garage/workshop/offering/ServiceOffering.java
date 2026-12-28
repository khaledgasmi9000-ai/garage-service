package com.garage.workshop.offering;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;

/** A fixed-price service. The price includes tax. */
@Entity
public class ServiceOffering {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	private String name;
	private String description;
	private BigDecimal price;
	private boolean active;

	@ElementCollection
	@CollectionTable(name = "service_offering_part", joinColumns = @JoinColumn(name = "service_offering_id"))
	@OrderColumn(name = "position")
	private List<ServicePart> parts = new ArrayList<>();

	protected ServiceOffering() {
	}

	void update(String name, String description, BigDecimal price, boolean active, List<ServicePart> parts) {
		this.name = name;
		this.description = description;
		this.price = price;
		this.active = active;
		this.parts.clear();
		this.parts.addAll(parts);
	}

	public Long id() {
		return id;
	}

	public String name() {
		return name;
	}

	public String description() {
		return description;
	}

	public BigDecimal price() {
		return price;
	}

	public boolean active() {
		return active;
	}

	public List<ServicePart> parts() {
		return parts;
	}

}
