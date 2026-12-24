package com.lostguilds.ui;

import com.lostguilds.LostGuildsPlugin;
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
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

public final class JavaGui implements Listener {
    private final LostGuildsPlugin plugin;
    private final GuildManager guildManager;
    private final VisualManager visualManager;
    private final PlatformUI platformUI;

    public JavaGui(LostGuildsPlugin plugin, GuildManager guildManager, VisualManager visualManager, PlatformUI platformUI) {
        this.plugin = plugin;
        this.guildManager = guildManager;
        this.visualManager = visualManager;
        this.platformUI = platformUI;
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
        MenuHolder holder = new MenuHolder();
        Inventory inv = Bukkit.createInventory(holder, 27, visualManager.colorize("&6&lLost Guilds"));
        holder.setInventory(inv);
        fillBorder(inv);

        List<GuildInvite> invites = guildManager.getPendingInvites(player.getUniqueId());

        if (player.hasPermission("lostguilds.create")) {
            setButton(holder, inv, 11,
                    createItem(Material.NETHER_STAR, "&a&lCriar Guilda", List.of(
                            "&7Crie sua própria guilda visual!",
                            "&7Mostre sua tag no chat e acima da cabeça.",
                            "",
                            "&eClique para criar"
                    )),
                    click -> {
                        player.closeInventory();
                        promptCreateCommand(player);
                    });
        }

        setButton(holder, inv, 13,
                createItem(invites.isEmpty() ? Material.PAPER : Material.WRITABLE_BOOK,
                        "&e&lConvites Pendentes &7(" + invites.size() + ")",
                        List.of(
                                invites.isEmpty() ? "&7Nenhum convite no momento." : "&aVocê tem convites aguardando!",
                                "",
                                "&eClique para abrir"
                        )),
                click -> openInvitesMenu(player));

        setButton(holder, inv, 15,
                createItem(Material.BOOKSHELF, "&b&lListar Guildas", List.of(
                        "&7Veja todas as guildas do servidor.",
                        "",
                        "&eClique para listar"
                )),
                click -> openGuildListMenu(player));

        player.openInventory(inv);
    }

