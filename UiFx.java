package com.donutfx;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

import java.util.List;

/** Shared glowing UI helpers for the leaderboard / auction / settings screens. */
final class UiFx {
    private UiFx() {}

    static void background(DrawContext ctx, int w, int h, float time) {
        ctx.fillGradient(0, 0, w, h, 0xFF05030F, 0xFF16092E);
        float pulse = 0.5f + 0.5f * (float) Math.sin(time * 1.5f);
        FxOverlay.fillCircle(ctx, w / 2, 90, 120f, FxOverlay.col(0.04f + 0.03f * pulse, 0xFFC83A));
        FxOverlay.fillCircle(ctx, w / 6, h - 40, 90f, FxOverlay.col(0.05f, 0x7A2BFF));
        FxOverlay.fillCircle(ctx, w * 5 / 6, h - 40, 90f, FxOverlay.col(0.05f, 0x35C8FF));
        for (int x = 0; x < w; x += 28) ctx.fill(x, 0, x + 1, h, FxOverlay.col(0.04f, 0x7A4DFF));
        int off = (int) ((time * 12f) % 28f);
        for (int y = -28 + off; y < h; y += 28) ctx.fill(0, y, w, y + 1, FxOverlay.col(0.04f, 0x7A4DFF));
        for (int i = 0; i < 46; i++) {
            float sx = ((i * 7919) % 1000) / 1000f * w;
            float sy = ((((i * 104729) % 1000) / 1000f * h) + time * (4 + i % 5)) % h;
            float a = 0.2f + 0.5f * (0.5f + 0.5f * (float) Math.sin(time * 2f + i));
            FxOverlay.pt(ctx, sx, sy, 1 + i % 2, FxOverlay.col(a, 0xFFFFFF));
        }
    }

    static void text(DrawContext ctx, TextRenderer tr, String s, float x, float y, float scale, int color, boolean shadow) {
        MatrixStack m = ctx.getMatrices();
        m.push();
        m.translate(x, y, 0f);
        m.scale(scale, scale, 1f);
        ctx.drawText(tr, s, 0, 0, color, shadow);
        m.pop();
    }

    static void centered(DrawContext ctx, TextRenderer tr, String s, float cx, float y, float scale, int color, boolean shadow) {
        text(ctx, tr, s, cx - tr.getWidth(s) * scale / 2f, y, scale, color, shadow);
    }

    /** Gold-shimmer title, centered. */
    static void title(DrawContext ctx, TextRenderer tr, String s, float cx, float y, float scale, float time) {
        float x = cx - tr.getWidth(s) * scale / 2f;
        for (int i = 0; i < s.length(); i++) {
            String ch = String.valueOf(s.charAt(i));
            float k = 0.5f + 0.5f * (float) Math.sin(time * 3f - i * 0.6f);
            int rgb = FxOverlay.lerpRgb(0xFFB300, 0xFFF6C8, k);
            text(ctx, tr, ch, x, y, scale, 0xFF000000 | rgb, true);
            x += tr.getWidth(ch) * scale;
        }
    }

    static void glowBox(DrawContext ctx, int x0, int y0, int x1, int y1, int rgb, float pulse) {
        ctx.fill(x0 - 4, y0 - 4, x1 + 4, y1 + 4, FxOverlay.col(0.08f + 0.08f * pulse, rgb));
        ctx.fill(x0 - 2, y0 - 2, x1 + 2, y1 + 2, FxOverlay.col(0.16f + 0.10f * pulse, rgb));
        ctx.fillGradient(x0, y0, x1, y1, 0xF00E0C1C, 0xF0080714);
        int c = FxOverlay.col(1f, rgb);
        ctx.fill(x0, y0, x1, y0 + 1, c);
        ctx.fill(x0, y1 - 1, x1, y1, c);
        ctx.fill(x0, y0, x0 + 1, y1, c);
        ctx.fill(x1 - 1, y0, x1, y1, c);
    }

    static boolean in(int mx, int my, int x0, int y0, int x1, int y1) {
        return mx >= x0 && mx < x1 && my >= y0 && my < y1;
    }

    static void button(DrawContext ctx, TextRenderer tr, String label, int x0, int y0, int x1, int y1,
                       int rgb, boolean hover, boolean selected, float time) {
        float pulse = selected ? 0.6f + 0.4f * (float) Math.sin(time * 5f) : (hover ? 0.9f : 0.15f);
        glowBox(ctx, x0, y0, x1, y1, rgb, pulse);
        if (selected) ctx.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, FxOverlay.col(0.25f, rgb));
        int color = (hover || selected) ? 0xFFFFFFFF : 0xFFBBBBCC;
        ctx.drawText(tr, label, (x0 + x1) / 2 - tr.getWidth(label) / 2, y0 + (y1 - y0 - 8) / 2 + 1, color, true);
    }

    static void tooltip(DrawContext ctx, TextRenderer tr, List<String> lines, int mx, int my, int sw, int sh, int rgb) {
        int w = 0;
        for (String l : lines) w = Math.max(w, tr.getWidth(l));
        w += 12;
        int h = lines.size() * 11 + 8;
        int x = Math.min(mx + 12, sw - w - 4);
        int y = Math.max(4, Math.min(my - 8, sh - h - 4));
        MatrixStack m = ctx.getMatrices();
        m.push();
        m.translate(0f, 0f, 600f);
        glowBox(ctx, x, y, x + w, y + h, rgb, 0.6f);
        for (int i = 0; i < lines.size(); i++) {
            ctx.drawText(tr, lines.get(i), x + 6, y + 5 + i * 11, i == 0 ? 0xFFFFFFFF : 0xFFC8C8D8, true);
        }
        m.pop();
    }

    /** Draws a player's face (with hat layer) from a skin texture. */
    static void face(DrawContext ctx, Identifier skin, int x, int y, int size) {
        ctx.drawTexture(RenderLayer::getGuiTextured, skin, x, y, 8f, 8f, size, size, 8, 8, 64, 64);
        ctx.drawTexture(RenderLayer::getGuiTextured, skin, x, y, 40f, 8f, size, size, 8, 8, 64, 64);
    }

    /** 1234567 -> "1.23M" (no $). */
    static String money(double a) {
        String[] suf = {"", "K", "M", "B", "T"};
        double[] div = {1, 1e3, 1e6, 1e9, 1e12};
        int i = 0;
        for (int k = 4; k >= 0; k--) if (a >= div[k]) { i = k; break; }
        String v = String.format("%.2f", a / div[i]);
        if (v.contains(".")) v = v.replaceAll("0+$", "").replaceAll("\\.$", "");
        return v + suf[i];
    }
}
