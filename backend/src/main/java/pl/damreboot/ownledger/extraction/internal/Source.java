package pl.damreboot.ownledger.extraction.internal;

/** Where a field's value came from. */
enum Source {
    /** The rules and patterns over the text. */
    RULES,
    /** The local LLM. */
    AI,
    /** A correction the space made before (the same tax id or the same wording). */
    MEMORY,
    /** Typed or confirmed by a member. */
    USER
}