    private void openInGuildMenu(Player player, Guild guild) {
        GuildRole role = guild.getMember(player.getUniqueId())
                .map(GuildMember::getRole)
                .orElse(GuildRole.MEMBER);
        boolean gcEnabled = guildManager.isGuildChatEnabled(player.getUniqueId());

        MenuHolder holder = new MenuHolder();
        Inventory inv = Bukkit.createInventory(holder, 27,
                visualManager.colorize(guild.getColor().getLegacyCode() + "&l[" + guild.getTag() + "] &f" + guild.getName()));
        holder.setInventory(inv);
        fillBorder(inv);

        setButton(holder, inv, 10,
                createItem(Material.PLAYER_HEAD, "&b&lMembros &7(" + guild.getMemberCount() + ")", List.of(
                        "&7Seu cargo: &f" + role.getDisplayName(),
                        "&7Veja e gerencie os membros da guilda.",
                        "",
                        "&eClique para abrir"
                )),
                click -> openMembersMenu(player, guild));

        if (role.canInvite()) {
            setButton(holder, inv, 11,
                    createItem(Material.EMERALD, "&a&lConvidar Jogador", List.of(
                            "&7Escolha um jogador online para convidar.",
                            "",
                            "&eClique para abrir"
                    )),
                    click -> openInvitePlayersMenu(player));
        }

        if (role.canCustomize()) {
            setButton(holder, inv, 12,
                    createItem(guild.getColor().getIcon(), "&6&lCor da Guilda", List.of(
                            "&7Cor atual: " + guild.getColor().getLegacyCode() + guild.getColor().getDisplayName(),
                            "",
                            "&eClique para escolher outra cor"
                    )),
                    click -> openColorPickerMenu(player, guild));

            setButton(holder, inv, 13,
                    createItem(Material.NAME_TAG, "&e&lAlterar Tag / Nome", List.of(
                            "&7Tag atual: &8[" + guild.getColor().getLegacyCode() + guild.getTag() + "&8]",
                            "&7Nome atual: &f" + guild.getName(),
                            "",
                            "&eClique esquerdo: &7Mudar Tag",
                            "&eClique direito: &7Renomear Guilda"
                    )),
                    click -> {
                        player.closeInventory();
                        if (click.getClick().isRightClick()) {
                            promptSuggestCommand(player, "/guild renomear ", "&eClique aqui para renomear a guilda: &f/guild renomear <novo nome>");
                        } else {
                            promptSuggestCommand(player, "/guild tag ", "&eClique aqui para alterar a tag: &f/guild tag <nova tag>");
                        }
                    });
        }

        setButton(holder, inv, 14,
                createGuildBannerItem(guild, role),
                click -> {
                    if (role.canCustomize() && click.getClick() == ClickType.SHIFT_RIGHT && guild.hasBanner()) {
                        platformUI.removeBanner(player);
                        openInGuildMenu(player, guild);
                    } else if (click.getClick().isRightClick() && guild.hasBanner() && platformUI.isBannerClaimAllowed()) {
                        platformUI.giveBannerCopy(player, guild);
                    } else if (role.canCustomize()) {
                        platformUI.setBannerFromHand(player);
                        openInGuildMenu(player, guild);
                    } else if (guild.hasBanner() && platformUI.isBannerClaimAllowed()) {
                        platformUI.giveBannerCopy(player, guild);
                    }
                });

        setButton(holder, inv, 15,
                createItem(gcEnabled ? Material.LIME_DYE : Material.GRAY_DYE,
                        gcEnabled ? "&a&lChat da Guilda: ATIVADO" : "&7&lChat da Guilda: DESATIVADO",
                        List.of(
                                "&7Alterne para conversar direto no chat da guilda.",
                                "&7Ou use &f/gc <mensagem>&7.",
                                "",
                                "&eClique para alternar"
                        )),
                click -> {
                    boolean nowOn = guildManager.toggleGuildChat(player.getUniqueId());
                    visualManager.send(player, nowOn
                            ? "&aChat da guilda &lATIVADO&a!"
                            : "&eChat da guilda &lDESATIVADO&e!");
                    openInGuildMenu(player, guild);
                });

        setButton(holder, inv, 22,
                createItem(Material.BOOKSHELF, "&f&lListar Guildas", List.of(
                        "&7Veja todas as guildas do servidor.",
                        "",
                        "&eClique para abrir"
                )),
                click -> openGuildListMenu(player));

        if (platformUI.isChestEnabled()) {
            setButton(holder, inv, 20,
                    createItem(Material.ENDER_CHEST, "&5&lBaú da Guilda", List.of(
                            "&7Ender Chest compartilhado da guilda (27 slots).",
                            "&7Ou use &f/guild chest&7.",
                            "",
                            "&eClique para abrir"
                    )),
                    click -> platformUI.openGuildChest(player));
        }

        int allyCount = guildManager.getRelatedGuilds(guild.getId(), GuildRelationType.ALLY).size();
        int rivalCount = guildManager.getRelatedGuilds(guild.getId(), GuildRelationType.RIVAL).size();
        int pendingAllies = guildManager.getPendingAllyRequests(guild.getId()).size();
        List<String> diploLore = new java.util.ArrayList<>();
        diploLore.add("&aAliadas: &f" + allyCount);
        diploLore.add("&cRivais: &f" + rivalCount);
        if (pendingAllies > 0) {
            diploLore.add("&ePedidos de aliança: &f" + pendingAllies);
        }
        diploLore.add("");
        diploLore.add("&eClique para abrir");
        setButton(holder, inv, 24,
                createItem(Material.SHIELD, "&3&lDiplomacia", diploLore),
                click -> openDiplomacyMenu(player, guild));

        List<String> homeLore = new java.util.ArrayList<>();
        if (guild.hasHome()) {
            homeLore.add("&7Coordenadas: &f" + guild.getHome().formatCoordinates());
        } else {
            homeLore.add("&7Nenhuma base marcada ainda.");
        }
        homeLore.add("");
        if (role == GuildRole.LEADER) {
            homeLore.add("&eClique esquerdo: &aMarcar base aqui");
        }
        if (guild.hasHome()) {
            homeLore.add("&eClique direito: &bMostrar no chat");
        }
        if (role == GuildRole.LEADER && guild.hasHome()) {
            homeLore.add("&cShift + Direito: &cRemover base");
        }
        setButton(holder, inv, 21,
                createItem(Material.COMPASS, "&e&lBase da Guilda", homeLore),
                click -> {
                    if (role == GuildRole.LEADER && click.getClick() == ClickType.SHIFT_RIGHT && guild.hasHome()) {
                        platformUI.clearHome(player);
                        openInGuildMenu(player, guild);
                    } else if (click.getClick().isRightClick() && guild.hasHome()) {
                        player.closeInventory();
                        platformUI.showHomeCoordinates(player);
                    } else if (role == GuildRole.LEADER && click.getClick().isLeftClick()) {
                        platformUI.setHomeHere(player);
                        openInGuildMenu(player, guild);
                    }
                });

        if (role == GuildRole.LEADER) {
            setButton(holder, inv, 16,
                    createItem(Material.BARRIER, "&c&lDesfazer Guilda", List.of(
                            "&7Apaga permanentemente esta guilda.",
                            "",
                            "&cClique para confirmar"
                    )),
                    click -> openConfirmMenu(player, "&c&lDesfazer " + guild.getName() + "?", () -> {
                        OperationResult<Guild> res = guildManager.disbandGuild(player.getUniqueId());
                        visualManager.send(player, (res.success() ? "&e" : "&c") + res.message());
                        if (res.success()) {
                            visualManager.notifyGuild(guild,
                                    "&cA guilda &f" + guild.getName() + " &cfoi desfeita pelo líder.",
                                    player.getUniqueId());
                        }
                        player.closeInventory();
                    }));
        } else {
            setButton(holder, inv, 16,
                    createItem(Material.OAK_DOOR, "&c&lSair da Guilda", List.of(
                            "&7Deixar a guilda atual.",
                            "",
                            "&cClique para confirmar"
                    )),
                    click -> openConfirmMenu(player, "&c&lSair de " + guild.getName() + "?", () -> {
                        OperationResult<Guild> res = guildManager.leaveGuild(player.getUniqueId());
                        visualManager.send(player, (res.success() ? "&e" : "&c") + res.message());
                        if (res.success()) {
                            visualManager.notifyGuild(guild,
                                    "&f" + player.getName() + " &esaiu da guilda.",
                                    player.getUniqueId());
                        }
                        player.closeInventory();
                    }));
        }

        player.openInventory(inv);
    }

