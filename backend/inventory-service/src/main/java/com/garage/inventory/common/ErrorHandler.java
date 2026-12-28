package com.garage.inventory.common;

import java.util.stream.Collectors;

import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
class ErrorHandler extends ResponseEntityExceptionHandler {

	/** Shows the messages written on the request fields. */
	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException error,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		var body = error.getBody();
		body.setDetail(error.getAllErrors().stream()
			.map(DefaultMessageSourceResolvable::getDefaultMessage)
			.distinct()
			.sorted()
			.collect(Collectors.joining(" ")));
		body.setProperty("code", "INVALID_FIELDS");
		return handleExceptionInternal(error, body, headers, status, request);
	}

	/** Two people saved the same thing at the same time: the second one has to look again. */
	@ExceptionHandler({ OptimisticLockingFailureException.class, PessimisticLockingFailureException.class,
			DataIntegrityViolationException.class })
	ResponseEntity<Object> changedMeanwhile(Exception error, WebRequest request) {
		logger.warn("Conflicting change: " + error.getMessage());
		var problem = Problem.conflict("CHANGED_MEANWHILE",
				"Someone else changed this at the same time. Reload the page and try again.");
		return handleExceptionInternal(problem, problem.getBody(), new HttpHeaders(), problem.getStatusCode(), request);
	}

}
