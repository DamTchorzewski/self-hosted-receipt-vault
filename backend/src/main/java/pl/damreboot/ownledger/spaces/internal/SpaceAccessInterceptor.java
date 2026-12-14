package pl.damreboot.ownledger.spaces.internal;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;
import pl.damreboot.ownledger.shared.SpaceId;
import pl.damreboot.ownledger.spaces.api.Role;
import pl.damreboot.ownledger.spaces.api.SpaceContext;
import pl.damreboot.ownledger.spaces.api.SpaceRole;

/**
 * The membership check of every endpoint with a {@code {spaceId}} in its path, before the controller runs: not a member
 * (or no such space, or not a UUID) answers 404, a lower role than {@link SpaceRole} asks answers 403, a missing
 * {@link SpaceRole} means {@link Role#OWNER}. The resulting {@link SpaceContext} is handed to the controller.
 */
@Component
class SpaceAccessInterceptor implements HandlerInterceptor {

    static final String CONTEXT_ATTRIBUTE = SpaceContext.class.getName();

    private final Memberships memberships;

    SpaceAccessInterceptor(Memberships memberships) {
        this.memberships = memberships;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod method)) {
            return true;
        }
        @SuppressWarnings("unchecked")
        var variables = (Map<String, String>) request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        var raw = variables != null ? variables.get("spaceId") : null;
        if (raw == null) {
            return true;
        }
        var user = CurrentUsers.signedIn();
        var spaceId = parse(raw);
        var membership = memberships
                .findById(new Membership.Key(spaceId.value(), user.userId()))
                .orElseThrow(Problems::spaceNotFound);
        var required = requiredRole(method);
        if (!membership.role().includes(required)) {
            throw Problems.of(
                    HttpStatus.FORBIDDEN,
                    "role-too-low",
                    "This needs the " + required.name().toLowerCase(java.util.Locale.ROOT) + " role in the space.");
        }
        request.setAttribute(CONTEXT_ATTRIBUTE, new SpaceContext(spaceId, user.userId(), membership.role()));
        return true;
    }

    static Role requiredRole(HandlerMethod method) {
        var annotation = method.getMethodAnnotation(SpaceRole.class);
        return annotation != null ? annotation.value() : Role.OWNER;
    }

    private static SpaceId parse(String raw) {
        try {
            return new SpaceId(UUID.fromString(raw));
        } catch (IllegalArgumentException e) {
            throw Problems.spaceNotFound();
        }
    }
}
