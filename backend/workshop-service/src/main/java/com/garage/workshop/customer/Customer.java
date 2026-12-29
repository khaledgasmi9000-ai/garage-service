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
	/** Null for an individual. For a company, the fields above are those of its contact. */
	private String companyName;
	private String taxNumber;
	private String address;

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

	/** Every account of the company then sees the whole history of this customer. */
	public void describeCompany(String companyName, String taxNumber, String address) {
		this.companyName = companyName;
		this.taxNumber = taxNumber;
		this.address = address;
	}

	public boolean isCompany() {
		return companyName != null;
	}

	/** For lists and invoices. */
	public String name() {
		return isCompany() ? companyName : fullName;
	}

	public String taxNumber() {
		return taxNumber;
	}

	public String address() {
		return address;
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
