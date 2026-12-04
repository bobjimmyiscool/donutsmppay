package com.donutfx;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** Custom 2D on-screen animations: payer banner (face + name), explosions, black hole, nuke. */
public final class FxOverlay {
    private static final Random R = new Random();
    private static final float[] SCALE = {0f, 0.85f, 1.0f, 1.15f, 1.3f, 1.5f, 1.65f, 1.8f};
    private static final int[] ACC = {0, 0x55FF77, 0x35C8FF, 0xFFC83A, 0xB866FF, 0xFF5A1F, 0x8FD8FF, 0xFFD54A};
    private static final String[] LABEL = {"", "", "PRETTY COOL", "NUKE", "INSANE", "EXTREMELY CRAZY", "THE HAMMER", "THE SUN EXPLODES"};

    private static final class Particle {
        float x, y, vx, vy, life, max, size, grav, drag;
        int rgb;
        boolean orbit;
        float cx, cy, ang, rad, angSp, radSp;
    }

    private static final class Ring {
        float cx, cy, r, speed, thick, life, max, sq = 1f;
        int rgb;
    }

    private static final class Rocket {
        float x, y, vy, burstY, trail;
        int shape;
        int[] cols;
    }

    private static final class Bolt {
        List<float[]> pts;
        float age, max;
        int rgb;
    }

    private static final class Crack {
        List<float[]> segs;
        float age, max, len;
        int rgb;
    }

    private static final class Ev {
        final float t;
        final Runnable r;
        Ev(float t, Runnable r) { this.t = t; this.r = r; }
    }

    private static final class Effect {
        int tier;
        String name, amount;
        Identifier skin;
        float t, life, acc;
        boolean hole, fire;
        final List<Ev> evs = new ArrayList<>();
        int next;
    }

    private static final List<Effect> effects = new ArrayList<>();
    private static final List<Particle> parts = new ArrayList<>();
    private static final List<Ring> rings = new ArrayList<>();
    private static final List<Bolt> bolts = new ArrayList<>();
    private static final List<Rocket> rockets = new ArrayList<>();
    private static final List<Crack> cracks = new ArrayList<>();
    private static long last = System.nanoTime();
    private static float flash = 0f, shake = 0f, coreNow = 0f, orbitBoost = 1f;
    private static int flashRgb = 0xFFFFFF;
    private static int W = 400, H = 225;

    private FxOverlay() {}

    // ------------------------------------------------------------ start

