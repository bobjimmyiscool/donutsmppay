package com.donutfx;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

/** F10: edit the on-screen sign - rename it, change the text, set a timer, set width/height, move it. */
public class CustomHudScreen extends Screen {
    private float time = 0f;
    private long last = System.nanoTime();
    private TextFieldWidget nameField, textField, timerField, zeroField;
    private String message = "";

    private int pw, px, y0;
    private static final int PH = 252;

    public CustomHudScreen() {
        super(Text.literal("Custom HUD"));
    }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float delta) { }

    private void layout() {
        pw = Math.min(width - 12, 340);
        px = width / 2 - pw / 2;
        y0 = Math.max(4, (height - PH) / 2);
    }

    @Override
    protected void init() {
        layout();
        var tr = textRenderer;
        int r1 = y0 + 84, r2 = y0 + 106, r3 = y0 + 128;
        nameField = new TextFieldWidget(tr, px + 62, r1, pw - 72, 16, Text.literal("Name"));
        nameField.setMaxLength(40);
        nameField.setText(CustomHud.name);
        nameField.setChangedListener(s -> CustomHud.name = s);
        textField = new TextFieldWidget(tr, px + 62, r2, pw - 72, 16, Text.literal("Text"));
        textField.setMaxLength(80);
        textField.setText(CustomHud.text);
        textField.setChangedListener(s -> CustomHud.text = s);
        timerField = new TextFieldWidget(tr, px + 62, r3, 60, 16, Text.literal("Timer"));
        timerField.setMaxLength(8);
        timerField.setPlaceholder(Text.literal("none"));
        timerField.setText(CustomHud.timerStr);
        timerField.setChangedListener(s -> CustomHud.timerStr = s);
        zeroField = new TextFieldWidget(tr, px + 190, r3, pw - 200, 16, Text.literal("At zero"));
        zeroField.setMaxLength(30);
        zeroField.setText(CustomHud.atZero);
        zeroField.setChangedListener(s -> CustomHud.atZero = s);
        for (TextFieldWidget f : new TextFieldWidget[]{nameField, textField, timerField, zeroField}) addDrawableChild(f);
    }

    private boolean typing() {
        return nameField.isFocused() || textField.isFocused() || timerField.isFocused() || zeroField.isFocused();
    }

    private static float step(float v, float d) {
        return Math.max(0.3f, Math.min(8f, Math.round((v + d) * 100f) / 100f));
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        long now = System.nanoTime();
        time += Math.min(0.05f, (now - last) / 1e9f);
        last = now;
        layout();
        var tr = textRenderer;

        UiFx.background(ctx, width, height, time);
        UiFx.glowBox(ctx, px, y0, px + pw, y0 + PH, 0x35C8FF, 0.4f + 0.3f * (float) Math.sin(time * 2f));
        UiFx.title(ctx, tr, "ON-SCREEN SIGN", width / 2f, y0 + 7, 1.3f, time);

        // preview (shrunk if needed to fit)
        float[] base = CustomHud.baseSize(tr);
        float k = Math.min(1f, Math.min((pw - 24f) / (base[0] * CustomHud.scaleX), 44f / (base[1] * CustomHud.scaleY)));
        float pw2 = base[0] * CustomHud.scaleX * k, ph2 = base[1] * CustomHud.scaleY * k;
        ctx.fill(px + 8, y0 + 24, px + pw - 8, y0 + 74, 0x55000000);
        CustomHud.drawAt(ctx, tr, width / 2f - pw2 / 2f, y0 + 49 - ph2 / 2f, CustomHud.scaleX * k, CustomHud.scaleY * k);
        ctx.drawText(tr, "preview", px + 12, y0 + 27, 0xFF6F688F, false);

        int r1 = y0 + 84, r2 = y0 + 106, r3 = y0 + 128;
        ctx.drawText(tr, "Name", px + 10, r1 + 4, 0xFFC8C8D8, false);
        ctx.drawText(tr, "Text", px + 10, r2 + 4, 0xFFC8C8D8, false);
        ctx.drawText(tr, "Timer", px + 10, r3 + 4, 0xFFC8C8D8, false);
        ctx.drawText(tr, "At zero", px + 144, r3 + 4, 0xFFC8C8D8, false);

        // width / height
        int r4 = y0 + 152, half = (pw - 24) / 2;
        sizeRow(ctx, tr, "Width", CustomHud.scaleX, px + 10, r4, half, mx, my);
        sizeRow(ctx, tr, "Height", CustomHud.scaleY, px + 14 + half, r4, half, mx, my);

        // show / timer controls
        int r5 = y0 + 176, bw = (pw - 20 - 8) / 3;
        UiFx.button(ctx, tr, CustomHud.visible ? "Showing: ON" : "Showing: OFF", px + 10, r5, px + 10 + bw, r5 + 20,
                CustomHud.visible ? 0x55FF77 : 0x8A8AA0, UiFx.in(mx, my, px + 10, r5, px + 10 + bw, r5 + 20), CustomHud.visible, time);
        UiFx.button(ctx, tr, "Start timer", px + 14 + bw, r5, px + 14 + 2 * bw, r5 + 20, 0xFFC83A,
                UiFx.in(mx, my, px + 14 + bw, r5, px + 14 + 2 * bw, r5 + 20), false, time);
        UiFx.button(ctx, tr, "Stop timer", px + 18 + 2 * bw, r5, px + pw - 10, r5 + 20, 0xFF5A1F,
                UiFx.in(mx, my, px + 18 + 2 * bw, r5, px + pw - 10, r5 + 20), false, time);

        // move / presets
        int r6 = y0 + 200, mw = (pw - 20) * 60 / 100;
        UiFx.button(ctx, tr, "Drag / resize on screen", px + 10, r6, px + 10 + mw, r6 + 20, 0x35C8FF,
                UiFx.in(mx, my, px + 10, r6, px + 10 + mw, r6 + 20), false, time);
        UiFx.button(ctx, tr, "Preset: " + CustomHud.PRESETS[CustomHud.preset], px + 14 + mw, r6, px + pw - 10, r6 + 20, 0xFFC83A,
                UiFx.in(mx, my, px + 14 + mw, r6, px + pw - 10, r6 + 20), false, time);

        int r7 = y0 + 224;
        UiFx.button(ctx, tr, "Done", px + 10, r7, px + pw - 10, r7 + 20, 0x55FF77, UiFx.in(mx, my, px + 10, r7, px + pw - 10, r7 + 20), false, time);
        if (!message.isEmpty()) UiFx.centered(ctx, tr, message, width / 2f, y0 + 214 - 0, 1f, 0xFFFF8A8A, false);

        super.render(ctx, mx, my, delta);
    }

    private void sizeRow(DrawContext ctx, net.minecraft.client.font.TextRenderer tr, String label, float v, int x, int y, int w, int mx, int my) {
        UiFx.button(ctx, tr, "-", x, y, x + 22, y + 18, 0x35C8FF, UiFx.in(mx, my, x, y, x + 22, y + 18), false, time);
        UiFx.centered(ctx, tr, String.format("%s %.2fx", label, v), x + w / 2f, y + 5, 1f, 0xFFFFFFFF, true);
        UiFx.button(ctx, tr, "+", x + w - 22, y, x + w, y + 18, 0x35C8FF, UiFx.in(mx, my, x + w - 22, y, x + w, y + 18), false, time);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        int imx = (int) mx, imy = (int) my;
        int r4 = y0 + 152, r5 = y0 + 176, r6 = y0 + 200, r7 = y0 + 224, bw = (pw - 20 - 8) / 3, half = (pw - 24) / 2;
        int hx = px + 14 + half;
        if (UiFx.in(imx, imy, px + 10, r4, px + 32, r4 + 18)) { CustomHud.scaleX = step(CustomHud.scaleX, -0.25f); return true; }
        if (UiFx.in(imx, imy, px + 10 + half - 22, r4, px + 10 + half, r4 + 18)) { CustomHud.scaleX = step(CustomHud.scaleX, 0.25f); return true; }
        if (UiFx.in(imx, imy, hx, r4, hx + 22, r4 + 18)) { CustomHud.scaleY = step(CustomHud.scaleY, -0.25f); return true; }
        if (UiFx.in(imx, imy, hx + half - 22, r4, hx + half, r4 + 18)) { CustomHud.scaleY = step(CustomHud.scaleY, 0.25f); return true; }
        if (UiFx.in(imx, imy, px + 10, r5, px + 10 + bw, r5 + 20)) { CustomHud.visible = !CustomHud.visible; return true; }
        if (UiFx.in(imx, imy, px + 14 + bw, r5, px + 14 + 2 * bw, r5 + 20)) {
            message = CustomHud.start() ? "" : "Set a timer first, like 10m (or 'none' for no timer)";
            return true;
        }
        if (UiFx.in(imx, imy, px + 18 + 2 * bw, r5, px + pw - 10, r5 + 20)) { CustomHud.stop(); return true; }
        int mw = (pw - 20) * 60 / 100;
        if (UiFx.in(imx, imy, px + 10, r6, px + 10 + mw, r6 + 20)) {
            CustomHud.save();
            MinecraftClient.getInstance().setScreen(new CustomHudMoveScreen(this));
            return true;
        }
        if (UiFx.in(imx, imy, px + 14 + mw, r6, px + pw - 10, r6 + 20)) {
            var mc = MinecraftClient.getInstance();
            CustomHud.applyPreset((CustomHud.preset + 1) % CustomHud.PRESETS.length,
                    mc.getWindow().getScaledWidth(), mc.getWindow().getScaledHeight(), mc.textRenderer);
            return true;
        }
        if (UiFx.in(imx, imy, px + 10, r7, px + pw - 10, r7 + 20)) { close(); return true; }
        return false;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (!typing() && key == Settings.hudKey) { close(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void removed() {
        CustomHud.save();
        super.removed();
    }
}
