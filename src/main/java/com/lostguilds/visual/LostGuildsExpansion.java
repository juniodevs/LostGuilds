package com.lostguilds.visual;

import com.lostguilds.LostGuildsPlugin;
import com.lostguilds.model.Guild;
import com.lostguilds.model.GuildMember;
import com.lostguilds.model.GuildRelationType;
import com.lostguilds.service.GuildManager;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public final class LostGuildsExpansion extends PlaceholderExpansion {
    private final LostGuildsPlugin plugin;
    private final GuildManager guildManager;
    private final VisualManager visualManager;

    public LostGuildsExpansion(LostGuildsPlugin plugin, GuildManager guildManager, VisualManager visualManager) {
        this.plugin = plugin;
        this.guildManager = guildManager;
        this.visualManager = visualManager;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "lostguilds";
    }

    @Override
    public @NotNull String getAuthor() {
        return "LostGuilds";
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public @Nullable String onRequest(OfflinePlayer player, @NotNull String params) {
        if (player == null) {
            return "";
        }
        Optional<Guild> guildOpt = guildManager.getGuildOf(player.getUniqueId());

        return switch (params.toLowerCase()) {
            case "has_guild" -> guildOpt.isPresent() ? "true" : "false";
            case "tag" -> guildOpt.map(Guild::getTag).orElse("");
            case "tag_formatted" -> guildOpt
                    .map(g -> visualManager.formatPrefixString("display.chat.prefix-format", g).replace('&', '§'))
                    .orElse("");
            case "name" -> guildOpt.map(Guild::getName).orElse("");
            case "color" -> guildOpt.map(g -> g.getColor().getSectionCode()).orElse("");
            case "role" -> guildOpt
                    .flatMap(g -> g.getMember(player.getUniqueId()))
                    .map(m -> m.getRole().getDisplayName())
                    .orElse("");
            case "members" -> guildOpt.map(g -> String.valueOf(g.getMemberCount())).orElse("0");
            case "allies" -> guildOpt.map(g -> String.valueOf(
                    guildManager.getRelatedGuilds(g.getId(), GuildRelationType.ALLY).size())).orElse("0");
            case "rivals" -> guildOpt.map(g -> String.valueOf(
                    guildManager.getRelatedGuilds(g.getId(), GuildRelationType.RIVAL).size())).orElse("0");
            case "home" -> guildOpt
                    .filter(Guild::hasHome)
                    .map(g -> g.getHome().formatShort())
                    .orElse("");
            default -> null;
        };
    }
}
