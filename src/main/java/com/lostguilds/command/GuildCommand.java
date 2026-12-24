package com.lostguilds.command;

import com.lostguilds.LostGuildsPlugin;
import com.lostguilds.model.Guild;
import com.lostguilds.model.GuildColor;
import com.lostguilds.model.GuildInvite;
import com.lostguilds.model.GuildMember;
import com.lostguilds.model.GuildRelationType;
import com.lostguilds.model.GuildRole;
import com.lostguilds.service.GuildManager;
import com.lostguilds.service.OperationResult;
import com.lostguilds.ui.PlatformUI;
import com.lostguilds.visual.VisualManager;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

public final class GuildCommand implements CommandExecutor, TabCompleter {
    private static final List<String> SUBCOMMANDS = List.of(
            "criar", "convidar", "aceitar", "recusar", "sair", "expulsar",
            "promover", "rebaixar", "transferir", "tag", "cor", "renomear",
            "bandeira", "chest", "bau", "sethome", "home", "delhome",
            "aliada", "rival", "neutra", "diplomacia",
            "info", "listar", "desfazer", "chat", "ajuda", "reload"
    );

    private final LostGuildsPlugin plugin;
    private final GuildManager guildManager;
    private final VisualManager visualManager;
    private final PlatformUI platformUI;

    public GuildCommand(LostGuildsPlugin plugin, GuildManager guildManager, VisualManager visualManager, PlatformUI platformUI) {
        this.plugin = plugin;
        this.guildManager = guildManager;
        this.visualManager = visualManager;
        this.platformUI = platformUI;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
            if (!sender.hasPermission("lostguilds.admin")) {
                visualManager.send(sender, "&cVocê não tem permissão para recarregar o plugin.");
                return true;
            }
            plugin.reloadPluginConfig();
            visualManager.send(sender, "&aConfigurações do LostGuilds recarregadas e visuais atualizados!");
            return true;
        }

        if (!(sender instanceof Player player)) {
            visualManager.send(sender, "&cEste comando só pode ser usado por jogadores (use /guild reload no console).");
            return true;
        }

        if (!player.hasPermission("lostguilds.use")) {
            visualManager.send(player, "&cVocê não tem permissão para usar guildas.");
            return true;
        }

