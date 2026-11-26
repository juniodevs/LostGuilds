package com.lostguilds.visual;

import com.lostguilds.model.Guild;
import com.lostguilds.service.GuildManager;
import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Optional;

public final class ChatListener implements Listener {
    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    private final GuildManager guildManager;
    private final VisualManager visualManager;

    public ChatListener(GuildManager guildManager, VisualManager visualManager) {
        this.guildManager = guildManager;
        this.visualManager = visualManager;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onAsyncChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        Optional<Guild> guildOpt = guildManager.getGuildOf(player.getUniqueId());
        if (guildOpt.isEmpty()) {
            return;
        }
        Guild guild = guildOpt.get();

        // If player has guild chat mode toggled on, route message to guild only
        if (guildManager.isGuildChatEnabled(player.getUniqueId())) {
            event.setCancelled(true);
            String plainMessage = PLAIN.serialize(event.message());
            visualManager.sendGuildChat(guild, player, plainMessage);
            return;
        }

        // Visual-only chat prefix
        if (visualManager.isChatDisplayEnabled()) {
            Component prefix = visualManager.formatChatPrefix(guild);
            ChatRenderer originalRenderer = event.renderer();
            event.renderer((source, sourceDisplayName, message, viewer) ->
                    originalRenderer.render(source, prefix.append(sourceDisplayName), message, viewer));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        guildManager.updateKnownPlayerName(player.getUniqueId(), player.getName());
        visualManager.applyPlayerVisuals(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        guildManager.disableGuildChat(event.getPlayer().getUniqueId());
    }
}
