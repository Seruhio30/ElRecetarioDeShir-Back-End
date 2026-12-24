package com.elrecetariodeshir.backend.admin.recipe;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import com.elrecetariodeshir.backend.shopping.search.ProductSearchException;
import com.elrecetariodeshir.backend.shopping.search.ShoppingPriceSearchController;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice(assignableTypes = {
        AdminRecipeController.class,
        com.elrecetariodeshir.backend.shopping.RecipeShoppingController.class,
        ShoppingPriceSearchController.class
})
public class AdminRecipeExceptionHandler {

    @ExceptionHandler({
            AdminRecipeValidationException.class,
            MethodArgumentNotValidException.class,
            MethodArgumentTypeMismatchException.class,
            org.springframework.web.bind.MissingServletRequestParameterException.class,
            HttpMessageNotReadableException.class
    })
    public ResponseEntity<AdminRecipeErrorResponse> handleBadRequest(
            Exception exception) {

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new AdminRecipeErrorResponse(
                        "BAD_REQUEST",
                        "Invalid admin recipe request."));
    }

    @ExceptionHandler(AdminRecipeNotFoundException.class)
    public ResponseEntity<AdminRecipeErrorResponse> handleNotFound(
            AdminRecipeNotFoundException exception) {

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(new AdminRecipeErrorResponse(
                        "NOT_FOUND",
                        "Recipe not found."));
    }

    @ExceptionHandler({
            AdminRecipeConflictException.class,
            DataIntegrityViolationException.class
    })
    public ResponseEntity<AdminRecipeErrorResponse> handleConflict(
            Exception exception) {

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(new AdminRecipeErrorResponse(
                        "CONFLICT",
                        "Recipe operation conflicts with current state."));
    }

    @ExceptionHandler(ProductSearchException.class)
    public ResponseEntity<AdminRecipeErrorResponse> handleProductSearch(
            ProductSearchException exception) {

        HttpStatus status = switch (exception.getCode()) {
            case DISABLED -> HttpStatus.SERVICE_UNAVAILABLE;
            case QUOTA_EXHAUSTED -> HttpStatus.TOO_MANY_REQUESTS;
            case REVIEW_REQUIRED -> HttpStatus.BAD_REQUEST;
            case SEARCH_FAILED -> HttpStatus.BAD_GATEWAY;
        };

        String message = switch (exception.getCode()) {
            case DISABLED -> "La búsqueda comercial está desactivada.";
            case QUOTA_EXHAUSTED -> "Se alcanzó el límite de búsquedas.";
            case REVIEW_REQUIRED -> "El ingrediente requiere revisión.";
            case SEARCH_FAILED -> "No se pudo completar la búsqueda comercial.";
        };

        return ResponseEntity.status(status)
                .body(new AdminRecipeErrorResponse(
                        exception.getCode().name(),
                        message));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<AdminRecipeErrorResponse> handleUnexpected(
            Exception exception) {

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new AdminRecipeErrorResponse(
                        "INTERNAL_SERVER_ERROR",
                        "Unable to process admin recipe request."));
    }
}
