package com.lostguilds.model;

import java.util.UUID;

public record AllyRequest(
        UUID requesterGuildId,
        String requesterGuildName,
        String requesterGuildTag,
        GuildColor requesterGuildColor,
        UUID targetGuildId,
        long expiresAt
) {
    public boolean isExpired(long nowMillis) {
        return nowMillis >= expiresAt;
    }
}
