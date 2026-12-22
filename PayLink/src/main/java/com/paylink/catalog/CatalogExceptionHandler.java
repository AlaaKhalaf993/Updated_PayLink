package com.paylink.catalog;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Maps catalog exceptions to RFC 7807 problem responses. */
@RestControllerAdvice(assignableTypes = {CatalogController.class, AdminCatalogController.class})
public class CatalogExceptionHandler {

    @ExceptionHandler(CatalogNotFoundException.class)
    public ProblemDetail notFound(CatalogNotFoundException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(CatalogConflictException.class)
    public ProblemDetail conflict(CatalogConflictException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(InvalidCatalogDataException.class)
    public ProblemDetail invalid(InvalidCatalogDataException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, ex.getMessage());
    }

    @ExceptionHandler(CatalogAuthorizationException.class)
    public ProblemDetail forbidden(CatalogAuthorizationException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
    }
}