    private void openMembersMenu(Player player, Guild guild) {
        GuildRole actorRole = guild.getMember(player.getUniqueId())
                .map(GuildMember::getRole)
                .orElse(GuildRole.MEMBER);

        MenuHolder holder = new MenuHolder();
        Inventory inv = Bukkit.createInventory(holder, 54, visualManager.colorize("&b&lMembros - " + guild.getTag()));
        holder.setInventory(inv);

        List<GuildMember> members = guild.getMembersSorted();
        int slot = 0;
        for (GuildMember member : members) {
            if (slot >= 45) {
                break;
            }
            boolean online = Bukkit.getPlayer(member.getUuid()) != null;
            List<String> lore = new java.util.ArrayList<>();
            lore.add("&7Cargo: &f" + member.getRole().getDisplayName());
            lore.add("&7Status: " + (online ? "&aOnline" : "&7Offline"));

            boolean canPromoteOrDemote = actorRole.canManageRoles() && !member.getUuid().equals(player.getUniqueId());
            boolean canKick = actorRole.canKick(member.getRole()) && !member.getUuid().equals(player.getUniqueId());

            if (canPromoteOrDemote) {
                lore.add("");
                lore.add(member.getRole() == GuildRole.MEMBER
                        ? "&eClique esquerdo: &bPromover para Oficial"
                        : "&eClique esquerdo: &eRebaixar para Membro");
            }
            if (canKick) {
                lore.add("&cShift + Direito: &cExpulsar");
            }

            ItemStack head = createPlayerHead(member.getUuid(),
                    (online ? "&a" : "&7") + member.getRole().getChatPrefix() + member.getLastKnownName(), lore);

            setButton(holder, inv, slot++, head, click -> {
                if (canKick && click.getClick() == ClickType.SHIFT_RIGHT) {
                    OperationResult<GuildMember> res = guildManager.kickMember(player.getUniqueId(), member.getUuid());
                    visualManager.send(player, (res.success() ? "&a" : "&c") + res.message());
                    if (res.success()) {
                        Player kicked = Bukkit.getPlayer(member.getUuid());
                        if (kicked != null) {
                            visualManager.send(kicked, "&cVocê foi expulso da guilda &f" + guild.getName() + "&c.");
                        }
                    }
                    openMembersMenu(player, guild);
                } else if (canPromoteOrDemote && click.getClick().isLeftClick()) {
                    GuildRole nextRole = member.getRole() == GuildRole.MEMBER ? GuildRole.OFFICER : GuildRole.MEMBER;
                    OperationResult<GuildMember> res = guildManager.setMemberRole(player.getUniqueId(), member.getUuid(), nextRole);
                    visualManager.send(player, (res.success() ? "&a" : "&c") + res.message());
                    openMembersMenu(player, guild);
                }
            });
        }

        setButton(holder, inv, 49, createItem(Material.ARROW, "&7Voltar", List.of()), click -> openMainMenu(player));
        player.openInventory(inv);
    }

