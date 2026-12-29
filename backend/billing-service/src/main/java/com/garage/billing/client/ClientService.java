package com.garage.billing.client;

import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.garage.billing.common.Problem;

@Service
@Transactional(readOnly = true)
public class ClientService {

	/** Content of the event client.updated. Without tax number and address, the client is an individual. */
	public record ClientUpdated(long customerId, String name, String contactName, String email, String phone,
			String taxNumber, String address) {
	}

	private final ClientRepository clients;

	ClientService(ClientRepository clients) {
		this.clients = clients;
	}

	public Optional<BillingClient> find(long customerId) {
		return clients.findById(customerId);
	}

	/** Empty for an individual, even one that was a company. */
	public Optional<BillingClient> company(long customerId) {
		return find(customerId).filter(BillingClient::isCompany);
	}

	@Transactional
	public void update(ClientUpdated client) {
		var row = clients.findById(client.customerId()).orElseGet(() -> new BillingClient(client.customerId()));
		row.update(client);
		clients.save(row);
	}

	/** Applies to the repairs finished from now on. Those already waiting stay on the monthly invoice. */
	@Transactional
	BillingMode change(long customerId, BillingMode mode) {
		company(customerId).orElseThrow(Problem::notFound).bill(mode);
		return mode;
	}

}
