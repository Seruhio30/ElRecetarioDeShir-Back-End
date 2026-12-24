package com.elrecetariodeshir.backend.shopping.search;

public class ProductSearchException extends RuntimeException {

    public enum Code {
        DISABLED,
        QUOTA_EXHAUSTED,
        REVIEW_REQUIRED,
        SEARCH_FAILED
    }

    private final Code code;

    public ProductSearchException(String message) {
        this(Code.SEARCH_FAILED, message);
    }

    public ProductSearchException(Code code, String message) {
        super(message);
        this.code = code;
    }

    public Code getCode() {
        return code;
    }
}
