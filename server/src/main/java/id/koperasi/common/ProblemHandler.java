package id.koperasi.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
class ProblemHandler {
    private static final Logger log = LoggerFactory.getLogger(ProblemHandler.class);

    @ExceptionHandler
    ProblemDetail invalid(MethodArgumentNotValidException error) {
        var field = error.getBindingResult().getFieldError();
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
            field == null ? "Isian tidak benar." : field.getDefaultMessage());
    }

    @ExceptionHandler
    ProblemDetail unreadable(HttpMessageNotReadableException error) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Isian tidak benar.");
    }

    /** The database is the last guard. When it refuses something, nothing was saved. */
    @ExceptionHandler
    ProblemDetail refused(DataIntegrityViolationException error) {
        log.warn("The database refused a change: {}", error.getMostSpecificCause().getMessage());
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Data baru saja berubah. Muat ulang halaman, lalu coba lagi.");
    }
}