    public static void start(int tier, String name, String amount, Identifier skin) {
        MinecraftClient mc = MinecraftClient.getInstance();
        W = mc.getWindow().getScaledWidth();
        H = mc.getWindow().getScaledHeight();
        Effect e = new Effect();
        e.tier = tier;
        e.name = name;
        e.amount = amount;
        e.skin = skin;

        switch (tier) {
            case 1 -> { // small: compact banner + tiny sparkle
                e.life = 3.0f;
                at(e, 0.1f, () -> burst(W / 2f, 36f, 14, 15f, 55f, 30f, 0.7f, 2f, 0x55FF77, 0xFFFFFF));
            }
            case 2 -> { // 10M: cyan burst
                e.life = 3.6f;
                at(e, 0.1f, () -> {
                    burst(W / 2f, 36f, 50, 40f, 140f, 50f, 1.0f, 2.5f, 0x35C8FF, 0x7AA2FF, 0xFFFFFF);
                    ring(W / 2f, 36f, 140f, 2f, 0.7f, 0x35C8FF);
                });
                at(e, 0.45f, () -> burst(W / 2f - 90f, 40f, 25, 30f, 90f, 40f, 0.9f, 2f, 0x35C8FF, 0xFFFFFF));
                at(e, 0.55f, () -> burst(W / 2f + 90f, 40f, 25, 30f, 90f, 40f, 0.9f, 2f, 0x35C8FF, 0xFFFFFF));
            }
            case 3 -> { // 100M: NUKE - falls, explodes, then the amount appears
                e.life = 8.5f;
                at(e, 1.6f, () -> {
                    float cx = W / 2f, gy = H * 0.74f;
                    flash(1f, 0xFFFFFF);
                    shake(26f);
                    ringSq(cx, gy, 950f, 6f, 1.6f, 0xFFFFFF, 0.25f);
                    ringSq(cx, gy, 680f, 5f, 1.5f, 0xFFB347, 0.25f);
                    ringSq(cx, gy, 420f, 4f, 1.3f, 0xFF3B0A, 0.25f);
                    burst(cx, gy, 320, 80f, 520f, 180f, 1.8f, 3.2f, 0xFFFFFF, 0xFFD27A, 0xFF8A1F, 0xFF3B0A);
                });
                at(e, 1.75f, () -> { flash(0.5f, 0xFFE9A8); shake(10f); });
                at(e, 2.4f, () -> ringSq(W / 2f, H * 0.74f, 800f, 4f, 1.8f, 0xFFD27A, 0.25f));
            }
            case 4 -> { // 1B: black hole
                e.life = 8.4f;
                e.hole = true;
                at(e, 4.4f, () -> shake(5f));
                at(e, 4.6f, () -> {
                    float cx = W / 2f, cy = H * 0.52f;
                    parts.removeIf(p -> p.orbit);
                    e.hole = false;
                    flash(1f, 0xFFFFFF);
                    shake(16f);
                    ring(cx, cy, 460f, 5f, 1.5f, 0xB866FF);
                    ring(cx, cy, 330f, 4f, 1.3f, 0xFF7A18);
                    ring(cx, cy, 220f, 3f, 1.1f, 0xFFFFFF);
                    burst(cx, cy, 380, 90f, 460f, 70f, 1.7f, 3f, 0xB866FF, 0xFF7A18, 0xFFFFFF, 0x7A2BFF);
                });
                at(e, 4.8f, () -> burst(W / 2f, H * 0.52f, 150, 30f, 200f, 40f, 2.0f, 2f, 0xFFFFFF, 0xB866FF));
            }
            case 5 -> { // 10B: SUPERNOVA - charge up, prismatic detonation, rotating rays, firework barrage
                e.life = 11f;
                at(e, 2.4f, () -> {
                    float cx = W / 2f, cy = H * 0.45f;
                    flash(1f, 0xFFFFFF);
                    shake(26f);
                    for (int i = 0; i < 7; i++) ring(cx, cy, 520f + i * 130f, 4f + (i % 3), 1.9f, RAINBOW[i]);
                    burst(cx, cy, 420, 80f, 620f, 60f, 2.2f, 3.4f, RAINBOW);
                });
                at(e, 2.6f, () -> flash(0.6f, 0xFFE9A8));
                for (int i = 0; i < 8; i++) {
                    at(e, 2.8f + i * 0.45f, () -> {
                        float x = W * (0.15f + R.nextFloat() * 0.7f), y = H * (0.15f + R.nextFloat() * 0.6f);
                        int c = RAINBOW[R.nextInt(RAINBOW.length)];
                        burst(x, y, 70, 60f, 280f, 80f, 1.4f, 3f, c, 0xFFFFFF, RAINBOW[R.nextInt(RAINBOW.length)]);
                        ring(x, y, 260f, 3f, 0.9f, c);
                        flash(0.15f, c);
                        shake(6f);
                    });
                }
            }
            case 6 -> { // 100B: the hammer from the sky
                e.life = 10f;
                float[] lt = {0.15f, 0.45f, 0.75f, 1.0f};
                for (float tt : lt) {
                    at(e, tt, () -> {
                        float x0 = W * (0.2f + R.nextFloat() * 0.6f);
                        bolt(x0, 0f, x0 + (R.nextFloat() - 0.5f) * 120f, H * 0.6f, 0x8FD8FF);
                        flash(0.18f, 0x8FD8FF);
                    });
                }
                at(e, 1.3f, () -> {
                    float ix = W / 2f, iy = H * 0.66f;
                    flash(1f, 0xFFFFFF);
                    shake(24f);
                    ringSq(ix, iy + 6f, 760f, 5f, 1.5f, 0xFFFFFF, 0.3f);
                    ringSq(ix, iy + 6f, 520f, 4f, 1.4f, 0x8FD8FF, 0.3f);
                    ring(ix, iy, 300f, 3f, 1.0f, 0x8FD8FF);
                    for (int i = 0; i < 12; i++) {
                        crack(ix, iy + 6f, i * 0.5236f + R.nextFloat() * 0.3f, 150f + R.nextFloat() * 250f, 0x8FD8FF);
                    }
                    for (int i = 0; i < 7; i++) {
                        float bx = W * (0.1f + R.nextFloat() * 0.8f);
                        bolt(bx, 0f, ix + (R.nextFloat() - 0.5f) * 200f, iy, 0xBFE8FF);
                    }
                    burst(ix, iy, 260, 60f, 420f, 320f, 1.6f, 3f, 0xCFE8FF, 0x8FD8FF, 0xFFFFFF, 0x7C8794);
                });
                float[] zap = {1.6f, 2.0f, 2.5f, 3.1f, 3.8f};
                for (float tt : zap) {
                    at(e, tt, () -> {
                        bolt(W * (0.1f + R.nextFloat() * 0.8f), 0f, W / 2f + (R.nextFloat() - 0.5f) * 260f, H * 0.66f, 0x8FD8FF);
                        flash(0.3f, 0x8FD8FF);
                        shake(6f);
                    });
                }
                at(e, 2.2f, () -> ringSq(W / 2f, H * 0.66f + 6f, 600f, 3f, 1.6f, 0x8FD8FF, 0.3f));
            }
            default -> { // 1T: the sun explodes
                e.life = 12f;
                at(e, 3.6f, () -> flash(0.2f, 0xFFFFFF));
                at(e, 3.9f, () -> flash(0.3f, 0xFFFFFF));
                at(e, 4.1f, () -> flash(0.5f, 0xFFFFFF));
                at(e, 4.3f, () -> {
                    float cx = W / 2f, cy = H * 0.42f;
                    flash(1f, 0xFFFFFF);
                    shake(28f);
                    ring(cx, cy, 900f, 7f, 2.2f, 0xFFFFFF);
                    ring(cx, cy, 700f, 6f, 2.2f, 0xFFE27A);
                    ring(cx, cy, 520f, 5f, 2.2f, 0xFFB347);
                    ring(cx, cy, 380f, 4f, 2.2f, 0xFF5A1F);
                    ring(cx, cy, 260f, 3f, 2.2f, 0xFF2A00);
                    burst(cx, cy, 500, 120f, 700f, 60f, 2.4f, 3.5f, 0xFFFFFF, 0xFFE27A, 0xFFB347, 0xFF5A1F);
                    burst(cx, cy, 300, 40f, 300f, 140f, 3.0f, 3f, 0xFFB347, 0xFF5A1F, 0xFF2A00);
                });
                at(e, 4.5f, () -> flash(0.6f, 0xFFE9A8));
                at(e, 5.2f, () -> {
                    ring(W / 2f, H * 0.42f, 1000f, 6f, 2.4f, 0xFFB347);
                    shake(12f);
                });
            }
        }
        switch (tier) {
            case 2 -> fireworks(e, 5, 0.3f, 2.2f);
            case 3 -> fireworks(e, 9, 2.4f, 3.0f);
            case 4 -> fireworks(e, 7, 4.9f, 2.5f);
            case 5 -> fireworks(e, 22, 2.6f, 5.0f);
            case 6 -> fireworks(e, 12, 1.6f, 4.0f);
            case 7 -> fireworks(e, 18, 4.6f, 5.0f);
            default -> { }
        }
        e.evs.sort((a, b) -> Float.compare(a.t, b.t));
        effects.add(e);
    }

    private static final int[] RAINBOW = {0xFF3B3B, 0xFF9A2E, 0xFFE23B, 0x55FF77, 0x35C8FF, 0x7A6BFF, 0xFF7AD9};

    private static final int[][] FW_COLORS = {
        {0xFF3B3B, 0xFFD27A}, {0x35C8FF, 0xFFFFFF}, {0x55FF77, 0xFFF1A8}, {0xB866FF, 0xFF7AD9},
        {0xFFC83A, 0xFF8A1F}, {0xFFFFFF, 0x8FD8FF}, {0xFF7AD9, 0xFFFFFF}
    };

    private static void fireworks(Effect e, int n, float t0, float span) {
        for (int i = 0; i < n; i++) {
            float tt = t0 + (n == 1 ? 0f : span * i / (n - 1)) + R.nextFloat() * 0.15f;
            at(e, tt, FxOverlay::launchRocket);
        }
    }

    private static void launchRocket() {
        Rocket r = new Rocket();
        r.x = W * (0.08f + R.nextFloat() * 0.84f);
        r.y = H + 4f;
        r.burstY = H * (0.10f + R.nextFloat() * 0.38f);
        r.vy = -(H * 1.15f);
        r.shape = R.nextInt(4);
        r.cols = FW_COLORS[R.nextInt(FW_COLORS.length)];
        rockets.add(r);
        DonutPayFx.fireworkSound(true);
    }

    private static void spark(float x, float y, float vx, float vy, float life, float size, int rgb) {
        if (parts.size() >= 1600) return;
        Particle p = new Particle();
        p.x = x; p.y = y; p.vx = vx; p.vy = vy;
        p.grav = 60f; p.drag = 1.4f;
        p.max = life * (0.8f + R.nextFloat() * 0.4f);
        p.size = size;
        p.rgb = rgb;
        parts.add(p);
    }

