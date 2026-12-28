package com.garage.workshop.order;

import static com.garage.workshop.order.OrderStatus.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import com.garage.workshop.common.Problem;

class OrderStatusTests {

	/** The arrows of the diagram in docs/04-workflow-and-events.md, plus the cancellations. */
	private static final Set<String> ALLOWED = Set.of(
			"RECEIVED>DIAGNOSED", "DIAGNOSED>AWAITING_APPROVAL", "AWAITING_APPROVAL>DIAGNOSED",
			"AWAITING_APPROVAL>REFUSED", "AWAITING_APPROVAL>APPROVED", "AWAITING_APPROVAL>READY_FOR_REPAIR",
			"APPROVED>READY_FOR_REPAIR", "APPROVED>WAITING_PARTS", "WAITING_PARTS>READY_FOR_REPAIR",
			"READY_FOR_REPAIR>IN_PROGRESS", "IN_PROGRESS>COMPLETED", "COMPLETED>DELIVERED",
			"RECEIVED>CANCELLED", "DIAGNOSED>CANCELLED", "AWAITING_APPROVAL>CANCELLED", "APPROVED>CANCELLED",
			"WAITING_PARTS>CANCELLED", "READY_FOR_REPAIR>CANCELLED");

	@Test
	void onlyTheChangesOfTheDiagramAreAllowed() {
		var possible = Arrays.stream(values())
			.flatMap(from -> Arrays.stream(values()).filter(from::canBecome).map(to -> from + ">" + to))
			.collect(Collectors.toSet());

		assertThat(possible).isEqualTo(ALLOWED);
	}

	@Test
	void anOrderIsClosedWhenDeliveredRefusedOrCancelled() {
		assertThat(Arrays.stream(values()).filter(OrderStatus::isClosed))
			.containsExactlyInAnyOrder(DELIVERED, REFUSED, CANCELLED);
	}

	@Test
	void aForbiddenChangeLeavesTheOrderAsItWas() {
		var order = new RepairOrder("RO-1", null, null, null);
		order.moveTo(RECEIVED, "Leila", Instant.EPOCH);

		assertThatThrownBy(() -> order.moveTo(IN_PROGRESS, "Sami", Instant.EPOCH)).isInstanceOf(Problem.class);
		assertThat(order.status()).isEqualTo(RECEIVED);
		assertThat(order.history()).hasSize(1);
	}

	@Test
	void anOrderCannotStartInTheMiddle() {
		var order = new RepairOrder("RO-1", null, null, null);

		assertThatThrownBy(() -> order.moveTo(COMPLETED, "Leila", Instant.EPOCH)).isInstanceOf(Problem.class);
	}

}
