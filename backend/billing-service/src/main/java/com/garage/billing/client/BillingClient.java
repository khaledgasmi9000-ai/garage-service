package com.garage.billing.client;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;

/** A company, as Workshop last described it, and how it wants its invoices. */
@Entity
public class BillingClient {

	@Id
	private Long customerId;
	private String name;
	private String contactName;
	private String email;
	private String phone;
	private String taxNumber;
	private String address;
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	private BillingMode mode = BillingMode.PER_REPAIR;

	protected BillingClient() {
	}

	BillingClient(long customerId) {
		this.customerId = customerId;
	}

	void update(ClientService.ClientUpdated client) {
		name = client.name();
		contactName = client.contactName();
		email = client.email();
		phone = client.phone();
		taxNumber = client.taxNumber();
		address = client.address();
		if (!isCompany()) {
			mode = BillingMode.PER_REPAIR;
		}
	}

	void bill(BillingMode newMode) {
		mode = newMode;
	}

	/** The row stays when a client is an individual again: repairs may still wait for their monthly invoice. */
	public boolean isCompany() {
		return taxNumber != null;
	}

	public Long customerId() {
		return customerId;
	}

	public String name() {
		return name;
	}

	public String contactName() {
		return contactName;
	}

	public String email() {
		return email;
	}

	public String phone() {
		return phone;
	}

	public String taxNumber() {
		return taxNumber;
	}

	public String address() {
		return address;
	}

	public BillingMode mode() {
		return mode;
	}

}
