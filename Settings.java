package com.donutfx;

import net.fabricmc.loader.api.FabricLoader;
import org.lwjgl.glfw.GLFW;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Key settings (saved to config/donutpayfx_keys.txt). */
public final class Settings {
    public static int leaderboardKey = GLFW.GLFW_KEY_BACKSLASH; // the # key on UK keyboards
    public static int auctionKey = GLFW.GLFW_KEY_F5;
    public static int hudKey = GLFW.GLFW_KEY_F10;

    private Settings() {}

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("donutpayfx_keys.txt"); }

    public static void load() {
        try {
            Path p = file();
            if (!Files.exists(p)) return;
            for (String line : Files.readAllLines(p, StandardCharsets.UTF_8)) {
                String[] s = line.split("=");
                if (s.length != 2) continue;
                if (s[0].equals("leaderboard")) leaderboardKey = Integer.parseInt(s[1].trim());
                if (s[0].equals("auction")) auctionKey = Integer.parseInt(s[1].trim());
                if (s[0].equals("hud")) hudKey = Integer.parseInt(s[1].trim());
            }
        } catch (Exception ignored) {
        }
    }

    public static void save() {
        try {
            Files.write(file(), List.of("leaderboard=" + leaderboardKey, "auction=" + auctionKey, "hud=" + hudKey), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }

    public static void reset() {
        leaderboardKey = GLFW.GLFW_KEY_BACKSLASH;
        auctionKey = GLFW.GLFW_KEY_F5;
        hudKey = GLFW.GLFW_KEY_F10;
        save();
    }
}
