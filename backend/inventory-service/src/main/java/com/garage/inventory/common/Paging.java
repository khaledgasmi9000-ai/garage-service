package com.garage.inventory.common;

import org.springframework.data.domain.PageRequest;

/** Page asked for in the address. Pages start at 0. */
public record Paging(Integer page, Integer size) {

	private static final int MAX_SIZE = 500;

	public PageRequest request() {
		int rows = size == null ? MAX_SIZE : Math.clamp(size, 1, MAX_SIZE);
		return PageRequest.of(page == null ? 0 : Math.max(page, 0), rows);
	}

}
