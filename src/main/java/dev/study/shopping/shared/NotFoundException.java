package dev.study.shopping.shared;

/**
 * A resource that does not exist (order, product...). Mapped to HTTP 404 by {@code shared.web.GlobalErrorHandler}.
 */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
