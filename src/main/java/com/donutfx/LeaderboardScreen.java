package com.donutfx;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** Glowing leaderboard: top 3 on podiums, then places 4-100 in a scrollable list. */
public class LeaderboardScreen extends Screen {
    private static final int[] PODIUM = {0xFFD54A, 0xC8D2E0, 0xE08A4A};
    private static final int ROW_H = 22;

    private float time = 0f;
    private float scroll = 0f, scrollTarget = 0f;
    private boolean dragging = false;
    private long last = System.nanoTime();
    private List<Leaderboard.Entry> entries;

    private int px, pw, listTop, listBottom;

    public LeaderboardScreen() {
        super(Text.literal("Leaderboard"));
    }

    @Override
    protected void init() {
        entries = Leaderboard.top(100);
    }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float delta) { }

    private float maxScroll() {
        return Math.max(0f, 97 * ROW_H - (listBottom - listTop));
    }

    private Leaderboard.Entry entry(int rank) {
        return rank - 1 < entries.size() ? entries.get(rank - 1) : null;
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        long now = System.nanoTime();
        float dt = Math.min(0.05f, (now - last) / 1e9f);
        last = now;
        time += dt;
        scroll += (scrollTarget - scroll) * Math.min(1f, dt * 14f);

        MinecraftClient mc = MinecraftClient.getInstance();
        var tr = mc.textRenderer;
        pw = Math.min(width - 16, 340);
        px = width / 2 - pw / 2;
        listTop = 166;
        listBottom = height - 22;
        scrollTarget = Math.max(0f, Math.min(maxScroll(), scrollTarget));

        UiFx.background(ctx, width, height, time);
        UiFx.title(ctx, tr, "TOP SUPPORTERS", width / 2f, 8, 1.7f, time);
        String sub = Leaderboard.isDemo() ? "DEMO DATA  -  /fake lb real to go back" : "total paid to you";
        UiFx.centered(ctx, tr, sub, width / 2f, 27, 1f, 0xFF9A8FC8, false);

        // ---- podiums
        int baseY = 152;
        float rise = FxOverlay.easeOut(FxOverlay.clamp(time / 0.9f));
        int cw = (pw - 24) / 3;
        int[] order = {2, 1, 3};
        int[] heights = {62, 78, 50};
        for (int i = 0; i < 3; i++) {
            int rank = order[i];
            int cx = width / 2 + (i - 1) * (cw + 6);
            int ph = (int) (heights[i] * rise);
            int rgb = PODIUM[rank - 1];
            float pulse = 0.5f + 0.5f * (float) Math.sin(time * 3f + rank);
            int x0 = cx - cw / 2, x1 = cx + cw / 2;
            UiFx.glowBox(ctx, x0, baseY - ph, x1, baseY, rgb, pulse);
            ctx.fillGradient(x0 + 1, baseY - ph + 1, x1 - 1, baseY - 1, FxOverlay.col(0.30f, rgb), FxOverlay.col(0.02f, rgb));
            Leaderboard.Entry e = entry(rank);
            UiFx.centered(ctx, tr, String.valueOf(rank), cx, baseY - ph + 5, 2f, 0xFF000000 | rgb, true);
            if (rise > 0.9f) {
                String nm = e == null ? "---" : trunc(e.name(), 12);
                UiFx.centered(ctx, tr, nm, cx, baseY - ph + 26, 1f, 0xFFFFFFFF, true);
                UiFx.centered(ctx, tr, e == null ? "" : "$" + UiFx.money(e.total()), cx, baseY - ph + 37, 1f, 0xFF000000 | rgb, false);
            }
            int fs = rank == 1 ? 32 : 26;
            int fy = baseY - ph - fs - 4 - (rank == 1 ? (int) (2 * Math.sin(time * 3f)) : 0);
            if (rise > 0.5f) {
                UiFx.glowBox(ctx, cx - fs / 2 - 2, fy - 2, cx + fs / 2 + 2, fy + fs + 2, rgb, pulse);
                if (e != null) UiFx.face(ctx, DonutPayFx.skinFor(mc, e.name()), cx - fs / 2, fy, fs);
                else ctx.fill(cx - fs / 2, fy, cx + fs / 2, fy + fs, 0xFF22202E);
                if (rank == 1) crown(ctx, cx, fy - 9, rgb, pulse);
            }
        }
        ctx.fill(px, baseY, px + pw, baseY + 2, FxOverlay.col(0.8f, 0xFFD54A));

        // ---- list 4..100
        UiFx.glowBox(ctx, px - 2, listTop - 2, px + pw + 2, listBottom + 2, 0x7A4DFF, 0.3f);
        ctx.enableScissor(px, listTop, px + pw - 8, listBottom);
        for (int rank = 4; rank <= 100; rank++) {
            int y = listTop + (rank - 4) * ROW_H - (int) scroll;
            if (y + ROW_H < listTop || y > listBottom) continue;
            Leaderboard.Entry e = entry(rank);
            boolean hover = UiFx.in(mx, my, px, Math.max(y, listTop), px + pw - 8, Math.min(y + ROW_H, listBottom));
            int rgb = rank <= 10 ? 0xFFC83A : (rank <= 25 ? 0x35C8FF : 0x8A6BFF);
            ctx.fill(px + 2, y + 1, px + pw - 10, y + ROW_H - 1, FxOverlay.col(hover ? 0.30f : 0.10f, rgb));
            ctx.fill(px + 2, y + 1, px + 5, y + ROW_H - 1, FxOverlay.col(1f, rgb));
            ctx.drawText(tr, "#" + rank, px + 10, y + 7, 0xFF000000 | rgb, true);
            if (e != null) {
                UiFx.face(ctx, DonutPayFx.skinFor(mc, e.name()), px + 36, y + 3, 16);
                ctx.drawText(tr, e.name(), px + 58, y + 7, 0xFFFFFFFF, true);
                String amt = "$" + UiFx.money(e.total());
                ctx.drawText(tr, amt, px + pw - 14 - tr.getWidth(amt), y + 7, 0xFF000000 | rgb, true);
            } else {
                ctx.drawText(tr, "---", px + 58, y + 7, 0xFF55506A, false);
            }
        }
        ctx.disableScissor();

        // scrollbar
        float ms = maxScroll();
        if (ms > 0) {
            int th = listBottom - listTop;
            int bh = Math.max(16, (int) (th * th / (th + ms)));
            int by = listTop + (int) ((th - bh) * (scroll / ms));
            ctx.fill(px + pw - 7, listTop, px + pw - 3, listBottom, 0x44FFFFFF);
            UiFx.glowBox(ctx, px + pw - 7, by, px + pw - 3, by + bh, 0xFFC83A, dragging ? 1f : 0.4f);
        }

        UiFx.centered(ctx, tr, "scroll / arrows  -  " + GLFW_NAME(Settings.leaderboardKey) + " or ESC to close  -  RIGHT SHIFT for key settings",
                width / 2f, height - 14, 1f, 0xFF8B84B0, false);
    }

    private static String GLFW_NAME(int key) { return SettingsScreen.keyName(key); }

    private static String trunc(String s, int n) { return s.length() <= n ? s : s.substring(0, n - 1) + "."; }

    private static void crown(DrawContext ctx, int cx, int y, int rgb, float pulse) {
        int c = FxOverlay.col(1f, rgb);
        ctx.fill(cx - 8, y + 4, cx + 8, y + 8, c);
        ctx.fill(cx - 8, y, cx - 5, y + 4, c);
        ctx.fill(cx - 2, y - 3, cx + 2, y + 4, c);
        ctx.fill(cx + 5, y, cx + 8, y + 4, c);
        ctx.fill(cx - 10, y - 2, cx + 10, y + 10, FxOverlay.col(0.12f + 0.1f * pulse, rgb));
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        scrollTarget = Math.max(0f, Math.min(maxScroll(), scrollTarget - (float) v * 44f));
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (mx >= px + pw - 9 && mx <= px + pw && my >= listTop && my <= listBottom) {
            dragging = true;
            dragTo(my);
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    private void dragTo(double my) {
        float f = (float) ((my - listTop) / Math.max(1, listBottom - listTop));
        scrollTarget = Math.max(0f, Math.min(maxScroll(), f * maxScroll()));
        scroll = scrollTarget;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging) { dragTo(my); return true; }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragging = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == Settings.leaderboardKey) { close(); return true; }
        switch (key) {
            case GLFW.GLFW_KEY_DOWN -> scrollTarget += ROW_H * 2;
            case GLFW.GLFW_KEY_UP -> scrollTarget -= ROW_H * 2;
            case GLFW.GLFW_KEY_PAGE_DOWN -> scrollTarget += 8 * ROW_H;
            case GLFW.GLFW_KEY_PAGE_UP -> scrollTarget -= 8 * ROW_H;
            case GLFW.GLFW_KEY_HOME -> scrollTarget = 0;
            case GLFW.GLFW_KEY_END -> scrollTarget = maxScroll();
            default -> { return super.keyPressed(key, scan, mods); }
        }
        scrollTarget = Math.max(0f, Math.min(maxScroll(), scrollTarget));
        return true;
    }
}
