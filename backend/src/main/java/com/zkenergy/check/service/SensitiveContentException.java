package com.zkenergy.check.service;

import java.util.List;

public class SensitiveContentException extends RuntimeException {
    private final String code;
    private final String status;
    private final List<String> categories;

    public SensitiveContentException(String code, String status, List<String> categories, String message) {
        super(message);
        this.code = code;
        this.status = status;
        this.categories = categories;
    }

    public String getCode() { return code; }
    public String getStatus() { return status; }
    public List<String> getCategories() { return categories; }
}
