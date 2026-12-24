package com.lostguilds.ui;

import com.lostguilds.LostGuildsPlugin;
import com.lostguilds.chest.GuildChestManager;
import com.lostguilds.model.Guild;
import com.lostguilds.model.GuildHome;
import com.lostguilds.model.GuildInvite;
import com.lostguilds.model.GuildMember;
import com.lostguilds.model.GuildRelationType;
import com.lostguilds.service.GuildManager;
import com.lostguilds.service.OperationResult;
import com.lostguilds.visual.BannerSerializer;
import com.lostguilds.visual.VisualManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Map;

public final class PlatformUI {
    private final LostGuildsPlugin plugin;
    private final GuildManager guildManager;
    private final VisualManager visualManager;
    private final GuildChestManager chestManager;
    private final JavaGui javaGui;
    private final BedrockForms bedrockForms;
    private final boolean floodgatePresent;

    public PlatformUI(LostGuildsPlugin plugin, GuildManager guildManager, VisualManager visualManager, GuildChestManager chestManager) {
        this.plugin = plugin;
        this.guildManager = guildManager;
        this.visualManager = visualManager;
        this.chestManager = chestManager;
        this.javaGui = new JavaGui(plugin, guildManager, visualManager, this);

        boolean hasFloodgate = Bukkit.getPluginManager().isPluginEnabled("floodgate");
        BedrockForms forms = null;
        if (hasFloodgate) {
            try {
                Class.forName("org.geysermc.floodgate.api.FloodgateApi");
                Class.forName("org.geysermc.cumulus.form.SimpleForm");
                forms = new BedrockForms(plugin, guildManager, visualManager, this);
            } catch (Throwable t) {
                hasFloodgate = false;
                plugin.getLogger().warning("Floodgate detectado, mas API indisponivel: " + t.getMessage());
            }
        }
        this.floodgatePresent = hasFloodgate;
        this.bedrockForms = forms;
    }

    public JavaGui getJavaGui() {
        return javaGui;
    }

    public boolean isFloodgateAvailable() {
        return floodgatePresent && bedrockForms != null;
    }

    public boolean isBedrockPlayer(Player player) {
        if (!isFloodgateAvailable()) {
            return false;
        }
        return bedrockForms.isBedrockPlayer(player.getUniqueId());
    }

    public void openMainMenu(Player player) {
        if (isBedrockPlayer(player)) {
            bedrockForms.openMainMenu(player);
        } else {
            javaGui.openMainMenu(player);
        }
    }

    public void openCreateMenu(Player player) {
        if (isBedrockPlayer(player)) {
            bedrockForms.openCreateGuildForm(player, null);
        } else {
            javaGui.promptCreateCommand(player);
        }
    }

    public void openGuildList(Player player) {
        if (isBedrockPlayer(player)) {
            bedrockForms.openGuildListForm(player);
        } else {
            javaGui.openGuildListMenu(player);
        }
    }

    public void openInvites(Player player) {
        if (isBedrockPlayer(player)) {
            bedrockForms.openInvitesForm(player);
        } else {
            javaGui.openInvitesMenu(player);
        }
    }

    public boolean isChestEnabled() {
        return chestManager.isEnabled();
    }

    public void openGuildChest(Player player) {
        chestManager.openChest(player);
    }

    public void openDiplomacy(Player player) {
        var guildOpt = guildManager.getGuildOf(player.getUniqueId());
        if (guildOpt.isEmpty()) {
            visualManager.send(player, "&cVocê não está em nenhuma guilda.");
            return;
        }
        if (isBedrockPlayer(player)) {
            bedrockForms.openDiplomacyForm(player, guildOpt.get());
        } else {
            javaGui.openDiplomacyMenu(player, guildOpt.get());
        }
    }

