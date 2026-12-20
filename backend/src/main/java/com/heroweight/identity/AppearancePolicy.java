package com.heroweight.identity;

import java.util.Map;
import java.util.UUID;

/** Identity owns the choices. The cosmetics module resolves the rights to display them. */
public interface AppearancePolicy {
    record Choice(String avatar, String cardStyle) {}

    /** Validate a change and return which selections can also serve as permanent fallbacks. */
    Choice validate(UUID id, Choice requested);

    /** Resolve a whole page at once. A missing selection falls back to the last free choice. */
    Map<UUID, Choice> visible(Map<UUID, Choice> choices);
}
