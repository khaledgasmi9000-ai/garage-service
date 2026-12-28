package com.garage.inventory.part;

import java.math.BigDecimal;

import com.garage.inventory.common.Problem;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

/** Quantities may only be changed after locking the row, see PartRepository.lock. */
@Entity
public class Part {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	private String reference;
	private String name;
	private BigDecimal unitPrice;
	private int quantityOnHand;
	private int quantityReserved;
	private int lowStockThreshold;
	private boolean active;

	protected Part() {
	}

	public void describe(String reference, String name, BigDecimal unitPrice, int lowStockThreshold, boolean active) {
		this.reference = reference;
		this.name = name;
		this.unitPrice = unitPrice;
		this.lowStockThreshold = lowStockThreshold;
		this.active = active;
	}

	public void add(int quantity) {
		if ((long) quantityOnHand + quantity < quantityReserved) {
			throw Problem.conflict("STOCK_TOO_LOW", "The stock cannot go below the reserved quantity.");
		}
		quantityOnHand = Math.addExact(quantityOnHand, quantity);
	}

	public void reserve(int quantity) {
		if (available() < quantity) {
			throw new IllegalStateException("Not enough stock of part " + id);
		}
		quantityReserved += quantity;
	}

	public void release(int quantity) {
		quantityReserved -= quantity;
	}

	/** The reserved parts leave the shelf. */
	public void consume(int quantity) {
		quantityReserved -= quantity;
		quantityOnHand -= quantity;
	}

	public int available() {
		return quantityOnHand - quantityReserved;
	}

	/** The shop should order it. A part that is no longer used does not count. */
	public boolean isLow() {
		return active && available() <= lowStockThreshold;
	}

	public Long id() {
		return id;
	}

	public String reference() {
		return reference;
	}

	public String name() {
		return name;
	}

	public BigDecimal unitPrice() {
		return unitPrice;
	}

	public int quantityOnHand() {
		return quantityOnHand;
	}

	public int quantityReserved() {
		return quantityReserved;
	}

	public int lowStockThreshold() {
		return lowStockThreshold;
	}

	public boolean active() {
		return active;
	}

}
