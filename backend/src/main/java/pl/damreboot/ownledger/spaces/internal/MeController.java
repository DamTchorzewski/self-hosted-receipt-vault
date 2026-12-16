package pl.damreboot.ownledger.spaces.internal;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pl.damreboot.ownledger.spaces.api.CurrentUser;

@RestController
@RequestMapping("/api/me")
@Tag(name = "Account", description = "The signed-in user, their spaces and API tokens")
class MeController {

    private final Accounts accounts;
    private final SpaceService spaces;
    private final ApiTokenService tokens;

    MeController(Accounts accounts, SpaceService spaces, ApiTokenService tokens) {
        this.accounts = accounts;
        this.spaces = spaces;
        this.tokens = tokens;
    }

    /**
     * @param hasPassword {@code false} for an account that signs in only with single sign-on
     * @param spaces the spaces the user is a member of, by name
     */
    record Me(
            UUID id,
            String email,
            String displayName,
            boolean instanceAdmin,
            boolean hasPassword,
            List<SpaceService.SpaceView> spaces) {}

    record ProfileChange(@NotBlank @Size(max = 100) String displayName) {}

    record PasswordChange(
            @Nullable String current,
            @NotBlank @Size(min = 10, max = 200) String password) {}

    record TokenRequest(
            @NotBlank @Size(max = 100) String name,
            @Nullable @Min(1) @Max(3650) Integer expiresInDays) {}

    /** @param prefix the first characters of the secret, to tell tokens apart */
    record TokenView(
            UUID id,
            String name,
            String prefix,
            Instant createdAt,
            @Nullable Instant lastUsedAt,
            @Nullable Instant expiresAt) {

        static TokenView of(ApiToken token) {
            return new TokenView(
                    token.id(), token.name(), token.prefix(), token.createdAt(), token.lastUsedAt(), token.expiresAt());
        }
    }

    /** @param secret the token itself, shown this once */
    record NewToken(TokenView token, String secret) {}

    @GetMapping
    @Operation(summary = "The signed-in user and their spaces")
    Me me(CurrentUser user) {
        return describe(accounts.find(user.id()).orElseThrow(() -> Problems.notFound("account")));
    }

    @PatchMapping
    @Operation(summary = "Change the display name")
    Me rename(CurrentUser user, @Valid @RequestBody ProfileChange change) {
        return describe(accounts.rename(user.id(), change.displayName()));
    }

    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Change the password (an account without one sets its first)")
    void changePassword(CurrentUser user, @Valid @RequestBody PasswordChange change) {
        accounts.changePassword(user.id(), change.current(), change.password());
    }

    @GetMapping("/tokens")
    @Operation(summary = "The user's API tokens (without their secrets)")
    List<TokenView> tokens(CurrentUser user) {
        return tokens.list(user.id()).stream().map(TokenView::of).toList();
    }

    @PostMapping("/tokens")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create an API token; its secret is shown only in this answer")
    NewToken createToken(CurrentUser user, @Valid @RequestBody TokenRequest request) {
        var days = request.expiresInDays();
        var created = tokens.create(user.id(), request.name(), days != null ? Duration.ofDays(days) : null);
        return new NewToken(TokenView.of(created.token()), created.secret());
    }

    @DeleteMapping("/tokens/{tokenId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Revoke an API token")
    void revokeToken(CurrentUser user, @PathVariable UUID tokenId) {
        tokens.revoke(user.id(), tokenId);
    }

    Me describe(UserAccount account) {
        return new Me(
                account.id(),
                account.email(),
                account.displayName(),
                account.instanceAdmin(),
                account.passwordHash() != null,
                spaces.spacesOf(account.id()));
    }
}
