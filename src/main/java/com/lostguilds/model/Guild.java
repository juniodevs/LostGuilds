package com.lostguilds.model;

import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class Guild {
    private final UUID id;
    private String name;
    private String tag;
    private GuildColor color;
    private String bannerData;
    private GuildHome home;
    private final long createdAt;
    private final Map<UUID, GuildMember> members = new ConcurrentHashMap<>();

    public Guild(UUID id, String name, String tag, GuildColor color, long createdAt) {
        this(id, name, tag, color, null, null, createdAt);
    }

    public Guild(UUID id, String name, String tag, GuildColor color, String bannerData, GuildHome home, long createdAt) {
        this.id = id;
        this.name = name;
        this.tag = tag;
        this.color = color;
        this.bannerData = bannerData;
        this.home = home;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getTag() {
        return tag;
    }

    public void setTag(String tag) {
        this.tag = tag;
    }

    public GuildColor getColor() {
        return color;
    }

    public void setColor(GuildColor color) {
        this.color = color;
    }

    public String getBannerData() {
        return bannerData;
    }

    public void setBannerData(String bannerData) {
        this.bannerData = (bannerData == null || bannerData.isBlank()) ? null : bannerData;
    }

    public boolean hasBanner() {
        return bannerData != null && !bannerData.isBlank();
    }

    public GuildHome getHome() {
        return home;
    }

    public void setHome(GuildHome home) {
        this.home = home;
    }

    public boolean hasHome() {
        return home != null;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void addMember(GuildMember member) {
        members.put(member.getUuid(), member);
    }

    public GuildMember removeMember(UUID uuid) {
        return members.remove(uuid);
    }

    public Optional<GuildMember> getMember(UUID uuid) {
        return Optional.ofNullable(members.get(uuid));
    }

    public boolean hasMember(UUID uuid) {
        return members.containsKey(uuid);
    }

    public Collection<GuildMember> getMembers() {
        return Collections.unmodifiableCollection(members.values());
    }

    public List<GuildMember> getMembersSorted() {
        return members.values().stream()
                .sorted(Comparator.comparingInt((GuildMember m) -> m.getRole().getWeight()).reversed()
                        .thenComparing(GuildMember::getLastKnownName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public int getMemberCount() {
        return members.size();
    }

    public Optional<GuildMember> getLeader() {
        return members.values().stream()
                .filter(m -> m.getRole() == GuildRole.LEADER)
                .findFirst();
    }
}
