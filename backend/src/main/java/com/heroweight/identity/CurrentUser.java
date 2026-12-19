package com.heroweight.identity;

import java.util.Set;
import java.util.UUID;

/**
 * The signed-in caller of the current request, taken from the access token. Controllers in any
 * module receive it with {@code @AuthenticationPrincipal CurrentUser}.
 *
 * @param sessionId the auth session (one signed-in device) the token belongs to
 * @param roles as they were when the token was issued; a role change shows up at the next refresh
 */
public record CurrentUser(UUID userId, UUID sessionId, Set<Role> roles) {

    public CurrentUser {
        roles = Set.copyOf(roles);
    }

    public boolean has(Role role) {
        return roles.contains(role);
    }
}
