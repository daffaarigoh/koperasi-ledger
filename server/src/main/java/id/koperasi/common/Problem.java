package id.koperasi.common;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/** An expected refusal, with a message that can be shown to the user. */
public class Problem extends ErrorResponseException {
    private Problem(HttpStatus status, String message) {
        super(status, ProblemDetail.forStatusAndDetail(status, message), null);
    }

    public static Problem badRequest(String message) {
        return new Problem(HttpStatus.BAD_REQUEST, message);
    }

    public static Problem unauthorized(String message) {
        return new Problem(HttpStatus.UNAUTHORIZED, message);
    }

    public static Problem forbidden(String message) {
        return new Problem(HttpStatus.FORBIDDEN, message);
    }

    public static Problem notFound(String message) {
        return new Problem(HttpStatus.NOT_FOUND, message);
    }

    public static Problem conflict(String message) {
        return new Problem(HttpStatus.CONFLICT, message);
    }

    public static Problem tooMany(String message) {
        return new Problem(HttpStatus.TOO_MANY_REQUESTS, message);
    }
}
