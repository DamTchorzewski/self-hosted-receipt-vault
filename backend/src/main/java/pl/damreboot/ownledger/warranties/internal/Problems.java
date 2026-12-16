package pl.damreboot.ownledger.warranties.internal;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/** The RFC 9457 problems of this module; each carries the {@code code} the web app switches on. */
final class Problems {

    private Problems() {}

    static ErrorResponseException of(HttpStatus status, String code, String detail) {
        var problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setProperty("code", code);
        return new ErrorResponseException(status, problem, null);
    }

    static ErrorResponseException coverageNotFound() {
        return of(HttpStatus.NOT_FOUND, "coverage-not-found", "There is no such warranty or date in this space.");
    }

    static ErrorResponseException unknownItem() {
        return of(HttpStatus.BAD_REQUEST, "unknown-item", "The linked item is not in this space.");
    }

    static ErrorResponseException unknownDocument() {
        return of(HttpStatus.BAD_REQUEST, "unknown-document", "The linked document is not in this space.");
    }

    static ErrorResponseException invalid(String code, String detail) {
        return of(HttpStatus.BAD_REQUEST, code, detail);
    }
}