    private static void explodeRocket(Rocket r) {
        float x = r.x, y = r.y;
        int[] c = r.cols;
        switch (r.shape) {
            case 0 -> burst(x, y, 110, 50f, 230f, 70f, 1.5f, 2.6f, c[0], c[1], 0xFFFFFF);
            case 1 -> {
                for (int i = 0; i < 56; i++) {
                    float a = i * 6.2831853f / 56f;
                    spark(x, y, (float) Math.cos(a) * 190f, (float) Math.sin(a) * 190f, 1.4f, 2.6f, c[i % 2]);
                }
                burst(x, y, 30, 20f, 80f, 60f, 1.0f, 2f, 0xFFFFFF);
            }
            case 2 -> {
                for (int i = 0; i < 90; i++) {
                    float a = i * 6.2831853f / 90f;
                    float sp = 215f * (0.40f + 0.60f * (float) Math.sqrt(Math.abs(Math.cos(2.5f * a))));
                    spark(x, y, (float) Math.cos(a) * sp, (float) Math.sin(a) * sp, 1.5f, 2.6f, c[i % 2]);
                }
            }
            default -> {
                for (int i = 0; i < 80; i++) {
                    float t = i * 6.2831853f / 80f;
                    float hx = 16f * (float) Math.pow(Math.sin(t), 3);
                    float hy = -(13f * (float) Math.cos(t) - 5f * (float) Math.cos(2 * t)
                            - 2f * (float) Math.cos(3 * t) - (float) Math.cos(4 * t));
                    spark(x, y, hx * 11f, hy * 11f, 1.5f, 2.8f, c[i % 2]);
                }
            }
        }
        ring(x, y, 120f, 2f, 0.5f, c[0]);
        flash(0.10f, c[0]);
        DonutPayFx.fireworkSound(false);
    }

    private static void updateRockets(float dt) {
        Iterator<Rocket> it = rockets.iterator();
        while (it.hasNext()) {
            Rocket r = it.next();
            r.y += r.vy * dt;
            r.vy *= (1f - 0.35f * dt);
            r.trail += dt * 90f;
            while (r.trail >= 1f) {
                r.trail -= 1f;
                spark(r.x + (R.nextFloat() - 0.5f) * 3f, r.y + 4f, (R.nextFloat() - 0.5f) * 18f,
                        25f + R.nextFloat() * 30f, 0.5f, 1.8f, R.nextBoolean() ? 0xFFD27A : 0xFFFFFF);
            }
            if (r.y <= r.burstY) {
                it.remove();
                explodeRocket(r);
            }
        }
    }

    private static void drawRockets(DrawContext ctx) {
        for (Rocket r : rockets) {
            int x = (int) r.x, y = (int) r.y;
            ctx.fill(x - 2, y - 3, x + 3, y + 6, col(0.25f, 0xFFD27A));
            ctx.fill(x - 1, y - 2, x + 1, y + 3, 0xFFFFFFFF);
        }
    }

    private static void at(Effect e, float t, Runnable r) { e.evs.add(new Ev(t, r)); }

    private static void firework(float x, float y, int n) {
        burst(x, y, n, 50f, 190f, 70f, 1.4f, 2.5f, 0xFFC83A, 0xFF8A1F, 0xFFF1A8);
        ring(x, y, 170f, 2f, 0.8f, 0xFFC83A);
    }

    private static void flash(float a, int rgb) { flash = Math.max(flash, a); flashRgb = rgb; }

    private static void shake(float s) { shake = Math.max(shake, s); }

    private static void burst(float x, float y, int n, float smin, float smax, float grav,
                              float life, float size, int... colors) {
        for (int i = 0; i < n && parts.size() < 1600; i++) {
            Particle p = new Particle();
            float a = R.nextFloat() * 6.2831853f;
            float s = smin + R.nextFloat() * (smax - smin);
            p.x = x;
            p.y = y;
            p.vx = (float) Math.cos(a) * s;
            p.vy = (float) Math.sin(a) * s;
            p.grav = grav;
            p.drag = 1.2f;
            p.max = life * (0.6f + R.nextFloat() * 0.6f);
            p.size = size * (0.6f + R.nextFloat() * 0.8f);
            p.rgb = colors[R.nextInt(colors.length)];
            parts.add(p);
        }
    }

    private static void ring(float x, float y, float speed, float thick, float life, int rgb) {
        Ring g = new Ring();
        g.cx = x;
        g.cy = y;
        g.r = 4f;
        g.speed = speed;
        g.thick = thick;
        g.max = life;
        g.rgb = rgb;
        rings.add(g);
    }

    // ------------------------------------------------------------ update

    private static void update(float dt) {
        orbitBoost = 1f;
        boolean holeActive = false;
        for (Effect e : new ArrayList<>(effects)) {
            e.t += dt;
            while (e.next < e.evs.size() && e.evs.get(e.next).t <= e.t) {
                e.evs.get(e.next++).r.run();
            }
            if (e.hole && e.t < 4.6f) {
                holeActive = true;
                if (e.t > 4.4f) orbitBoost = 7f;
                if (e.t < 4.4f) {
                    e.acc += dt * 70f;
                    while (e.acc >= 1f) {
                        e.acc -= 1f;
                        spawnOrbit();
                    }
                }
            }
            if (e.tier == 7 && e.t < 4.3f) shake(0.5f + 6f * clamp(e.t / 4.3f));
            if (e.tier == 6 && e.t < 1.3f) shake(1f + 4f * clamp(e.t / 1.3f));
            if (e.tier == 3 && e.t < 1.6f) shake(0.5f + 4f * clamp(e.t / 1.6f));
            if (e.tier == 5 && e.t < 2.4f) shake(0.5f + 5f * clamp(e.t / 2.4f));
            if (e.tier == 7 && e.t > 4.4f && e.t < 9f) {
                e.acc += dt * 60f;
                while (e.acc >= 1f) {
                    e.acc -= 1f;
                    spawnEmber();
                }
            }
        }
        if (!holeActive) coreNow = 0f;
        effects.removeIf(e -> e.t >= e.life);
        updateRockets(dt);

        Iterator<Particle> it = parts.iterator();
        while (it.hasNext()) {
            Particle p = it.next();
            p.life += dt;
            if (p.orbit) {
                p.ang += p.angSp * (220f / (p.rad + 40f)) * dt;
                p.rad -= p.radSp * orbitBoost * dt * (1f + 120f / (p.rad + 30f));
                if (p.rad < coreNow * 1.05f + 3f) { it.remove(); continue; }
                p.x = p.cx + (float) Math.cos(p.ang) * p.rad;
                p.y = p.cy + (float) Math.sin(p.ang) * p.rad * 0.38f;
            } else {
                if (p.life >= p.max) { it.remove(); continue; }
                p.vy += p.grav * dt;
                p.vx -= p.vx * p.drag * dt;
                p.vy -= p.vy * p.drag * dt;
                p.x += p.vx * dt;
                p.y += p.vy * dt;
            }
        }
        Iterator<Ring> rt = rings.iterator();
        while (rt.hasNext()) {
            Ring g = rt.next();
            g.life += dt;
            g.r += g.speed * dt;
            g.speed -= g.speed * 0.8f * dt;
            if (g.life >= g.max) rt.remove();
        }
        for (Bolt bt : bolts) bt.age += dt;
        bolts.removeIf(bt -> bt.age >= bt.max);
        for (Crack ck : cracks) ck.age += dt;
        cracks.removeIf(ck -> ck.age >= ck.max);
        flash = Math.max(0f, flash - dt * 1.5f);
        shake = Math.max(0f, shake - dt * 10f);
    }

