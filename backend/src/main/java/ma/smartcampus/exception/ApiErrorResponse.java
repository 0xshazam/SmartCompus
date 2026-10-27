package ma.smartcampus.exception;

public record ApiErrorResponse(int status, String error, String message) {
}
