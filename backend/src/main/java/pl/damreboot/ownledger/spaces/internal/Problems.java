package pl.damreboot.ownledger.spaces.internal;

import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;
import tools.jackson.databind.ObjectMapper;

/**
 * The RFC 9457 problems of this module. Each carries a {@code code} the web app switches on; the {@code title} is for
 * people.
 */
final class Problems {

    private Problems() {}

    static ErrorResponseException of(HttpStatus status, String code, String detail) {
        return new ErrorResponseException(status, problem(status, code, detail), null);
    }

    static ProblemDetail problem(HttpStatus status, String code, String detail) {
        var problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setProperty("code", code);
        return problem;
    }

    /** Not a member, or no such space: the same answer, so a space's existence is not revealed. */
    static ErrorResponseException spaceNotFound() {
        return of(HttpStatus.NOT_FOUND, "space-not-found", "There is no such space, or you are not its member.");
    }

    static ErrorResponseException notFound(String what) {
        return of(HttpStatus.NOT_FOUND, "not-found", "There is no such " + what + ".");
    }

    /** Writes a problem from a filter, before Spring MVC (and its exception handling) runs. */
    static void write(
            jakarta.servlet.http.HttpServletResponse response,
            ObjectMapper json,
            HttpStatus status,
            String code,
            String detail)
            throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        json.writeValue(response.getOutputStream(), problem(status, code, detail));
    }
}
