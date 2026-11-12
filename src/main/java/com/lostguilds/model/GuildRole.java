package com.lostguilds.model;

public enum GuildRole {
    LEADER("Líder", "★ ", "&6", 3),
    OFFICER("Oficial", "✦ ", "&b", 2),
    MEMBER("Membro", "", "&7", 1);

    private final String displayName;
    private final String chatPrefix;
    private final String colorCode;
    private final int weight;

    GuildRole(String displayName, String chatPrefix, String colorCode, int weight) {
        this.displayName = displayName;
        this.chatPrefix = chatPrefix;
        this.colorCode = colorCode;
        this.weight = weight;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getChatPrefix() {
        return chatPrefix;
    }

    public String getColorCode() {
        return colorCode;
    }

    public int getWeight() {
        return weight;
    }

    public boolean canInvite() {
        return this == LEADER || this == OFFICER;
    }

    public boolean canKick(GuildRole targetRole) {
        return this.weight > targetRole.weight && (this == LEADER || this == OFFICER);
    }

    public boolean canCustomize() {
        return this == LEADER;
    }

    public boolean canManageRoles() {
        return this == LEADER;
    }

    public static GuildRole fromNameOrDefault(String name) {
        if (name == null) {
            return MEMBER;
        }
        try {
            return GuildRole.valueOf(name.toUpperCase());
        } catch (IllegalArgumentException ex) {
            return MEMBER;
        }
    }
}
