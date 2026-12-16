package pl.damreboot.ownledger.extraction.internal;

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

    static ErrorResponseException documentNotFound() {
        return of(HttpStatus.NOT_FOUND, "document-not-found", "There is no such document in this space.");
    }

    static ErrorResponseException extractionNotFound() {
        return of(HttpStatus.NOT_FOUND, "extraction-not-found", "The details of this document have not been read yet.");
    }

    static ErrorResponseException invalidDate(String value) {
        return of(HttpStatus.BAD_REQUEST, "invalid-date", "“" + value + "” is not a date.");
    }
}
