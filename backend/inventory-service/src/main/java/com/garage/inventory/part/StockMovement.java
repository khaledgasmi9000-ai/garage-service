package com.garage.inventory.part;

import java.time.Instant;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

/** One line of the stock history. Never changed afterwards. */
@Entity
public class StockMovement {

	enum Type {

		RECEIPT, CONSUMPTION, ADJUSTMENT

	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	private long partId;
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	private Type type;
	private int quantity;
	private String reason;
	private String createdBy;
	private Instant createdAt;

	protected StockMovement() {
	}

	StockMovement(long partId, Type type, int quantity, String reason, String createdBy, Instant createdAt) {
		this.partId = partId;
		this.type = type;
		this.quantity = quantity;
		this.reason = reason;
		this.createdBy = createdBy;
		this.createdAt = createdAt;
	}

	@Schema(name = "StockMovement")
	record View(long id, Type type, int quantity, String reason, String createdBy, Instant createdAt) {
	}

	View view() {
		return new View(id, type, quantity, reason, createdBy, createdAt);
	}

}
