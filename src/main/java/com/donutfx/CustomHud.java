package com.donutfx;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.math.MatrixStack;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** The F10 on-screen sign: renamable, free width/height, draggable, with an optional countdown timer. */
public final class CustomHud {
    public static String name = "STARTING SOON";
    public static String text = "Welcome to the stream!";
    public static String timerStr = "10m";
    public static String atZero = "NOW!";
    public static float scaleX = 1f, scaleY = 1f;
    /** Position as a fraction of the free space (0 = left/top edge, 1 = right/bottom edge). */
    public static float fx = 0f, fy = 0.5f;
    public static boolean visible = false;
    public static int preset = 1;

    public static final String[] PRESETS = {"Top", "Left", "Right", "Bottom", "Center"};

    private static boolean running = false;
    private static boolean done = false;
    private static long endMs = 0;
    private static float pulse = 0f;

    private CustomHud() {}

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("donutpayfx_hud.txt"); }

    private static float clampScale(float v) { return Math.max(0.3f, Math.min(8f, v)); }

    public static void load() {
        try {
            Path p = file();
            if (!Files.exists(p)) return;
            for (String line : Files.readAllLines(p, StandardCharsets.UTF_8)) {
                int i = line.indexOf('=');
                if (i < 0) continue;
                String k = line.substring(0, i), v = URLDecoder.decode(line.substring(i + 1), StandardCharsets.UTF_8);
                switch (k) {
                    case "name" -> name = v;
                    case "text" -> text = v;
                    case "timer" -> timerStr = v;
                    case "atzero" -> atZero = v;
                    case "scale" -> { scaleX = clampScale(Float.parseFloat(v)); scaleY = scaleX; }
                    case "scalex" -> scaleX = clampScale(Float.parseFloat(v));
                    case "scaley" -> scaleY = clampScale(Float.parseFloat(v));
                    case "fx" -> fx = Math.max(0f, Math.min(1f, Float.parseFloat(v)));
                    case "fy" -> fy = Math.max(0f, Math.min(1f, Float.parseFloat(v)));
                    case "visible" -> visible = Boolean.parseBoolean(v);
                    default -> { }
                }
            }
        } catch (Exception ignored) {
        }
    }

    public static void save() {
        try {
            Files.write(file(), List.of(
                    "name=" + URLEncoder.encode(name, StandardCharsets.UTF_8),
                    "text=" + URLEncoder.encode(text, StandardCharsets.UTF_8),
                    "timer=" + URLEncoder.encode(timerStr, StandardCharsets.UTF_8),
                    "atzero=" + URLEncoder.encode(atZero, StandardCharsets.UTF_8),
                    "scalex=" + scaleX,
                    "scaley=" + scaleY,
                    "fx=" + fx,
                    "fy=" + fy,
                    "visible=" + visible), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }

    /** "90", "2m", "1h", "30s" -> seconds. "none" / empty -> 0. */
    public static int parseSeconds(String s) {
        s = s.trim().toLowerCase();
        if (s.isEmpty() || s.equals("none") || s.equals("no") || s.equals("off")) return 0;
        try {
            char u = s.charAt(s.length() - 1);
            if (u == 's') return (int) Double.parseDouble(s.substring(0, s.length() - 1));
            if (u == 'm') return (int) (Double.parseDouble(s.substring(0, s.length() - 1)) * 60);
            if (u == 'h') return (int) (Double.parseDouble(s.substring(0, s.length() - 1)) * 3600);
            return (int) Double.parseDouble(s);
        } catch (Exception e) {
            return -1;
        }
    }

    public static boolean start() {
        int secs = parseSeconds(timerStr);
        if (secs <= 0) return false;
        endMs = System.currentTimeMillis() + secs * 1000L;
        running = true;
        done = false;
        visible = true;
        return true;
    }

    public static void stop() {
        running = false;
        done = false;
    }

    private static String clock(int sec) {
        sec = Math.max(0, sec);
        int h = sec / 3600, m = (sec % 3600) / 60, s = sec % 60;
        return h > 0 ? h + ":" + String.format("%02d:%02d", m, s) : m + ":" + String.format("%02d", s);
    }

    private static String timerLine() {
        if (done) return atZero;
        int cfg = parseSeconds(timerStr);
        if (running) return clock((int) Math.ceil((endMs - System.currentTimeMillis()) / 1000.0));
        return cfg > 0 ? clock(cfg) : "";
    }

    /** Unscaled size of the box. */
    static float[] baseSize(TextRenderer tr) {
        String t = timerLine();
        float w = Math.max(60f, Math.max(tr.getWidth(name), Math.max(tr.getWidth(text), tr.getWidth(t) * 2f))) + 24f;
        float h = 12f;
        if (!name.isEmpty()) h += 12f;
        if (!text.isEmpty()) h += 12f;
        if (!t.isEmpty()) h += 22f;
        return new float[]{w, Math.max(h, 24f)};
    }

    /** On-screen rectangle {x, y, w, h, effectiveScaleX, effectiveScaleY}, kept inside the screen. */
    static float[] rect(int W, int H, TextRenderer tr) {
        float[] b = baseSize(tr);
        float sx = Math.min(scaleX, (W - 4f) / b[0]);
        float sy = Math.min(scaleY, (H - 4f) / b[1]);
        float w = b[0] * sx, h = b[1] * sy;
        float x = fx * Math.max(0f, W - w);
        float y = fy * Math.max(0f, H - h);
        return new float[]{x, y, w, h, sx, sy};
    }

    /** Set position and size from an on-screen rectangle (used by the drag/resize screen). */
    static void setRect(float x, float y, float sx, float sy, int W, int H, TextRenderer tr) {
        float[] b = baseSize(tr);
        scaleX = clampScale(sx);
        scaleY = clampScale(sy);
        float w = Math.min(b[0] * scaleX, W - 4f), h = Math.min(b[1] * scaleY, H - 4f);
        fx = W - w <= 1f ? 0f : Math.max(0f, Math.min(1f, x / (W - w)));
        fy = H - h <= 1f ? 0f : Math.max(0f, Math.min(1f, y / (H - h)));
    }

    static void applyPreset(int i, int W, int H, TextRenderer tr) {
        preset = i;
        float[] r = rect(W, H, tr);
        switch (i) {
            case 0 -> { fx = 0.5f; fy = 6f / Math.max(1f, H - r[3]); }
            case 1 -> { fx = 6f / Math.max(1f, W - r[2]); fy = 0.5f; }
            case 2 -> { fx = 1f - 6f / Math.max(1f, W - r[2]); fy = 0.5f; }
            case 3 -> { fx = 0.5f; fy = (H - r[3] - 46f) / Math.max(1f, H - r[3]); }
            default -> { fx = 0.5f; fy = 0.5f; }
        }
        fx = Math.max(0f, Math.min(1f, fx));
        fy = Math.max(0f, Math.min(1f, fy));
    }

    /** Draws the box with its top-left corner at (x, y), stretched by sx / sy. */
    static void drawAt(DrawContext ctx, TextRenderer tr, float x, float y, float sx, float sy) {
        if (running && System.currentTimeMillis() >= endMs) { running = false; done = true; }
        pulse += 0.06f;
        float p = 0.5f + 0.5f * (float) Math.sin(pulse);
        float[] sz = baseSize(tr);
        float w = sz[0], h = sz[1];
        String t = timerLine();
        boolean urgent = running && (endMs - System.currentTimeMillis()) < 10_000L;
        int rgb = done ? 0x55FF77 : (urgent ? 0xFF4A3A : 0xFFC83A);

        MatrixStack m = ctx.getMatrices();
        m.push();
        m.translate(x, y, 0f);
        m.scale(sx, sy, 1f);
        UiFx.glowBox(ctx, 0, 0, (int) w, (int) h, rgb, (done || urgent) ? p : 0.3f);
        float cy = 7f;
        if (!name.isEmpty()) {
            UiFx.centered(ctx, tr, name, w / 2f, cy, 1f, 0xFF000000 | rgb, true);
            cy += 12f;
        }
        if (!text.isEmpty()) {
            UiFx.centered(ctx, tr, text, w / 2f, cy, 1f, 0xFFFFFFFF, true);
            cy += 12f;
        }
        if (!t.isEmpty()) {
            int col = done ? FxOverlay.lerpRgb(0x55FF77, 0xFFFFFF, p) : (urgent ? FxOverlay.lerpRgb(0xFF4A3A, 0xFFFFFF, p) : 0xFFFFFF);
            UiFx.centered(ctx, tr, t, w / 2f, cy + 1f, 2f, 0xFF000000 | col, true);
        }
        m.pop();
    }

    public static void render(DrawContext ctx, RenderTickCounter tc) {
        if (!visible) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        if (mc.currentScreen instanceof CustomHudMoveScreen) return; // the move screen draws it itself
        TextRenderer tr = mc.textRenderer;
        float[] r = rect(mc.getWindow().getScaledWidth(), mc.getWindow().getScaledHeight(), tr);
        drawAt(ctx, tr, r[0], r[1], r[4], r[5]);
    }
}
