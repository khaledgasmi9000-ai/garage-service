package com.garage.inventory.common;

import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;

/** An error the user can understand. Sent in the Problem Details format, with a code for the frontend. */
public class Problem extends ErrorResponseException {

	public Problem(HttpStatus status, String code, String detail) {
		super(status);
		setDetail(detail);
		getBody().setProperty("code", code);
	}

	public static Problem invalid(String detail) {
		return new Problem(HttpStatus.BAD_REQUEST, "INVALID_FIELDS", detail);
	}

	public static Problem notFound() {
		return new Problem(HttpStatus.NOT_FOUND, "NOT_FOUND", "This item does not exist.");
	}

	public static Problem forbidden() {
		return new Problem(HttpStatus.FORBIDDEN, "FORBIDDEN", "You do not have access to this.");
	}

	public static Problem conflict(String code, String detail) {
		return new Problem(HttpStatus.CONFLICT, code, detail);
	}

}
