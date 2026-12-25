package com.lostguilds;

import com.lostguilds.chest.DeathChestListener;
import com.lostguilds.chest.GuildChestManager;
import com.lostguilds.command.GuildChatCommand;
import com.lostguilds.command.GuildCommand;
import com.lostguilds.protection.BaseProtectionListener;
import com.lostguilds.service.GuildManager;
import com.lostguilds.service.GuildSettings;
import com.lostguilds.storage.GuildStorage;
import com.lostguilds.ui.PlatformUI;
import com.lostguilds.visual.BossBarAnnouncementManager;
import com.lostguilds.visual.ChatListener;
import com.lostguilds.visual.LostGuildsExpansion;
import com.lostguilds.visual.VisualManager;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.sql.SQLException;
import java.util.logging.Level;

public final class LostGuildsPlugin extends JavaPlugin {
    private GuildStorage storage;
    private GuildManager guildManager;
    private VisualManager visualManager;
    private GuildChestManager chestManager;
    private PlatformUI platformUI;
    private BossBarAnnouncementManager bossBarManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        storage = new GuildStorage(new File(getDataFolder(), "guilds.db"));
        try {
            storage.init();
        } catch (SQLException ex) {
            getLogger().log(Level.SEVERE, "Falha ao inicializar banco SQLite do LostGuilds.", ex);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        guildManager = new GuildManager(storage, readSettings());
        try {
            guildManager.load();
        } catch (SQLException ex) {
            getLogger().log(Level.SEVERE, "Falha ao carregar guildas do banco de dados.", ex);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        visualManager = new VisualManager(this, guildManager);
        chestManager = new GuildChestManager(this, storage, guildManager, visualManager);
        guildManager.setOnVisualUpdate(visualManager::refreshAllOnline);
        guildManager.setOnMemberRemoved(chestManager::closeChestForPlayer);
        guildManager.setOnGuildDisbanded(chestManager::closeAndRemoveGuildChest);
        guildManager.setHasRemainingChestItems(chestManager::hasItems);

        platformUI = new PlatformUI(this, guildManager, visualManager, chestManager);

        bossBarManager = new BossBarAnnouncementManager(this, visualManager);

        getServer().getPluginManager().registerEvents(new ChatListener(guildManager, visualManager), this);
        getServer().getPluginManager().registerEvents(platformUI.getJavaGui(), this);
        getServer().getPluginManager().registerEvents(chestManager, this);
        getServer().getPluginManager().registerEvents(new BaseProtectionListener(this, guildManager, visualManager), this);
        getServer().getPluginManager().registerEvents(new DeathChestListener(this, guildManager, visualManager), this);
        getServer().getPluginManager().registerEvents(bossBarManager, this);

        GuildCommand guildCommand = new GuildCommand(this, guildManager, visualManager, platformUI);
        PluginCommand cmd = getCommand("guild");
        if (cmd != null) {
            cmd.setExecutor(guildCommand);
            cmd.setTabCompleter(guildCommand);
        }

        PluginCommand gcCmd = getCommand("guildchat");
        if (gcCmd != null) {
            gcCmd.setExecutor(new GuildChatCommand(guildManager, visualManager));
        }

        PluginCommand avisoCmd = getCommand("aviso");
        if (avisoCmd != null) {
            avisoCmd.setExecutor(bossBarManager);
            avisoCmd.setTabCompleter(bossBarManager);
        }

        PluginCommand pararAvisoCmd = getCommand("pararaviso");
        if (pararAvisoCmd != null) {
            pararAvisoCmd.setExecutor(bossBarManager);
            pararAvisoCmd.setTabCompleter(bossBarManager);
        }

        if (Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            new LostGuildsExpansion(this, guildManager, visualManager).register();
            getLogger().info("PlaceholderAPI detectado! Placeholders %lostguilds_*% registrados.");
        }

        if (platformUI.isFloodgateAvailable()) {
            getLogger().info("Floodgate detectado! Formulários nativos para Bedrock/Celular ativados.");
        } else {
            getLogger().info("Floodgate não encontrado. Modo Java GUI + comandos ativo.");
        }

        visualManager.refreshAllOnline();
        getLogger().info("LostGuilds ativado com sucesso (" + guildManager.getAllGuilds().size() + " guildas carregadas).");
    }

    @Override
    public void onDisable() {
        if (bossBarManager != null) {
            bossBarManager.shutdown();
        }
        if (chestManager != null) {
            chestManager.saveAllAndClose();
        }
        if (visualManager != null) {
            visualManager.cleanupTeams();
        }
        if (storage != null) {
            storage.close();
        }
    }

    public void reloadPluginConfig() {
        reloadConfig();
        if (guildManager != null) {
            guildManager.updateSettings(readSettings());
            guildManager.refreshHomeCache();
        }
        if (visualManager != null) {
            visualManager.refreshAllOnline();
        }
        if (bossBarManager != null) {
            bossBarManager.reload();
        }
    }

    private GuildSettings readSettings() {
        return new GuildSettings(
                getConfig().getInt("guild.min-name-length", 3),
                getConfig().getInt("guild.max-name-length", 24),
                getConfig().getInt("guild.min-tag-length", 2),
                getConfig().getInt("guild.max-tag-length", 5),
                getConfig().getInt("guild.max-members", 30),
                getConfig().getInt("guild.invite-expire-seconds", 120),
                getConfig().getBoolean("base-protection.enabled", true),
                getConfig().getInt("base-protection.radius", 100),
                getConfig().getBoolean("base-protection.prevent-overlapping-homes", true)
        );
    }
}