    private static void spawnOrbit() {
        if (parts.size() > 1500) return;
        Particle p = new Particle();
        p.orbit = true;
        p.cx = W / 2f;
        p.cy = H * 0.52f;
        p.ang = R.nextFloat() * 6.2831853f;
        p.rad = 90f + R.nextFloat() * 220f;
        p.angSp = 0.8f + R.nextFloat() * 0.6f;
        p.radSp = 25f + R.nextFloat() * 35f;
        p.size = 1.5f + R.nextFloat() * 1.2f;
        p.max = 999f;
        int pick = R.nextInt(3);
        p.rgb = pick == 0 ? 0xB866FF : (pick == 1 ? 0xFF8A1F : 0xFFFFFF);
        parts.add(p);
    }

    private static void spawnEmber() {
        if (parts.size() > 1500) return;
        Particle p = new Particle();
        p.x = R.nextFloat() * W;
        p.y = -4f;
        p.vx = (R.nextFloat() - 0.5f) * 30f;
        p.vy = 40f + R.nextFloat() * 70f;
        p.grav = 20f;
        p.drag = 0.2f;
        p.max = 2.5f;
        p.size = 1.5f + R.nextFloat() * 1.5f;
        p.rgb = R.nextBoolean() ? 0xFF8A1F : 0xFFD27A;
        parts.add(p);
    }

    // ------------------------------------------------------------ render

    public static void render(DrawContext ctx, RenderTickCounter tc) {
        long now = System.nanoTime();
        float dt = Math.min(0.05f, (now - last) / 1e9f);
        last = now;
        if (effects.isEmpty() && parts.isEmpty() && rings.isEmpty() && rockets.isEmpty() && flash <= 0.01f) return;

        MinecraftClient mc = MinecraftClient.getInstance();
        W = mc.getWindow().getScaledWidth();
        H = mc.getWindow().getScaledHeight();
        TextRenderer tr = mc.textRenderer;

        update(dt);

        MatrixStack m = ctx.getMatrices();
        m.push();
        if (shake > 0.1f) {
            m.translate((R.nextFloat() - 0.5f) * 2f * shake, (R.nextFloat() - 0.5f) * 2f * shake, 0f);
        }
        for (Effect e : effects) drawBack(ctx, e);
        drawCracks(ctx);
        drawRings(ctx);
        drawBolts(ctx);
        drawParts(ctx);
        drawRockets(ctx);
        m.pop();

        if (flash > 0.01f) ctx.fill(0, 0, W, H, col(flash, flashRgb));

        int slot = 0;
        for (Effect e : effects) banner(ctx, tr, e, slot++);
    }

    private static void drawBack(DrawContext ctx, Effect e) {
        if (e.tier == 4) {
            float fade = e.t < 4.6f ? 1f : 1f - clamp((e.t - 4.6f) / 0.8f);
            float a = 0.6f * clamp(e.t / 1.0f) * fade;
            if (a > 0.01f) ctx.fill(0, 0, W, H, col(a, 0x000000));
            if (e.hole) drawHole(ctx, e);
        } else if (e.tier == 5) {
            drawSupernova(ctx, e);
        } else if (e.tier == 3) {
            drawNuke(ctx, e);
        } else if (e.tier == 6) {
            drawHammer(ctx, e);
        } else if (e.tier == 7) {
            drawSun(ctx, e);
        }
    }

    private static void drawFire(DrawContext ctx, Effect e) {
        float fade = 1f - clamp((e.t - 0.5f) / 2.0f);
        if (fade <= 0f) return;
        float maxR = Math.min(W, H) * 0.45f * easeOut(clamp(e.t / 0.6f));
        int cx = W / 2, cy = H / 2;
        fillCircle(ctx, cx, cy, maxR, col(0.35f * fade, 0xFF3B0A));
        fillCircle(ctx, cx, cy, maxR * 0.72f, col(0.5f * fade, 0xFF8A1F));
        fillCircle(ctx, cx, cy, maxR * 0.40f, col(0.7f * fade, 0xFFE066));
        fillCircle(ctx, cx, cy, maxR * 0.18f, col(0.9f * fade, 0xFFFFFF));
    }

    private static void drawHole(DrawContext ctx, Effect e) {
        int cx = W / 2, cy = (int) (H * 0.52f);
        float t = e.t;
        float grow = easeOut(clamp(t / 1.0f));
        float collapse = t > 4.4f ? Math.max(0f, 1f - (t - 4.4f) / 0.2f) : 1f;
        float b = t > 4.4f ? 1f + clamp((t - 4.4f) / 0.2f) * 0.8f : 1f;
        float core = Math.min(W, H) * 0.085f * grow * collapse * (1f + 0.03f * (float) Math.sin(t * 12f));
        coreNow = core;
        if (core < 1f) return;

        fillCircle(ctx, cx, cy, core * 3.0f, col(0.07f * b, 0x8A3DFF));
        fillCircle(ctx, cx, cy, core * 2.2f, col(0.10f * b, 0xB866FF));
        fillCircle(ctx, cx, cy, core * 1.6f, col(0.16f * b, 0xFF7A18));
        disk(ctx, cx, cy, core, t, false, b);
        fillCircle(ctx, cx, cy, core, 0xFF000000);
        int n = Math.max(60, (int) (core * 5f));
        for (int i = 0; i < n; i++) {
            float a = (float) (i * 6.2831853 / n);
            float x = cx + (float) Math.cos(a) * core * 1.08f;
            float y = cy + (float) Math.sin(a) * core * 1.08f;
            pt(ctx, x, y, 2, col(0.9f * b, 0xFFE7C2));
        }
        disk(ctx, cx, cy, core, t, true, b);
    }

    private static void disk(DrawContext ctx, int cx, int cy, float core, float t, boolean front, float b) {
        for (int k = 0; k < 5; k++) {
            float rr = core * (1.45f + 0.3f * k);
            int n = Math.max(40, (int) (rr * 1.6f));
            int rgb = k < 2 ? 0xFFD9A0 : (k < 4 ? 0xFF8A1F : 0xB866FF);
            int sz = k < 2 ? 3 : 2;
            for (int i = 0; i < n; i++) {
                float a = (float) (i * 6.2831853 / n) + t * (1.8f - 0.25f * k);
                float sn = (float) Math.sin(a);
                if ((sn > 0f) != front) continue;
                float x = cx + (float) Math.cos(a) * rr;
                float y = cy + sn * rr * 0.32f;
                float br = 0.45f + 0.55f * (float) Math.sin(a * 3f - t * 5f + k);
                br = Math.max(0.15f, br) * b;
                pt(ctx, x, y, sz, col(br, rgb));
            }
        }
    }

