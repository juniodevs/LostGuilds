package com.lostguilds.chest;

import com.lostguilds.LostGuildsPlugin;
import com.lostguilds.model.Guild;
import com.lostguilds.service.GuildManager;
import com.lostguilds.storage.GuildStorage;
import com.lostguilds.visual.VisualManager;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Gerencia o Baú da Guilda (27 slots, estilo Ender Chest compartilhado)
 * com proteções anti-duplicação:
 *  - Uma única instância canônica de Inventory por guilda (evita sobrescrita entre membros).
 *  - Verificação de pertencimento à guilda em cada clique/arraste.
 *  - Salvamento imediato após alterações (1 tick) e ao fechar/sair/morrer/desligar servidor.
 *  - Fechamento forçado ao ser expulso, sair ou desfazer a guilda.
 *  - Cooldown curto anti-spam de abertura e bloqueio de estado inválido (morto/dormindo).
 */
public final class GuildChestManager implements Listener {
    public static final int CHEST_SIZE = 27;
    private static final long OPEN_COOLDOWN_MS = 500L;

    private final LostGuildsPlugin plugin;
    private final GuildStorage storage;
    private final GuildManager guildManager;
    private final VisualManager visualManager;

    // Instância canônica única por guilda
    private final Map<UUID, Inventory> loadedChests = new ConcurrentHashMap<>();
    private final Set<UUID> pendingSaves = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Long> lastOpenAttempt = new ConcurrentHashMap<>();

    public GuildChestManager(LostGuildsPlugin plugin, GuildStorage storage, GuildManager guildManager, VisualManager visualManager) {
        this.plugin = plugin;
        this.storage = storage;
        this.guildManager = guildManager;
        this.visualManager = visualManager;
    }

    public boolean isEnabled() {
        return plugin.getConfig().getBoolean("guild.chest.enabled", true);
    }

    public boolean areShulkerBoxesAllowed() {
        return plugin.getConfig().getBoolean("guild.chest.allow-shulker-boxes", true);
    }

    public void openChest(Player player) {
        if (!Bukkit.isPrimaryThread()) {
            Bukkit.getScheduler().runTask(plugin, () -> openChest(player));
            return;
        }
        if (!isEnabled()) {
            visualManager.send(player, "&cO baú da guilda está desativado neste servidor.");
            return;
        }
        if (!player.isOnline() || player.isDead() || player.isSleeping()) {
            visualManager.send(player, "&cVocê não pode abrir o baú da guilda agora.");
            return;
        }

        long now = System.currentTimeMillis();
        Long last = lastOpenAttempt.get(player.getUniqueId());
        if (last != null && (now - last) < OPEN_COOLDOWN_MS) {
            return;
        }
        lastOpenAttempt.put(player.getUniqueId(), now);

        Optional<Guild> guildOpt = guildManager.getGuildOf(player.getUniqueId());
        if (guildOpt.isEmpty()) {
            visualManager.send(player, "&cVocê não está em nenhuma guilda.");
            return;
        }

        Guild guild = guildOpt.get();
        Inventory chest = getOrLoadChest(guild);
        if (chest == null) {
            visualManager.send(player, "&cErro ao carregar o baú da guilda. Tente novamente.");
            return;
        }

        player.openInventory(chest);
        player.playSound(player.getLocation(), Sound.BLOCK_ENDER_CHEST_OPEN, 0.7f, 1.0f);
    }

    public boolean hasItems(Guild guild) {
        Inventory chest = getOrLoadChest(guild);
        if (chest == null) {
            return false;
        }
        for (ItemStack item : chest.getContents()) {
            if (item != null && !item.getType().isAir()) {
                return true;
            }
        }
        return false;
    }

    public void closeChestForPlayer(UUID playerUuid) {
        Player player = Bukkit.getPlayer(playerUuid);
        if (player == null || !player.isOnline()) {
            return;
        }
        Inventory top = player.getOpenInventory().getTopInventory();
        if (top.getHolder() instanceof GuildChestHolder holder) {
            player.closeInventory();
            saveChestNow(holder.getGuildId());
        }
    }

    public void closeAndRemoveGuildChest(UUID guildId) {
        Inventory chest = loadedChests.remove(guildId);
        if (chest != null) {
            List<HumanEntity> viewers = new ArrayList<>(chest.getViewers());
            for (HumanEntity viewer : viewers) {
                viewer.closeInventory();
            }
        }
        pendingSaves.remove(guildId);
        try {
            storage.deleteChestContents(guildId);
        } catch (SQLException ex) {
            plugin.getLogger().log(Level.WARNING, "Erro ao limpar bau da guilda " + guildId, ex);
        }
    }

    public void saveAllAndClose() {
        for (Map.Entry<UUID, Inventory> entry : new ArrayList<>(loadedChests.entrySet())) {
            UUID guildId = entry.getKey();
            Inventory chest = entry.getValue();
            List<HumanEntity> viewers = new ArrayList<>(chest.getViewers());
            for (HumanEntity viewer : viewers) {
                viewer.closeInventory();
            }
            saveChestNow(guildId);
        }
        loadedChests.clear();
        pendingSaves.clear();
    }

