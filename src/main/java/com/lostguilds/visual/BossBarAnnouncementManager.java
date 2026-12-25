package com.lostguilds.visual;

import com.lostguilds.LostGuildsPlugin;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class BossBarAnnouncementManager implements CommandExecutor, TabCompleter, Listener {
    private final LostGuildsPlugin plugin;
    private final VisualManager visualManager;
    private BossBar activeBar;

    public BossBarAnnouncementManager(LostGuildsPlugin plugin, VisualManager visualManager) {
        this.plugin = plugin;
        this.visualManager = visualManager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("lostguilds.admin")) {
            visualManager.send(sender, "&cVocê não tem permissão para usar este comando.");
            return true;
        }

        String cmdName = command.getName().toLowerCase(Locale.ROOT);
        if (cmdName.equals("pararaviso")) {
            handleStop(sender);
            return true;
        }

        if (!plugin.getConfig().getBoolean("bossbar-announcement.enabled", true)) {
            visualManager.send(sender, "&cOs avisos na Boss Bar estão desativados no config.yml.");
            return true;
        }

        if (args.length == 0) {
            visualManager.send(sender, "&eUso correto: &f/" + label + " <mensagem>");
            return true;
        }

        String rawMessage = String.join(" ", args);
        Component title = visualManager.colorize(rawMessage);
        showOrUpdate(title);
        visualManager.send(sender, "&aAviso global exibido na Boss Bar.");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("lostguilds.admin")) {
            return Collections.emptyList();
        }
        if (command.getName().equalsIgnoreCase("aviso") && args.length == 1) {
            return List.of("<mensagem>");
        }
        return Collections.emptyList();
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        if (activeBar != null) {
            event.getPlayer().showBossBar(activeBar);
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        if (activeBar != null) {
            event.getPlayer().hideBossBar(activeBar);
        }
    }

    public void reload() {
        if (activeBar == null) {
            return;
        }
        if (!plugin.getConfig().getBoolean("bossbar-announcement.enabled", true)) {
            clearActiveBar();
            return;
        }
        activeBar.color(readColor());
        activeBar.overlay(readOverlay());
        activeBar.progress(readProgress());
    }

    public void shutdown() {
        clearActiveBar();
    }

    private void handleStop(CommandSender sender) {
        if (activeBar == null) {
            visualManager.send(sender, "&7Nenhum aviso global está ativo no momento.");
            return;
        }
        clearActiveBar();
        visualManager.send(sender, "&eAviso global removido da Boss Bar.");
    }

    private void showOrUpdate(Component title) {
        BossBar.Color color = readColor();
        BossBar.Overlay overlay = readOverlay();
        float progress = readProgress();

        if (activeBar == null) {
            activeBar = BossBar.bossBar(title, progress, color, overlay);
            for (Player player : Bukkit.getOnlinePlayers()) {
                player.showBossBar(activeBar);
            }
        } else {
            activeBar.name(title);
            activeBar.color(color);
            activeBar.overlay(overlay);
            activeBar.progress(progress);
        }
    }

    private void clearActiveBar() {
        if (activeBar == null) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.hideBossBar(activeBar);
        }
        activeBar = null;
    }

    private BossBar.Color readColor() {
        String raw = plugin.getConfig().getString("bossbar-announcement.color", "YELLOW");
        if (raw == null) {
            return BossBar.Color.YELLOW;
        }
        try {
            return BossBar.Color.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return BossBar.Color.YELLOW;
        }
    }

    private BossBar.Overlay readOverlay() {
        String raw = plugin.getConfig().getString("bossbar-announcement.style", "SOLID");
        if (raw == null) {
            return BossBar.Overlay.PROGRESS;
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "SEGMENTED_6", "NOTCHED_6" -> BossBar.Overlay.NOTCHED_6;
            case "SEGMENTED_10", "NOTCHED_10" -> BossBar.Overlay.NOTCHED_10;
            case "SEGMENTED_12", "NOTCHED_12" -> BossBar.Overlay.NOTCHED_12;
            case "SEGMENTED_20", "NOTCHED_20" -> BossBar.Overlay.NOTCHED_20;
            default -> BossBar.Overlay.PROGRESS;
        };
    }

    private float readProgress() {
        double raw = plugin.getConfig().getDouble("bossbar-announcement.progress", 1.0);
        if (Double.isNaN(raw)) {
            return 1.0f;
        }
        return (float) Math.max(0.0, Math.min(1.0, raw));
    }
}
