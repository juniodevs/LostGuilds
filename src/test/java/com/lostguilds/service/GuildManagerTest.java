package com.lostguilds.service;

import com.lostguilds.model.Guild;
import com.lostguilds.model.GuildColor;
import com.lostguilds.model.GuildHome;
import com.lostguilds.model.GuildInvite;
import com.lostguilds.model.GuildRelationType;
import com.lostguilds.model.GuildRole;
import com.lostguilds.storage.GuildStorage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class GuildManagerTest {
    @TempDir
    Path tempDir;

    private GuildStorage storage;
    private GuildManager manager;

    @BeforeEach
    void setUp() throws Exception {
        File dbFile = tempDir.resolve("test-guilds.db").toFile();
        storage = new GuildStorage(dbFile);
        storage.init();
        manager = new GuildManager(storage, GuildSettings.defaults());
        manager.load();
    }

    @AfterEach
    void tearDown() {
        storage.close();
    }

    @Test
    void createGuildPersistsAndPreventsDuplicates() throws Exception {
        UUID leader = UUID.randomUUID();
        UUID other = UUID.randomUUID();

        OperationResult<Guild> created = manager.createGuild(leader, "Steve", "Cavaleiros", "lost", GuildColor.AQUA);
        assertTrue(created.success());
        assertEquals("LOST", created.value().getTag());
        assertEquals(GuildColor.AQUA, created.value().getColor());

        // Duplicate tag or name must fail
        assertFalse(manager.createGuild(other, "Alex", "Outra Guilda", "LOST", GuildColor.RED).success());
        assertFalse(manager.createGuild(other, "Alex", "cavaleiros", "NEW", GuildColor.RED).success());

        // Reload from SQLite and confirm persistence
        GuildManager reloaded = new GuildManager(storage, GuildSettings.defaults());
        reloaded.load();
        Guild persisted = reloaded.getGuildOf(leader).orElseThrow();
        assertEquals("Cavaleiros", persisted.getName());
        assertEquals("LOST", persisted.getTag());
        assertEquals(GuildColor.AQUA, persisted.getColor());
        assertEquals(GuildRole.LEADER, persisted.getMember(leader).orElseThrow().getRole());
    }

    @Test
    void inviteAcceptPromoteKickAndTransferFlow() {
        UUID leader = UUID.randomUUID();
        UUID member = UUID.randomUUID();
        UUID third = UUID.randomUUID();

        Guild guild = manager.createGuild(leader, "Lider", "Guardioes", "GRD", GuildColor.GOLD).value();

        OperationResult<GuildInvite> invite = manager.invitePlayer(leader, "Lider", member, ".BedrockUser");
        assertTrue(invite.success());
        assertEquals(1, manager.getPendingInvites(member).size());

        OperationResult<Guild> accepted = manager.acceptInvite(member, ".BedrockUser", guild.getId());
        assertTrue(accepted.success());
        assertEquals(2, guild.getMemberCount());

        // Promote member to Officer
        assertTrue(manager.setMemberRole(leader, member, GuildRole.OFFICER).success());
        assertEquals(GuildRole.OFFICER, guild.getMember(member).orElseThrow().getRole());

        // Officer can invite third player
        assertTrue(manager.invitePlayer(member, ".BedrockUser", third, "Player3").success());
        assertTrue(manager.acceptInvite(third, "Player3", guild.getId()).success());
        assertEquals(3, guild.getMemberCount());

        // Officer can kick regular member, but cannot kick leader
        assertTrue(manager.kickMember(member, third).success());
        assertFalse(manager.kickMember(member, leader).success());

        // Leader cannot leave while other members exist without transferring
        assertFalse(manager.leaveGuild(leader).success());

        // Transfer leadership and leave
        assertTrue(manager.transferLeadership(leader, member).success());
        assertEquals(GuildRole.LEADER, guild.getMember(member).orElseThrow().getRole());
        assertEquals(GuildRole.OFFICER, guild.getMember(leader).orElseThrow().getRole());
        assertTrue(manager.leaveGuild(leader).success());
        assertTrue(manager.getGuildOf(leader).isEmpty());
    }

    @Test
    void updateAppearanceAndDisband() {
        UUID leader = UUID.randomUUID();
        manager.createGuild(leader, "Lider", "Antiga", "OLD", GuildColor.WHITE);

        OperationResult<Guild> updated = manager.updateAppearance(leader, "Nova Guilda", "NEW", GuildColor.LIGHT_PURPLE);
        assertTrue(updated.success());
        assertEquals("Nova Guilda", updated.value().getName());
        assertEquals("NEW", updated.value().getTag());
        assertEquals(GuildColor.LIGHT_PURPLE, updated.value().getColor());

        assertTrue(manager.disbandGuild(leader).success());
        assertTrue(manager.getGuildOf(leader).isEmpty());
        assertTrue(manager.getAllGuilds().isEmpty());
    }

    @Test
    void setAndClearBannerPersistsAndRestrictsToLeader() throws Exception {
        UUID leader = UUID.randomUUID();
        UUID member = UUID.randomUUID();

        Guild guild = manager.createGuild(leader, "Lider", "Bandeirantes", "BND", GuildColor.RED).value();
        manager.invitePlayer(leader, "Lider", member, "Membro");
        manager.acceptInvite(member, "Membro", guild.getId());

        String bannerData = "RED_BANNER|minecraft:skull=WHITE,minecraft:border=BLACK";

        // Member cannot set banner
        assertFalse(manager.setBanner(member, bannerData).success());
        assertFalse(guild.hasBanner());

        // Leader sets banner
        assertTrue(manager.setBanner(leader, bannerData).success());
        assertTrue(guild.hasBanner());
        assertEquals(bannerData, guild.getBannerData());

        // Persists across SQLite reload
        GuildManager reloaded = new GuildManager(storage, GuildSettings.defaults());
        reloaded.load();
        Guild persisted = reloaded.getGuildOf(leader).orElseThrow();
        assertEquals(bannerData, persisted.getBannerData());

        // Member cannot clear banner, leader can
        assertFalse(manager.clearBanner(member).success());
        assertTrue(manager.clearBanner(leader).success());
        assertFalse(guild.hasBanner());
    }

    @Test
    void chestStoragePersistsBlobAndBlocksDisbandWhenNotEmpty() throws Exception {
        UUID leader = UUID.randomUUID();
        UUID member = UUID.randomUUID();
        Guild guild = manager.createGuild(leader, "Lider", "Tesouro", "TSR", GuildColor.GOLD).value();
        manager.invitePlayer(leader, "Lider", member, "Membro");
        manager.acceptInvite(member, "Membro", guild.getId());

        byte[] payload = new byte[]{1, 2, 3, 4, 42};
        storage.saveChestContents(guild.getId(), payload);
        assertArrayEquals(payload, storage.loadChestContents(guild.getId()));

        // Guard prevents disbanding while chest has items
        manager.setHasRemainingChestItems(g -> g.getId().equals(guild.getId()));
        assertFalse(manager.disbandGuild(leader).success());

        // Kick triggers onMemberRemoved callback (closes open chest)
        java.util.List<UUID> removed = new java.util.ArrayList<>();
        manager.setOnMemberRemoved(removed::add);
        assertTrue(manager.kickMember(leader, member).success());
        assertEquals(java.util.List.of(member), removed);

        // Once chest is empty, disband succeeds and removes chest blob
        manager.setHasRemainingChestItems(g -> false);
        assertTrue(manager.disbandGuild(leader).success());
        assertNull(storage.loadChestContents(guild.getId()));
    }

    @Test
    void allyAndRivalDiplomacyPersistsCorrectly() throws Exception {
        UUID leaderA = UUID.randomUUID();
        UUID leaderB = UUID.randomUUID();

        Guild guildA = manager.createGuild(leaderA, "LiderA", "Ordem", "ORD", GuildColor.BLUE).value();
        Guild guildB = manager.createGuild(leaderB, "LiderB", "Sombra", "SMB", GuildColor.RED).value();

        // A requests ally with B -> pending until B accepts
        OperationResult<GuildRelationType> req = manager.requestOrAcceptAlly(leaderA, guildB.getId());
        assertTrue(req.success());
        assertEquals(GuildRelationType.NEUTRAL, manager.getRelation(guildA.getId(), guildB.getId()));
        assertEquals(1, manager.getPendingAllyRequests(guildB.getId()).size());

        // B accepts via requestOrAcceptAlly -> mutual ALLY
        OperationResult<GuildRelationType> accepted = manager.requestOrAcceptAlly(leaderB, guildA.getId());
        assertTrue(accepted.success());
        assertEquals(GuildRelationType.ALLY, accepted.value());
        assertEquals(GuildRelationType.ALLY, manager.getRelation(guildA.getId(), guildB.getId()));
        assertEquals(GuildRelationType.ALLY, manager.getRelation(guildB.getId(), guildA.getId()));

        // Reload from SQLite and verify mutual ALLY persisted
        GuildManager reloaded = new GuildManager(storage, GuildSettings.defaults());
        reloaded.load();
        assertEquals(GuildRelationType.ALLY, reloaded.getRelation(guildA.getId(), guildB.getId()));
        assertEquals(GuildRelationType.ALLY, reloaded.getRelation(guildB.getId(), guildA.getId()));

        // A marks B as RIVAL -> breaks alliance on both sides, A sees B as RIVAL
        assertTrue(reloaded.setRival(leaderA, guildB.getId()).success());
        assertEquals(GuildRelationType.RIVAL, reloaded.getRelation(guildA.getId(), guildB.getId()));
        assertEquals(GuildRelationType.NEUTRAL, reloaded.getRelation(guildB.getId(), guildA.getId()));

        // A resets B to NEUTRAL
        assertTrue(reloaded.setNeutral(leaderA, guildB.getId()).success());
        assertEquals(GuildRelationType.NEUTRAL, reloaded.getRelation(guildA.getId(), guildB.getId()));
    }

    @Test
    void onlyLeaderCanSetAndClearHomeCoordinates() throws Exception {
        UUID leader = UUID.randomUUID();
        UUID officer = UUID.randomUUID();

        Guild guild = manager.createGuild(leader, "Lider", "Exploradores", "EXP", GuildColor.GREEN).value();
        manager.invitePlayer(leader, "Lider", officer, "Oficial");
        manager.acceptInvite(officer, "Oficial", guild.getId());
        manager.setMemberRole(leader, officer, GuildRole.OFFICER);

        GuildHome home = new GuildHome("world", 120, 64, -340);

        // Officer cannot set home
        assertFalse(manager.setHome(officer, home).success());
        assertFalse(guild.hasHome());

        // Leader sets home
        assertTrue(manager.setHome(leader, home).success());
        assertTrue(guild.hasHome());
        assertEquals(home, guild.getHome());

        // Reload from SQLite and verify persistence
        GuildManager reloaded = new GuildManager(storage, GuildSettings.defaults());
        reloaded.load();
        Guild persisted = reloaded.getGuildOf(leader).orElseThrow();
        assertEquals(home, persisted.getHome());

        // Officer cannot clear home, leader can
        assertFalse(reloaded.clearHome(officer).success());
        assertTrue(reloaded.clearHome(leader).success());
        assertFalse(persisted.hasHome());
    }

    @Test
    void homeCacheAndOverlapProtectionWorkCorrectly() {
        UUID leaderA = UUID.randomUUID();
        UUID leaderB = UUID.randomUUID();

        Guild guildA = manager.createGuild(leaderA, "LiderA", "Alfa", "ALF", GuildColor.BLUE).value();
        Guild guildB = manager.createGuild(leaderB, "LiderB", "Beta", "BET", GuildColor.RED).value();

        assertTrue(manager.setHome(leaderA, new GuildHome("world", 0, 64, 0)).success());

        // Inside 100-block radius
        assertEquals(guildA.getId(), manager.getGuildProtecting("world", 100, -100).orElseThrow().getId());
        assertTrue(manager.getGuildProtecting("world", 101, 0).isEmpty());
        assertTrue(manager.getGuildProtecting("world_nether", 0, 0).isEmpty());

        // Overlapping home within 2 * radius (<= 200) must fail
        assertFalse(manager.setHome(leaderB, new GuildHome("world", 150, 70, 50)).success());

        // Outside 2 * radius (> 200) must succeed
        assertTrue(manager.setHome(leaderB, new GuildHome("world", 250, 70, 0)).success());
        assertEquals(guildB.getId(), manager.getGuildProtecting("world", 260, 10).orElseThrow().getId());

        // Clearing home removes from cache
        assertTrue(manager.clearHome(leaderA).success());
        assertTrue(manager.getGuildProtecting("world", 0, 0).isEmpty());
    }
}