        // Sem argumentos: abre o menu nativo (Bedrock Form ou Java GUI)
        if (args.length == 0) {
            platformUI.openMainMenu(player);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "criar", "create" -> handleCreate(player, args);
            case "convidar", "invite" -> handleInvite(player, args);
            case "aceitar", "accept" -> handleAccept(player, args);
            case "recusar", "decline" -> handleDecline(player, args);
            case "sair", "leave" -> handleLeave(player);
            case "expulsar", "kick" -> handleKick(player, args);
            case "promover", "promote" -> handleRoleChange(player, args, GuildRole.OFFICER);
            case "rebaixar", "demote" -> handleRoleChange(player, args, GuildRole.MEMBER);
            case "transferir", "transfer" -> handleTransfer(player, args);
            case "tag" -> handleTag(player, args);
            case "cor", "color" -> handleColor(player, args);
            case "renomear", "rename" -> handleRename(player, args);
            case "bandeira", "banner" -> handleBanner(player, args);
            case "chest", "bau", "baú", "enderchest", "ec" -> platformUI.openGuildChest(player);
            case "sethome", "setbase", "marcarbase" -> platformUI.setHomeHere(player);
            case "home", "base", "coords", "coordenadas" -> platformUI.showHomeCoordinates(player);
            case "delhome", "remhome", "removehome", "removerbase" -> platformUI.clearHome(player);
            case "aliada", "aliado", "ally" -> handleRelation(player, args, GuildRelationType.ALLY);
            case "rival", "inimiga" -> handleRelation(player, args, GuildRelationType.RIVAL);
            case "neutra", "neutro", "neutral" -> handleRelation(player, args, GuildRelationType.NEUTRAL);
            case "diplomacia", "diplomacy", "relacoes" -> platformUI.openDiplomacy(player);
            case "info" -> handleInfo(player, args);
            case "listar", "list" -> platformUI.openGuildList(player);
            case "desfazer", "disband" -> handleDisband(player);
            case "chat", "gc" -> handleChatToggle(player, args);
            case "convites", "invites" -> platformUI.openInvites(player);
            case "ajuda", "help" -> sendHelp(player);
            default -> {
                visualManager.send(player, "&cSubcomando desconhecido. Use &f/guild &cpara abrir o menu ou &f/guild ajuda&c.");
            }
        }
        return true;
    }

    private void handleCreate(Player player, String[] args) {
        if (!player.hasPermission("lostguilds.create")) {
            visualManager.send(player, "&cVocê não tem permissão para criar guildas.");
            return;
        }
        if (args.length < 3) {
            if (platformUI.isBedrockPlayer(player)) {
                platformUI.openCreateMenu(player);
            } else {
                visualManager.send(player, "&eUso: &f/guild criar <TAG> <Nome da Guilda>");
            }
            return;
        }
        String tag = args[1];
        String name = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
        OperationResult<Guild> res = guildManager.createGuild(player.getUniqueId(), player.getName(), name, tag, GuildColor.GOLD);
        visualManager.send(player, (res.success() ? "&a" : "&c") + res.message());
    }

    private void handleInvite(Player player, String[] args) {
        if (args.length < 2) {
            visualManager.send(player, "&eUso: &f/guild convidar <jogador>");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            target = Bukkit.getPlayer(args[1]);
        }
        if (target == null || !target.isOnline()) {
            visualManager.send(player, "&cJogador &f" + args[1] + " &cnão encontrado online.");
            return;
        }
        OperationResult<GuildInvite> res = guildManager.invitePlayer(
                player.getUniqueId(), player.getName(), target.getUniqueId(), target.getName());
        if (res.success()) {
            visualManager.send(player, "&a" + res.message());
            platformUI.notifyInviteReceived(target, res.value());
        } else {
            visualManager.send(player, "&c" + res.message());
        }
    }

    private void handleAccept(Player player, String[] args) {
        UUID guildId = null;
        if (args.length >= 2) {
            String query = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
            guildId = guildManager.findGuildByNameOrTag(query).map(Guild::getId).orElse(null);
        }
        OperationResult<Guild> res = guildManager.acceptInvite(player.getUniqueId(), player.getName(), guildId);
        if (res.success()) {
            visualManager.send(player, "&a" + res.message());
            visualManager.notifyGuild(res.value(), "&f" + player.getName() + " &aentrou na guilda!", player.getUniqueId());
        } else {
            visualManager.send(player, "&c" + res.message());
        }
    }

    private void handleDecline(Player player, String[] args) {
        UUID guildId = null;
        if (args.length >= 2) {
            String query = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
            guildId = guildManager.findGuildByNameOrTag(query).map(Guild::getId).orElse(null);
        }
        OperationResult<Void> res = guildManager.declineInvite(player.getUniqueId(), guildId);
        visualManager.send(player, (res.success() ? "&e" : "&c") + res.message());
    }

    private void handleLeave(Player player) {
        Optional<Guild> before = guildManager.getGuildOf(player.getUniqueId());
        OperationResult<Guild> res = guildManager.leaveGuild(player.getUniqueId());
        visualManager.send(player, (res.success() ? "&e" : "&c") + res.message());
        if (res.success() && before.isPresent()) {
            visualManager.notifyGuild(before.get(), "&f" + player.getName() + " &esaiu da guilda.", player.getUniqueId());
        }
    }

    private void handleDisband(Player player) {
        Optional<Guild> before = guildManager.getGuildOf(player.getUniqueId());
        OperationResult<Guild> res = guildManager.disbandGuild(player.getUniqueId());
        visualManager.send(player, (res.success() ? "&e" : "&c") + res.message());
        if (res.success() && before.isPresent()) {
            visualManager.notifyGuild(before.get(),
                    "&cA guilda &f" + before.get().getName() + " &cfoi desfeita pelo líder.",
                    player.getUniqueId());
        }
    }

    private void handleKick(Player player, String[] args) {
        if (args.length < 2) {
            visualManager.send(player, "&eUso: &f/guild expulsar <membro>");
            return;
        }
        Optional<Guild> guildOpt = guildManager.getGuildOf(player.getUniqueId());
        if (guildOpt.isEmpty()) {
            visualManager.send(player, "&cVocê não está em nenhuma guilda.");
            return;
        }
        Guild guild = guildOpt.get();
        Optional<GuildMember> target = findMemberByName(guild, args[1]);
        if (target.isEmpty()) {
            visualManager.send(player, "&cMembro &f" + args[1] + " &cnão encontrado na guilda.");
            return;
        }
        OperationResult<GuildMember> res = guildManager.kickMember(player.getUniqueId(), target.get().getUuid());
        visualManager.send(player, (res.success() ? "&a" : "&c") + res.message());
        if (res.success()) {
            Player kicked = Bukkit.getPlayer(target.get().getUuid());
            if (kicked != null) {
                visualManager.send(kicked, "&cVocê foi expulso da guilda &f" + guild.getName() + "&c.");
            }
        }
    }

    private void handleRoleChange(Player player, String[] args, GuildRole role) {
        if (args.length < 2) {
            visualManager.send(player, "&eUso: &f/guild " + args[0].toLowerCase(Locale.ROOT) + " <membro>");
            return;
        }
        Optional<Guild> guildOpt = guildManager.getGuildOf(player.getUniqueId());
        if (guildOpt.isEmpty()) {
            visualManager.send(player, "&cVocê não está em nenhuma guilda.");
            return;
        }
        Optional<GuildMember> target = findMemberByName(guildOpt.get(), args[1]);
        if (target.isEmpty()) {
            visualManager.send(player, "&cMembro &f" + args[1] + " &cnão encontrado na guilda.");
            return;
        }
        OperationResult<GuildMember> res = guildManager.setMemberRole(player.getUniqueId(), target.get().getUuid(), role);
        visualManager.send(player, (res.success() ? "&a" : "&c") + res.message());
    }

    private void handleTransfer(Player player, String[] args) {
        if (args.length < 2) {
            visualManager.send(player, "&eUso: &f/guild transferir <membro>");
            return;
        }
        Optional<Guild> guildOpt = guildManager.getGuildOf(player.getUniqueId());
        if (guildOpt.isEmpty()) {
            visualManager.send(player, "&cVocê não está em nenhuma guilda.");
            return;
        }
        Guild guild = guildOpt.get();
        Optional<GuildMember> target = findMemberByName(guild, args[1]);
        if (target.isEmpty()) {
            visualManager.send(player, "&cMembro &f" + args[1] + " &cnão encontrado na guilda.");
            return;
        }
        OperationResult<GuildMember> res = guildManager.transferLeadership(player.getUniqueId(), target.get().getUuid());
        visualManager.send(player, (res.success() ? "&a" : "&c") + res.message());
        if (res.success()) {
            visualManager.notifyGuild(guild,
                    "&6" + target.get().getLastKnownName() + " &eagora é o novo Líder da guilda!",
                    player.getUniqueId());
        }
    }

    private void handleTag(Player player, String[] args) {
        if (args.length < 2) {
            visualManager.send(player, "&eUso: &f/guild tag <nova_tag>");
            return;
        }
        OperationResult<Guild> res = guildManager.updateAppearance(player.getUniqueId(), null, args[1], null);
        visualManager.send(player, (res.success() ? "&a" : "&c") + res.message());
    }

    private void handleColor(Player player, String[] args) {
        if (args.length < 2) {
            String colors = String.join("&7, ", Arrays.stream(GuildColor.values())
                    .map(c -> c.getLegacyCode() + c.name().toLowerCase(Locale.ROOT))
                    .toList());
            visualManager.send(player, "&eUso: &f/guild cor <cor>");
            visualManager.send(player, "&7Cores disponíveis: " + colors);
            return;
        }
        Optional<GuildColor> colorOpt = GuildColor.parse(args[1]);
        if (colorOpt.isEmpty()) {
            visualManager.send(player, "&cCor inválida. Use &f/guild cor &cpara ver as opções.");
            return;
        }
        OperationResult<Guild> res = guildManager.updateAppearance(player.getUniqueId(), null, null, colorOpt.get());
        visualManager.send(player, (res.success() ? "&a" : "&c") + res.message());
    }

    private void handleRename(Player player, String[] args) {
        if (args.length < 2) {
            visualManager.send(player, "&eUso: &f/guild renomear <novo nome>");
            return;
        }
        String newName = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
        OperationResult<Guild> res = guildManager.updateAppearance(player.getUniqueId(), newName, null, null);
        visualManager.send(player, (res.success() ? "&a" : "&c") + res.message());
    }

    private void handleBanner(Player player, String[] args) {
        Optional<Guild> guildOpt = guildManager.getGuildOf(player.getUniqueId());
        if (guildOpt.isEmpty()) {
            visualManager.send(player, "&cVocê não está em nenhuma guilda.");
            return;
        }
        String action = args.length >= 2 ? args[1].toLowerCase(Locale.ROOT) : "definir";
        switch (action) {
            case "definir", "set", "setar" -> platformUI.setBannerFromHand(player);
            case "pegar", "get", "claim" -> platformUI.giveBannerCopy(player, guildOpt.get());
            case "remover", "remove", "limpar", "clear" -> platformUI.removeBanner(player);
            default -> visualManager.send(player, "&eUso: &f/guild bandeira [definir|pegar|remover]");
        }
    }

    private void handleRelation(Player player, String[] args, GuildRelationType targetType) {
        if (args.length < 2) {
            platformUI.openDiplomacy(player);
            return;
        }
        Optional<Guild> ownOpt = guildManager.getGuildOf(player.getUniqueId());
        if (ownOpt.isEmpty()) {
            visualManager.send(player, "&cVocê não está em nenhuma guilda.");
            return;
        }
        String query = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
        Optional<Guild> targetOpt = guildManager.findGuildByNameOrTag(query);
        if (targetOpt.isEmpty()) {
            visualManager.send(player, "&cGuilda &f" + query + " &cnão encontrada.");
            return;
        }
        Guild own = ownOpt.get();
        Guild target = targetOpt.get();

        switch (targetType) {
            case ALLY -> {
                OperationResult<GuildRelationType> res = guildManager.requestOrAcceptAlly(player.getUniqueId(), target.getId());
                visualManager.send(player, (res.success() ? "&a" : "&c") + res.message());
                if (res.success()) {
                    if (res.value() == GuildRelationType.ALLY) {
                        visualManager.notifyGuild(target, "&aAgora vocês são aliados da guilda &f" + own.getName() + "&a!", null);
                    } else {
                        platformUI.notifyAllyRequest(own, target);
                    }
                }
            }
            case RIVAL -> {
                OperationResult<GuildRelationType> res = guildManager.setRival(player.getUniqueId(), target.getId());
                visualManager.send(player, (res.success() ? "&e" : "&c") + res.message());
                if (res.success()) {
                    visualManager.notifyGuild(target, "&cA guilda &f" + own.getName() + " &cmarcou vocês como rivais.", null);
                }
            }
            case NEUTRAL -> {
                OperationResult<GuildRelationType> res = guildManager.setNeutral(player.getUniqueId(), target.getId());
                visualManager.send(player, (res.success() ? "&e" : "&c") + res.message());
            }
        }
    }

    private void handleInfo(Player player, String[] args) {
        Optional<Guild> guildOpt;
        if (args.length >= 2) {
            String query = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
            guildOpt = guildManager.findGuildByNameOrTag(query);
        } else {
            guildOpt = guildManager.getGuildOf(player.getUniqueId());
        }
        if (guildOpt.isEmpty()) {
            visualManager.send(player, "&cGuilda não encontrada.");
            return;
        }
        platformUI.showGuildInfo(player, guildOpt.get());
    }

    private void handleChatToggle(Player player, String[] args) {
        Optional<Guild> guildOpt = guildManager.getGuildOf(player.getUniqueId());
        if (guildOpt.isEmpty()) {
            visualManager.send(player, "&cVocê não está em nenhuma guilda.");
            return;
        }
        if (args.length >= 2) {
            String msg = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
            visualManager.sendGuildChat(guildOpt.get(), player, msg);
            return;
        }
        boolean enabled = guildManager.toggleGuildChat(player.getUniqueId());
        visualManager.send(player, enabled
                ? "&aChat da guilda &lATIVADO&a! Suas mensagens agora vão só para a guilda."
                : "&eChat da guilda &lDESATIVADO&e! Você voltou para o chat normal.");
    }

    private void sendHelp(Player player) {
        visualManager.sendRaw(player, "&8&m----------------------------------------");
        visualManager.sendRaw(player, "  &6&lLost Guilds &7- Comandos");
        visualManager.sendRaw(player, "  &e/guild &7- Abre o menu visual (PC e Celular)");
        visualManager.sendRaw(player, "  &e/guild criar <TAG> <Nome> &7- Cria uma guilda");
        visualManager.sendRaw(player, "  &e/guild convidar <jogador> &7- Convida alguém");
        visualManager.sendRaw(player, "  &e/guild aceitar [tag] &7- Aceita um convite");
        visualManager.sendRaw(player, "  &e/guild recusar [tag] &7- Recusa um convite");
        visualManager.sendRaw(player, "  &e/guild tag <nova> &7| &e/guild cor <cor> &7| &e/guild renomear <nome>");
        visualManager.sendRaw(player, "  &e/guild bandeira [definir|pegar|remover] &7- Define a bandeira na mão");
        visualManager.sendRaw(player, "  &e/guild chest &7(ou &e/guild bau&7) - Abre o baú compartilhado da guilda");
        visualManager.sendRaw(player, "  &e/guild sethome &7| &e/guild home &7| &e/guild delhome &7- Coordenadas da base (sem TP)");
        visualManager.sendRaw(player, "  &e/guild aliada/rival/neutra <tag> &7| &e/guild diplomacia");
        visualManager.sendRaw(player, "  &e/guild promover/rebaixar/expulsar <membro>");
        visualManager.sendRaw(player, "  &e/guild transferir <membro> &7- Passa a liderança");
        visualManager.sendRaw(player, "  &e/guild info [tag] &7| &e/guild listar &7| &e/guild sair");
        visualManager.sendRaw(player, "  &e/gc [mensagem] &7- Chat da guilda (ou ativa/desativa)");
        visualManager.sendRaw(player, "&8&m----------------------------------------");
    }

    private Optional<GuildMember> findMemberByName(Guild guild, String name) {
        return guild.getMembers().stream()
                .filter(m -> m.getLastKnownName().equalsIgnoreCase(name))
                .findFirst();
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return SUBCOMMANDS.stream()
                    .filter(s -> !s.equals("reload") || sender.hasPermission("lostguilds.admin"))
                    .filter(s -> s.startsWith(prefix))
                    .toList();
        }
        if (!(sender instanceof Player player)) {
            return List.of();
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        String current = args[args.length - 1].toLowerCase(Locale.ROOT);

        if (args.length == 2) {
            return switch (sub) {
                case "convidar", "invite" -> Bukkit.getOnlinePlayers().stream()
                        .filter(p -> !p.getUniqueId().equals(player.getUniqueId()))
                        .filter(p -> guildManager.getGuildOf(p.getUniqueId()).isEmpty())
                        .map(Player::getName)
                        .filter(n -> n.toLowerCase(Locale.ROOT).startsWith(current))
                        .toList();
                case "expulsar", "kick", "promover", "promote", "rebaixar", "demote", "transferir", "transfer" ->
                        guildManager.getGuildOf(player.getUniqueId())
                                .map(g -> g.getMembers().stream()
                                        .filter(m -> !m.getUuid().equals(player.getUniqueId()))
                                        .map(GuildMember::getLastKnownName)
                                        .filter(n -> n.toLowerCase(Locale.ROOT).startsWith(current))
                                        .toList())
                                .orElse(List.of());
                case "cor", "color" -> Arrays.stream(GuildColor.values())
                        .map(c -> c.name().toLowerCase(Locale.ROOT))
                        .filter(c -> c.startsWith(current))
                        .toList();
                case "info", "aliada", "aliado", "ally", "rival", "inimiga", "neutra", "neutro", "neutral" -> guildManager.getAllGuilds().stream()
                        .map(Guild::getTag)
                        .filter(t -> t.toLowerCase(Locale.ROOT).startsWith(current))
                        .toList();
                case "aceitar", "accept", "recusar", "decline" -> guildManager.getPendingInvites(player.getUniqueId()).stream()
                        .map(GuildInvite::guildTag)
                        .filter(t -> t.toLowerCase(Locale.ROOT).startsWith(current))
                        .toList();
                case "bandeira", "banner" -> List.of("definir", "pegar", "remover").stream()
                        .filter(s -> s.startsWith(current))
                        .toList();
                default -> List.of();
            };
        }
        return List.of();
    }
}
