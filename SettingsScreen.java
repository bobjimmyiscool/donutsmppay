package com.donutfx;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Right Shift opens this: click a row, then press the key you want. */
public class SettingsScreen extends Screen {
    private float time = 0f;
    private long last = System.nanoTime();
    private int listening = -1; // 0 = leaderboard, 1 = auction, 2 = on-screen sign (HUD)

    public SettingsScreen() {
        super(Text.literal("Donut Pay FX Settings"));
    }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float delta) { }

    static String keyName(int key) {
        if (key == GLFW.GLFW_KEY_BACKSLASH) return "# (hash)";
        if (key == GLFW.GLFW_KEY_RIGHT_SHIFT) return "RIGHT SHIFT";
        try {
            return net.minecraft.client.util.InputUtil.fromKeyCode(key, 0).getLocalizedText().getString().toUpperCase();
        } catch (Throwable t) {
            return "KEY " + key;
        }
    }

    private int pw() { return Math.min(width - 16, 300); }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        long now = System.nanoTime();
        time += Math.min(0.05f, (now - last) / 1e9f);
        last = now;
        var tr = MinecraftClient.getInstance().textRenderer;
        UiFx.background(ctx, width, height, time);
        int pw = pw(), px = width / 2 - pw / 2, y0 = Math.max(10, height / 2 - 96);
        UiFx.glowBox(ctx, px, y0, px + pw, y0 + 192, 0x8A6BFF, 0.5f + 0.5f * (float) Math.sin(time * 2f));
        UiFx.title(ctx, tr, "KEY SETTINGS", width / 2f, y0 + 10, 1.6f, time);

        String[] labels = {"Leaderboard", "Auction", "On-screen sign"};
        int[] keys = {Settings.leaderboardKey, Settings.auctionKey, Settings.hudKey};
        for (int i = 0; i < 3; i++) {
            int y = y0 + 42 + i * 28;
            boolean hover = UiFx.in(mx, my, px + 14, y, px + pw - 14, y + 22);
            boolean sel = listening == i;
            String right = sel ? "press a key..." : keyName(keys[i]);
            UiFx.button(ctx, tr, labels[i] + ":   " + right, px + 14, y, px + pw - 14, y + 22,
                    i == 0 ? 0xFFC83A : (i == 1 ? 0x35C8FF : 0x55FF77), hover, sel, time);
        }
        int y = y0 + 134;
        boolean h1 = UiFx.in(mx, my, px + 14, y, px + pw / 2 - 4, y + 20);
        boolean h2 = UiFx.in(mx, my, px + pw / 2 + 4, y, px + pw - 14, y + 20);
        UiFx.button(ctx, tr, "Reset to default", px + 14, y, px + pw / 2 - 4, y + 20, 0xFF5A1F, h1, false, time);
        UiFx.button(ctx, tr, "Done", px + pw / 2 + 4, y, px + pw - 14, y + 20, 0x55FF77, h2, false, time);
        UiFx.centered(ctx, tr, "ESC cancels while choosing a key", width / 2f, y0 + 168, 1f, 0xFF8B84B0, false);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int pw = pw(), px = width / 2 - pw / 2, y0 = Math.max(10, height / 2 - 96);
        for (int i = 0; i < 3; i++) {
            int y = y0 + 42 + i * 28;
            if (UiFx.in((int) mx, (int) my, px + 14, y, px + pw - 14, y + 22)) { listening = i; return true; }
        }
        int y = y0 + 134;
        if (UiFx.in((int) mx, (int) my, px + 14, y, px + pw / 2 - 4, y + 20)) { Settings.reset(); listening = -1; return true; }
        if (UiFx.in((int) mx, (int) my, px + pw / 2 + 4, y, px + pw - 14, y + 20)) { close(); return true; }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (listening >= 0) {
            if (key != GLFW.GLFW_KEY_ESCAPE) {
                if (listening == 0) Settings.leaderboardKey = key;
                else if (listening == 1) Settings.auctionKey = key;
                else Settings.hudKey = key;
                Settings.save();
            }
            listening = -1;
            return true;
        }
        if (key == GLFW.GLFW_KEY_RIGHT_SHIFT) { close(); return true; }
        return super.keyPressed(key, scan, mods);
    }
}
