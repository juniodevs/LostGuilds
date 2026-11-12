package com.lostguilds.model;

import java.util.UUID;

public final class GuildMember {
    private final UUID uuid;
    private String lastKnownName;
    private GuildRole role;
    private final long joinedAt;

    public GuildMember(UUID uuid, String lastKnownName, GuildRole role, long joinedAt) {
        this.uuid = uuid;
        this.lastKnownName = lastKnownName;
        this.role = role;
        this.joinedAt = joinedAt;
    }

    public UUID getUuid() {
        return uuid;
    }

    public String getLastKnownName() {
        return lastKnownName;
    }

    public void setLastKnownName(String lastKnownName) {
        this.lastKnownName = lastKnownName;
    }

    public GuildRole getRole() {
        return role;
    }

    public void setRole(GuildRole role) {
        this.role = role;
    }

    public long getJoinedAt() {
        return joinedAt;
    }
}
