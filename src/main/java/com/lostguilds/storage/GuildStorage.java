package com.lostguilds.storage;

import com.lostguilds.model.Guild;
import com.lostguilds.model.GuildColor;
import com.lostguilds.model.GuildHome;
import com.lostguilds.model.GuildMember;
import com.lostguilds.model.GuildRelationType;
import com.lostguilds.model.GuildRole;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class GuildStorage {
    private final String jdbcUrl;
    private Connection connection;

    public GuildStorage(File databaseFile) {
        File parent = databaseFile.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        this.jdbcUrl = "jdbc:sqlite:" + databaseFile.getAbsolutePath();
    }

    public synchronized void init() throws SQLException {
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException ex) {
            throw new SQLException("Driver SQLite nao encontrado.", ex);
        }
        connection = DriverManager.getConnection(jdbcUrl);
        try (Statement stmt = connection.createStatement()) {
            stmt.execute("PRAGMA foreign_keys = ON;");
            stmt.execute("PRAGMA journal_mode = WAL;");
            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS guilds (
                        id TEXT PRIMARY KEY,
                        name TEXT NOT NULL UNIQUE COLLATE NOCASE,
                        tag TEXT NOT NULL UNIQUE COLLATE NOCASE,
                        color TEXT NOT NULL,
                        banner_data TEXT,
                        home_world TEXT,
                        home_x INTEGER,
                        home_y INTEGER,
                        home_z INTEGER,
                        created_at INTEGER NOT NULL
                    );
                    """);
            migrateSchema(stmt);
            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS guild_members (
                        player_uuid TEXT PRIMARY KEY,
                        guild_id TEXT NOT NULL,
                        last_name TEXT NOT NULL,
                        role TEXT NOT NULL,
                        joined_at INTEGER NOT NULL,
                        FOREIGN KEY (guild_id) REFERENCES guilds(id) ON DELETE CASCADE
                    );
                    """);
            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS guild_chests (
                        guild_id TEXT PRIMARY KEY,
                        contents BLOB NOT NULL,
                        updated_at INTEGER NOT NULL,
                        FOREIGN KEY (guild_id) REFERENCES guilds(id) ON DELETE CASCADE
                    );
                    """);
            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS guild_relations (
                        guild_id TEXT NOT NULL,
                        target_guild_id TEXT NOT NULL,
                        relation TEXT NOT NULL,
                        created_at INTEGER NOT NULL,
                        PRIMARY KEY (guild_id, target_guild_id),
                        FOREIGN KEY (guild_id) REFERENCES guilds(id) ON DELETE CASCADE,
                        FOREIGN KEY (target_guild_id) REFERENCES guilds(id) ON DELETE CASCADE
                    );
                    """);
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_guild_members_guild_id ON guild_members(guild_id);");
        }
    }

    public synchronized List<Guild> loadAll() throws SQLException {
        Map<UUID, Guild> guilds = new HashMap<>();
        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery(
                     "SELECT id, name, tag, color, banner_data, home_world, home_x, home_y, home_z, created_at FROM guilds")) {
            while (rs.next()) {
                UUID id = UUID.fromString(rs.getString("id"));
                String name = rs.getString("name");
                String tag = rs.getString("tag");
                GuildColor color = GuildColor.fromNameOrDefault(rs.getString("color"));
                String bannerData = rs.getString("banner_data");
                String homeWorld = rs.getString("home_world");
                GuildHome home = null;
                if (homeWorld != null && !homeWorld.isBlank()) {
                    home = new GuildHome(
                            homeWorld,
                            rs.getInt("home_x"),
                            rs.getInt("home_y"),
                            rs.getInt("home_z")
                    );
                }
                long createdAt = rs.getLong("created_at");
                guilds.put(id, new Guild(id, name, tag, color, bannerData, home, createdAt));
            }
        }

        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT player_uuid, guild_id, last_name, role, joined_at FROM guild_members")) {
            while (rs.next()) {
                UUID guildId = UUID.fromString(rs.getString("guild_id"));
                Guild guild = guilds.get(guildId);
                if (guild == null) {
                    continue;
                }
                UUID playerUuid = UUID.fromString(rs.getString("player_uuid"));
                String lastName = rs.getString("last_name");
                GuildRole role = GuildRole.fromNameOrDefault(rs.getString("role"));
                long joinedAt = rs.getLong("joined_at");
                guild.addMember(new GuildMember(playerUuid, lastName, role, joinedAt));
            }
        }

        return new ArrayList<>(guilds.values());
    }

    public synchronized void createGuild(Guild guild, GuildMember leader) throws SQLException {
        boolean oldAutoCommit = connection.getAutoCommit();
        connection.setAutoCommit(false);
        try {
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO guilds (id, name, tag, color, banner_data, home_world, home_x, home_y, home_z, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                ps.setString(1, guild.getId().toString());
                ps.setString(2, guild.getName());
                ps.setString(3, guild.getTag());
                ps.setString(4, guild.getColor().name());
                ps.setString(5, guild.getBannerData());
                bindHomeParams(ps, 6, guild.getHome());
                ps.setLong(10, guild.getCreatedAt());
                ps.executeUpdate();
            }
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO guild_members (player_uuid, guild_id, last_name, role, joined_at) VALUES (?, ?, ?, ?, ?)")) {
                ps.setString(1, leader.getUuid().toString());
                ps.setString(2, guild.getId().toString());
                ps.setString(3, leader.getLastKnownName());
                ps.setString(4, leader.getRole().name());
                ps.setLong(5, leader.getJoinedAt());
                ps.executeUpdate();
            }
            connection.commit();
        } catch (SQLException ex) {
            connection.rollback();
            throw ex;
        } finally {
            connection.setAutoCommit(oldAutoCommit);
        }
    }

    public synchronized void updateGuild(Guild guild) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE guilds SET name = ?, tag = ?, color = ?, banner_data = ?, home_world = ?, home_x = ?, home_y = ?, home_z = ? WHERE id = ?")) {
            ps.setString(1, guild.getName());
            ps.setString(2, guild.getTag());
            ps.setString(3, guild.getColor().name());
            ps.setString(4, guild.getBannerData());
            bindHomeParams(ps, 5, guild.getHome());
            ps.setString(9, guild.getId().toString());
            ps.executeUpdate();
        }
    }

    private void bindHomeParams(PreparedStatement ps, int startIndex, GuildHome home) throws SQLException {
        if (home == null) {
            ps.setNull(startIndex, java.sql.Types.VARCHAR);
            ps.setNull(startIndex + 1, java.sql.Types.INTEGER);
            ps.setNull(startIndex + 2, java.sql.Types.INTEGER);
            ps.setNull(startIndex + 3, java.sql.Types.INTEGER);
        } else {
            ps.setString(startIndex, home.world());
            ps.setInt(startIndex + 1, home.x());
            ps.setInt(startIndex + 2, home.y());
            ps.setInt(startIndex + 3, home.z());
        }
    }

    private void migrateSchema(Statement stmt) throws SQLException {
        java.util.Set<String> columns = new java.util.HashSet<>();
        try (ResultSet rs = stmt.executeQuery("PRAGMA table_info(guilds)")) {
            while (rs.next()) {
                columns.add(rs.getString("name").toLowerCase());
            }
        }
        if (!columns.contains("banner_data")) {
            stmt.execute("ALTER TABLE guilds ADD COLUMN banner_data TEXT;");
        }
        if (!columns.contains("home_world")) {
            stmt.execute("ALTER TABLE guilds ADD COLUMN home_world TEXT;");
        }
        if (!columns.contains("home_x")) {
            stmt.execute("ALTER TABLE guilds ADD COLUMN home_x INTEGER;");
        }
        if (!columns.contains("home_y")) {
            stmt.execute("ALTER TABLE guilds ADD COLUMN home_y INTEGER;");
        }
        if (!columns.contains("home_z")) {
            stmt.execute("ALTER TABLE guilds ADD COLUMN home_z INTEGER;");
        }
    }

    public synchronized void deleteGuild(UUID guildId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM guilds WHERE id = ?")) {
            ps.setString(1, guildId.toString());
            ps.executeUpdate();
        }
    }

    public synchronized void upsertMember(UUID guildId, GuildMember member) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("""
                INSERT INTO guild_members (player_uuid, guild_id, last_name, role, joined_at)
                VALUES (?, ?, ?, ?, ?)
                ON CONFLICT(player_uuid) DO UPDATE SET
                    guild_id = excluded.guild_id,
                    last_name = excluded.last_name,
                    role = excluded.role
                """)) {
            ps.setString(1, member.getUuid().toString());
            ps.setString(2, guildId.toString());
            ps.setString(3, member.getLastKnownName());
            ps.setString(4, member.getRole().name());
            ps.setLong(5, member.getJoinedAt());
            ps.executeUpdate();
        }
    }

    public synchronized void removeMember(UUID playerUuid) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM guild_members WHERE player_uuid = ?")) {
            ps.setString(1, playerUuid.toString());
            ps.executeUpdate();
        }
    }

    public synchronized void updateMemberName(UUID playerUuid, String name) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE guild_members SET last_name = ? WHERE player_uuid = ?")) {
            ps.setString(1, name);
            ps.setString(2, playerUuid.toString());
            ps.executeUpdate();
        }
    }

    public synchronized byte[] loadChestContents(UUID guildId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT contents FROM guild_chests WHERE guild_id = ?")) {
            ps.setString(1, guildId.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getBytes("contents");
                }
            }
        }
        return null;
    }

    public synchronized void saveChestContents(UUID guildId, byte[] contents) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("""
                INSERT INTO guild_chests (guild_id, contents, updated_at)
                VALUES (?, ?, ?)
                ON CONFLICT(guild_id) DO UPDATE SET
                    contents = excluded.contents,
                    updated_at = excluded.updated_at
                """)) {
            ps.setString(1, guildId.toString());
            ps.setBytes(2, contents);
            ps.setLong(3, System.currentTimeMillis());
            ps.executeUpdate();
        }
    }

    public synchronized void deleteChestContents(UUID guildId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "DELETE FROM guild_chests WHERE guild_id = ?")) {
            ps.setString(1, guildId.toString());
            ps.executeUpdate();
        }
    }

    public synchronized Map<UUID, Map<UUID, GuildRelationType>> loadAllRelations() throws SQLException {
        Map<UUID, Map<UUID, GuildRelationType>> result = new HashMap<>();
        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT guild_id, target_guild_id, relation FROM guild_relations")) {
            while (rs.next()) {
                UUID guildId = UUID.fromString(rs.getString("guild_id"));
                UUID targetId = UUID.fromString(rs.getString("target_guild_id"));
                GuildRelationType type = GuildRelationType.fromNameOrDefault(rs.getString("relation"));
                if (type != GuildRelationType.NEUTRAL) {
                    result.computeIfAbsent(guildId, ignored -> new HashMap<>()).put(targetId, type);
                }
            }
        }
        return result;
    }

    public synchronized void setRelation(UUID guildId, UUID targetGuildId, GuildRelationType type) throws SQLException {
        if (type == null || type == GuildRelationType.NEUTRAL) {
            try (PreparedStatement ps = connection.prepareStatement(
                    "DELETE FROM guild_relations WHERE guild_id = ? AND target_guild_id = ?")) {
                ps.setString(1, guildId.toString());
                ps.setString(2, targetGuildId.toString());
                ps.executeUpdate();
            }
            return;
        }
        try (PreparedStatement ps = connection.prepareStatement("""
                INSERT INTO guild_relations (guild_id, target_guild_id, relation, created_at)
                VALUES (?, ?, ?, ?)
                ON CONFLICT(guild_id, target_guild_id) DO UPDATE SET
                    relation = excluded.relation,
                    created_at = excluded.created_at
                """)) {
            ps.setString(1, guildId.toString());
            ps.setString(2, targetGuildId.toString());
            ps.setString(3, type.name());
            ps.setLong(4, System.currentTimeMillis());
            ps.executeUpdate();
        }
    }

    public synchronized void close() {
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException ignored) {
            }
            connection = null;
        }
    }
}
