package com.lostguilds.ui;

import com.lostguilds.LostGuildsPlugin;
import com.lostguilds.model.AllyRequest;
import com.lostguilds.model.Guild;
import com.lostguilds.model.GuildColor;
import com.lostguilds.model.GuildInvite;
import com.lostguilds.model.GuildMember;
import com.lostguilds.model.GuildRelationType;
import com.lostguilds.model.GuildRole;
import com.lostguilds.service.GuildManager;
import com.lostguilds.service.OperationResult;
import com.lostguilds.visual.BannerSerializer;
import com.lostguilds.visual.VisualManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.geysermc.cumulus.form.CustomForm;
import org.geysermc.cumulus.form.ModalForm;
import org.geysermc.cumulus.form.SimpleForm;
import org.geysermc.floodgate.api.FloodgateApi;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class BedrockForms {
    private final LostGuildsPlugin plugin;
    private final GuildManager guildManager;
    private final VisualManager visualManager;
    private final PlatformUI platformUI;

    public BedrockForms(LostGuildsPlugin plugin, GuildManager guildManager, VisualManager visualManager, PlatformUI platformUI) {
        this.plugin = plugin;
        this.guildManager = guildManager;
        this.visualManager = visualManager;
        this.platformUI = platformUI;
    }

    public boolean isBedrockPlayer(UUID uuid) {
        try {
            return FloodgateApi.getInstance().isFloodgatePlayer(uuid);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void sendForm(Player player, org.geysermc.cumulus.form.Form form) {
        FloodgateApi.getInstance().sendForm(player.getUniqueId(), form);
    }

    private void runSync(Runnable action) {
        Bukkit.getScheduler().runTask(plugin, action);
    }

    public void openMainMenu(Player player) {
        Optional<Guild> guildOpt = guildManager.getGuildOf(player.getUniqueId());
        if (guildOpt.isEmpty()) {
            openNoGuildMenu(player);
        } else {
            openInGuildMenu(player, guildOpt.get());
        }
    }

    private void openNoGuildMenu(Player player) {
        List<GuildInvite> invites = guildManager.getPendingInvites(player.getUniqueId());
        String content = "§7Você ainda não faz parte de uma guilda.\n"
                + "§7Crie a sua própria guilda para exibir sua tag no chat e acima da cabeça!";
        if (!invites.isEmpty()) {
            content += "\n\n§eVocê tem §l" + invites.size() + " §r§econvite(s) pendente(s)!";
        }

        SimpleForm.Builder builder = SimpleForm.builder()
                .title("§6§lLost Guilds")
                .content(content);

        List<Runnable> actions = new ArrayList<>();

        if (player.hasPermission("lostguilds.create")) {
            builder.button("§a§lCriar Guilda\n§r§7Escolha nome, tag e cor");
            actions.add(() -> openCreateGuildForm(player, null));
        }

        String inviteLabel = invites.isEmpty()
                ? "§7Ver Convites (0)"
                : "§e§lVer Convites (" + invites.size() + ")\n§r§7Toque para aceitar ou recusar";
        builder.button(inviteLabel);
        actions.add(() -> openInvitesForm(player));

        builder.button("§bListar Guildas\n§r§7Ver todas as guildas do servidor");
        actions.add(() -> openGuildListForm(player));

        builder.validResultHandler(response -> runSync(() -> {
            int idx = response.clickedButtonId();
            if (idx >= 0 && idx < actions.size()) {
                actions.get(idx).run();
            }
        }));

        sendForm(player, builder.build());
    }

    private void openInGuildMenu(Player player, Guild guild) {
        GuildMember self = guild.getMember(player.getUniqueId()).orElse(null);
        GuildRole role = self != null ? self.getRole() : GuildRole.MEMBER;
        boolean gcEnabled = guildManager.isGuildChatEnabled(player.getUniqueId());
        int maxMembers = guildManager.getSettings().maxMembers();
        String membersText = maxMembers > 0
                ? guild.getMemberCount() + "/" + maxMembers
                : String.valueOf(guild.getMemberCount());

        String content = "§7Guilda: §f" + guild.getName()
                + "\n§7Tag: §8[" + guild.getColor().getSectionCode() + guild.getTag() + "§8]"
                + "\n§7Seu cargo: §f" + role.getDisplayName()
                + "\n§7Membros: §f" + membersText
                + "\n§7Chat da Guilda: " + (gcEnabled ? "§aATIVADO" : "§cDESATIVADO");

        SimpleForm.Builder builder = SimpleForm.builder()
                .title(guild.getColor().getSectionCode() + "§l[" + guild.getTag() + "] §r§f" + guild.getName())
                .content(content);

        List<Runnable> actions = new ArrayList<>();

        builder.button("§bMembros (" + guild.getMemberCount() + ")\n§r§7Ver e gerenciar membros");
        actions.add(() -> openMembersForm(player, guild));

        if (platformUI.isChestEnabled()) {
            builder.button("§5§lBaú da Guilda\n§r§7Abrir Ender Chest compartilhado (27 slots)");
            actions.add(() -> platformUI.openGuildChest(player));
        }

        if (role.canInvite()) {
            builder.button("§aConvidar Jogador\n§r§7Escolher jogador online");
            actions.add(() -> openInvitePlayerForm(player));
        }

        if (role.canCustomize()) {
            builder.button("§6Personalizar Visual\n§r§7Alterar nome, tag ou cor");
            actions.add(() -> openCustomizeForm(player, guild, null));
        }

        builder.button(guild.hasBanner()
                ? "§eBandeira da Guilda\n§r§7" + BannerSerializer.describe(guild.getBannerData())
                : "§eBandeira da Guilda\n§r§7Nenhuma definida");
        actions.add(() -> openBannerForm(player, guild));

        int allyCount = guildManager.getRelatedGuilds(guild.getId(), GuildRelationType.ALLY).size();
        int rivalCount = guildManager.getRelatedGuilds(guild.getId(), GuildRelationType.RIVAL).size();
        int pendingAllies = guildManager.getPendingAllyRequests(guild.getId()).size();
        String diploSub = "§a" + allyCount + " aliada(s) §8| §c" + rivalCount + " rival(is)"
                + (pendingAllies > 0 ? " §8| §e" + pendingAllies + " pedido(s)" : "");
        builder.button("§3Diplomacia\n§r" + diploSub);
        actions.add(() -> openDiplomacyForm(player, guild));

        String homeSub = guild.hasHome()
                ? "§f" + guild.getHome().formatShort()
                : "§7Nenhuma marcada";
        builder.button("§eCoordenadas da Base\n§r" + homeSub);
        actions.add(() -> openHomeForm(player, guild));

        builder.button(gcEnabled
                ? "§aChat da Guilda: ATIVADO\n§r§7Toque para voltar ao chat global"
                : "§7Chat da Guilda: DESATIVADO\n§r§7Toque para falar só na guilda");
        actions.add(() -> {
            boolean nowEnabled = guildManager.toggleGuildChat(player.getUniqueId());
            visualManager.send(player, nowEnabled
                    ? "&aChat da guilda &lATIVADO&a! Suas mensagens agora vão só para a guilda."
                    : "&eChat da guilda &lDESATIVADO&e! Você voltou para o chat normal.");
            openMainMenu(player);
        });

        builder.button("§fListar Guildas\n§r§7Ver guildas do servidor");
        actions.add(() -> openGuildListForm(player));

        if (role == GuildRole.LEADER) {
            builder.button("§c§lDesfazer Guilda\n§r§7Apagar a guilda permanentemente");
            actions.add(() -> openConfirmDisbandForm(player, guild));
        } else {
            builder.button("§cSair da Guilda\n§r§7Deixar esta guilda");
            actions.add(() -> openConfirmLeaveForm(player, guild));
        }

        builder.validResultHandler(response -> runSync(() -> {
            int idx = response.clickedButtonId();
            if (idx >= 0 && idx < actions.size()) {
                actions.get(idx).run();
            }
        }));

        sendForm(player, builder.build());
    }

    private void openHomeForm(Player player, Guild guild) {
        GuildRole role = guild.getMember(player.getUniqueId())
                .map(GuildMember::getRole)
                .orElse(GuildRole.MEMBER);

        StringBuilder content = new StringBuilder();
        if (guild.hasHome()) {
            content.append("§7Coordenadas da base:\n")
                    .append("§f").append(guild.getHome().formatCoordinates());
        } else {
            content.append("§7Nenhuma base marcada ainda.");
        }

        SimpleForm.Builder builder = SimpleForm.builder()
                .title("§e§lBase da Guilda")
                .content(content.toString());

        List<Runnable> actions = new ArrayList<>();

        if (role == GuildRole.LEADER) {
            builder.button("§a§lMarcar Base Aqui\n§r§7Salva sua posição atual (só coordenadas)");
            actions.add(() -> {
                platformUI.setHomeHere(player);
                openHomeForm(player, guild);
            });

            if (guild.hasHome()) {
                builder.button("§cRemover Base\n§r§7Apaga as coordenadas salvas");
                actions.add(() -> {
                    platformUI.clearHome(player);
                    openHomeForm(player, guild);
                });
            }
        }

        builder.button("§7Voltar");
        actions.add(() -> openMainMenu(player));

        builder.validResultHandler(response -> runSync(() -> {
            int idx = response.clickedButtonId();
            if (idx >= 0 && idx < actions.size()) {
                actions.get(idx).run();
            }
        }));

        sendForm(player, builder.build());
    }

    private void openBannerForm(Player player, Guild guild) {
        GuildRole role = guild.getMember(player.getUniqueId())
                .map(GuildMember::getRole)
                .orElse(GuildRole.MEMBER);

        StringBuilder content = new StringBuilder();
        content.append("§7Bandeira atual: §f").append(BannerSerializer.describe(guild.getBannerData()));
        if (role.canCustomize()) {
            content.append("\n\n§7Segure qualquer bandeira personalizada na mão principal e toque em §aDefinir Bandeira da Mão§7.");
        }

        SimpleForm.Builder builder = SimpleForm.builder()
                .title("§6§lBandeira da Guilda")
                .content(content.toString());

        List<Runnable> actions = new ArrayList<>();

        if (role.canCustomize()) {
            builder.button("§a§lDefinir Bandeira da Mão\n§r§7Usa a bandeira que você está segurando");
            actions.add(() -> {
                platformUI.setBannerFromHand(player);
                openBannerForm(player, guild);
            });
        }

        if (guild.hasBanner() && platformUI.isBannerClaimAllowed()) {
            builder.button("§bPegar Cópia da Bandeira\n§r§7Receber a bandeira no inventário");
            actions.add(() -> platformUI.giveBannerCopy(player, guild));
        }

        if (role.canCustomize() && guild.hasBanner()) {
            builder.button("§cRemover Bandeira\n§r§7Limpar a bandeira da guilda");
            actions.add(() -> {
                platformUI.removeBanner(player);
                openBannerForm(player, guild);
            });
        }

        builder.button("§7Voltar");
        actions.add(() -> openMainMenu(player));

        builder.validResultHandler(response -> runSync(() -> {
            int idx = response.clickedButtonId();
            if (idx >= 0 && idx < actions.size()) {
                actions.get(idx).run();
            }
        }));

        sendForm(player, builder.build());
    }

    public void openDiplomacyForm(Player player, Guild guild) {
        GuildRole role = guild.getMember(player.getUniqueId())
                .map(GuildMember::getRole)
                .orElse(GuildRole.MEMBER);

        List<Guild> allies = guildManager.getRelatedGuilds(guild.getId(), GuildRelationType.ALLY);
        List<Guild> rivals = guildManager.getRelatedGuilds(guild.getId(), GuildRelationType.RIVAL);
        List<AllyRequest> requests = guildManager.getPendingAllyRequests(guild.getId());

        StringBuilder content = new StringBuilder();
        content.append("§aAliadas (").append(allies.size()).append("): ");
        if (allies.isEmpty()) {
            content.append("§7Nenhuma\n");
        } else {
            content.append(String.join("§7, ", allies.stream().map(g -> "§a[" + g.getTag() + "] " + g.getName()).toList())).append("\n");
        }
        content.append("§cRivais (").append(rivals.size()).append("): ");
        if (rivals.isEmpty()) {
            content.append("§7Nenhuma\n");
        } else {
            content.append(String.join("§7, ", rivals.stream().map(g -> "§c[" + g.getTag() + "] " + g.getName()).toList())).append("\n");
        }
        if (!requests.isEmpty()) {
            content.append("\n§eVocê tem §l").append(requests.size()).append(" §r§epedido(s) de aliança aguardando resposta.");
        }

        SimpleForm.Builder builder = SimpleForm.builder()
                .title("§3§lDiplomacia da Guilda")
                .content(content.toString());

        List<Runnable> actions = new ArrayList<>();

        if (role.canInvite() && !requests.isEmpty()) {
            builder.button("§e§lPedidos de Aliança (" + requests.size() + ")\n§r§7Aceitar ou recusar");
            actions.add(() -> openAllyRequestsForm(player, guild));
        }

        if (role.canInvite()) {
            builder.button("§bGerenciar Aliadas e Rivais\n§r§7Escolher uma guilda do servidor");
            actions.add(() -> openManageDiplomacyGuildsForm(player, guild));
        }

        builder.button("§7Voltar");
        actions.add(() -> openMainMenu(player));

        builder.validResultHandler(response -> runSync(() -> {
            int idx = response.clickedButtonId();
            if (idx >= 0 && idx < actions.size()) {
                actions.get(idx).run();
            }
        }));

        sendForm(player, builder.build());
    }

    private void openAllyRequestsForm(Player player, Guild guild) {
        List<AllyRequest> requests = guildManager.getPendingAllyRequests(guild.getId());
        SimpleForm.Builder builder = SimpleForm.builder()
                .title("§e§lPedidos de Aliança");

        if (requests.isEmpty()) {
            builder.content("§7Nenhum pedido de aliança pendente.");
            builder.button("§7Voltar");
            builder.validResultHandler(r -> runSync(() -> openDiplomacyForm(player, guild)));
            sendForm(player, builder.build());
            return;
        }

        builder.content("§7Toque em uma guilda para aceitar ou recusar a aliança:");
        for (AllyRequest req : requests) {
            builder.button(req.requesterGuildColor().getSectionCode() + "[" + req.requesterGuildTag() + "] §f"
                    + req.requesterGuildName() + "\n§r§eToque para responder");
        }
        builder.button("§7Voltar");

        builder.validResultHandler(response -> runSync(() -> {
            int idx = response.clickedButtonId();
            if (idx >= 0 && idx < requests.size()) {
                AllyRequest req = requests.get(idx);
                ModalForm modal = ModalForm.builder()
                        .title("§eAliança: " + req.requesterGuildName())
                        .content("§7A guilda §f" + req.requesterGuildName() + " §8[" + req.requesterGuildColor().getSectionCode()
                                + req.requesterGuildTag() + "§8] §7quer ser aliada da sua guilda.\n\n§7Aceitar aliança?")
                        .button1("§a§lAceitar Aliança")
                        .button2("§cRecusar")
                        .validResultHandler(mRes -> runSync(() -> {
                            if (mRes.clickedFirst()) {
                                OperationResult<GuildRelationType> res = guildManager.acceptAlly(player.getUniqueId(), req.requesterGuildId());
                                visualManager.send(player, (res.success() ? "&a" : "&c") + res.message());
                                if (res.success()) {
                                    guildManager.getGuildById(req.requesterGuildId()).ifPresent(other ->
                                            visualManager.notifyGuild(other,
                                                    "&aA guilda &f" + guild.getName() + " &aaceitou seu pedido de aliança!", null));
                                }
                            } else {
                                OperationResult<Void> res = guildManager.declineAlly(player.getUniqueId(), req.requesterGuildId());
                                visualManager.send(player, "&e" + res.message());
                            }
                            openDiplomacyForm(player, guild);
                        }))
                        .build();
                sendForm(player, modal);
            } else {
                openDiplomacyForm(player, guild);
            }
        }));

        sendForm(player, builder.build());
    }

    private void openManageDiplomacyGuildsForm(Player player, Guild guild) {
        List<Guild> others = guildManager.getAllGuilds().stream()
                .filter(g -> !g.getId().equals(guild.getId()))
                .toList();

        SimpleForm.Builder builder = SimpleForm.builder()
                .title("§3§lEscolher Guilda");

        if (others.isEmpty()) {
            builder.content("§7Não há outras guildas criadas no servidor ainda.");
            builder.button("§7Voltar");
            builder.validResultHandler(r -> runSync(() -> openDiplomacyForm(player, guild)));
            sendForm(player, builder.build());
            return;
        }

        builder.content("§7Toque em uma guilda para definir como Aliada, Rival ou Neutra:");
        for (Guild other : others) {
            GuildRelationType rel = guildManager.getRelation(guild.getId(), other.getId());
            builder.button(other.getColor().getSectionCode() + "[" + other.getTag() + "] §f" + other.getName()
                    + "\n§r§7Status: " + rel.getSectionCode() + rel.getDisplayName());
        }
        builder.button("§7Voltar");

        builder.validResultHandler(response -> runSync(() -> {
            int idx = response.clickedButtonId();
            if (idx >= 0 && idx < others.size()) {
                openGuildRelationActionForm(player, guild, others.get(idx));
            } else {
                openDiplomacyForm(player, guild);
            }
        }));

        sendForm(player, builder.build());
    }

    private void openGuildRelationActionForm(Player player, Guild guild, Guild target) {
        GuildRelationType current = guildManager.getRelation(guild.getId(), target.getId());
        SimpleForm.Builder builder = SimpleForm.builder()
                .title("§3" + target.getName())
                .content("§7Guilda: §f" + target.getName()
                        + " §8[" + target.getColor().getSectionCode() + target.getTag() + "§8]\n"
                        + "§7Relação atual: " + current.getSectionCode() + current.getDisplayName());

        List<Runnable> actions = new ArrayList<>();

        if (current != GuildRelationType.ALLY) {
            builder.button("§a§lPedir / Aceitar Aliança\n§r§7Marcar como guilda aliada");
            actions.add(() -> {
                OperationResult<GuildRelationType> res = guildManager.requestOrAcceptAlly(player.getUniqueId(), target.getId());
                visualManager.send(player, (res.success() ? "&a" : "&c") + res.message());
                if (res.success()) {
                    if (res.value() == GuildRelationType.ALLY) {
                        visualManager.notifyGuild(target, "&aAgora vocês são aliados da guilda &f" + guild.getName() + "&a!", null);
                    } else {
                        platformUI.notifyAllyRequest(guild, target);
                    }
                }
                openDiplomacyForm(player, guild);
            });
        }

        if (current != GuildRelationType.RIVAL) {
            builder.button("§c§lMarcar como Rival\n§r§7Definir esta guilda como rival");
            actions.add(() -> {
                OperationResult<GuildRelationType> res = guildManager.setRival(player.getUniqueId(), target.getId());
                visualManager.send(player, (res.success() ? "&e" : "&c") + res.message());
                if (res.success()) {
                    visualManager.notifyGuild(target, "&cA guilda &f" + guild.getName() + " &cmarcou vocês como rivais.", null);
                }
                openDiplomacyForm(player, guild);
            });
        }

        if (current != GuildRelationType.NEUTRAL) {
            builder.button("§7Tornar Neutra\n§r§7Remover aliança ou rivalidade");
            actions.add(() -> {
                OperationResult<GuildRelationType> res = guildManager.setNeutral(player.getUniqueId(), target.getId());
                visualManager.send(player, (res.success() ? "&e" : "&c") + res.message());
                openDiplomacyForm(player, guild);
            });
        }

        builder.button("§7Voltar");
        actions.add(() -> openManageDiplomacyGuildsForm(player, guild));

        builder.validResultHandler(response -> runSync(() -> {
            int idx = response.clickedButtonId();
            if (idx >= 0 && idx < actions.size()) {
                actions.get(idx).run();
            }
        }));

        sendForm(player, builder.build());
    }

    public void openCreateGuildForm(Player player, String errorMessage) {
        GuildColor[] colors = GuildColor.values();
        List<String> colorLabels = Arrays.stream(colors)
                .map(c -> c.getSectionCode() + c.getDisplayName())
                .toList();

        CustomForm.Builder builder = CustomForm.builder()
                .title("§6§lCriar Nova Guilda");

        if (errorMessage != null && !errorMessage.isBlank()) {
            builder.label("§c" + errorMessage);
        } else {
            builder.label("§7Preencha os campos abaixo para criar sua guilda:");
        }

        int minName = guildManager.getSettings().minNameLength();
        int maxName = guildManager.getSettings().maxNameLength();
        int minTag = guildManager.getSettings().minTagLength();
        int maxTag = guildManager.getSettings().maxTagLength();

        builder.input("Nome da Guilda (" + minName + "-" + maxName + " letras)", "Ex: Cavaleiros Perdidos")
                .input("Tag Visual (" + minTag + "-" + maxTag + " letras/números)", "Ex: LOST")
                .dropdown("Cor da Tag", colorLabels, 0);

        builder.validResultHandler(response -> runSync(() -> {
            String name = response.asInput(1);
            String tag = response.asInput(2);
            int colorIdx = response.asDropdown(3);
            GuildColor color = (colorIdx >= 0 && colorIdx < colors.length) ? colors[colorIdx] : GuildColor.GOLD;

            OperationResult<Guild> result = guildManager.createGuild(
                    player.getUniqueId(), player.getName(), name, tag, color);
            if (result.success()) {
                visualManager.send(player, "&a" + result.message());
                openMainMenu(player);
            } else {
                openCreateGuildForm(player, result.message());
            }
        }));

        sendForm(player, builder.build());
    }

    private void openCustomizeForm(Player player, Guild guild, String errorMessage) {
        GuildColor[] colors = GuildColor.values();
        List<String> colorLabels = Arrays.stream(colors)
                .map(c -> c.getSectionCode() + c.getDisplayName())
                .toList();
        int currentColorIndex = guild.getColor().ordinal();

        CustomForm.Builder builder = CustomForm.builder()
                .title("§6§lPersonalizar Guilda");

        if (errorMessage != null && !errorMessage.isBlank()) {
            builder.label("§c" + errorMessage);
        } else {
            builder.label("§7Altere o nome, a tag ou a cor exibida no chat e na cabeça:");
        }

        builder.input("Nome da Guilda", "Nome da guilda", guild.getName())
                .input("Tag Visual", "Tag", guild.getTag())
                .dropdown("Cor da Tag", colorLabels, currentColorIndex);

        builder.validResultHandler(response -> runSync(() -> {
            String newName = response.asInput(1);
            String newTag = response.asInput(2);
            int colorIdx = response.asDropdown(3);
            GuildColor newColor = (colorIdx >= 0 && colorIdx < colors.length) ? colors[colorIdx] : guild.getColor();

            OperationResult<Guild> result = guildManager.updateAppearance(
                    player.getUniqueId(), newName, newTag, newColor);
            if (result.success()) {
                visualManager.send(player, "&a" + result.message());
                visualManager.notifyGuild(result.value(),
                        "&eO visual da guilda foi atualizado para &f" + result.value().getName()
                                + " &8[" + result.value().getColor().getLegacyCode() + result.value().getTag() + "&8]&e!",
                        player.getUniqueId());
                openMainMenu(player);
            } else {
                openCustomizeForm(player, guild, result.message());
            }
        }));

        sendForm(player, builder.build());
    }

    private void openInvitePlayerForm(Player player) {
        List<Player> candidates = Bukkit.getOnlinePlayers().stream()
                .filter(p -> !p.getUniqueId().equals(player.getUniqueId()))
                .filter(p -> guildManager.getGuildOf(p.getUniqueId()).isEmpty())
                .map(p -> (Player) p)
                .toList();

        SimpleForm.Builder builder = SimpleForm.builder()
                .title("§a§lConvidar Jogador");

        if (candidates.isEmpty()) {
            builder.content("§7Não há nenhum jogador online sem guilda no momento.");
            builder.button("§7Voltar");
            builder.validResultHandler(r -> runSync(() -> openMainMenu(player)));
            sendForm(player, builder.build());
            return;
        }

        builder.content("§7Toque no jogador que deseja convidar:");
        for (Player candidate : candidates) {
            builder.button("§f" + candidate.getName() + "\n§r§aToque para convidar");
        }
        builder.button("§7Voltar");

        builder.validResultHandler(response -> runSync(() -> {
            int idx = response.clickedButtonId();
            if (idx >= 0 && idx < candidates.size()) {
                Player target = candidates.get(idx);
                if (!target.isOnline()) {
                    visualManager.send(player, "&cEsse jogador saiu do servidor.");
                    openMainMenu(player);
                    return;
                }
                OperationResult<GuildInvite> result = guildManager.invitePlayer(
                        player.getUniqueId(), player.getName(), target.getUniqueId(), target.getName());
                if (result.success()) {
                    visualManager.send(player, "&a" + result.message());
                    platformUI.notifyInviteReceived(target, result.value());
                } else {
                    visualManager.send(player, "&c" + result.message());
                }
            }
            openMainMenu(player);
        }));

        sendForm(player, builder.build());
    }

    public void openInvitesForm(Player player) {
        List<GuildInvite> invites = guildManager.getPendingInvites(player.getUniqueId());
        SimpleForm.Builder builder = SimpleForm.builder()
                .title("§e§lConvites de Guilda");

        if (invites.isEmpty()) {
            builder.content("§7Você não tem nenhum convite pendente no momento.");
            builder.button("§7Voltar");
            builder.validResultHandler(r -> runSync(() -> openMainMenu(player)));
            sendForm(player, builder.build());
            return;
        }

        builder.content("§7Toque em um convite para aceitar ou recusar:");
        for (GuildInvite invite : invites) {
            builder.button(invite.guildColor().getSectionCode() + "[" + invite.guildTag() + "] §f"
                    + invite.guildName() + "\n§r§7Convidado por " + invite.inviterName());
        }
        builder.button("§7Voltar");

        builder.validResultHandler(response -> runSync(() -> {
            int idx = response.clickedButtonId();
            if (idx >= 0 && idx < invites.size()) {
                openInviteDecisionForm(player, invites.get(idx));
            } else {
                openMainMenu(player);
            }
        }));

        sendForm(player, builder.build());
    }

    private void openInviteDecisionForm(Player player, GuildInvite invite) {
        ModalForm form = ModalForm.builder()
                .title("§eConvite: " + invite.guildName())
                .content("§7Você foi convidado por §f" + invite.inviterName()
                        + " §7para entrar na guilda §f" + invite.guildName()
                        + " §8[" + invite.guildColor().getSectionCode() + invite.guildTag() + "§8]§7.\n\n"
                        + "§7Deseja entrar?")
                .button1("§a§lAceitar Convite")
                .button2("§cRecusar")
                .validResultHandler(response -> runSync(() -> {
                    if (response.clickedFirst()) {
                        OperationResult<Guild> res = guildManager.acceptInvite(
                                player.getUniqueId(), player.getName(), invite.guildId());
                        if (res.success()) {
                            visualManager.send(player, "&a" + res.message());
                            visualManager.notifyGuild(res.value(),
                                    "&f" + player.getName() + " &aentrou na guilda!", player.getUniqueId());
                        } else {
                            visualManager.send(player, "&c" + res.message());
                        }
                    } else {
                        OperationResult<Void> res = guildManager.declineInvite(player.getUniqueId(), invite.guildId());
                        visualManager.send(player, "&e" + res.message());
                    }
                    openMainMenu(player);
                }))
                .build();

        sendForm(player, form);
    }

    private void openMembersForm(Player player, Guild guild) {
        List<GuildMember> members = guild.getMembersSorted();
        GuildRole actorRole = guild.getMember(player.getUniqueId())
                .map(GuildMember::getRole)
                .orElse(GuildRole.MEMBER);

        SimpleForm.Builder builder = SimpleForm.builder()
                .title("§b§lMembros (" + members.size() + ")")
                .content(actorRole == GuildRole.MEMBER
                        ? "§7Lista de membros da guilda:"
                        : "§7Toque em um membro para gerenciar cargo ou expulsar:");

        for (GuildMember member : members) {
            boolean online = Bukkit.getPlayer(member.getUuid()) != null;
            String status = online ? "§a● Online" : "§7○ Offline";
            builder.button("§f" + member.getRole().getChatPrefix() + member.getLastKnownName()
                    + "\n§r§7" + member.getRole().getDisplayName() + " §8| " + status);
        }
        builder.button("§7Voltar");

        builder.validResultHandler(response -> runSync(() -> {
            int idx = response.clickedButtonId();
            if (idx >= 0 && idx < members.size()) {
                GuildMember target = members.get(idx);
                if (!target.getUuid().equals(player.getUniqueId())
                        && (actorRole.canManageRoles() || actorRole.canKick(target.getRole()))) {
                    openMemberActionForm(player, guild, actorRole, target);
                    return;
                }
                openMembersForm(player, guild);
                return;
            }
            openMainMenu(player);
        }));

        sendForm(player, builder.build());
    }

    private void openMemberActionForm(Player player, Guild guild, GuildRole actorRole, GuildMember target) {
        SimpleForm.Builder builder = SimpleForm.builder()
                .title("§6Gerenciar: " + target.getLastKnownName())
                .content("§7Jogador: §f" + target.getLastKnownName()
                        + "\n§7Cargo atual: §f" + target.getRole().getDisplayName());

        List<Runnable> actions = new ArrayList<>();

        if (actorRole.canManageRoles()) {
            if (target.getRole() == GuildRole.MEMBER) {
                builder.button("§bPromover para Oficial");
                actions.add(() -> {
                    OperationResult<GuildMember> res = guildManager.setMemberRole(
                            player.getUniqueId(), target.getUuid(), GuildRole.OFFICER);
                    visualManager.send(player, (res.success() ? "&a" : "&c") + res.message());
                    openMembersForm(player, guild);
                });
            } else if (target.getRole() == GuildRole.OFFICER) {
                builder.button("§eRebaixar para Membro");
                actions.add(() -> {
                    OperationResult<GuildMember> res = guildManager.setMemberRole(
                            player.getUniqueId(), target.getUuid(), GuildRole.MEMBER);
                    visualManager.send(player, (res.success() ? "&a" : "&c") + res.message());
                    openMembersForm(player, guild);
                });
            }

            builder.button("§6Transferir Liderança\n§r§7Passar o cargo de Líder");
            actions.add(() -> openConfirmTransferForm(player, guild, target));
        }

        if (actorRole.canKick(target.getRole())) {
            builder.button("§c§lExpulsar da Guilda");
            actions.add(() -> openConfirmKickForm(player, guild, target));
        }

        builder.button("§7Voltar");
        actions.add(() -> openMembersForm(player, guild));

        builder.validResultHandler(response -> runSync(() -> {
            int idx = response.clickedButtonId();
            if (idx >= 0 && idx < actions.size()) {
                actions.get(idx).run();
            }
        }));

        sendForm(player, builder.build());
    }

    private void openConfirmKickForm(Player player, Guild guild, GuildMember target) {
        ModalForm form = ModalForm.builder()
                .title("§cConfirmar Expulsão")
                .content("§7Tem certeza que deseja expulsar §f" + target.getLastKnownName() + " §7da guilda?")
                .button1("§c§lSim, Expulsar")
                .button2("§7Cancelar")
                .validResultHandler(response -> runSync(() -> {
                    if (response.clickedFirst()) {
                        OperationResult<GuildMember> res = guildManager.kickMember(player.getUniqueId(), target.getUuid());
                        visualManager.send(player, (res.success() ? "&a" : "&c") + res.message());
                        if (res.success()) {
                            Player kickedOnline = Bukkit.getPlayer(target.getUuid());
                            if (kickedOnline != null) {
                                visualManager.send(kickedOnline, "&cVocê foi expulso da guilda &f" + guild.getName() + "&c.");
                            }
                        }
                    }
                    openMembersForm(player, guild);
                }))
                .build();
        sendForm(player, form);
    }

    private void openConfirmTransferForm(Player player, Guild guild, GuildMember target) {
        ModalForm form = ModalForm.builder()
                .title("§6Transferir Liderança")
                .content("§7Deseja passar a liderança da guilda §f" + guild.getName()
                        + " §7para §f" + target.getLastKnownName() + "§7?\n\n§eVocê passará a ser Oficial.")
                .button1("§6§lSim, Transferir")
                .button2("§7Cancelar")
                .validResultHandler(response -> runSync(() -> {
                    if (response.clickedFirst()) {
                        OperationResult<GuildMember> res = guildManager.transferLeadership(player.getUniqueId(), target.getUuid());
                        visualManager.send(player, (res.success() ? "&a" : "&c") + res.message());
                        if (res.success()) {
                            visualManager.notifyGuild(guild,
                                    "&6" + target.getLastKnownName() + " &eagora é o novo Líder da guilda!",
                                    player.getUniqueId());
                        }
                    }
                    openMainMenu(player);
                }))
                .build();
        sendForm(player, form);
    }

    private void openConfirmLeaveForm(Player player, Guild guild) {
        ModalForm form = ModalForm.builder()
                .title("§cSair da Guilda")
                .content("§7Tem certeza que deseja sair da guilda §f" + guild.getName() + "§7?")
                .button1("§c§lSim, Sair")
                .button2("§7Cancelar")
                .validResultHandler(response -> runSync(() -> {
                    if (response.clickedFirst()) {
                        OperationResult<Guild> res = guildManager.leaveGuild(player.getUniqueId());
                        visualManager.send(player, (res.success() ? "&e" : "&c") + res.message());
                        if (res.success()) {
                            visualManager.notifyGuild(guild, "&f" + player.getName() + " &esaiu da guilda.", player.getUniqueId());
                        }
                    }
                    openMainMenu(player);
                }))
                .build();
        sendForm(player, form);
    }

    private void openConfirmDisbandForm(Player player, Guild guild) {
        ModalForm form = ModalForm.builder()
                .title("§c§lDesfazer Guilda")
                .content("§cATENÇÃO: §7Isso vai apagar permanentemente a guilda §f" + guild.getName()
                        + " §7e remover todos os " + guild.getMemberCount() + " membros.\n\n§7Deseja continuar?")
                .button1("§c§lSim, Desfazer")
                .button2("§7Cancelar")
                .validResultHandler(response -> runSync(() -> {
                    if (response.clickedFirst()) {
                        OperationResult<Guild> res = guildManager.disbandGuild(player.getUniqueId());
                        visualManager.send(player, (res.success() ? "&e" : "&c") + res.message());
                        if (res.success()) {
                            visualManager.notifyGuild(guild,
                                    "&cA guilda &f" + guild.getName() + " &cfoi desfeita pelo líder.",
                                    player.getUniqueId());
                        }
                    } else {
                        openMainMenu(player);
                    }
                }))
                .build();
        sendForm(player, form);
    }

    public void openGuildListForm(Player player) {
        List<Guild> guilds = guildManager.getAllGuilds();
        SimpleForm.Builder builder = SimpleForm.builder()
                .title("§6§lGuildas do Servidor (" + guilds.size() + ")");

        if (guilds.isEmpty()) {
            builder.content("§7Ainda não existe nenhuma guilda criada no servidor.");
            builder.button("§7Voltar");
            builder.validResultHandler(r -> runSync(() -> openMainMenu(player)));
            sendForm(player, builder.build());
            return;
        }

        builder.content("§7Toque em uma guilda para ver os detalhes:");
        for (Guild g : guilds) {
            builder.button(g.getColor().getSectionCode() + "[" + g.getTag() + "] §f" + g.getName()
                    + "\n§r§7" + g.getMemberCount() + " membro(s)");
        }
        builder.button("§7Voltar");

        builder.validResultHandler(response -> runSync(() -> {
            int idx = response.clickedButtonId();
            if (idx >= 0 && idx < guilds.size()) {
                openGuildInfoForm(player, guilds.get(idx));
            } else {
                openMainMenu(player);
            }
        }));

        sendForm(player, builder.build());
    }

    public void openGuildInfoForm(Player player, Guild guild) {
        String leaderName = guild.getLeader().map(GuildMember::getLastKnownName).orElse("Nenhum");
        StringBuilder sb = new StringBuilder();
        sb.append("§7Nome: §f").append(guild.getName()).append("\n");
        sb.append("§7Tag: §8[").append(guild.getColor().getSectionCode()).append(guild.getTag()).append("§8]\n");
        sb.append("§7Líder: §f").append(leaderName).append("\n");
        if (guild.hasBanner()) {
            sb.append("§7Bandeira: §f").append(BannerSerializer.describe(guild.getBannerData())).append("\n");
        }
        List<Guild> allies = guildManager.getRelatedGuilds(guild.getId(), GuildRelationType.ALLY);
        if (!allies.isEmpty()) {
            sb.append("§aAliadas: ").append(String.join("§7, ", allies.stream().map(g -> "§a[" + g.getTag() + "]").toList())).append("\n");
        }
        List<Guild> rivals = guildManager.getRelatedGuilds(guild.getId(), GuildRelationType.RIVAL);
        if (!rivals.isEmpty()) {
            sb.append("§cRivais: ").append(String.join("§7, ", rivals.stream().map(g -> "§c[" + g.getTag() + "]").toList())).append("\n");
        }
        sb.append("§7Membros (").append(guild.getMemberCount()).append("):\n");

        for (GuildMember m : guild.getMembersSorted()) {
            boolean online = Bukkit.getPlayer(m.getUuid()) != null;
            sb.append(online ? "§a● " : "§7○ ")
                    .append("§f").append(m.getRole().getChatPrefix()).append(m.getLastKnownName())
                    .append(" §8(").append(m.getRole().getDisplayName()).append(")\n");
        }

        SimpleForm form = SimpleForm.builder()
                .title(guild.getColor().getSectionCode() + "[" + guild.getTag() + "] §f" + guild.getName())
                .content(sb.toString())
                .button("§7Voltar")
                .validResultHandler(r -> runSync(() -> openGuildListForm(player)))
                .build();

        sendForm(player, form);
    }
}
