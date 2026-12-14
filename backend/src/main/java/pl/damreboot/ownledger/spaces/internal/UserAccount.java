package pl.damreboot.ownledger.spaces.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import pl.damreboot.ownledger.shared.Ids;
import pl.damreboot.ownledger.spaces.api.CurrentUser;

@Entity
@Table(name = "user_account")
class UserAccount {

    @Id
    private UUID id;

    private String email;

    @Column(name = "display_name")
    private String displayName;

    @Column(name = "password_hash")
    private @Nullable String passwordHash;

    @Column(name = "instance_admin")
    private boolean instanceAdmin;

    @Column(name = "created_at")
    private Instant createdAt;

    @SuppressWarnings("NullAway.Init")
    protected UserAccount() {}

    UserAccount(String email, String displayName, @Nullable String passwordHash, boolean instanceAdmin, Instant now) {
        this.id = Ids.newId();
        this.email = normaliseEmail(email);
        this.displayName = displayName.strip();
        this.passwordHash = passwordHash;
        this.instanceAdmin = instanceAdmin;
        this.createdAt = now;
    }

    static String normaliseEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    UUID id() {
        return id;
    }

    String email() {
        return email;
    }

    String displayName() {
        return displayName;
    }

    @Nullable String passwordHash() {
        return passwordHash;
    }

    boolean instanceAdmin() {
        return instanceAdmin;
    }

    void rename(String displayName) {
        this.displayName = displayName.strip();
    }

    void changePasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    CurrentUser toCurrentUser() {
        return new CurrentUser(id, email, displayName);
    }
}
