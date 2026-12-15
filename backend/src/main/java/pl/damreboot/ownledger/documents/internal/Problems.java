package pl.damreboot.ownledger.documents.internal;

import java.util.UUID;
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

    static ErrorResponseException unsupportedType(String detected) {
        return of(
                HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                "unsupported-file-type",
                "OwnLedger keeps PDF, JPEG, PNG, TIFF and WebP files; this file is " + detected + ".");
    }

    static ErrorResponseException emptyFile() {
        return of(HttpStatus.BAD_REQUEST, "empty-file", "The file is empty.");
    }

    /** The same file is in the space already; {@code documentId} says which one. */
    static ErrorResponseException duplicate(UUID existing) {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "This file is in the space already.");
        problem.setProperty("code", "document-exists");
        problem.setProperty("documentId", existing);
        return new ErrorResponseException(HttpStatus.CONFLICT, problem, null);
    }
}
