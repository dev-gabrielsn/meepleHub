package dev.ifrs.meeplehub.catalog.exception;

import java.util.stream.Collectors;

import jakarta.annotation.Priority;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.ValidationException;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

@Provider
@Priority(Priorities.USER - 1)
public class ValidationExceptionMapper implements ExceptionMapper<ValidationException> {

    @Override
    public Response toResponse(ValidationException exception) {
        return ApiErrors.of(400, "Bad Request", message(exception));
    }

    private String message(ValidationException exception) {
        if (exception instanceof ConstraintViolationException violations
                && violations.getConstraintViolations() != null
                && !violations.getConstraintViolations().isEmpty()) {
            return violations.getConstraintViolations().stream()
                    .map(this::violationMessage)
                    .distinct()
                    .sorted()
                    .collect(Collectors.joining(" "));
        }
        return "Requisição inválida.";
    }

    private String violationMessage(ConstraintViolation<?> violation) {
        return field(violation) + ": " + violation.getMessage();
    }

    private String field(ConstraintViolation<?> violation) {
        String path = violation.getPropertyPath() == null ? "" : violation.getPropertyPath().toString();
        if (path.contains("categories")) {
            return "categories";
        }
        int lastDot = path.lastIndexOf('.');
        if (lastDot >= 0 && lastDot < path.length() - 1) {
            return path.substring(lastDot + 1);
        }
        return path.isBlank() ? "request" : path;
    }
}
