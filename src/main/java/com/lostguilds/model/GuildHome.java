package com.lostguilds.model;

public record GuildHome(String world, int x, int y, int z) {
    public String formatCoordinates() {
        return "X: " + x + ", Y: " + y + ", Z: " + z + " (" + world + ")";
    }

    public String formatShort() {
        return x + ", " + y + ", " + z + " (" + world + ")";
    }
}