    private static void drawRings(DrawContext ctx) {
        for (Ring g : rings) {
            float a = 1f - g.life / g.max;
            int n = Math.max(36, Math.min(220, (int) (g.r * 0.9f)));
            int th = Math.max(1, Math.round(g.thick));
            for (int i = 0; i < n; i++) {
                float ang = (float) (i * 6.2831853 / n);
                float x = g.cx + (float) Math.cos(ang) * g.r;
                float y = g.cy + (float) Math.sin(ang) * g.r * g.sq;
                pt(ctx, x - th, y - th, th * 3, col(a * 0.18f, g.rgb));
                pt(ctx, x, y, th, col(a, g.rgb));
            }
        }
    }

    private static void drawParts(DrawContext ctx) {
        for (Particle p : parts) {
            float a = p.orbit ? Math.min(1f, p.life / 0.5f)
                    : 1f - (p.life / p.max) * (p.life / p.max);
            int s = Math.max(1, Math.round(p.size * (p.orbit ? 1f : (1f - 0.5f * p.life / p.max))));
            int ix = (int) p.x, iy = (int) p.y;
            if (p.size >= 1.8f) ctx.fill(ix - s, iy - s, ix + 2 * s, iy + 2 * s, col(a * 0.18f, p.rgb));
            ctx.fill(ix, iy, ix + s, iy + s, col(a, p.rgb));
        }
    }

    // ------------------------------------------------------------ banner (face + name)

    private static void banner(DrawContext ctx, TextRenderer tr, Effect e, int slot) {
        float t = e.t - (e.tier == 3 ? 1.9f : 0f);
        if (t < 0f) return;
        float in = clamp(t / 0.5f);
        float out = clamp((e.life - e.t) / 0.5f);
        float slide = (1f - Math.min(easeOutBack(in), 1.15f)) * -80f;
        float exit = (1f - out) * -90f;
        float s = SCALE[e.tier];
        int acc = e.tier == 5 ? 0xFFFFFF & hsv((t * 0.5f) % 1f) : ACC[e.tier];
        float pulse = 0.5f + 0.5f * (float) Math.sin(t * 6f);

        Text nameT = Text.literal(e.name).formatted(Formatting.BOLD);
        String label = LABEL[e.tier];
        Text subT = Text.literal(label.isEmpty() ? "paid you" : "paid you  -  " + label);
        Text amtT = Text.literal(e.amount).formatted(Formatting.BOLD);
        int nameW = tr.getWidth(nameT), subW = tr.getWidth(subT), amtW = tr.getWidth(amtT);
        float amtScale = 1.5f;
        float w = 7 + 22 + 8 + Math.max(nameW, subW) + 14 + amtW * amtScale + 9;
        int h = 36;
        s = Math.min(s, (W - 16f) / w);
        int x0 = -(int) (w / 2f), x1 = (int) (w / 2f);

        MatrixStack m = ctx.getMatrices();
        m.push();
        m.translate(W / 2f, 6f + slot * (h * s + 6f) + slide + exit, 0f);
        m.scale(s, s, 1f);

        ctx.fill(x0 - 4, -4, x1 + 4, h + 4, col(0.10f + 0.10f * pulse, acc));
        ctx.fill(x0 - 2, -2, x1 + 2, h + 2, col(0.18f + 0.12f * pulse, acc));
        ctx.fill(x0, 0, x1, h, 0xEE0B0B12);
        ctx.fill(x0, 0, x1, 1, col(1f, acc));
        ctx.fill(x0, h - 1, x1, h, col(1f, acc));
        ctx.fill(x0, 0, x0 + 3, h, col(1f, acc));
        ctx.fill(x1 - 1, 0, x1, h, col(1f, acc));

        ctx.fill(x0 + 6, 6, x0 + 6 + 24, 6 + 24, col(1f, acc));
        ctx.drawTexture(RenderLayer::getGuiTextured, e.skin, x0 + 7, 7, 8f, 8f, 22, 22, 8, 8, 64, 64);
        ctx.drawTexture(RenderLayer::getGuiTextured, e.skin, x0 + 7, 7, 40f, 8f, 22, 22, 8, 8, 64, 64);

        int tx = x0 + 7 + 22 + 8;
        ctx.drawText(tr, nameT, tx, 7, 0xFFFFFFFF, true);
        ctx.drawText(tr, subT, tx, 20, 0xFFAAAAAA, false);

        m.push();
        m.translate(x1 - 9f - amtW * amtScale, 12f, 0f);
        m.scale(amtScale, amtScale, 1f);
        ctx.drawText(tr, amtT, 0, 0, 0xFF000000 | acc, true);
        m.pop();

        m.pop();
    }

    private static void ringSq(float x, float y, float speed, float thick, float life, int rgb, float sq) {
        ring(x, y, speed, thick, life, rgb);
        rings.get(rings.size() - 1).sq = sq;
    }

    private static void bolt(float x0, float y0, float x1, float y1, int rgb) {
        List<float[]> pts = new ArrayList<>();
        pts.add(new float[]{x0, y0});
        pts.add(new float[]{x1, y1});
        float jitter = (float) Math.hypot(x1 - x0, y1 - y0) * 0.22f;
        for (int iter = 0; iter < 4; iter++) {
            List<float[]> next = new ArrayList<>();
            for (int i = 0; i < pts.size() - 1; i++) {
                float[] a = pts.get(i), b = pts.get(i + 1);
                float mx = (a[0] + b[0]) / 2f + (R.nextFloat() - 0.5f) * 2f * jitter;
                float my = (a[1] + b[1]) / 2f + (R.nextFloat() - 0.5f) * 2f * jitter * 0.4f;
                next.add(a);
                next.add(new float[]{mx, my});
            }
            next.add(pts.get(pts.size() - 1));
            pts = next;
            jitter *= 0.5f;
        }
        Bolt bt = new Bolt();
        bt.pts = pts;
        bt.max = 0.28f + R.nextFloat() * 0.15f;
        bt.rgb = rgb;
        bolts.add(bt);
    }

    private static void crack(float cx, float cy, float ang, float len, int rgb) {
        Crack c = new Crack();
        c.rgb = rgb;
        c.max = 5.5f;
        c.len = len;
        c.segs = new ArrayList<>();
        walk(c.segs, cx, cy, ang, len, 0f, 0);
        cracks.add(c);
    }

    private static void walk(List<float[]> seg, float x, float y, float ang, float len, float dist0, int depth) {
        float step = 14f;
        for (float d = 0f; d < len; d += step) {
            ang += (R.nextFloat() - 0.5f) * 0.7f;
            float nx = x + (float) Math.cos(ang) * step;
            float ny = y + (float) Math.sin(ang) * step * 0.6f;
            seg.add(new float[]{x, y, nx, ny, dist0 + d});
            x = nx;
            y = ny;
            if (depth < 2 && R.nextFloat() < 0.12f) {
                walk(seg, x, y, ang + (R.nextBoolean() ? 0.9f : -0.9f), (len - d) * 0.5f, dist0 + d, depth + 1);
            }
        }
    }

