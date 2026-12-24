package com.lostguilds.protection;

import com.lostguilds.LostGuildsPlugin;
import com.lostguilds.model.Guild;
import com.lostguilds.model.GuildRelationType;
import com.lostguilds.service.GuildManager;
import com.lostguilds.visual.VisualManager;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEvent;

import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class BaseProtectionListener implements Listener {
    private final LostGuildsPlugin plugin;
    private final GuildManager guildManager;
    private final VisualManager visualManager;
    private final Map<UUID, Long> notifyCooldowns = new ConcurrentHashMap<>();

    public BaseProtectionListener(LostGuildsPlugin plugin, GuildManager guildManager, VisualManager visualManager) {
        this.plugin = plugin;
        this.guildManager = guildManager;
        this.visualManager = visualManager;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        if (!isBlockModificationAllowed(event.getPlayer(), event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (!isBlockModificationAllowed(event.getPlayer(), event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        if (!isBlockModificationAllowed(event.getPlayer(), event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent event) {
        if (!isBlockModificationAllowed(event.getPlayer(), event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockIgnite(BlockIgniteEvent event) {
        if (!isEnabled() || !plugin.getConfig().getBoolean("base-protection.prevent-fire", true)) {
            return;
        }
        Optional<Guild> ownerOpt = getProtectingGuild(event.getBlock());
        if (ownerOpt.isEmpty()) {
            return;
        }
        Player player = event.getPlayer();
        if (player != null) {
            if (!canModify(player, ownerOpt.get())) {
                event.setCancelled(true);
                notifyBlocked(player, ownerOpt.get());
            }
            return;
        }
        // Cancel fire spread, lightning, lava or dispenser ignition inside protected area
        event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockBurn(BlockBurnEvent event) {
        if (!isEnabled() || !plugin.getConfig().getBoolean("base-protection.prevent-fire", true)) {
            return;
        }
        if (getProtectingGuild(event.getBlock()).isPresent()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        filterProtectedBlocks(event.blockList());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        filterProtectedBlocks(event.blockList());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (!isEnabled() || !plugin.getConfig().getBoolean("base-protection.block-container-access", true)) {
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) {
            return;
        }
        Block block = event.getClickedBlock();
        if (!isProtectedInteractiveBlock(block)) {
            return;
        }
        Optional<Guild> ownerOpt = getProtectingGuild(block);
        if (ownerOpt.isEmpty()) {
            return;
        }
        Guild owner = ownerOpt.get();
        Player player = event.getPlayer();
        if (canModify(player, owner)) {
            return;
        }
        if (!plugin.getConfig().getBoolean("base-protection.block-ally-interaction", false) && isAlly(player, owner)) {
            return;
        }
        event.setCancelled(true);
        notifyBlocked(player, owner);
    }

    private void filterProtectedBlocks(List<Block> blocks) {
        if (!isEnabled() || !plugin.getConfig().getBoolean("base-protection.prevent-explosions", true)) {
            return;
        }
        Iterator<Block> it = blocks.iterator();
        while (it.hasNext()) {
            if (getProtectingGuild(it.next()).isPresent()) {
                it.remove();
            }
        }
    }

    private boolean isBlockModificationAllowed(Player player, Block block) {
        if (!isEnabled()) {
            return true;
        }
        Optional<Guild> ownerOpt = getProtectingGuild(block);
        if (ownerOpt.isEmpty()) {
            return true;
        }
        Guild owner = ownerOpt.get();
        if (canModify(player, owner)) {
            return true;
        }
        notifyBlocked(player, owner);
        return false;
    }

    private boolean isEnabled() {
        return plugin.getConfig().getBoolean("base-protection.enabled", true);
    }

    private Optional<Guild> getProtectingGuild(Block block) {
        if (block == null) {
            return Optional.empty();
        }
        return guildManager.getGuildProtecting(block.getWorld().getName(), block.getX(), block.getZ());
    }

    private boolean canModify(Player player, Guild owner) {
        if (player.hasPermission("lostguilds.admin") || player.hasPermission("lostguilds.bypass")) {
            return true;
        }
        return owner.hasMember(player.getUniqueId());
    }

    private boolean isAlly(Player player, Guild owner) {
        Optional<Guild> playerGuildOpt = guildManager.getGuildOf(player.getUniqueId());
        if (playerGuildOpt.isEmpty()) {
            return false;
        }
        return guildManager.getRelation(playerGuildOpt.get().getId(), owner.getId()) == GuildRelationType.ALLY;
    }

    private void notifyBlocked(Player player, Guild owner) {
        int cooldownSeconds = Math.max(0, plugin.getConfig().getInt("base-protection.notify-cooldown-seconds", 3));
        long now = System.currentTimeMillis();
        Long last = notifyCooldowns.get(player.getUniqueId());
        if (last != null && now - last < cooldownSeconds * 1000L) {
            return;
        }
        notifyCooldowns.put(player.getUniqueId(), now);
        player.sendActionBar(visualManager.colorize("&cÁrea protegida pela guilda &f" + owner.getName() + "&c!"));
    }

    private boolean isProtectedInteractiveBlock(Block block) {
        if (block.getState() instanceof Container) {
            return true;
        }
        Material type = block.getType();
        if (Tag.DOORS.isTagged(type)
                || Tag.TRAPDOORS.isTagged(type)
                || Tag.FENCE_GATES.isTagged(type)
                || Tag.BUTTONS.isTagged(type)
                || Tag.BEDS.isTagged(type)
                || Tag.SHULKER_BOXES.isTagged(type)) {
            return true;
        }
        return switch (type) {
            case ENDER_CHEST, LEVER, REPEATER, COMPARATOR, DAYLIGHT_DETECTOR,
                    ANVIL, CHIPPED_ANVIL, DAMAGED_ANVIL, GRINDSTONE, SMITHING_TABLE,
                    LOOM, CARTOGRAPHY_TABLE, STONECUTTER, ENCHANTING_TABLE,
                    BEACON, NOTE_BLOCK, JUKEBOX, BELL, DECORATED_POT, CRAFTER -> true;
            default -> false;
        };
    }
}
