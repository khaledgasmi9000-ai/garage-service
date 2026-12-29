package com.garage.workshop;

import java.lang.reflect.AnnotatedElement;
import java.util.List;
import java.util.regex.Pattern;

import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.method.HandlerMethod;

import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;

/** Description of the API, read from the code. The gateway shows it at /api/docs. */
@Configuration
class ApiDocs {

	private static final String TOKEN = "token";
	private static final Pattern ROLE = Pattern.compile("hasRole\\('(\\w+)'\\)");

	@Bean
	OpenAPI api() {
		var components = new Components().addSecuritySchemes(TOKEN,
				new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")
					.description("Access token of a staff member or of a company account, issued by Keycloak."));
		ModelConverters.getInstance(true).read(ProblemDetail.class).forEach(components::addSchemas);
		return new OpenAPI()
			.info(new Info().title("Garage Workshop API").version("1"))
			// Relative: calls go to the address the page came from, which is the gateway.
			.servers(List.of(new Server().url("/")))
			.components(components);
	}

	/** Adds what the annotations of the API do not say: who may call it, and the format of the errors. */
	@Bean
	OperationCustomizer accessAndErrors() {
		return (operation, method) -> {
			if (!isPublic(method)) {
				operation.addSecurityItem(new SecurityRequirement().addList(TOKEN));
				String access = "**Role:** " + role(method);
				operation.setDescription(
						operation.getDescription() == null ? access : operation.getDescription() + "\n\n" + access);
			}
			addError(operation);
			return operation;
		};
	}

	private static void addError(Operation operation) {
		var problem = new MediaType().schema(new Schema<>().$ref("#/components/schemas/ProblemDetail"));
		operation.getResponses().addApiResponse("4XX", new ApiResponse()
			.description("Refused. `detail` can be shown to the user, `code` names the reason.")
			.content(new Content().addMediaType("application/problem+json", problem)));
	}

	/** The same annotation that protects the method, so the description cannot disagree with it. */
	private static String role(HandlerMethod method) {
		var rule = AnnotatedElementUtils.findMergedAnnotation(method.getMethod(), PreAuthorize.class);
		if (rule == null) {
			rule = AnnotatedElementUtils.findMergedAnnotation(method.getBeanType(), PreAuthorize.class);
		}
		if (rule == null) {
			return "all staff";
		}
		var role = ROLE.matcher(rule.value());
		return role.matches() ? role.group(1) : rule.value();
	}

	private static boolean isPublic(HandlerMethod method) {
		return path(method.getBeanType()).concat(path(method.getMethod())).startsWith("/api/public/");
	}

	private static String path(AnnotatedElement element) {
		var mapping = AnnotatedElementUtils.findMergedAnnotation(element, RequestMapping.class);
		return mapping == null || mapping.path().length == 0 ? "" : mapping.path()[0];
	}

}
