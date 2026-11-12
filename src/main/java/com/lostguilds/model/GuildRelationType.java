package com.lostguilds.model;

public enum GuildRelationType {
    ALLY("Aliada", "&a", "§a"),
    RIVAL("Rival", "&c", "§c"),
    NEUTRAL("Neutra", "&7", "§7");

    private final String displayName;
    private final String legacyCode;
    private final String sectionCode;

    GuildRelationType(String displayName, String legacyCode, String sectionCode) {
        this.displayName = displayName;
        this.legacyCode = legacyCode;
        this.sectionCode = sectionCode;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getLegacyCode() {
        return legacyCode;
    }

    public String getSectionCode() {
        return sectionCode;
    }

    public static GuildRelationType fromNameOrDefault(String name) {
        if (name == null) {
            return NEUTRAL;
        }
        try {
            return GuildRelationType.valueOf(name.toUpperCase());
        } catch (IllegalArgumentException ex) {
            return NEUTRAL;
        }
    }
}