    private Inventory getOrLoadChest(Guild guild) {
        return loadedChests.computeIfAbsent(guild.getId(), guildId -> {
            GuildChestHolder holder = new GuildChestHolder(guildId);
            Inventory inv = Bukkit.createInventory(
                    holder,
                    CHEST_SIZE,
                    visualManager.colorize("&5&lBaú da Guilda &8[" + guild.getColor().getLegacyCode() + guild.getTag() + "&8]")
            );
            holder.setInventory(inv);

            try {
                byte[] bytes = storage.loadChestContents(guildId);
                if (bytes != null && bytes.length > 0) {
                    ItemStack[] items = ItemStack.deserializeItemsFromBytes(bytes);
                    int limit = Math.min(items.length, CHEST_SIZE);
                    for (int i = 0; i < limit; i++) {
                        inv.setItem(i, items[i]);
                    }
                }
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Falha ao desserializar bau da guilda " + guildId, ex);
                return null;
            }
            return inv;
        });
    }

    private void scheduleSave(UUID guildId) {
        if (pendingSaves.add(guildId)) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                pendingSaves.remove(guildId);
                saveChestNow(guildId);
            }, 1L);
        }
    }

    private void saveChestNow(UUID guildId) {
        Inventory chest = loadedChests.get(guildId);
        if (chest == null) {
            return;
        }
        try {
            byte[] serialized = ItemStack.serializeItemsAsBytes(chest.getContents());
            storage.saveChestContents(guildId, serialized);
        } catch (Exception ex) {
            plugin.getLogger().log(Level.SEVERE, "Falha ao salvar bau da guilda " + guildId, ex);
        }
    }

    private boolean isShulkerBox(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return false;
        }
        Material type = item.getType();
        return type == Material.SHULKER_BOX || type.name().endsWith("_SHULKER_BOX");
    }

    private boolean validateViewerMembership(Player player, UUID guildId) {
        if (!player.isOnline() || player.isDead()) {
            return false;
        }
        Optional<Guild> currentGuild = guildManager.getGuildOf(player.getUniqueId());
        return currentGuild.isPresent() && currentGuild.get().getId().equals(guildId);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof GuildChestHolder holder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            event.setCancelled(true);
            return;
        }

        UUID guildId = holder.getGuildId();
        if (!validateViewerMembership(player, guildId)) {
            event.setCancelled(true);
            player.closeInventory();
            visualManager.send(player, "&cVocê não faz mais parte desta guilda.");
            return;
        }

        // Opcional: bloquear shulker boxes dentro do baú se configurado
        if (!areShulkerBoxesAllowed()) {
            boolean movingIntoChest = false;
            ItemStack moved = null;
            if (event.getClickedInventory() == event.getView().getTopInventory()) {
                movingIntoChest = true;
                moved = event.getCursor();
                if (event.getClick() == ClickType.NUMBER_KEY && event.getHotbarButton() >= 0) {
                    moved = player.getInventory().getItem(event.getHotbarButton());
                } else if (event.getClick() == ClickType.SWAP_OFFHAND) {
                    moved = player.getInventory().getItemInOffHand();
                }
            } else if (event.isShiftClick()) {
                movingIntoChest = true;
                moved = event.getCurrentItem();
            }

            if (movingIntoChest && isShulkerBox(moved)) {
                event.setCancelled(true);
                visualManager.send(player, "&cShulker Boxes não podem ser guardadas no baú da guilda.");
                return;
            }
        }

        scheduleSave(guildId);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof GuildChestHolder holder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            event.setCancelled(true);
            return;
        }

        UUID guildId = holder.getGuildId();
        if (!validateViewerMembership(player, guildId)) {
            event.setCancelled(true);
            player.closeInventory();
            return;
        }

        if (!areShulkerBoxesAllowed() && isShulkerBox(event.getOldCursor())) {
            boolean affectsTop = event.getRawSlots().stream().anyMatch(slot -> slot < CHEST_SIZE);
            if (affectsTop) {
                event.setCancelled(true);
                visualManager.send(player, "&cShulker Boxes não podem ser guardadas no baú da guilda.");
                return;
            }
        }

        scheduleSave(guildId);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof GuildChestHolder holder)) {
            return;
        }
        UUID guildId = holder.getGuildId();
        saveChestNow(guildId);

        if (event.getPlayer() instanceof Player player) {
            player.playSound(player.getLocation(), Sound.BLOCK_ENDER_CHEST_CLOSE, 0.7f, 1.0f);
        }

        // Só remove da memória se ninguém mais estiver olhando (evita qualquer dessincronia!)
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Inventory inv = loadedChests.get(guildId);
            if (inv != null && inv.getViewers().isEmpty()) {
                saveChestNow(guildId);
                loadedChests.remove(guildId, inv);
            }
        }, 20L);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        lastOpenAttempt.remove(uuid);
        closeChestForPlayer(uuid);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerDeath(PlayerDeathEvent event) {
        closeChestForPlayer(event.getEntity().getUniqueId());
    }

    public static final class GuildChestHolder implements InventoryHolder {
        private final UUID guildId;
        private Inventory inventory;

        public GuildChestHolder(UUID guildId) {
            this.guildId = guildId;
        }

        public UUID getGuildId() {
            return guildId;
        }

        public void setInventory(Inventory inventory) {
            this.inventory = inventory;
        }

        @Override
        public @NotNull Inventory getInventory() {
            return inventory;
        }
    }
}
