package com.garage.workshop.customer;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;

@Entity
public class Customer {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	private String fullName;
	private String email;
	private String phone;

	@OneToMany(mappedBy = "customer")
	@OrderBy("id")
	private List<Vehicle> vehicles = new ArrayList<>();

	protected Customer() {
	}

	public Customer(String fullName, String email, String phone) {
		this.fullName = fullName;
		this.email = email;
		this.phone = phone;
	}

	public void update(String fullName, String email, String phone) {
		this.fullName = fullName;
		this.email = email;
		this.phone = phone;
	}

	public Long id() {
		return id;
	}

	public String fullName() {
		return fullName;
	}

	public String email() {
		return email;
	}

	public String phone() {
		return phone;
	}

	public List<Vehicle> vehicles() {
		return vehicles;
	}

}
