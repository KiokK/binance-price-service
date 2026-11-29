package by.kiok.exception;

/** The requested page or page size is not valid */
public class InvalidPagingException extends RuntimeException {

    public InvalidPagingException(String message) {
        super(message);
    }
}