    public void notifyAllyRequest(Guild requester, Guild target) {
        String tagDisplay = "&8[" + requester.getColor().getLegacyCode() + requester.getTag() + "&8]";
        for (GuildMember member : target.getMembers()) {
            if (!member.getRole().canInvite()) {
                continue;
            }
            Player online = Bukkit.getPlayer(member.getUuid());
            if (online == null || !online.isOnline()) {
                continue;
            }
            visualManager.send(online, "&eA guilda &f" + requester.getName() + " " + tagDisplay
                    + " &epediu aliança com a sua guilda!");
            if (isBedrockPlayer(online)) {
                visualManager.send(online, "&7Abra &f/g &7e toque em &fDiplomacia &7para aceitar ou recusar.");
            } else {
                Component acceptBtn = visualManager.colorize("&a&l[ACEITAR]")
                        .clickEvent(ClickEvent.runCommand("/guild aliada " + requester.getTag()))
                        .hoverEvent(HoverEvent.showText(visualManager.colorize("&aClique para aceitar aliança com " + requester.getName())));
                online.sendMessage(visualManager.colorize(visualManager.getMessagePrefix()).append(acceptBtn));
            }
        }
    }

    public void notifyInviteReceived(Player target, GuildInvite invite) {
        String tagDisplay = "&8[" + invite.guildColor().getLegacyCode() + invite.guildTag() + "&8]";
        if (isBedrockPlayer(target)) {
            visualManager.send(target, "&eVocê recebeu um convite de &f" + invite.inviterName()
                    + " &epara entrar na guilda &f" + invite.guildName() + " " + tagDisplay + "&e!");
            visualManager.send(target, "&7Toque no chat e digite &f/g &7para aceitar ou recusar no menu.");
        } else {
            visualManager.send(target, "&eVocê recebeu um convite de &f" + invite.inviterName()
                    + " &epara entrar na guilda &f" + invite.guildName() + " " + tagDisplay + "&e!");

            Component acceptBtn = visualManager.colorize("&a&l[ACEITAR]")
                    .clickEvent(ClickEvent.runCommand("/guild aceitar " + invite.guildTag()))
                    .hoverEvent(HoverEvent.showText(visualManager.colorize("&aClique para entrar na guilda " + invite.guildName())));
            Component declineBtn = visualManager.colorize("&c&l[RECUSAR]")
                    .clickEvent(ClickEvent.runCommand("/guild recusar " + invite.guildTag()))
                    .hoverEvent(HoverEvent.showText(visualManager.colorize("&cClique para recusar o convite")));

            target.sendMessage(visualManager.colorize(visualManager.getMessagePrefix())
                    .append(acceptBtn)
                    .append(Component.text("  "))
                    .append(declineBtn));
        }
    }

    public void showGuildInfo(Player player, Guild guild) {
        if (isBedrockPlayer(player)) {
            bedrockForms.openGuildInfoForm(player, guild);
            return;
        }
        String tag = "&8[" + guild.getColor().getLegacyCode() + guild.getTag() + "&8]";
        String leaderName = guild.getLeader().map(m -> m.getLastKnownName()).orElse("Nenhum");
        visualManager.sendRaw(player, "&8&m----------------------------------------");
        visualManager.sendRaw(player, "  &6&l" + guild.getName() + " " + tag);
        visualManager.sendRaw(player, "  &7Líder: &f" + leaderName);
        visualManager.sendRaw(player, "  &7Membros: &f" + guild.getMemberCount());
        if (guild.hasBanner()) {
            visualManager.sendRaw(player, "  &7Bandeira: &f" + BannerSerializer.describe(guild.getBannerData()));
        }
        List<Guild> allies = guildManager.getRelatedGuilds(guild.getId(), GuildRelationType.ALLY);
        if (!allies.isEmpty()) {
            String allyTags = String.join("&7, ", allies.stream()
                    .map(g -> "&a[" + g.getTag() + "] " + g.getName()).toList());
            visualManager.sendRaw(player, "  &7Aliadas: " + allyTags);
        }
        List<Guild> rivals = guildManager.getRelatedGuilds(guild.getId(), GuildRelationType.RIVAL);
        if (!rivals.isEmpty()) {
            String rivalTags = String.join("&7, ", rivals.stream()
                    .map(g -> "&c[" + g.getTag() + "] " + g.getName()).toList());
            visualManager.sendRaw(player, "  &7Rivais: " + rivalTags);
        }
        StringBuilder membersLine = new StringBuilder("  &7Lista: ");
        boolean first = true;
        for (var member : guild.getMembersSorted()) {
            if (!first) {
                membersLine.append("&8, ");
            }
            first = false;
            boolean online = Bukkit.getPlayer(member.getUuid()) != null;
            membersLine.append(online ? "&a" : "&7")
                    .append(member.getRole().getChatPrefix())
                    .append(member.getLastKnownName());
        }
        visualManager.sendRaw(player, membersLine.toString());
        visualManager.sendRaw(player, "&8&m----------------------------------------");
    }

