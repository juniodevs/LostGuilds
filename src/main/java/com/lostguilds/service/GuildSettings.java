package com.lostguilds.service;

public record GuildSettings(
        int minNameLength,
        int maxNameLength,
        int minTagLength,
        int maxTagLength,
        int maxMembers,
        int inviteExpireSeconds
) {
    public static GuildSettings defaults() {
        return new GuildSettings(3, 24, 2, 5, 30, 120);
    }
}
