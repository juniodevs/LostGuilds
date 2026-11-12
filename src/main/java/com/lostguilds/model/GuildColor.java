package com.lostguilds.model;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;

import java.util.Arrays;
import java.util.Optional;

public enum GuildColor {
    GOLD("Dourado", "&6", "§6", NamedTextColor.GOLD, Material.ORANGE_WOOL),
    AQUA("Ciano", "&b", "§b", NamedTextColor.AQUA, Material.LIGHT_BLUE_WOOL),
    RED("Vermelho", "&c", "§c", NamedTextColor.RED, Material.RED_WOOL),
    GREEN("Verde", "&a", "§a", NamedTextColor.GREEN, Material.LIME_WOOL),
    LIGHT_PURPLE("Rosa", "&d", "§d", NamedTextColor.LIGHT_PURPLE, Material.PINK_WOOL),
    YELLOW("Amarelo", "&e", "§e", NamedTextColor.YELLOW, Material.YELLOW_WOOL),
    BLUE("Azul", "&9", "§9", NamedTextColor.BLUE, Material.BLUE_WOOL),
    DARK_PURPLE("Roxo", "&5", "§5", NamedTextColor.DARK_PURPLE, Material.PURPLE_WOOL),
    DARK_AQUA("Azul Escuro", "&3", "§3", NamedTextColor.DARK_AQUA, Material.CYAN_WOOL),
    DARK_GREEN("Verde Escuro", "&2", "§2", NamedTextColor.DARK_GREEN, Material.GREEN_WOOL),
    WHITE("Branco", "&f", "§f", NamedTextColor.WHITE, Material.WHITE_WOOL),
    GRAY("Cinza", "&7", "§7", NamedTextColor.GRAY, Material.LIGHT_GRAY_WOOL);

    private final String displayName;
    private final String legacyCode;
    private final String sectionCode;
    private final NamedTextColor adventureColor;
    private final Material icon;

    GuildColor(String displayName, String legacyCode, String sectionCode, NamedTextColor adventureColor, Material icon) {
        this.displayName = displayName;
        this.legacyCode = legacyCode;
        this.sectionCode = sectionCode;
        this.adventureColor = adventureColor;
        this.icon = icon;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getLegacyCode() {
        return legacyCode;
    }

    public String getSectionCode() {
        return sectionCode;
    }

    public NamedTextColor getAdventureColor() {
        return adventureColor;
    }

    public Material getIcon() {
        return icon;
    }

    public static Optional<GuildColor> parse(String input) {
        if (input == null || input.isBlank()) {
            return Optional.empty();
        }
        String normalized = input.trim().toLowerCase()
                .replace("á", "a")
                .replace("é", "e")
                .replace("í", "i")
                .replace("ó", "o")
                .replace("ú", "u")
                .replace(" ", "_");
        return Arrays.stream(values())
                .filter(c -> c.name().equalsIgnoreCase(normalized)
                        || c.displayName.toLowerCase().replace(" ", "_").equals(normalized)
                        || c.legacyCode.equalsIgnoreCase(normalized))
                .findFirst();
    }

    public static GuildColor fromNameOrDefault(String name) {
        return parse(name).orElse(GOLD);
    }
}