    public boolean isBannerClaimAllowed() {
        return plugin.getConfig().getBoolean("guild.allow-banner-claim", true);
    }

    public boolean setBannerFromHand(Player player) {
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (!BannerSerializer.isBanner(hand)) {
            visualManager.send(player, "&cSegure uma bandeira na mão principal para defini-la como bandeira da guilda!");
            return false;
        }
        String serialized = BannerSerializer.serialize(hand);
        OperationResult<Guild> res = guildManager.setBanner(player.getUniqueId(), serialized);
        visualManager.send(player, (res.success() ? "&a" : "&c") + res.message());
        if (res.success()) {
            visualManager.notifyGuild(res.value(),
                    "&eO líder definiu uma nova bandeira para a guilda: &f" + BannerSerializer.describe(serialized) + "&e!",
                    player.getUniqueId());
        }
        return res.success();
    }

    public boolean giveBannerCopy(Player player, Guild guild) {
        if (!isBannerClaimAllowed()) {
            visualManager.send(player, "&cPegar cópia da bandeira está desativado neste servidor.");
            return false;
        }
        if (!guild.hasBanner()) {
            visualManager.send(player, "&cSua guilda ainda não tem uma bandeira definida.");
            return false;
        }
        Component name = visualManager.colorize(
                guild.getColor().getLegacyCode() + "&l[" + guild.getTag() + "] &fBandeira de " + guild.getName());
        List<Component> lore = List.of(
                visualManager.colorize("&7Bandeira oficial da guilda &f" + guild.getName())
        );
        ItemStack banner = BannerSerializer.deserialize(guild.getBannerData(), name, lore);
        if (banner == null) {
            visualManager.send(player, "&cNão foi possível carregar a bandeira da guilda.");
            return false;
        }
        Map<Integer, ItemStack> leftover = player.getInventory().addItem(banner);
        if (!leftover.isEmpty()) {
            leftover.values().forEach(item -> player.getWorld().dropItemNaturally(player.getLocation(), item));
            visualManager.send(player, "&eSeu inventário estava cheio! A bandeira foi dropada aos seus pés.");
        } else {
            visualManager.send(player, "&aVocê recebeu uma cópia da bandeira da guilda!");
        }
        return true;
    }

    public boolean removeBanner(Player player) {
        OperationResult<Guild> res = guildManager.clearBanner(player.getUniqueId());
        visualManager.send(player, (res.success() ? "&e" : "&c") + res.message());
        return res.success();
    }

    public boolean setHomeHere(Player player) {
        var loc = player.getLocation();
        GuildHome home = new GuildHome(
                loc.getWorld().getName(),
                loc.getBlockX(),
                loc.getBlockY(),
                loc.getBlockZ()
        );
        OperationResult<GuildHome> res = guildManager.setHome(player.getUniqueId(), home);
        visualManager.send(player, (res.success() ? "&a" : "&c") + res.message());
        if (res.success()) {
            guildManager.getGuildOf(player.getUniqueId()).ifPresent(guild ->
                    visualManager.notifyGuild(guild,
                            "&eO líder marcou a base da guilda em &f" + home.formatCoordinates() + "&e.",
                            player.getUniqueId()));
        }
        return res.success();
    }

    public void showHomeCoordinates(Player player) {
        var guildOpt = guildManager.getGuildOf(player.getUniqueId());
        if (guildOpt.isEmpty()) {
            visualManager.send(player, "&cVocê não está em nenhuma guilda.");
            return;
        }
        Guild guild = guildOpt.get();
        if (!guild.hasHome()) {
            visualManager.send(player, "&eSua guilda ainda não tem uma base marcada pelo líder.");
            return;
        }
        visualManager.send(player, "&6Base da guilda: &f" + guild.getHome().formatCoordinates());
    }

    public boolean clearHome(Player player) {
        OperationResult<Void> res = guildManager.clearHome(player.getUniqueId());
        visualManager.send(player, (res.success() ? "&e" : "&c") + res.message());
        return res.success();
    }
}
