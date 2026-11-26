package com.lostguilds.visual;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.text.Component;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.block.banner.Pattern;
import org.bukkit.block.banner.PatternType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BannerMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class BannerSerializer {
    private static final Map<String, String> BANNER_NAMES_PT = Map.ofEntries(
            Map.entry("WHITE_BANNER", "Bandeira Branca"),
            Map.entry("ORANGE_BANNER", "Bandeira Laranja"),
            Map.entry("MAGENTA_BANNER", "Bandeira Magenta"),
            Map.entry("LIGHT_BLUE_BANNER", "Bandeira Azul Claro"),
            Map.entry("YELLOW_BANNER", "Bandeira Amarela"),
            Map.entry("LIME_BANNER", "Bandeira Verde Limão"),
            Map.entry("PINK_BANNER", "Bandeira Rosa"),
            Map.entry("GRAY_BANNER", "Bandeira Cinza"),
            Map.entry("LIGHT_GRAY_BANNER", "Bandeira Cinza Claro"),
            Map.entry("CYAN_BANNER", "Bandeira Ciano"),
            Map.entry("PURPLE_BANNER", "Bandeira Roxa"),
            Map.entry("BLUE_BANNER", "Bandeira Azul"),
            Map.entry("BROWN_BANNER", "Bandeira Marrom"),
            Map.entry("GREEN_BANNER", "Bandeira Verde"),
            Map.entry("RED_BANNER", "Bandeira Vermelha"),
            Map.entry("BLACK_BANNER", "Bandeira Preta")
    );

    private BannerSerializer() {
    }

    public static boolean isBanner(ItemStack item) {
        return item != null && !item.getType().isAir() && item.getItemMeta() instanceof BannerMeta;
    }

    public static String serialize(ItemStack item) {
        if (!isBanner(item)) {
            return null;
        }
        BannerMeta meta = (BannerMeta) item.getItemMeta();
        StringBuilder sb = new StringBuilder(item.getType().name());
        List<Pattern> patterns = meta.getPatterns();
        if (!patterns.isEmpty()) {
            Registry<PatternType> registry = RegistryAccess.registryAccess().getRegistry(RegistryKey.BANNER_PATTERN);
            sb.append('|');
            boolean first = true;
            for (Pattern pattern : patterns) {
                NamespacedKey key = registry.getKey(pattern.getPattern());
                if (key == null) {
                    continue;
                }
                if (!first) {
                    sb.append(',');
                }
                first = false;
                sb.append(key.asString()).append('=').append(pattern.getColor().name());
            }
        }
        return sb.toString();
    }

    public static ItemStack deserialize(String data, Component displayName, List<Component> lore) {
        if (data == null || data.isBlank()) {
            return null;
        }
        String[] parts = data.split("\\|", 2);
        Material material = Material.matchMaterial(parts[0]);
        if (material == null || !material.name().endsWith("_BANNER")) {
            material = Material.WHITE_BANNER;
        }

        ItemStack stack = new ItemStack(material);
        if (!(stack.getItemMeta() instanceof BannerMeta meta)) {
            return stack;
        }

        if (parts.length == 2 && !parts[1].isBlank()) {
            Registry<PatternType> registry = RegistryAccess.registryAccess().getRegistry(RegistryKey.BANNER_PATTERN);
            List<Pattern> patterns = new ArrayList<>();
            for (String entry : parts[1].split(",")) {
                String[] kv = entry.split("=", 2);
                if (kv.length != 2) {
                    continue;
                }
                NamespacedKey key = NamespacedKey.fromString(kv[0]);
                if (key == null) {
                    continue;
                }
                PatternType type = registry.get(key);
                if (type == null) {
                    continue;
                }
                try {
                    DyeColor color = DyeColor.valueOf(kv[1]);
                    patterns.add(new Pattern(color, type));
                } catch (IllegalArgumentException ignored) {
                }
            }
            meta.setPatterns(patterns);
        }

        if (displayName != null) {
            meta.displayName(displayName);
        }
        if (lore != null && !lore.isEmpty()) {
            meta.lore(lore);
        }
        stack.setItemMeta(meta);
        return stack;
    }

    public static String describe(String data) {
        if (data == null || data.isBlank()) {
            return "Nenhuma bandeira definida";
        }
        String[] parts = data.split("\\|", 2);
        String baseName = BANNER_NAMES_PT.getOrDefault(parts[0], "Bandeira Personalizada");
        int patternCount = 0;
        if (parts.length == 2 && !parts[1].isBlank()) {
            patternCount = parts[1].split(",").length;
        }
        if (patternCount == 0) {
            return baseName + " (sem estampas)";
        }
        return baseName + " (" + patternCount + (patternCount == 1 ? " estampa)" : " estampas)");
    }
}
