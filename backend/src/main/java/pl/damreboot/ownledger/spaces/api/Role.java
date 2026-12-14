package pl.damreboot.ownledger.spaces.api;

/** What a member may do in a space. Each role includes everything of the roles below it. */
public enum Role {
    /** Reads everything in the space. */
    VIEWER(1),
    /** Adds, changes and deletes documents, items and dates. */
    EDITOR(2),
    /** Also manages the space: its name, members, invitations; deletes it. */
    OWNER(3);

    private final int rank;

    Role(int rank) {
        this.rank = rank;
    }

    public boolean includes(Role required) {
        return rank >= required.rank;
    }
}
