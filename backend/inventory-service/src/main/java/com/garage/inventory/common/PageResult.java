package com.garage.inventory.common;

import java.util.List;
import java.util.function.Function;

import org.springframework.data.domain.Page;

public record PageResult<T>(List<T> content, long totalElements) {

	public static <E, T> PageResult<T> of(Page<E> page, Function<E, T> view) {
		return new PageResult<>(page.getContent().stream().map(view).toList(), page.getTotalElements());
	}

}
