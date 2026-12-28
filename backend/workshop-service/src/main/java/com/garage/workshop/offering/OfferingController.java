package com.garage.workshop.offering;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.garage.workshop.common.PageResult;
import com.garage.workshop.common.Paging;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;

@RestController
class OfferingController {

	private final OfferingService offerings;

	OfferingController(OfferingService offerings) {
		this.offerings = offerings;
	}

	@Operation(tags = "Client site", summary = "Fixed-price services with their prices")
	@GetMapping("/api/public/services")
	List<OfferingService.PublicOffering> bookable() {
		return offerings.bookable();
	}

	@Operation(tags = "Services", summary = "Fixed-price services, including inactive ones")
	@GetMapping("/api/workshop/services")
	@PreAuthorize("hasRole('MANAGER')")
	PageResult<OfferingService.OfferingView> list(Paging paging) {
		return offerings.list(paging);
	}

	@Operation(tags = "Services", summary = "Create a service with its parts")
	@PostMapping("/api/workshop/services")
	@PreAuthorize("hasRole('MANAGER')")
	@ResponseStatus(HttpStatus.CREATED)
	OfferingService.OfferingView create(@Valid @RequestBody OfferingInput input) {
		return offerings.save(null, input);
	}

	@Operation(tags = "Services", summary = "Change or deactivate a service")
	@PutMapping("/api/workshop/services/{id}")
	@PreAuthorize("hasRole('MANAGER')")
	OfferingService.OfferingView change(@PathVariable long id, @Valid @RequestBody OfferingInput input) {
		return offerings.save(id, input);
	}

}
