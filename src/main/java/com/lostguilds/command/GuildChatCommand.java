package com.lostguilds.command;

import com.lostguilds.model.Guild;
import com.lostguilds.service.GuildManager;
import com.lostguilds.visual.VisualManager;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

public final class GuildChatCommand implements CommandExecutor {
    private final GuildManager guildManager;
    private final VisualManager visualManager;

    public GuildChatCommand(GuildManager guildManager, VisualManager visualManager) {
        this.guildManager = guildManager;
        this.visualManager = visualManager;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            visualManager.send(sender, "&cApenas jogadores podem usar o chat da guilda.");
            return true;
        }
        Optional<Guild> guildOpt = guildManager.getGuildOf(player.getUniqueId());
        if (guildOpt.isEmpty()) {
            visualManager.send(player, "&cVocê não está em nenhuma guilda.");
            return true;
        }

        if (args.length == 0) {
            boolean enabled = guildManager.toggleGuildChat(player.getUniqueId());
            visualManager.send(player, enabled
                    ? "&aChat da guilda &lATIVADO&a! Suas mensagens agora vão só para a guilda."
                    : "&eChat da guilda &lDESATIVADO&e! Você voltou para o chat normal.");
            return true;
        }

        String message = String.join(" ", args);
        visualManager.sendGuildChat(guildOpt.get(), player, message);
        return true;
    }
}
