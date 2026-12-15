package io.github.sametugurlu.einvoice.dto;

public record ValidationErrorDto(String code, String field, String message) {
}
