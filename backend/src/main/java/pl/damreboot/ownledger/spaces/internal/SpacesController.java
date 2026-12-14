package pl.damreboot.ownledger.spaces.internal;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pl.damreboot.ownledger.spaces.api.CurrentUser;
import pl.damreboot.ownledger.spaces.api.Role;
import pl.damreboot.ownledger.spaces.api.SpaceContext;
import pl.damreboot.ownledger.spaces.api.SpaceRole;

@RestController
@RequestMapping("/api/spaces")
@Tag(name = "Spaces", description = "Spaces, their members and invitations")
class SpacesController {

    private final SpaceService spaces;

    SpacesController(SpaceService spaces) {
        this.spaces = spaces;
    }

    record SpaceRequest(
            @NotBlank @Size(max = 100) String name,
            @NotNull @Pattern(regexp = "[A-Z]{3}") String currency) {}

    record SpaceChange(
            @Nullable @Size(min = 1, max = 100) String name,
            @Nullable @Pattern(regexp = "[A-Z]{3}") String currency) {}

    record RoleChange(@NotNull Role role) {}

    record InvitationRequest(
            @NotNull Role role, @Nullable @Min(1) @Max(30) Integer expiresInDays) {}

    record InvitationView(UUID id, Role role, Instant createdAt, Instant expiresAt) {
        static InvitationView of(Invitation invitation) {
            return new InvitationView(
                    invitation.id(), invitation.role(), invitation.createdAt(), invitation.expiresAt());
        }
    }

    /** @param token the secret of the link ({@code /invite/<token>}), shown this once */
    record NewInvitation(InvitationView invitation, String token) {}

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a space; the caller becomes its owner")
    SpaceService.SpaceView create(CurrentUser user, @Valid @RequestBody SpaceRequest request) {
        return spaces.create(user.id(), request.name(), request.currency());
    }

    @GetMapping("/{spaceId}")
    @SpaceRole(Role.VIEWER)
    @Operation(summary = "A space and the caller's role in it")
    SpaceService.SpaceView get(SpaceContext space) {
        return spaces.view(space.spaceId(), space.role());
    }

    @PatchMapping("/{spaceId}")
    @SpaceRole(Role.OWNER)
    @Operation(summary = "Rename a space or change its currency")
    SpaceService.SpaceView update(SpaceContext space, @Valid @RequestBody SpaceChange change) {
        return spaces.update(space.spaceId(), space.role(), change.name(), change.currency());
    }

    @DeleteMapping("/{spaceId}")
    @SpaceRole(Role.OWNER)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a space with everything in it")
    void delete(SpaceContext space) {
        spaces.delete(space.spaceId());
    }

    @GetMapping("/{spaceId}/members")
    @SpaceRole(Role.VIEWER)
    @Operation(summary = "The members of a space")
    List<SpaceService.MemberView> members(SpaceContext space) {
        return spaces.memberViews(space.spaceId());
    }

    @PatchMapping("/{spaceId}/members/{userId}")
    @SpaceRole(Role.OWNER)
    @Operation(summary = "Change a member's role")
    SpaceService.MemberView changeRole(
            SpaceContext space, @PathVariable UUID userId, @Valid @RequestBody RoleChange change) {
        return spaces.changeRole(space.spaceId(), userId, change.role());
    }

    @DeleteMapping("/{spaceId}/members/{userId}")
    @SpaceRole(Role.OWNER)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove a member from a space")
    void removeMember(SpaceContext space, @PathVariable UUID userId) {
        spaces.remove(space.spaceId(), userId);
    }

    @DeleteMapping("/{spaceId}/membership")
    @SpaceRole(Role.VIEWER)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Leave a space")
    void leave(SpaceContext space) {
        spaces.remove(space.spaceId(), space.userId());
    }

    @GetMapping("/{spaceId}/invitations")
    @SpaceRole(Role.OWNER)
    @Operation(summary = "Invitations not yet used or expired")
    List<InvitationView> invitations(SpaceContext space) {
        return spaces.openInvitations(space.spaceId()).stream()
                .map(InvitationView::of)
                .toList();
    }

    @PostMapping("/{spaceId}/invitations")
    @SpaceRole(Role.OWNER)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create an invitation link for one person (7 days unless told otherwise)")
    NewInvitation invite(SpaceContext space, @Valid @RequestBody InvitationRequest request) {
        var days = request.expiresInDays();
        var lifetime = days != null ? Duration.ofDays(days) : SpaceService.DEFAULT_INVITATION_LIFETIME;
        var created = spaces.invite(space.spaceId(), space.userId(), request.role(), lifetime);
        return new NewInvitation(InvitationView.of(created.invitation()), created.token());
    }

    @DeleteMapping("/{spaceId}/invitations/{invitationId}")
    @SpaceRole(Role.OWNER)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Withdraw an invitation")
    void withdraw(SpaceContext space, @PathVariable UUID invitationId) {
        spaces.withdraw(space.spaceId(), invitationId);
    }
}
