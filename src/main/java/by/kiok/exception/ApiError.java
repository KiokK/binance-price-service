package by.kiok.exception;

public record ApiError(
        int status,
        String error,
        String message) {
}
