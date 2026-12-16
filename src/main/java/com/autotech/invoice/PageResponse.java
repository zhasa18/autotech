package com.autotech.invoice;

import java.util.List;

import org.springframework.data.domain.Page;

/**
 * One page of results as JSON. Spring Data's own Page is not meant to be serialized
 * directly, so the API returns this smaller, stable shape instead. {@code page} counts
 * from 0.
 */
public record PageResponse<T>(List<T> content, int page, int totalPages, long totalElements) {

	public static <T> PageResponse<T> of(Page<T> page) {
		return new PageResponse<>(page.getContent(), page.getNumber(), page.getTotalPages(), page.getTotalElements());
	}

}
