package pl.damreboot.ownledger.documents.internal;

import java.io.IOException;

/** The file itself cannot be read (password-protected, damaged): trying again will not help. */
class Unreadable extends IOException {

    private static final long serialVersionUID = 1L;

    private final String reason;

    Unreadable(String reason) {
        super(reason);
        this.reason = reason;
    }

    Unreadable(String reason, Throwable cause) {
        super(reason, cause);
        this.reason = reason;
    }

    /** Why, for people; shown on the document. */
    String reason() {
        return reason;
    }
}