    private void openInvitePlayersMenu(Player player) {
        MenuHolder holder = new MenuHolder();
        Inventory inv = Bukkit.createInventory(holder, 54, visualManager.colorize("&a&lConvidar Jogador"));
        holder.setInventory(inv);

        List<Player> candidates = Bukkit.getOnlinePlayers().stream()
                .filter(p -> !p.getUniqueId().equals(player.getUniqueId()))
                .filter(p -> guildManager.getGuildOf(p.getUniqueId()).isEmpty())
                .map(p -> (Player) p)
                .toList();

        int slot = 0;
        for (Player target : candidates) {
            if (slot >= 45) {
                break;
            }
            ItemStack head = createPlayerHead(target.getUniqueId(), "&f" + target.getName(), List.of(
                    "&7Sem guilda",
                    "",
                    "&aClique para convidar"
            ));
            setButton(holder, inv, slot++, head, click -> {
                if (!target.isOnline()) {
                    visualManager.send(player, "&cEsse jogador saiu do servidor.");
                    openInvitePlayersMenu(player);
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
                player.closeInventory();
            });
        }

        if (candidates.isEmpty()) {
            inv.setItem(22, createItem(Material.BARRIER, "&7Nenhum jogador disponível",
                    List.of("&7Todos os jogadores online já estão em guildas.")));
        }

        setButton(holder, inv, 49, createItem(Material.ARROW, "&7Voltar", List.of()), click -> openMainMenu(player));
        player.openInventory(inv);
    }

    private void openColorPickerMenu(Player player, Guild guild) {
        MenuHolder holder = new MenuHolder();
        Inventory inv = Bukkit.createInventory(holder, 27, visualManager.colorize("&6&lEscolha a Cor da Tag"));
        holder.setInventory(inv);

        int slot = 0;
        for (GuildColor color : GuildColor.values()) {
            boolean selected = color == guild.getColor();
            ItemStack item = createItem(color.getIcon(),
                    color.getLegacyCode() + color.getDisplayName() + (selected ? " &a(Atual)" : ""),
                    List.of(
                            "&7Prévia: &8[" + color.getLegacyCode() + guild.getTag() + "&8] &f" + player.getName(),
                            "",
                            "&eClique para aplicar"
                    ));
            setButton(holder, inv, slot++, item, click -> {
                OperationResult<Guild> res = guildManager.updateAppearance(player.getUniqueId(), null, null, color);
                visualManager.send(player, (res.success() ? "&a" : "&c") + res.message());
                openMainMenu(player);
            });
        }

        setButton(holder, inv, 22, createItem(Material.ARROW, "&7Voltar", List.of()), click -> openMainMenu(player));
        player.openInventory(inv);
    }

    public void openInvitesMenu(Player player) {
        MenuHolder holder = new MenuHolder();
        Inventory inv = Bukkit.createInventory(holder, 27, visualManager.colorize("&e&lConvites Pendentes"));
        holder.setInventory(inv);

        List<GuildInvite> invites = guildManager.getPendingInvites(player.getUniqueId());
        int slot = 0;
        for (GuildInvite invite : invites) {
            if (slot >= 18) {
                break;
            }
            ItemStack item = createItem(invite.guildColor().getIcon(),
                    invite.guildColor().getLegacyCode() + "[" + invite.guildTag() + "] &f" + invite.guildName(),
                    List.of(
                            "&7Convidado por: &f" + invite.inviterName(),
                            "",
                            "&aClique esquerdo: &7Aceitar",
                            "&cClique direito: &7Recusar"
                    ));
            setButton(holder, inv, slot++, item, click -> {
                if (click.getClick().isRightClick()) {
                    OperationResult<Void> res = guildManager.declineInvite(player.getUniqueId(), invite.guildId());
                    visualManager.send(player, "&e" + res.message());
                    openInvitesMenu(player);
                } else {
                    OperationResult<Guild> res = guildManager.acceptInvite(
                            player.getUniqueId(), player.getName(), invite.guildId());
                    if (res.success()) {
                        visualManager.send(player, "&a" + res.message());
                        visualManager.notifyGuild(res.value(),
                                "&f" + player.getName() + " &aentrou na guilda!", player.getUniqueId());
                        openMainMenu(player);
                    } else {
                        visualManager.send(player, "&c" + res.message());
                        openInvitesMenu(player);
                    }
                }
            });
        }

        if (invites.isEmpty()) {
            inv.setItem(13, createItem(Material.PAPER, "&7Sem convites pendentes", List.of()));
        }

        setButton(holder, inv, 22, createItem(Material.ARROW, "&7Voltar", List.of()), click -> openMainMenu(player));
        player.openInventory(inv);
    }

    public void openGuildListMenu(Player player) {
        MenuHolder holder = new MenuHolder();
        Inventory inv = Bukkit.createInventory(holder, 54, visualManager.colorize("&6&lGuildas do Servidor"));
        holder.setInventory(inv);

        List<Guild> guilds = guildManager.getAllGuilds();
        int slot = 0;
        for (Guild g : guilds) {
            if (slot >= 45) {
                break;
            }
            String leaderName = g.getLeader().map(GuildMember::getLastKnownName).orElse("Nenhum");
            String itemName = g.getColor().getLegacyCode() + "[" + g.getTag() + "] &f" + g.getName();
            List<String> lore = List.of(
                    "&7Líder: &f" + leaderName,
                    "&7Membros: &f" + g.getMemberCount(),
                    "",
                    "&eClique para ver detalhes"
            );
            ItemStack item = g.hasBanner()
                    ? BannerSerializer.deserialize(g.getBannerData(), visualManager.colorize(itemName),
                            lore.stream().map(visualManager::colorize).toList())
                    : createItem(g.getColor().getIcon(), itemName, lore);
            setButton(holder, inv, slot++, item, click -> {
                player.closeInventory();
                platformUI.showGuildInfo(player, g);
            });
        }

        if (guilds.isEmpty()) {
            inv.setItem(22, createItem(Material.BARRIER, "&7Nenhuma guilda criada ainda", List.of()));
        }

        setButton(holder, inv, 49, createItem(Material.ARROW, "&7Voltar", List.of()), click -> openMainMenu(player));
        player.openInventory(inv);
    }

    public void openDiplomacyMenu(Player player, Guild guild) {
        GuildRole actorRole = guild.getMember(player.getUniqueId())
                .map(GuildMember::getRole)
                .orElse(GuildRole.MEMBER);
        boolean canEdit = actorRole.canInvite();

        MenuHolder holder = new MenuHolder();
        Inventory inv = Bukkit.createInventory(holder, 54, visualManager.colorize("&3&lDiplomacia - " + guild.getTag()));
        holder.setInventory(inv);

        List<Guild> others = guildManager.getAllGuilds().stream()
                .filter(g -> !g.getId().equals(guild.getId()))
                .toList();
        var pendingFrom = guildManager.getPendingAllyRequests(guild.getId()).stream()
                .map(r -> r.requesterGuildId())
                .collect(java.util.stream.Collectors.toSet());

        int slot = 0;
        for (Guild other : others) {
            if (slot >= 45) {
                break;
            }
            GuildRelationType rel = guildManager.getRelation(guild.getId(), other.getId());
            boolean hasRequest = pendingFrom.contains(other.getId());

            List<String> lore = new java.util.ArrayList<>();
            lore.add("&7Relação: " + rel.getLegacyCode() + rel.getDisplayName());
            if (hasRequest) {
                lore.add("&e★ Esta guilda pediu aliança!");
            }
            lore.add("&7Membros: &f" + other.getMemberCount());
            if (canEdit) {
                lore.add("");
                if (rel != GuildRelationType.ALLY) {
                    lore.add(hasRequest
                            ? "&aClique esquerdo: &7Aceitar aliança"
                            : "&aClique esquerdo: &7Pedir aliança");
                }
                if (rel != GuildRelationType.RIVAL) {
                    lore.add("&cClique direito: &7Marcar como rival");
                }
                if (rel != GuildRelationType.NEUTRAL) {
                    lore.add("&7Shift + Direito: &7Tornar neutra");
                }
            }

            String itemName = other.getColor().getLegacyCode() + "[" + other.getTag() + "] &f" + other.getName();
            ItemStack item = other.hasBanner()
                    ? BannerSerializer.deserialize(other.getBannerData(), visualManager.colorize(itemName),
                            lore.stream().map(visualManager::colorize).toList())
                    : createItem(other.getColor().getIcon(), itemName, lore);

            setButton(holder, inv, slot++, item, click -> {
                if (!canEdit) {
                    return;
                }
                if (click.getClick() == ClickType.SHIFT_RIGHT) {
                    OperationResult<GuildRelationType> res = guildManager.setNeutral(player.getUniqueId(), other.getId());
                    visualManager.send(player, (res.success() ? "&e" : "&c") + res.message());
                } else if (click.getClick().isRightClick()) {
                    OperationResult<GuildRelationType> res = guildManager.setRival(player.getUniqueId(), other.getId());
                    visualManager.send(player, (res.success() ? "&e" : "&c") + res.message());
                    if (res.success()) {
                        visualManager.notifyGuild(other, "&cA guilda &f" + guild.getName() + " &cmarcou vocês como rivais.", null);
                    }
                } else if (click.getClick().isLeftClick()) {
                    OperationResult<GuildRelationType> res = guildManager.requestOrAcceptAlly(player.getUniqueId(), other.getId());
                    visualManager.send(player, (res.success() ? "&a" : "&c") + res.message());
                    if (res.success()) {
                        if (res.value() == GuildRelationType.ALLY) {
                            visualManager.notifyGuild(other, "&aAgora vocês são aliados da guilda &f" + guild.getName() + "&a!", null);
                        } else {
                            platformUI.notifyAllyRequest(guild, other);
                        }
                    }
                }
                openDiplomacyMenu(player, guild);
            });
        }

        if (others.isEmpty()) {
            inv.setItem(22, createItem(Material.BARRIER, "&7Nenhuma outra guilda no servidor", List.of()));
        }

        setButton(holder, inv, 49, createItem(Material.ARROW, "&7Voltar", List.of()), click -> openMainMenu(player));
        player.openInventory(inv);
    }

    private void openConfirmMenu(Player player, String title, Runnable onConfirm) {
        MenuHolder holder = new MenuHolder();
        Inventory inv = Bukkit.createInventory(holder, 27, visualManager.colorize(title));
        holder.setInventory(inv);
        fillBorder(inv);

        setButton(holder, inv, 11, createItem(Material.LIME_WOOL, "&a&lConfirmar", List.of("&7Clique para confirmar")),
                click -> onConfirm.run());
        setButton(holder, inv, 15, createItem(Material.RED_WOOL, "&c&lCancelar", List.of("&7Voltar ao menu")),
                click -> openMainMenu(player));

        player.openInventory(inv);
    }

    public void promptCreateCommand(Player player) {
        promptSuggestCommand(player, "/guild criar ",
                "&eClique aqui para criar sua guilda: &f/guild criar <TAG> <Nome da Guilda>");
    }

    private void promptSuggestCommand(Player player, String commandPrefix, String displayMessage) {
        Component msg = visualManager.colorize(visualManager.getMessagePrefix() + displayMessage)
                .clickEvent(ClickEvent.suggestCommand(commandPrefix))
                .hoverEvent(HoverEvent.showText(visualManager.colorize("&aClique para preencher o comando no chat")));
        player.sendMessage(msg);
    }

    private void fillBorder(Inventory inv) {
        ItemStack filler = createItem(Material.GRAY_STAINED_GLASS_PANE, " ", List.of());
        for (int i = 0; i < inv.getSize(); i++) {
            inv.setItem(i, filler);
        }
    }

    private void setButton(MenuHolder holder, Inventory inv, int slot, ItemStack item, Consumer<InventoryClickEvent> handler) {
        inv.setItem(slot, item);
        holder.putAction(slot, handler);
    }

    private ItemStack createGuildBannerItem(Guild guild, GuildRole role) {
        List<String> lore = new java.util.ArrayList<>();
        lore.add("&7Atual: &f" + BannerSerializer.describe(guild.getBannerData()));
        lore.add("");
        if (role.canCustomize()) {
            lore.add("&eClique esquerdo: &aDefinir bandeira da mão");
        }
        if (guild.hasBanner() && platformUI.isBannerClaimAllowed()) {
            lore.add(role.canCustomize()
                    ? "&eClique direito: &bPegar cópia da bandeira"
                    : "&eClique: &bPegar cópia da bandeira");
        }
        if (role.canCustomize() && guild.hasBanner()) {
            lore.add("&cShift + Direito: &cRemover bandeira");
        }

        Component title = visualManager.colorize("&6&lBandeira da Guilda");
        List<Component> loreComp = lore.stream().map(visualManager::colorize).toList();
        if (guild.hasBanner()) {
            ItemStack custom = BannerSerializer.deserialize(guild.getBannerData(), title, loreComp);
            if (custom != null) {
                return custom;
            }
        }
        return createItem(Material.WHITE_BANNER, "&6&lBandeira da Guilda", lore);
    }

    private ItemStack createItem(Material material, String name, List<String> loreLines) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(visualManager.colorize(name));
            if (loreLines != null && !loreLines.isEmpty()) {
                meta.lore(loreLines.stream().map(visualManager::colorize).toList());
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack createPlayerHead(java.util.UUID uuid, String name, List<String> loreLines) {
        ItemStack stack = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) stack.getItemMeta();
        if (meta != null) {
            meta.setOwningPlayer(Bukkit.getOfflinePlayer(uuid));
            meta.displayName(visualManager.colorize(name));
            if (loreLines != null && !loreLines.isEmpty()) {
                meta.lore(loreLines.stream().map(visualManager::colorize).toList());
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof MenuHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getInventory()) {
            return;
        }
        Consumer<InventoryClickEvent> action = holder.getAction(event.getSlot());
        if (action != null) {
            action.accept(event);
        }
    }

    private static final class MenuHolder implements InventoryHolder {
        private Inventory inventory;
        private final Map<Integer, Consumer<InventoryClickEvent>> actions = new HashMap<>();

        void setInventory(Inventory inventory) {
            this.inventory = inventory;
        }

        void putAction(int slot, Consumer<InventoryClickEvent> action) {
            actions.put(slot, action);
        }

        Consumer<InventoryClickEvent> getAction(int slot) {
            return actions.get(slot);
        }

        @Override
        public @NotNull Inventory getInventory() {
            return inventory;
        }
    }
}
