package com.garage.workshop.offering;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.garage.workshop.common.PageResult;
import com.garage.workshop.common.Paging;
import com.garage.workshop.common.Problem;
import com.garage.workshop.stock.PartCatalog;

@Service
@Transactional(readOnly = true)
public class OfferingService {

	record PublicOffering(long id, String name, String description, BigDecimal price) {
	}

	record OfferingView(long id, String name, String description, BigDecimal price, boolean active,
			List<ServicePart> parts) {

		static OfferingView of(ServiceOffering o) {
			return new OfferingView(o.id(), o.name(), o.description(), o.price(), o.active(), List.copyOf(o.parts()));
		}

	}

	private final OfferingRepository offerings;
	private final PartCatalog catalog;

	OfferingService(OfferingRepository offerings, PartCatalog catalog) {
		this.offerings = offerings;
		this.catalog = catalog;
	}

	List<PublicOffering> bookable() {
		return offerings.findByActiveTrueOrderById().stream()
			.map(o -> new PublicOffering(o.id(), o.name(), o.description(), o.price()))
			.toList();
	}

	PageResult<OfferingView> list(Paging paging) {
		return PageResult.of(offerings.findAll(paging.request().withSort(Sort.by("id"))), OfferingView::of);
	}

	@Transactional
	OfferingView save(Long id, OfferingInput input) {
		var offering = id == null ? new ServiceOffering() : offerings.findById(id).orElseThrow(Problem::notFound);
		var parts = (input.parts() == null ? List.<OfferingInput.PartInput>of() : input.parts()).stream()
			.map(p -> new ServicePart(p.partId(), catalog.part(p.partId()).name(), p.quantity()))
			.toList();
		offering.update(input.name().trim(), input.description() == null ? "" : input.description().trim(),
				input.price(), !Boolean.FALSE.equals(input.active()), parts);
		return OfferingView.of(offerings.save(offering));
	}

	/** A service the client may book. */
	public ServiceOffering bookable(long id) {
		return offerings.findById(id)
			.filter(ServiceOffering::active)
			.orElseThrow(() -> Problem.invalid("This service is not available."));
	}

	/** Includes the inactive ones: a service may be withdrawn after it was booked. */
	public List<ServiceOffering> withIds(Collection<Long> ids) {
		return offerings.findAllById(ids);
	}

}
