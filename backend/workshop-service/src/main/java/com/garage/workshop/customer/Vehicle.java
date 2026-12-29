package com.garage.workshop.customer;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

@Entity
public class Vehicle {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	@ManyToOne(fetch = FetchType.LAZY)
	private Customer customer;
	private String plateNumber;
	private String make;
	private String model;
	private Integer mileage;

	protected Vehicle() {
	}

	public Vehicle(String plateNumber, String make, String model) {
		this.plateNumber = plateNumber;
		this.make = make;
		this.model = model;
	}

	/** At each visit: the car may have been sold since the last one. */
	public void arrive(Customer owner, Integer mileage) {
		customer = owner;
		if (mileage != null) {
			this.mileage = mileage;
		}
	}

	public Long id() {
		return id;
	}

	public Customer customer() {
		return customer;
	}

	public String plateNumber() {
		return plateNumber;
	}

	public String make() {
		return make;
	}

	public String model() {
		return model;
	}

	public String label() {
		return make + " " + model;
	}

	public Integer mileage() {
		return mileage;
	}

}
