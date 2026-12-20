package com.heroweight.cosmetics;

import com.heroweight.identity.AppearancePolicy;
import com.heroweight.membership.Memberships;
import com.heroweight.membership.Tier;
import com.heroweight.platform.ApiException;
import com.heroweight.progression.PlayerLevels;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
class PlayerLooks implements AppearancePolicy {
    private static final Set<String> STANDARD = Set.of(
            "fox", "bear", "wolf", "owl", "lion", "panda", "frog", "shark", "bull", "gorilla", "cat", "dragon");
    private static final Set<String> PORTRAITS = Set.of(
            "inferno", "glacier", "ronin", "astral", "titan", "phantom",
            "solar", "cyber", "wildheart", "abyss", "storm", "ember-fox");
    private static final Map<String, Integer> EARNED = Map.of(
            "ironheart", 5, "trailblazer", 10, "champion", 20, "sentinel", 30, "vanguard", 50, "summit", 75);
    private static final Set<String> BASIC = Set.of("classic", "tide", "dusk");
    private static final Set<String> STYLES = Set.of(
            "obsidian", "supernova", "molten", "aurora", "holographic", "cyberpunk", "frozen", "ancient");

    private final Memberships memberships;
    private final PlayerLevels levels;

    PlayerLooks(Memberships memberships, PlayerLevels levels) {
        this.memberships = memberships;
        this.levels = levels;
    }

    @Override
    public Choice validate(UUID id, Choice requested) {
        String avatar = requested.avatar();
        String card = requested.cardStyle();
        if ((avatar != null && !STANDARD.contains(avatar) && !PORTRAITS.contains(avatar) && !EARNED.containsKey(avatar))
                || (card != null && !BASIC.contains(card) && !STYLES.contains(card))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "unknown_look", "Choose a look from the gallery.");
        }
        Choice allowed = visible(Map.of(id, requested)).get(id);
        if (avatar != null && EARNED.containsKey(avatar) && allowed.avatar() == null) {
            throw new ApiException(HttpStatus.FORBIDDEN, "level_required", "Reach level " + EARNED.get(avatar) + " first.");
        }
        if (!requested.equals(allowed)) {
            throw new ApiException(HttpStatus.PAYMENT_REQUIRED, "membership_required", "This look needs HeroWeight Plus.");
        }
        return new Choice(avatar != null && STANDARD.contains(avatar) ? avatar : null,
                card != null && BASIC.contains(card) ? card : null);
    }

    @Override
    public Map<UUID, Choice> visible(Map<UUID, Choice> choices) {
        Set<UUID> members = new HashSet<>();
        Set<UUID> players = new HashSet<>();
        choices.forEach((id, choice) -> {
            if ((choice.avatar() != null && PORTRAITS.contains(choice.avatar()))
                    || (choice.cardStyle() != null && STYLES.contains(choice.cardStyle()))) {
                members.add(id);
            }
            if (choice.avatar() != null && EARNED.containsKey(choice.avatar())) {
                players.add(id);
            }
        });
        Map<UUID, Tier> tiers = members.isEmpty() ? Map.of() : memberships.activeTiers(members);
        Map<UUID, PlayerLevels.Level> earned = players.isEmpty() ? Map.of() : levels.of(players);
        Map<UUID, Choice> result = new HashMap<>();
        choices.forEach((id, choice) -> {
            String avatar = choice.avatar();
            String card = choice.cardStyle();
            Tier tier = tiers.get(id);
            boolean showAvatar = avatar != null && (STANDARD.contains(avatar)
                    || (tier != null && PORTRAITS.contains(avatar))
                    || (EARNED.containsKey(avatar) && earned.get(id).level() >= EARNED.get(avatar)));
            boolean showCard = card != null && (BASIC.contains(card)
                    || ((tier == Tier.PLUS || tier == Tier.MAX) && STYLES.contains(card)));
            result.put(id, new Choice(showAvatar ? avatar : null, showCard ? card : null));
        });
        return result;
    }
}
