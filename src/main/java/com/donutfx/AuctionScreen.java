package com.donutfx;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** F5: browse EVERY item in the game (or your inventory), search it, set time / min bid / qty, start the auction. */
public class AuctionScreen extends Screen {
    private static final Pattern LORE_VALUE = Pattern.compile("(?i)(?:worth|value|price|sell)[^\\d$]*\\$?\\s*([\\d,]+(?:\\.\\d+)?)\\s*([kmbt])?");
    private static final int SLOT = 20;
    private static List<ItemStack> ALL = null;

    private float time = 0f;
    private long last = System.nanoTime();
    private TextFieldWidget searchField, timeField, minField, valueField, qtyField;
    private boolean inventoryTab = false;
    private List<ItemStack> shown = new ArrayList<>();
    private ItemStack selected = ItemStack.EMPTY;
    private float scroll = 0f, scrollTarget = 0f;
    private boolean dragging = false;
    private String message = "";

    private int px, pw, y0, ph, gx, gy0, gy1, cols;

    public AuctionScreen() {
        super(Text.literal("Auction"));
    }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float delta) { }

    private static List<ItemStack> all() {
        if (ALL == null) {
            ALL = new ArrayList<>();
            for (Item it : Registries.ITEM) {
                if (it == Items.AIR) continue;
                ALL.add(new ItemStack(it));
            }
        }
        return ALL;
    }

    private void layout() {
        pw = Math.min(width - 12, 420);
        ph = Math.min(height - 8, 300);
        px = width / 2 - pw / 2;
        y0 = (height - ph) / 2;
        cols = Math.max(1, (pw - 26) / SLOT);
        gx = px + 10 + ((pw - 26) - cols * SLOT) / 2;
        gy0 = y0 + 46;
        gy1 = y0 + ph - 100;
    }

    @Override
    protected void init() {
        layout();
        var tr = textRenderer;
        int r1 = y0 + ph - 78, r2 = y0 + ph - 58;
        searchField = new TextFieldWidget(tr, px + 10, y0 + 24, pw - 20 - 118, 16, Text.literal("Search"));
        searchField.setPlaceholder(Text.literal("Search any item..."));
        searchField.setMaxLength(40);
        searchField.setChangedListener(s -> rebuild());
        timeField = new TextFieldWidget(tr, px + 40, r1, 50, 16, Text.literal("Time"));
        timeField.setText("60");
        timeField.setMaxLength(8);
        qtyField = new TextFieldWidget(tr, px + 246, r1, 44, 16, Text.literal("Qty"));
        qtyField.setText("1");
        qtyField.setMaxLength(2);
        minField = new TextFieldWidget(tr, px + 58, r2, 84, 16, Text.literal("Min bid"));
        minField.setPlaceholder(Text.literal("optional"));
        minField.setMaxLength(14);
        valueField = new TextFieldWidget(tr, px + 184, r2, 84, 16, Text.literal("Value"));
        valueField.setPlaceholder(Text.literal("each"));
        valueField.setMaxLength(14);
        for (TextFieldWidget f : new TextFieldWidget[]{searchField, timeField, qtyField, minField, valueField}) addDrawableChild(f);
        setInitialFocus(searchField);
        rebuild();
    }

    private void rebuild() {
        String q = searchField == null ? "" : searchField.getText().toLowerCase().trim();
        String qid = q.replace(' ', '_');
        List<ItemStack> src = new ArrayList<>();
        if (inventoryTab) {
            var p = MinecraftClient.getInstance().player;
            if (p != null) for (int i = 0; i < 36; i++) if (!p.getInventory().getStack(i).isEmpty()) src.add(p.getInventory().getStack(i));
        } else {
            src = all();
        }
        shown = new ArrayList<>();
        for (ItemStack s : src) {
            if (q.isEmpty()
                    || s.getName().getString().toLowerCase().contains(q)
                    || Registries.ITEM.getId(s.getItem()).getPath().contains(qid)) shown.add(s);
        }
        scroll = 0;
        scrollTarget = 0;
    }

    private float maxScroll() {
        int rows = (shown.size() + cols - 1) / cols;
        return Math.max(0f, rows * SLOT - (gy1 - gy0));
    }

    /** Value per item: saved price first, then a best-effort read of "worth / value / price" in the item lore. */
    private static Double valueOf(ItemStack s) {
        Double saved = Prices.get(Registries.ITEM.getId(s.getItem()).toString());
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
        float dt = Math.min(0.05f, (now - last) / 1e9f);
        last = now;
        time += dt;
        layout();
        scrollTarget = Math.max(0f, Math.min(maxScroll(), scrollTarget));
        scroll += (scrollTarget - scroll) * Math.min(1f, dt * 16f);
        var tr = textRenderer;

        UiFx.background(ctx, width, height, time);
        UiFx.glowBox(ctx, px, y0, px + pw, y0 + ph, 0xFFC83A, 0.4f + 0.3f * (float) Math.sin(time * 2f));
        UiFx.title(ctx, tr, "START AN AUCTION", width / 2f, y0 + 7, 1.3f, time);

        // tabs
        int tx1 = px + pw - 10 - 112, tx2 = tx1 + 58;
        UiFx.button(ctx, tr, "All items", tx1, y0 + 24, tx1 + 54, y0 + 40, 0xFFC83A, UiFx.in(mx, my, tx1, y0 + 24, tx1 + 54, y0 + 40), !inventoryTab, time);
        UiFx.button(ctx, tr, "Inventory", tx2, y0 + 24, tx2 + 54, y0 + 40, 0x35C8FF, UiFx.in(mx, my, tx2, y0 + 24, tx2 + 54, y0 + 40), inventoryTab, time);

        // grid
        ctx.fill(px + 6, gy0 - 2, px + pw - 6, gy1 + 2, 0x55000000);
        List<String> tip = null;
        ctx.enableScissor(px + 6, gy0, px + pw - 14, gy1);
        int first = (int) (scroll / SLOT) * cols;
        int visibleRows = (gy1 - gy0) / SLOT + 2;
        for (int i = first; i < Math.min(shown.size(), first + visibleRows * cols); i++) {
            int r = i / cols, c = i % cols;
            int sx = gx + c * SLOT, sy = gy0 + r * SLOT - (int) scroll;
            if (sy + 18 < gy0 || sy > gy1) continue;
            ItemStack s = shown.get(i);
            boolean hover = UiFx.in(mx, my, sx, sy, sx + 18, sy + 18) && my >= gy0 && my < gy1;
            boolean sel = !selected.isEmpty() && selected.getItem() == s.getItem();
            ctx.fill(sx, sy, sx + 18, sy + 18, sel ? FxOverlay.col(0.55f, 0xFFC83A) : (hover ? 0x66FFFFFF : 0x33FFFFFF));
            if (sel) {
                ctx.fill(sx - 1, sy - 1, sx + 19, sy, 0xFFFFC83A);
                ctx.fill(sx - 1, sy + 18, sx + 19, sy + 19, 0xFFFFC83A);
            }
            ctx.drawItem(s, sx + 1, sy + 1);
            if (inventoryTab) ctx.drawStackOverlay(tr, s, sx + 1, sy + 1);
            if (hover) {
                tip = new ArrayList<>();
                tip.add(s.getName().getString());
                Double v = valueOf(s);
                tip.add(v == null ? "Value: not set (type it below)" : "Each: $" + UiFx.money(v));
                tip.add("Click to select");
            }
        }
        ctx.disableScissor();
        float ms = maxScroll();
        if (ms > 0) {
            int th = gy1 - gy0;
            int bh = Math.max(16, (int) (th * th / (th + ms)));
            int by = gy0 + (int) ((th - bh) * (scroll / ms));
            ctx.fill(px + pw - 12, gy0, px + pw - 8, gy1, 0x44FFFFFF);
            UiFx.glowBox(ctx, px + pw - 12, by, px + pw - 8, by + bh, 0xFFC83A, dragging ? 1f : 0.4f);
        }
        if (shown.isEmpty()) UiFx.centered(ctx, tr, "No items match", width / 2f, (gy0 + gy1) / 2f - 4, 1f, 0xFF8B84B0, false);
        ctx.drawText(tr, shown.size() + " items", px + 10, y0 + 38 + 0, 0xFF6F688F, false);

        // selected
        int iy = y0 + ph - 96;
        if (selected.isEmpty()) {
            ctx.drawText(tr, "Pick an item above", px + 10, iy + 3, 0xFF9A8FC8, false);
        } else {
            ctx.drawItem(selected, px + 10, iy - 1);
            ctx.drawText(tr, selected.getName().getString(), px + 30, iy + 3, 0xFFFFFFFF, true);
        }
        int r1 = y0 + ph - 78, r2 = y0 + ph - 58;
        ctx.drawText(tr, "Time", px + 10, r1 + 4, 0xFFC8C8D8, false);
        ctx.drawText(tr, "Qty", px + 228, r1 + 4, 0xFFC8C8D8, false);
        ctx.drawText(tr, "Min bid", px + 10, r2 + 4, 0xFFC8C8D8, false);
        ctx.drawText(tr, "Value", px + 152, r2 + 4, 0xFFC8C8D8, false);
        String[] pre = {"30s", "1m", "5m", "10m"};
        for (int i = 0; i < 4; i++) {
            int bx = px + 96 + i * 30;
            UiFx.button(ctx, tr, pre[i], bx, r1, bx + 28, r1 + 16, 0x35C8FF, UiFx.in(mx, my, bx, r1, bx + 28, r1 + 16), false, time);
        }

        boolean active = AuctionManager.isActive();
        int by = y0 + ph - 30;
        UiFx.button(ctx, tr, active ? "Replace auction" : "START AUCTION", px + 10, by, px + pw / 2 - 4, by + 20, 0x55FF77,
                UiFx.in(mx, my, px + 10, by, px + pw / 2 - 4, by + 20), false, time);
        UiFx.button(ctx, tr, active ? "Cancel live auction" : "Close", px + pw / 2 + 4, by, px + pw - 10, by + 20, 0xFF5A1F,
                UiFx.in(mx, my, px + pw / 2 + 4, by, px + pw - 10, by + 20), false, time);
        if (!message.isEmpty()) UiFx.centered(ctx, tr, message, width / 2f, y0 + ph - 9, 1f, 0xFFFF8A8A, false);

        super.render(ctx, mx, my, delta);
        if (tip != null) UiFx.tooltip(ctx, tr, tip, mx, my, width, height, 0xFFC83A);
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
        if (selected.isEmpty()) { message = "Pick an item first"; return; }
        int secs = parseSeconds(timeField.getText());
        if (secs < 5 || secs > 86400) { message = "Time must be between 5s and 24h"; return; }
        double min = parseMoney(minField.getText());
        if (min < 0) { message = "Min bid: try 5m or 250000"; return; }
        double val = parseMoney(valueField.getText());
        if (val < 0) { message = "Value: try 120k"; return; }
        int qty;
        try { qty = Integer.parseInt(qtyField.getText().trim()); } catch (Exception e) { qty = -1; }
        if (qty < 1 || qty > 99) { message = "Qty must be 1-99"; return; }
        if (val > 0) Prices.set(Registries.ITEM.getId(selected.getItem()).toString(), val);
        ItemStack s = selected.copy();
        s.setCount(qty);
        AuctionManager.start(s, secs, min);
        close();
    }

    private void select(ItemStack s) {
        selected = s.copy();
        message = "";
        if (inventoryTab) qtyField.setText(String.valueOf(Math.min(99, s.getCount())));
        Double v = valueOf(s);
        valueField.setText(v == null ? "" : UiFx.money(v));
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        scrollTarget = Math.max(0f, Math.min(maxScroll(), scrollTarget - (float) v * SLOT * 2f));
        return true;
    }

    private void dragTo(double my) {
        float f = (float) ((my - gy0) / Math.max(1, gy1 - gy0));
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
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        int imx = (int) mx, imy = (int) my;

        // tabs
        int tx1 = px + pw - 10 - 112, tx2 = tx1 + 58;
        if (UiFx.in(imx, imy, tx1, y0 + 24, tx1 + 54, y0 + 40)) { inventoryTab = false; rebuild(); return true; }
        if (UiFx.in(imx, imy, tx2, y0 + 24, tx2 + 54, y0 + 40)) { inventoryTab = true; rebuild(); return true; }

        // scrollbar
        if (UiFx.in(imx, imy, px + pw - 13, gy0, px + pw - 6, gy1)) { dragging = true; dragTo(my); return true; }

        // grid
        if (my >= gy0 && my < gy1) {
            int c = (int) ((mx - gx) / SLOT);
            int r = (int) ((my - gy0 + scroll) / SLOT);
            int idx = r * cols + c;
            if (c >= 0 && c < cols && idx >= 0 && idx < shown.size()) {
                int sx = gx + c * SLOT, sy = gy0 + r * SLOT - (int) scroll;
                if (UiFx.in(imx, imy, sx, sy, sx + 18, sy + 18)) { select(shown.get(idx)); return true; }
            }
        }

        // presets
        String[] pre = {"30", "60", "300", "600"};
        int r1 = y0 + ph - 78;
        for (int i = 0; i < 4; i++) {
            int bx = px + 96 + i * 30;
            if (UiFx.in(imx, imy, bx, r1, bx + 28, r1 + 16)) { timeField.setText(pre[i]); return true; }
        }

        int by = y0 + ph - 30;
        if (UiFx.in(imx, imy, px + 10, by, px + pw / 2 - 4, by + 20)) { tryStart(); return true; }
        if (UiFx.in(imx, imy, px + pw / 2 + 4, by, px + pw - 10, by + 20)) {
            if (AuctionManager.isActive()) AuctionManager.cancel();
            close();
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        boolean typing = searchField.isFocused() || timeField.isFocused() || minField.isFocused()
                || valueField.isFocused() || qtyField.isFocused();
        if (!typing && key == Settings.auctionKey) { close(); return true; }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) { tryStart(); return true; }
        return super.keyPressed(key, scan, mods);
    }
}
