package com.cardbound.arena.location;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * One battle location: what players see (name, texts), its rules ({@link LocationAbility}) and a hint for the client visuals.
 * Build with {@link #builder}. PUBLIC API.
 *
 * @param id         unique id, e.g. {@code mymod:mushroom_cavern}; the client looks up its scene by this id
 * @param weight     how likely it is to be drawn (1 = normal, 2 = twice as likely, 0 = never)
 * @param sceneTheme built-in visuals to use on clients that do not have a scene for this id: 0 overworld, 1 cave, 2 nether,
 *                   3 the end, 4 ancient city, 5 ocean, -1 = a generated gradient
 */
public record LocationDef(ResourceLocation id, String name, String description, String abilityTitle, String abilityText,
                          LocationAbility ability, int weight, int sceneTheme) {

    /** Texts are trimmed to what the network packet can carry (name 48, description 96, ability title 48, ability text 160 characters). */
    public LocationDef {
        name = cut(name, 48);
        description = cut(description, 96);
        abilityTitle = cut(abilityTitle, 48);
        abilityText = cut(abilityText, 160);
        if (ability == null) ability = new LocationAbility() {};
    }

    private static String cut(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }

    public static Builder builder(ResourceLocation id, String name) { return new Builder(id, name); }

    public static final class Builder {
        private final ResourceLocation id;
        private final String name;
        private String description = "";
        private String abilityTitle = "", abilityText = "";
        private LocationAbility ability = new LocationAbility() {};
        private int weight = 1, sceneTheme = -1;

        private Builder(ResourceLocation id, String name) {
            this.id = id;
            this.name = name;
        }

        /** One flavour line, shown in the tooltip of the location sign. */
        public Builder description(String description) { this.description = description; return this; }

        /** The ability and how it is described to players: a short title (shown on the sign) and the rules text (tooltip). */
        public Builder ability(String title, @Nullable String text, LocationAbility ability) {
            this.abilityTitle = title;
            this.abilityText = text != null ? text : Abilities.describe(ability);
            this.ability = ability;
            return this;
        }

        public Builder weight(int weight) { this.weight = weight; return this; }

        public Builder sceneTheme(int sceneTheme) { this.sceneTheme = sceneTheme; return this; }

        public LocationDef build() {
            return new LocationDef(id, name, description, abilityTitle, abilityText, ability, weight, sceneTheme);
        }
    }
}