    private static void drawBolts(DrawContext ctx) {
        for (Bolt bt : bolts) {
            float a = 1f - bt.age / bt.max;
            if (((int) (bt.age * 50f)) % 2 == 1) a *= 0.55f;
            for (int i = 0; i < bt.pts.size() - 1; i++) {
                float[] p0 = bt.pts.get(i), p1 = bt.pts.get(i + 1);
                fillLine(ctx, p0[0], p0[1], p1[0], p1[1], 6, col(a * 0.22f, bt.rgb), 4f);
                fillLine(ctx, p0[0], p0[1], p1[0], p1[1], 2, col(a, 0xFFFFFF), 2f);
            }
        }
    }

    private static void drawCracks(DrawContext ctx) {
        for (Crack c : cracks) {
            float p = clamp(c.age / 0.5f);
            float a = 1f - clamp((c.age - c.max * 0.6f) / (c.max * 0.4f));
            float reach = c.len * 1.6f * p;
            for (float[] s : c.segs) {
                if (s[4] > reach) continue;
                fillLine(ctx, s[0], s[1], s[2], s[3], 2, col(a, c.rgb), 2f);
                pt(ctx, (s[0] + s[2]) / 2f - 2f, (s[1] + s[3]) / 2f - 2f, 5, col(a * 0.2f, c.rgb));
            }
        }
    }

    private static void drawSupernova(DrawContext ctx, Effect e) {
        float t = e.t, imp = 2.4f;
        int cx = W / 2, cy = (int) (H * 0.45f);
        float diag = (float) Math.sqrt((double) W * W + (double) H * H);
        float fadeAll = 1f - clamp((t - 8.2f) / 2.6f);

        if (t < imp) {
            float p = clamp(t / imp);
            ctx.fill(0, 0, W, H, col(0.55f * clamp(t / 0.6f), 0x05000F));
            int n = 70;
            for (int i = 0; i < n; i++) {
                float ph = (t * (0.7f + 1.6f * p) + i / (float) n * 3.7f) % 1f;
                float r = (1f - ph) * diag * 0.45f;
                float a = i * 2.39996f + t * 0.6f;
                int rgb = hsv((i / (float) n + t * 0.3f) % 1f);
                float x = cx + (float) Math.cos(a) * r, y = cy + (float) Math.sin(a) * r * 0.8f;
                float al = clamp(ph * 1.5f) * 0.9f;
                pt(ctx, x - 2f, y - 2f, 6, col(al * 0.2f, rgb));
                pt(ctx, x, y, 2 + (int) (2 * ph), col(al, rgb));
            }
            float cr = Math.min(W, H) * (0.02f + 0.10f * p * p) * (1f + 0.08f * (float) Math.sin(t * (10f + 20f * p)));
            fillCircle(ctx, cx, cy, cr * 3f, col(0.10f * p, 0xFFFFFF));
            fillCircle(ctx, cx, cy, cr * 1.8f, col(0.25f * p + 0.1f, hsv((t * 0.5f) % 1f)));
            fillCircle(ctx, cx, cy, cr, col(0.95f, 0xFFFFFF));
            return;
        }

        float u = t - imp;
        ctx.fill(0, 0, W, H, col(0.35f * (1f - clamp(u / 3f)) * fadeAll, 0x05000F));
        float tint = 0.30f * (1f - clamp(u / 1.2f));
        if (tint > 0.01f) ctx.fill(0, 0, W, H, col(tint, hsv((u * 1.5f) % 1f)));

        float ra = fadeAll * (1f - clamp((u - 2f) / 4f)) * clamp(u / 0.2f);
        if (ra > 0.01f) {
            int rays = 18;
            float len = diag * 0.75f * easeOut(clamp(u / 0.9f));
            for (int k = 0; k < rays; k++) {
                float a = k * 6.2831853f / rays + u * (k % 2 == 0 ? 0.35f : -0.15f);
                int rgb = hsv((k / (float) rays + u * 0.2f) % 1f);
                for (float d = 10f; d < len; d += 8f) {
                    float f = 1f - d / len;
                    int sz = Math.max(1, (int) (6f * f));
                    pt(ctx, cx + (float) Math.cos(a) * d, cy + (float) Math.sin(a) * d, sz, col(ra * 0.5f * f + 0.04f, rgb));
                }
            }
            int fl = (int) (diag * 0.5f * easeOut(clamp(u / 0.5f)));
            ctx.fill(cx - fl, cy - 2, cx + fl, cy + 2, col(0.5f * ra, 0xFFFFFF));
            ctx.fill(cx - 2, cy - fl / 2, cx + 2, cy + fl / 2, col(0.4f * ra, 0xFFFFFF));
        }
        float core = Math.min(W, H) * 0.16f * (1f - clamp(u / 3.2f));
        if (core > 2f) {
            fillCircle(ctx, cx, cy, core * 2.2f, col(0.15f * fadeAll, hsv((u * 0.6f) % 1f)));
            fillCircle(ctx, cx, cy, core, col(0.9f * fadeAll, 0xFFFFFF));
        }
    }

