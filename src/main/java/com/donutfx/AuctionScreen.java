package com.donutfx;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** F5: pick an item from your inventory, set time + minimum bid, start the auction. */
public class AuctionScreen extends Screen {
    private static final Pattern LORE_VALUE = Pattern.compile("(?i)(?:worth|value|price|sell)[^\\d$]*\\$?\\s*([\\d,]+(?:\\.\\d+)?)\\s*([kmbt])?");

    private float time = 0f;
    private long last = System.nanoTime();
    private int selected = -1;
    private TextFieldWidget timeField, minField, valueField;
    private String message = "";

    public AuctionScreen() {
        super(Text.literal("Auction"));
    }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float delta) { }

    private int pw() { return Math.min(width - 12, 300); }
    private int px() { return width / 2 - pw() / 2; }
    private int y0() { return Math.max(4, (height - 224) / 2); }

    @Override
    protected void init() {
        var tr = textRenderer;
        int px = px(), y0 = y0();
        timeField = new TextFieldWidget(tr, px + 70, y0 + 128, 70, 16, Text.literal("Time"));
        timeField.setText("60");
        timeField.setMaxLength(8);
        minField = new TextFieldWidget(tr, px + 70, y0 + 150, 110, 16, Text.literal("Min bid"));
        minField.setPlaceholder(Text.literal("optional, e.g. 5m"));
        minField.setMaxLength(14);
        valueField = new TextFieldWidget(tr, px + 70, y0 + 172, 110, 16, Text.literal("Value"));
        valueField.setPlaceholder(Text.literal("each, e.g. 120k"));
        valueField.setMaxLength(14);
        addDrawableChild(timeField);
        addDrawableChild(minField);
        addDrawableChild(valueField);
    }

    private ItemStack slot(int i) {
        var p = MinecraftClient.getInstance().player;
        return p == null ? ItemStack.EMPTY : p.getInventory().getStack(i);
    }

    private static int slotIndex(int gridRow, int col) {
        // top grid row 0..2 = main inventory (9..35), row 3 = hotbar (0..8)
        return gridRow == 3 ? col : 9 + gridRow * 9 + col;
    }

    /** Value per item: saved price first, then a best-effort read of "worth / value / price" in the item lore. */
    private static Double valueOf(ItemStack s) {
        String id = Registries.ITEM.getId(s.getItem()).toString();
        Double saved = Prices.get(id);
        if (saved != null) return saved;
        LoreComponent lore = s.get(DataComponentTypes.LORE);
        if (lore != null) {
            for (Text line : lore.lines()) {
                Matcher m = LORE_VALUE.matcher(line.getString());
                if (m.find()) {
                    try { return DonutPayFx.parse(m.group(1), m.group(2)); } catch (Exception ignored) { }
                }
            }
        }
        return null;
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        long now = System.nanoTime();
        time += Math.min(0.05f, (now - last) / 1e9f);
        last = now;
        var tr = textRenderer;
        int pw = pw(), px = px(), y0 = y0();

        UiFx.background(ctx, width, height, time);
        UiFx.glowBox(ctx, px, y0, px + pw, y0 + 224, 0xFFC83A, 0.4f + 0.3f * (float) Math.sin(time * 2f));
        UiFx.title(ctx, tr, "START AN AUCTION", width / 2f, y0 + 8, 1.4f, time);

        // inventory grid
        int gx = width / 2 - (9 * 20) / 2, gy = y0 + 28;
        List<String> tip = null;
        int tipX = mx, tipY = my;
        for (int r = 0; r < 4; r++) {
            for (int c = 0; c < 9; c++) {
                int idx = slotIndex(r, c);
                int sx = gx + c * 20, sy = gy + r * 20 + (r == 3 ? 4 : 0);
                ItemStack s = slot(idx);
                boolean hover = UiFx.in(mx, my, sx, sy, sx + 18, sy + 18);
                boolean sel = selected == idx;
                ctx.fill(sx, sy, sx + 18, sy + 18, sel ? FxOverlay.col(0.55f, 0xFFC83A) : (hover ? 0x66FFFFFF : 0x33FFFFFF));
                if (sel) {
                    ctx.fill(sx - 1, sy - 1, sx + 19, sy, 0xFFFFC83A);
                    ctx.fill(sx - 1, sy + 18, sx + 19, sy + 19, 0xFFFFC83A);
                }
                if (!s.isEmpty()) {
                    ctx.drawItem(s, sx + 1, sy + 1);
                    ctx.drawStackOverlay(tr, s, sx + 1, sy + 1);
                    if (hover) {
                        tip = new ArrayList<>();
                        tip.add(s.getName().getString());
                        Double v = valueOf(s);
                        tip.add(v == null ? "Value: not set (set it below)" : "Each: $" + UiFx.money(v));
                        if (v != null && s.getCount() > 1) tip.add("Stack of " + s.getCount() + ": $" + UiFx.money(v * s.getCount()));
                        tip.add("Click to select");
                    }
                }
            }
        }

        // selected info
        ItemStack sel = selected >= 0 ? slot(selected) : ItemStack.EMPTY;
        int iy = y0 + 118;
        if (sel.isEmpty()) {
            ctx.drawText(tr, "Pick an item above", px + 10, iy - 1, 0xFF9A8FC8, false);
        } else {
            ctx.drawItem(sel, px + 10, iy - 5);
            ctx.drawText(tr, sel.getName().getString() + " x" + sel.getCount(), px + 30, iy - 1, 0xFFFFFFFF, true);
        }

        ctx.drawText(tr, "Time", px + 10, y0 + 132, 0xFFC8C8D8, false);
        ctx.drawText(tr, "Min bid", px + 10, y0 + 154, 0xFFC8C8D8, false);
        ctx.drawText(tr, "Value", px + 10, y0 + 176, 0xFFC8C8D8, false);
        String[] pre = {"30s", "1m", "5m", "10m"};
        for (int i = 0; i < 4; i++) {
            int bx = px + 148 + i * 36;
            UiFx.button(ctx, tr, pre[i], bx, y0 + 127, bx + 32, y0 + 145, 0x35C8FF, UiFx.in(mx, my, bx, y0 + 127, bx + 32, y0 + 145), false, time);
        }
        ctx.drawText(tr, "e.g. 90, 2m, 1h", px + 190, y0 + 154, 0xFF6F688F, false);
        ctx.drawText(tr, "saved per item", px + 190, y0 + 176, 0xFF6F688F, false);

        // value hint
        Double v = sel.isEmpty() ? null : valueOf(sel);
        if (v != null && valueField.getText().isEmpty()) valueField.setPlaceholder(Text.literal("$" + UiFx.money(v) + " (saved)"));

        // buttons
        boolean active = AuctionManager.isActive();
        int by = y0 + 196;
        boolean hs = UiFx.in(mx, my, px + 10, by, px + pw / 2 - 4, by + 20);
        boolean hc = UiFx.in(mx, my, px + pw / 2 + 4, by, px + pw - 10, by + 20);
        UiFx.button(ctx, tr, active ? "Replace auction" : "START AUCTION", px + 10, by, px + pw / 2 - 4, by + 20, 0x55FF77, hs, false, time);
        UiFx.button(ctx, tr, active ? "Cancel live auction" : "Close", px + pw / 2 + 4, by, px + pw - 10, by + 20, 0xFF5A1F, hc, false, time);
        if (!message.isEmpty()) UiFx.centered(ctx, tr, message, width / 2f, y0 + 214, 1f, 0xFFFF8A8A, false);

        super.render(ctx, mx, my, delta);
        if (tip != null) UiFx.tooltip(ctx, tr, tip, tipX, tipY, width, height, 0xFFC83A);
    }

    private static int parseSeconds(String s) {
        s = s.trim().toLowerCase();
        if (s.isEmpty()) return -1;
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

    private static double parseMoney(String s) {
        s = s.trim();
        if (s.isEmpty()) return 0;
        Matcher m = Pattern.compile("(?i)\\$?([\\d,]+(?:\\.\\d+)?)([kmbt])?").matcher(s);
        if (!m.matches()) return -1;
        return DonutPayFx.parse(m.group(1), m.group(2));
    }

    private void tryStart() {
        ItemStack s = selected >= 0 ? slot(selected) : ItemStack.EMPTY;
        if (s.isEmpty()) { message = "Pick an item first"; return; }
        int secs = parseSeconds(timeField.getText());
        if (secs < 5 || secs > 86400) { message = "Time must be between 5s and 24h"; return; }
        double min = parseMoney(minField.getText());
        if (min < 0) { message = "Min bid: try 5m or 250000"; return; }
        double val = parseMoney(valueField.getText());
        if (val < 0) { message = "Value: try 120k"; return; }
        if (val > 0) Prices.set(Registries.ITEM.getId(s.getItem()).toString(), val);
        AuctionManager.start(s, secs, min);
        close();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        int pw = pw(), px = px(), y0 = y0();
        int gx = width / 2 - (9 * 20) / 2, gy = y0 + 28;
        for (int r = 0; r < 4; r++) {
            for (int c = 0; c < 9; c++) {
                int sx = gx + c * 20, sy = gy + r * 20 + (r == 3 ? 4 : 0);
                if (UiFx.in((int) mx, (int) my, sx, sy, sx + 18, sy + 18) && !slot(slotIndex(r, c)).isEmpty()) {
                    selected = slotIndex(r, c);
                    message = "";
                    Double v = valueOf(slot(selected));
                    if (v != null) valueField.setText("");
                    return true;
                }
            }
        }
        String[] pre = {"30", "60", "300", "600"};
        for (int i = 0; i < 4; i++) {
            int bx = px + 148 + i * 36;
            if (UiFx.in((int) mx, (int) my, bx, y0 + 127, bx + 32, y0 + 145)) { timeField.setText(pre[i]); return true; }
        }
        int by = y0 + 196;
        if (UiFx.in((int) mx, (int) my, px + 10, by, px + pw / 2 - 4, by + 20)) { tryStart(); return true; }
        if (UiFx.in((int) mx, (int) my, px + pw / 2 + 4, by, px + pw - 10, by + 20)) {
            if (AuctionManager.isActive()) AuctionManager.cancel();
            close();
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        boolean typing = (timeField != null && timeField.isFocused()) || (minField != null && minField.isFocused())
                || (valueField != null && valueField.isFocused());
        if (!typing && key == Settings.auctionKey) { close(); return true; }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) { tryStart(); return true; }
        return super.keyPressed(key, scan, mods);
    }
}
