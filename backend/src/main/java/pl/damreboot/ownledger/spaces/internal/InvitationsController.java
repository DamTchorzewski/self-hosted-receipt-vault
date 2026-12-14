package pl.damreboot.ownledger.spaces.internal;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pl.damreboot.ownledger.spaces.api.CurrentUser;
import pl.damreboot.ownledger.spaces.api.Role;

/** The page an invitation link opens: what it is for, before and after signing in. */
@RestController
@RequestMapping("/api/invitations/{token}")
@Tag(name = "Spaces")
class InvitationsController {

    private final Accounts accounts;
    private final Spaces spaces;
    private final UserAccounts users;
    private final SpaceService spaceService;

    InvitationsController(Accounts accounts, Spaces spaces, UserAccounts users, SpaceService spaceService) {
        this.accounts = accounts;
        this.spaces = spaces;
        this.users = users;
        this.spaceService = spaceService;
    }

    record InvitationPreview(String spaceName, Role role, String invitedBy, Instant expiresAt) {}

    @GetMapping
    @Transactional(readOnly = true)
    @Operation(summary = "What an invitation link is for; public, the link's secret is the permission")
    InvitationPreview preview(@PathVariable String token) {
        var invitation = accounts.usableInvitation(token);
        var space = spaces.findById(invitation.spaceId()).orElseThrow(Problems::spaceNotFound);
        var inviter = users.findById(invitation.createdBy())
                .map(UserAccount::displayName)
                .orElse("A member");
        return new InvitationPreview(space.name(), invitation.role(), inviter, invitation.expiresAt());
    }

    @PostMapping("/accept")
    @Transactional
    @Operation(summary = "Join the invitation's space as the signed-in user")
    SpaceService.SpaceView accept(CurrentUser user, @PathVariable String token) {
        var invitation = accounts.usableInvitation(token);
        accounts.join(invitation, user.id());
        return spaceService.spacesOf(user.id()).stream()
                .filter(space -> space.id().equals(invitation.spaceId()))
                .findFirst()
                .orElseThrow(Problems::spaceNotFound);
    }
}
