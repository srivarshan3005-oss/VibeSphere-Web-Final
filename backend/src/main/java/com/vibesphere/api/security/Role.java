package com.vibesphere.api.security;

import java.util.ArrayList;
import java.util.List;

/**
 * Platform roles, lowest to highest privilege. A role implies every role below it
 * (so MODERATOR also passes hasRole("CONTRIBUTOR")). Pure Java: no framework types.
 */
public enum Role {
    VIEWER(0), CONTRIBUTOR(1), RESEARCHER(2), MODERATOR(3), ADMIN(4), OWNER(5);

    private final int level;

    Role(int level) { this.level = level; }

    public int level() { return level; }

    public boolean atLeast(Role other) { return level >= other.level; }

    /** True when this role is strictly more privileged than {@code other}. */
    public boolean outranks(Role other) { return level > other.level; }

    /** Spring-style authority names ("ROLE_X") for this role and every role below it. */
    public List<String> authorities() {
        List<String> out = new ArrayList<>();
        for (Role r : values()) if (r.level <= level) out.add("ROLE_" + r.name());
        return out;
    }

    /** Unknown or null values fall back instead of throwing, so a bad row can never lock the app. */
    public static Role parse(String value, Role fallback) {
        if (value == null) return fallback;
        try {
            return Role.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }
}
