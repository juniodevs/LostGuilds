package com.lostguilds.model;

import java.util.UUID;

public record GuildInvite(
        UUID guildId,
        String guildName,
        String guildTag,
        GuildColor guildColor,
        UUID inviterUuid,
        String inviterName,
        long expiresAt
) {
    public boolean isExpired(long nowMillis) {
        return nowMillis >= expiresAt;
    }
}
