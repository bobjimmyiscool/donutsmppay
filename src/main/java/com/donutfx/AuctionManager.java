package com.donutfx;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;

/** One live auction at a time. Bids come from chat ("Name bid 5m") or /fake bid. Client-side overlay only. */
public final class AuctionManager {
    private static boolean active = false;
    private static ItemStack stack = ItemStack.EMPTY;
    private static long endMs;
    private static long startMs;
    private static double minBid, highest;
    private static String bidder = null;
    private static long soldUntil = 0;
    private static String soldText = "";
    private static float pulse = 0f;
    private static long lastBidMs = 0;
    private static int bidCount = 0;

    private AuctionManager() {}

    public static boolean isActive() { return active; }

    public static void start(ItemStack item, int seconds, double min) {
        stack = item.copy();
        startMs = System.currentTimeMillis();
        endMs = startMs + seconds * 1000L;
        minBid = Math.max(0, min);
        highest = 0;
        bidder = null;
        bidCount = 0;
        active = true;
        soldUntil = 0;
        FxAudio.coin();
    }

    public static void cancel() {
        active = false;
        soldUntil = System.currentTimeMillis() + 3000;
        soldText = "Auction cancelled";
    }

    public static void bid(String name, double amount) {
        if (!active) return;
        if (amount < minBid || amount <= highest) return;
        highest = amount;
        bidder = name;
        bidCount++;
        lastBidMs = System.currentTimeMillis();
        // anti-snipe: a bid in the last 10 seconds resets the clock to 10 seconds
        if (endMs - lastBidMs < 10_000L) endMs = lastBidMs + 10_000L;
        if (amount >= 1e6) FxAudio.sparkle(); else FxAudio.coin();
    }

    private static void finish() {
        active = false;
        if (bidder == null) {
            soldText = "No bids - not sold";
            soldUntil = System.currentTimeMillis() + 6000;
            return;
        }
        soldText = "SOLD to " + bidder + " for $" + UiFx.money(highest);
        soldUntil = System.currentTimeMillis() + 8000;
        DonutPayFx.trigger(highest, bidder); // winner gets the same face + effect as a payment
    }

    public static void render(DrawContext ctx, RenderTickCounter tc) {
        long now = System.currentTimeMillis();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        if (active && now >= endMs) finish();
        boolean showSold = !active && now < soldUntil;
        if (!active && !showSold) return;

        var tr = mc.textRenderer;
        int W = mc.getWindow().getScaledWidth(), H = mc.getWindow().getScaledHeight();
        pulse += 0.05f;
        float p = 0.5f + 0.5f * (float) Math.sin(pulse);
        int w = 230, h = active ? 58 : 30;
        int x0 = W / 2 - w / 2, y0 = H / 2 + 26;

        if (showSold) {
            UiFx.glowBox(ctx, x0, y0, x0 + w, y0 + h, 0xFFD54A, p);
            UiFx.centered(ctx, tr, soldText, W / 2f, y0 + 11, 1f, 0xFFFFD54A, true);
            return;
        }

        float left = Math.max(0f, (endMs - now) / 1000f);
        boolean urgent = left < 10f;
        int rgb = urgent ? 0xFF4A3A : 0xFFC83A;
        float flash = (now - lastBidMs < 600) ? 1f : 0f;
        UiFx.glowBox(ctx, x0, y0, x0 + w, y0 + h, rgb, urgent ? p : 0.3f + flash);

        ctx.drawItem(stack, x0 + 8, y0 + 7);
        ctx.drawStackOverlay(tr, stack, x0 + 8, y0 + 7);
        ctx.drawText(tr, trunc(stack.getName().getString(), 22), x0 + 30, y0 + 6, 0xFFFFFFFF, true);
        String t = formatTime(left);
        ctx.drawText(tr, t, x0 + w - 8 - tr.getWidth(t), y0 + 6, 0xFF000000 | rgb, true);

        String line;
        if (bidder == null) line = "No bids yet  -  min $" + UiFx.money(minBid);
        else line = "$" + UiFx.money(highest) + "  by " + bidder;
        ctx.drawText(tr, line, x0 + 30, y0 + 19, flash > 0 ? 0xFFFFFFFF : 0xFFFFE08A, true);
        if (bidder != null) {
            Identifier skin = DonutPayFx.skinFor(mc, bidder);
            UiFx.face(ctx, skin, x0 + w - 24, y0 + 18, 16);
        }

        float total = Math.max(1f, (endMs - startMs) / 1000f);
        float frac = Math.min(1f, left / total);
        ctx.fill(x0 + 8, y0 + h - 12, x0 + w - 8, y0 + h - 8, 0x55FFFFFF);
        ctx.fill(x0 + 8, y0 + h - 12, x0 + 8 + (int) ((w - 16) * frac), y0 + h - 8, 0xFF000000 | rgb);
        ctx.drawText(tr, bidCount + " bids", x0 + 8, y0 + 33, 0xFF9A8FC8, false);
    }

    private static String trunc(String s, int n) { return s.length() <= n ? s : s.substring(0, n - 1) + "."; }

    private static String formatTime(float s) {
        int sec = (int) Math.ceil(s);
        return (sec / 60) + ":" + String.format("%02d", sec % 60);
    }
}
