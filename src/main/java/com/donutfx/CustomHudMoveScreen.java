package com.donutfx;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Drag the sign anywhere; drag its right edge, bottom edge or corner to change its width / height / ratio. */
public class CustomHudMoveScreen extends Screen {
    private static final int NONE = 0, MOVE = 1, RIGHT = 2, BOTTOM = 3, CORNER = 4;
    private final Screen parent;
    private int mode = NONE;
    private float time = 0f;
    private long last = System.nanoTime();

    public CustomHudMoveScreen(Screen parent) {
        super(Text.literal("Move sign"));
        this.parent = parent;
        CustomHud.visible = true;
    }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float delta) { }

    @Override
    public void close() {
        CustomHud.save();
        MinecraftClient.getInstance().setScreen(parent);
    }

    private TextRenderer tr() { return MinecraftClient.getInstance().textRenderer; }

    private int hit(double mx, double my) {
        float[] r = CustomHud.rect(width, height, tr());
        float x = r[0], y = r[1], w = r[2], h = r[3];
        boolean nearR = Math.abs(mx - (x + w)) <= 7 && my >= y - 7 && my <= y + h + 7;
        boolean nearB = Math.abs(my - (y + h)) <= 7 && mx >= x - 7 && mx <= x + w + 7;
        if (nearR && nearB) return CORNER;
        if (nearR) return RIGHT;
        if (nearB) return BOTTOM;
        if (mx >= x && mx <= x + w && my >= y && my <= y + h) return MOVE;
        return NONE;
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        long now = System.nanoTime();
        time += Math.min(0.05f, (now - last) / 1e9f);
        last = now;
        var tr = tr();
        ctx.fill(0, 0, width, height, 0x40000000);
        float[] r = CustomHud.rect(width, height, tr);
        CustomHud.drawAt(ctx, tr, r[0], r[1], r[4], r[5]);

        int x0 = (int) r[0], y0 = (int) r[1], x1 = (int) (r[0] + r[2]), y1 = (int) (r[1] + r[3]);
        int c = FxOverlay.col(0.9f, 0x35C8FF);
        ctx.fill(x0 - 2, y0 - 2, x1 + 2, y0 - 1, c);
        ctx.fill(x0 - 2, y1 + 1, x1 + 2, y1 + 2, c);
        ctx.fill(x0 - 2, y0 - 2, x0 - 1, y1 + 2, c);
        ctx.fill(x1 + 1, y0 - 2, x1 + 2, y1 + 2, c);
        int hv = mode != NONE ? mode : hit(mx, my);
        handle(ctx, x1, (y0 + y1) / 2, hv == RIGHT);
        handle(ctx, (x0 + x1) / 2, y1, hv == BOTTOM);
        handle(ctx, x1, y1, hv == CORNER);

        UiFx.centered(ctx, tr, "Drag the sign to move it  -  drag its right edge, bottom edge or corner to resize  -  scroll = scale both",
                width / 2f, 6, 1f, 0xFFFFFFFF, true);
        UiFx.centered(ctx, tr, "ENTER or ESC when you're done", width / 2f, 18, 1f, 0xFFB8B0E0, true);
        UiFx.centered(ctx, tr, String.format("%.2fx wide  %.2fx tall", CustomHud.scaleX, CustomHud.scaleY), width / 2f, height - 14, 1f, 0xFF9AF0FF, true);
    }

    private static void handle(DrawContext ctx, int x, int y, boolean on) {
        ctx.fill(x - 4, y - 4, x + 5, y + 5, on ? 0xFFFFFFFF : 0xFF35C8FF);
        ctx.fill(x - 3, y - 3, x + 4, y + 4, on ? 0xFF35C8FF : 0xFF0A1830);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return super.mouseClicked(mx, my, button);
        mode = hit(mx, my);
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        mode = NONE;
        CustomHud.save();
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (mode == NONE) return super.mouseDragged(mx, my, button, dx, dy);
        var tr = tr();
        float[] r = CustomHud.rect(width, height, tr);
        float[] b = CustomHud.baseSize(tr);
        float x = r[0], y = r[1], sx = r[4], sy = r[5];
        switch (mode) {
            case MOVE -> { x += (float) dx; y += (float) dy; }
            case RIGHT -> sx += (float) dx / b[0];
            case BOTTOM -> sy += (float) dy / b[1];
            case CORNER -> { sx += (float) dx / b[0]; sy += (float) dy / b[1]; }
            default -> { }
        }
        CustomHud.setRect(x, y, sx, sy, width, height, tr);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        var tr = tr();
        float[] r = CustomHud.rect(width, height, tr);
        float k = (float) Math.pow(1.1, v);
        CustomHud.setRect(r[0], r[1], r[4] * k, r[5] * k, width, height, tr);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) { close(); return true; }
        return super.keyPressed(key, scan, mods);
    }
}
