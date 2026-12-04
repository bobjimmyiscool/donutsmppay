package com.donutfx;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/** "Are you sure?" popup for /reset leaderboard. */
public class ConfirmResetScreen extends Screen {
    private float time = 0f;
    private long last = System.nanoTime();

    public ConfirmResetScreen() {
        super(Text.literal("Reset leaderboard"));
    }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float delta) { }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        long now = System.nanoTime();
        time += Math.min(0.05f, (now - last) / 1e9f);
        last = now;
        var tr = MinecraftClient.getInstance().textRenderer;
        ctx.fill(0, 0, width, height, 0xB0000000);
        int pw = Math.min(width - 16, 280), px = width / 2 - pw / 2, y0 = height / 2 - 55;
        UiFx.glowBox(ctx, px, y0, px + pw, y0 + 110, 0xFF4A3A, 0.5f + 0.5f * (float) Math.sin(time * 4f));
        UiFx.centered(ctx, tr, "RESET LEADERBOARD?", width / 2f, y0 + 12, 1.5f, 0xFFFF6A5A, true);
        UiFx.centered(ctx, tr, "Everyone's totals will be wiped.", width / 2f, y0 + 40, 1f, 0xFFE0E0F0, false);
        UiFx.centered(ctx, tr, "This cannot be undone.", width / 2f, y0 + 53, 1f, 0xFFFF9A8A, false);
        int by = y0 + 76;
        UiFx.button(ctx, tr, "YES, RESET", px + 14, by, px + pw / 2 - 5, by + 22, 0xFF4A3A,
                UiFx.in(mx, my, px + 14, by, px + pw / 2 - 5, by + 22), false, time);
        UiFx.button(ctx, tr, "Cancel", px + pw / 2 + 5, by, px + pw - 14, by + 22, 0x55FF77,
                UiFx.in(mx, my, px + pw / 2 + 5, by, px + pw - 14, by + 22), false, time);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int pw = Math.min(width - 16, 280), px = width / 2 - pw / 2, y0 = height / 2 - 55, by = y0 + 76;
        if (UiFx.in((int) mx, (int) my, px + 14, by, px + pw / 2 - 5, by + 22)) {
            Leaderboard.reset();
            MinecraftClient mc = MinecraftClient.getInstance();
            close();
            if (mc.player != null) mc.player.sendMessage(Text.literal("§aLeaderboard reset."), false);
            return true;
        }
        if (UiFx.in((int) mx, (int) my, px + pw / 2 + 5, by, px + pw - 14, by + 22)) { close(); return true; }
        return super.mouseClicked(mx, my, button);
    }
}