    private static void drawNuke(DrawContext ctx, Effect e) {
        float t = e.t, imp = 1.6f;
        int cx = W / 2, gy = (int) (H * 0.74f);
        float fadeAll = 1f - clamp((t - 5.6f) / 2.4f);
        ctx.fill(0, 0, W, H, col(0.5f * clamp(t / 0.5f) * fadeAll, 0x000000));
        ctx.fillGradient(0, gy, W, H, col(0.35f * fadeAll, 0x2A1A10), col(0f, 0x000000));
        ctx.fill(0, gy, W, gy + 1, col(0.5f * fadeAll, 0x8A6A4A));

        if (t < imp) {
            float p = clamp(t / imp);
            float warn = 0.5f + 0.5f * (float) Math.sin(t * 14f);
            ctx.fill(0, 0, W, H, col(0.10f * warn, 0xFF0000));
            float s = Math.max(1.2f, H / 270f * 1.4f);
            float by = -70f * s + (gy + 70f * s) * p * p;
            float sr = 10f + 60f * p;
            fillEllipse(ctx, cx, gy + 4, sr, sr * 0.25f, col(0.4f * p, 0x000000));
            MatrixStack m = ctx.getMatrices();
            m.push();
            m.translate((float) cx, by, 0f);
            m.scale(s, s, 1f);
            ctx.fillGradient(-6, -120, 6, -30, 0x00FF8A1F, 0xAAFF8A1F);
            ctx.fill(-8, -60, 8, -30, col(0.25f, 0xFFD27A));
            ctx.fill(-16, -44, -9, -24, 0xFF2A3038);
            ctx.fill(9, -44, 16, -24, 0xFF2A3038);
            ctx.fill(-9, -40, 9, 10, 0xFF3E4650);
            ctx.fill(-9, -40, -4, 10, 0xFF5A6572);
            ctx.fill(-9, -10, 9, -4, 0xFFE0B020);
            ctx.fill(-7, 10, 7, 16, 0xFF3E4650);
            ctx.fill(-4, 16, 4, 22, 0xFF3E4650);
            ctx.fill(-1, 22, 1, 26, 0xFFB0B8C0);
            m.pop();
            return;
        }

        float u = t - imp;
        float fb = easeOut(clamp(u / 0.45f));
        float fireR = Math.min(W, H) * 0.20f * fb;
        float fa = 1f - clamp((u - 0.4f) / 1.6f);
        if (fa > 0.01f) {
            fillCircle(ctx, cx, gy, fireR * 1.3f, col(0.30f * fa, 0xFF5A1F));
            fillCircle(ctx, cx, gy, fireR, col(0.7f * fa, 0xFF8A1F));
            fillCircle(ctx, cx, gy, fireR * 0.6f, col(0.9f * fa, 0xFFE066));
            fillCircle(ctx, cx, gy, fireR * 0.3f, col(fa, 0xFFFFFF));
        }

        // mushroom cloud
        float g = easeOut(clamp(u / 2.2f));
        float sc = Math.max(1f, H / 270f);
        float stemH = H * 0.36f * g;
        int stemW = (int) ((10f + 14f * g) * sc);
        float cool = clamp(u / 4.5f);
        int cap = lerpRgb(0xFF8A1F, 0x5A5560, cool);
        int hot = lerpRgb(0xFFE066, 0x8A8490, cool);
        float ma = fadeAll * clamp(u / 0.3f);
        int capY = (int) (gy - stemH);
        float capR = Math.min(W, H) * 0.17f * g;
        if (ma > 0.01f && capR > 2f) {
            ctx.fillGradient(cx - stemW, capY, cx + stemW, gy, col(0.85f * ma, cap), col(0.95f * ma, hot));
            fillCircle(ctx, cx, capY, capR, col(0.9f * ma, cap));
            fillCircle(ctx, cx - (int) (capR * 0.8f), capY + (int) (capR * 0.35f), capR * 0.6f, col(0.85f * ma, cap));
            fillCircle(ctx, cx + (int) (capR * 0.8f), capY + (int) (capR * 0.35f), capR * 0.6f, col(0.85f * ma, cap));
            fillCircle(ctx, cx, capY - (int) (capR * 0.45f), capR * 0.7f, col(0.85f * ma, cap));
            fillCircle(ctx, cx, capY + (int) (capR * 0.1f), capR * 0.55f, col(0.8f * ma * (1f - cool), hot));
        }

        // the donated amount appears after the blast
        if (u > 0.9f) {
            TextRenderer tr = MinecraftClient.getInstance().textRenderer;
            float a = clamp((u - 0.9f) / 0.4f) * fadeAll;
            float pop = 1f + 0.35f * (1f - easeOut(clamp((u - 0.9f) / 0.5f)));
            float scale = Math.max(3f, H / 270f * 3.6f);
            scale = Math.min(scale, (W - 24f) / Math.max(1, tr.getWidth(e.amount)));
            scale *= pop;
            float tw = tr.getWidth(e.amount) * scale;
            float ty = H * 0.22f;
            fillEllipse(ctx, cx, (int) (ty + 4f * scale), tw * 0.65f, 14f * scale, col(0.12f * a, 0xFFB347));
            UiFx.text(ctx, tr, e.amount, cx - tw / 2f + 2f, ty + 2f, scale, col(a * 0.6f, 0x000000), false);
            UiFx.text(ctx, tr, e.amount, cx - tw / 2f, ty, scale, col(a, 0xFFD54A), false);
        }
    }

    private static void drawHammer(DrawContext ctx, Effect e) {
        float t = e.t;
        float impact = 1.3f;
        int ix = W / 2, iy = (int) (H * 0.66f);
        float hs = Math.max(1.2f, H / 270f * 1.8f);
        float da = 0.45f * clamp(t / 0.6f) * (t < 5f ? 1f : 1f - clamp((t - 5f) / 1.5f));
        if (da > 0.01f) ctx.fill(0, 0, W, H, col(da, 0x000000));
        float ha = clamp((e.life - t) / 1.5f);
        float p = clamp(t / impact);
        if (t < impact) {
            float rx = 14f + 90f * p;
            fillEllipse(ctx, ix, iy + 6, rx, rx * 0.28f, col(0.45f * p, 0x000000));
            fillEllipse(ctx, ix, iy + 6, rx * 0.6f, rx * 0.17f, col(0.35f * p, 0x8FD8FF));
        } else {
            float rx = 55f * Math.min(1.5f, hs);
            fillEllipse(ctx, ix, iy + 6, rx, rx * 0.28f, col(0.22f * ha, 0x8FD8FF));
        }
        float hy;
        if (t < impact) {
            hy = -120f * hs + (iy + 120f * hs) * p * p;
        } else {
            float u = t - impact;
            hy = iy - (u < 0.25f ? 8f * hs * (float) Math.sin(u / 0.25f * 3.14159f) : 0f);
        }
        if (t < impact && hy > 4f) {
            int bw = (int) (14f * hs);
            ctx.fillGradient(ix - bw, 0, ix + bw, (int) hy, 0x008FD8FF, 0x668FD8FF);
        }
        float g = 0.75f + 0.25f * (float) Math.sin(t * 10f);
        MatrixStack m = ctx.getMatrices();
        m.push();
        m.translate((float) ix, hy, 0f);
        m.scale(hs, hs, 1f);
        ctx.fill(-60, -140, 60, 10, col(0.05f * ha * g, 0x8FD8FF));
        ctx.fill(-46, -40, 46, 6, col(0.10f * ha * g, 0x8FD8FF));
        ctx.fill(-40, -34, 40, 2, col(0.16f * ha * g, 0x8FD8FF));
        ctx.fill(-4, -110, 4, -30, col(ha, 0x6B4A2B));
        for (int y = -104; y < -36; y += 9) ctx.fill(-4, y, 4, y + 2, col(ha, 0x2E1B0E));
        ctx.fill(-6, -116, 6, -108, col(ha, 0xB8C2CE));
        ctx.fill(-32, -34, 32, 0, col(ha, 0x7C8794));
        ctx.fill(-32, -34, 32, -30, col(ha, 0xD3DCE6));
        ctx.fill(-32, -4, 32, 0, col(ha, 0x4A5360));
        ctx.fill(-37, -31, -32, -3, col(ha, 0x59636F));
        ctx.fill(32, -31, 37, -3, col(ha, 0x59636F));
        ctx.fill(-3, -26, 3, -8, col(ha * g, 0x8FD8FF));
        ctx.fill(-14, -18, 14, -14, col(ha * g, 0x8FD8FF));
        m.pop();
    }

