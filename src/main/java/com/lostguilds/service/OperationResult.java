package com.lostguilds.service;

public record OperationResult<T>(boolean success, String message, T value) {
    public static <T> OperationResult<T> ok(String message, T value) {
        return new OperationResult<>(true, message, value);
    }

    public static <T> OperationResult<T> ok(String message) {
        return new OperationResult<>(true, message, null);
    }

    public static <T> OperationResult<T> fail(String message) {
        return new OperationResult<>(false, message, null);
    }
}
