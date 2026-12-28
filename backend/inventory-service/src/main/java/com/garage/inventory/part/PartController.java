package com.garage.inventory.part;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.garage.inventory.common.PageResult;
import com.garage.inventory.common.Paging;
import com.garage.inventory.common.Problem;
import com.garage.inventory.part.PartService.PartInput;
import com.garage.inventory.part.PartService.PartView;
import com.garage.inventory.reservation.ReservationService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@Tag(name = "Parts")
@RestController
@RequestMapping("/api/inventory/parts")
class PartController {

	private static final String QUANTITY = "Enter a whole number above zero.";
	private static final String ADJUSTMENT = "Enter a quantity and a reason.";

	record Receipt(
			@NotNull(message = QUANTITY) @Positive(message = QUANTITY) @Max(value = 100_000, message = "This quantity is too high.") Integer quantity,
			@Size(max = 255, message = "The reason is too long.") String reason) {
	}

	record Adjustment(
			@NotNull(message = ADJUSTMENT) @Min(value = -100_000, message = "This quantity is too low.") @Max(value = 100_000, message = "This quantity is too high.") Integer quantity,
			@NotBlank(message = ADJUSTMENT) @Size(max = 255, message = "The reason is too long.") String reason) {
	}

	private final PartService parts;
	private final ReservationService reservations;

	PartController(PartService parts, ReservationService reservations) {
		this.parts = parts;
		this.reservations = reservations;
	}

	@Operation(summary = "Search the parts, with their available stock", description = "`low` keeps the parts to order.")
	@GetMapping
	PageResult<PartView> list(@RequestParam(defaultValue = "") String search,
			@RequestParam(defaultValue = "false") boolean low, Paging paging) {
		return parts.list(search, low, paging);
	}

	@Operation(summary = "One part")
	@GetMapping("/{id}")
	PartView one(@PathVariable long id) {
		return parts.one(id);
	}

	@Operation(summary = "Create a part")
	@PostMapping
	@PreAuthorize("hasRole('MANAGER')")
	@ResponseStatus(HttpStatus.CREATED)
	PartView create(@Valid @RequestBody PartInput input) {
		return parts.save(null, input);
	}

	@Operation(summary = "Change or deactivate a part")
	@PutMapping("/{id}")
	@PreAuthorize("hasRole('MANAGER')")
	PartView change(@PathVariable long id, @Valid @RequestBody PartInput input) {
		return parts.save(id, input);
	}

	@Operation(summary = "Record received stock")
	@PostMapping("/{id}/receipts")
	@PreAuthorize("hasRole('MANAGER')")
	PartView receive(@PathVariable long id, @Valid @RequestBody Receipt body, JwtAuthenticationToken token) {
		parts.receive(id, body.quantity(), body.reason(), name(token));
		reservations.retryPending();
		return parts.one(id);
	}

	@Operation(summary = "Correct the stock, with a reason")
	@PostMapping("/{id}/adjustments")
	@PreAuthorize("hasRole('MANAGER')")
	PartView adjust(@PathVariable long id, @Valid @RequestBody Adjustment body, JwtAuthenticationToken token) {
		if (body.quantity() == 0) {
			throw Problem.invalid(ADJUSTMENT);
		}
		parts.adjust(id, body.quantity(), body.reason(), name(token));
		reservations.retryPending();
		return parts.one(id);
	}

	@Operation(summary = "Stock history")
	@GetMapping("/{id}/movements")
	@PreAuthorize("hasRole('MANAGER')")
	PageResult<StockMovement.View> movements(@PathVariable long id, Paging paging) {
		return parts.movements(id, paging);
	}

	private static String name(JwtAuthenticationToken token) {
		String name = token.getToken().getClaimAsString("name");
		return name == null || name.isBlank() ? token.getToken().getClaimAsString("preferred_username") : name;
	}

}