    private static void drawSun(DrawContext ctx, Effect e) {
        float t = e.t;
        int cx = W / 2, cy = (int) (H * 0.42f);
        float diag = (float) Math.sqrt((double) W * W + (double) H * H);
        if (t < 4.3f) {
            float base = Math.min(W, H) * 0.22f;
            float grow = easeOut(clamp(t / 1.5f));
            float pulse = 1f + 0.03f * (float) Math.sin(t * (4f + t * 3f));
            float shrink = t > 3.6f ? 1f - 0.3f * clamp((t - 3.6f) / 0.7f) : 1f;
            float r = base * grow * shrink * pulse;
            float boost = 1f + 0.6f * clamp((t - 3f) / 1.3f);
            ctx.fill(0, 0, W, H, col(0.18f * clamp(t / 3.5f), 0xFF5A00));
            if (r > 2f) sunBody(ctx, cx, cy, r, t, boost);
            return;
        }
        float u = t - 4.3f;
        float rE = diag * 0.75f * easeOut(clamp(u / 1.4f));
        float a = 0.96f * (1f - clamp((u - 1.2f) / 3.0f));
        int rgb;
        if (u < 0.8f) rgb = 0xFFFFFF;
        else if (u < 1.6f) rgb = lerpRgb(0xFFFFFF, 0xFFD54A, (u - 0.8f) / 0.8f);
        else if (u < 3.0f) rgb = lerpRgb(0xFFD54A, 0xFF5A1F, (u - 1.6f) / 1.4f);
        else rgb = lerpRgb(0xFF5A1F, 0x7A0E00, (u - 3f) / 1.5f);
        if (a > 0.01f) {
            if (rE >= diag * 0.5f) ctx.fill(0, 0, W, H, col(a, rgb));
            else fillCircle(ctx, cx, cy, rE, col(a, rgb));
        }
        if (u < 2.5f) {
            fillCircle(ctx, cx, cy, Math.min(rE * 0.6f, diag * 0.5f), col(0.8f * (1f - clamp(u / 2.5f)), 0xFFFFFF));
        }
        float d = 0.55f * clamp((u - 2f) / 2f) * (1f - clamp((u - 5f) / 2.5f));
        if (d > 0.01f) ctx.fill(0, 0, W, H, col(d, 0x120000));
        if (u > 3.5f) {
            float ra = clamp((u - 3.5f) / 1f) * clamp((e.life - t) / 1.5f);
            float pl = 0.8f + 0.2f * (float) Math.sin(t * 5f);
            fillCircle(ctx, cx, cy, 10f, col(0.25f * ra * pl, 0xAEDCFF));
            fillCircle(ctx, cx, cy, 4f, col(0.9f * ra, 0xFFFFFF));
        }
    }

    private static void sunBody(DrawContext ctx, int cx, int cy, float r, float t, float boost) {
        fillCircle(ctx, cx, cy, r * 1.9f, col(0.06f * boost, 0xFF7A18));
        fillCircle(ctx, cx, cy, r * 1.5f, col(0.10f * boost, 0xFF9A2E));
        fillCircle(ctx, cx, cy, r * 1.2f, col(0.16f * boost, 0xFFB347));
        fillCircle(ctx, cx, cy, r, col(0.97f, 0xFFB020));
        fillCircle(ctx, cx, cy, r * 0.82f, col(0.9f, 0xFFD45A));
        fillCircle(ctx, cx, cy, r * 0.5f, col(Math.min(1f, 0.9f * boost), 0xFFF3C2));
        for (int i = 0; i < 22; i++) {
            float a = i * 2.39996f + t * 0.12f;
            float d = r * (float) Math.sqrt((i + 0.5f) / 22f) * 0.92f;
            pt(ctx, cx + (float) Math.cos(a) * d, cy + (float) Math.sin(a) * d, 3 + i % 3, col(0.22f, 0xC8591A));
        }
        for (int k = 0; k < 28; k++) {
            float a = k * 6.2831853f / 28f + t * 0.15f;
            float len = r * (1.15f + 0.25f * (float) Math.sin(t * 3f + k * 1.7f));
            fillLine(ctx, cx + (float) Math.cos(a) * r * 1.02f, cy + (float) Math.sin(a) * r * 1.02f,
                    cx + (float) Math.cos(a) * len, cy + (float) Math.sin(a) * len, 2, col(0.45f, 0xFFD27A), 3f);
        }
        for (int k = 0; k < 5; k++) {
            float a0 = k * 1.2566f + t * 0.2f;
            for (int j = 0; j <= 24; j++) {
                float u = j / 24f;
                float ang = a0 + u * 0.35f;
                float rad = r * (1f + 0.35f * (float) Math.sin(u * 3.14159f) * (0.6f + 0.4f * (float) Math.sin(t * 2f + k)));
                pt(ctx, cx + (float) Math.cos(ang) * rad, cy + (float) Math.sin(ang) * rad, 2, col(0.8f, 0xFF8A1F));
            }
        }
    }

    private static void fillLine(DrawContext ctx, float x0, float y0, float x1, float y1, int size, int color, float step) {
        float dx = x1 - x0, dy = y1 - y0;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        int n = Math.max(1, (int) (len / step));
        for (int i = 0; i <= n; i++) {
            pt(ctx, x0 + dx * i / n - size / 2f, y0 + dy * i / n - size / 2f, size, color);
        }
    }

    private static void fillEllipse(DrawContext ctx, int cx, int cy, float rx, float ry, int color) {
        int ri = (int) ry;
        for (int dy = -ri; dy <= ri; dy++) {
            float k = 1f - (dy * dy) / Math.max(1f, ry * ry);
            int w = (int) (rx * Math.sqrt(Math.max(0f, k)));
            ctx.fill(cx - w, cy + dy, cx + w, cy + dy + 1, color);
        }
    }

    static int lerpRgb(int a, int b, float t) {
        t = clamp(t);
        int r = (int) (((a >> 16) & 255) * (1f - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1f - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1f - t) + (b & 255) * t);
        return (r << 16) | (g << 8) | bl;
    }

    // ------------------------------------------------------------ helpers

    static void pt(DrawContext ctx, float x, float y, int size, int color) {
        int ix = (int) x, iy = (int) y;
        ctx.fill(ix, iy, ix + size, iy + size, color);
    }

    static void fillCircle(DrawContext ctx, int cx, int cy, float r, int color) {
        int ri = (int) r;
        for (int dy = -ri; dy <= ri; dy++) {
            int w = (int) Math.sqrt(Math.max(0f, r * r - dy * dy));
            ctx.fill(cx - w, cy + dy, cx + w, cy + dy + 1, color);
        }
    }

    static int col(float a, int rgb) {
        int al = (int) (Math.max(0f, Math.min(1f, a)) * 255f);
        return (al << 24) | (rgb & 0xFFFFFF);
    }

    static float clamp(float v) { return Math.max(0f, Math.min(1f, v)); }

    static float easeOut(float x) { float u = 1f - x; return 1f - u * u * u; }

    private static float easeOutBack(float x) {
        float c1 = 1.70158f, c3 = c1 + 1f, u = x - 1f;
        return 1f + c3 * u * u * u + c1 * u * u;
    }

    static int hsv(float h) {
        float f = h * 6f;
        int i = (int) f;
        f -= i;
        float q = 1f - f;
        float r, g, b;
        switch (i % 6) {
            case 0 -> { r = 1; g = f; b = 0; }
            case 1 -> { r = q; g = 1; b = 0; }
            case 2 -> { r = 0; g = 1; b = f; }
            case 3 -> { r = 0; g = q; b = 1; }
            case 4 -> { r = f; g = 0; b = 1; }
            default -> { r = 1; g = 0; b = q; }
        }
        return ((int) (r * 255) << 16) | ((int) (g * 255) << 8) | (int) (b * 255);
    }
}
