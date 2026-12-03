package com.donutfx;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class DonutPayFx implements ClientModInitializer {

    /**
     * Matches messages like "Steve paid you $1,500,000" / "...paid you $10M" / "...sent you 2.5B".
     * I can't see DonutSMP's exact wording, so if nothing triggers, run /donutfx 1000000 to test the
     * effects, then tweak this regex to match the real message in your chat.
     * Group 1 = number, group 2 = optional K/M/B/T suffix.
     */
    private static final Pattern PAY = Pattern.compile(
            "(?i)(?:paid you|sent you|gave you|you received|you got)\\s*\\$?\\s*([\\d,]+(?:\\.\\d+)?)\\s*([kmbt])?\\b");

    private static final Pattern AMOUNT = Pattern.compile("(?i)\\$?([\\d,]+(?:\\.\\d+)?)([kmbt])?");

    private static final Random RNG = new Random();

    private static final class Task {
        long at; Runnable run;
        Task(long at, Runnable run) { this.at = at; this.run = run; }
    }
    private static final List<Task> tasks = new ArrayList<>();
    private static long tick = 0;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(c -> {
            tick++;
            Iterator<Task> it = new ArrayList<>(tasks).iterator();
            while (it.hasNext()) {
                Task t = it.next();
                if (tick >= t.at) { tasks.remove(t); t.run.run(); }
            }
        });

        // Only system/game messages (not player chat) so people can't easily spoof it in /chat.
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (overlay) return;
            Matcher m = PAY.matcher(message.getString());
            if (m.find()) {
                double amount = parse(m.group(1), m.group(2));
                trigger(amount);
            }
        });

        // /donutfx <amount>  -> test the effects, e.g. /donutfx 10000000
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommandManager.literal("fake")
                        .then(ClientCommandManager.literal("pay")
                                .then(ClientCommandManager.argument("amount", StringArgumentType.word())
                                        .executes(ctx -> {
                                            String raw = StringArgumentType.getString(ctx, "amount");
                                            Matcher am = AMOUNT.matcher(raw);
                                            if (!am.matches()) {
                                                ctx.getSource().sendFeedback(Text.literal(
                                                        "§cTry /fake pay 1000000, /fake pay 10m or /fake pay 1.5b"));
                                                return 0;
                                            }
                                            trigger(parse(am.group(1), am.group(2)));
                                            return 1;
                                        })))));

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommandManager.literal("donutfx")
                        .then(ClientCommandManager.argument("amount", DoubleArgumentType.doubleArg(0))
                                .executes(ctx -> {
                                    trigger(DoubleArgumentType.getDouble(ctx, "amount"));
                                    return 1;
                                }))));
    }

    private static double parse(String num, String suffix) {
        double v = Double.parseDouble(num.replace(",", ""));
        if (suffix == null) return v;
        switch (suffix.toLowerCase()) {
            case "k": return v * 1e3;
            case "m": return v * 1e6;
            case "b": return v * 1e9;
            case "t": return v * 1e12;
            default: return v;
        }
    }

    private static int tierOf(double a) {
        if (a >= 10e9) return 5;   // 10B  EXTREMELY CRAZY
        if (a >= 1e9)  return 4;   // 1B   INSANE
        if (a >= 100e6) return 3;  // 100M CRAZY
        if (a >= 10e6) return 2;   // 10M  PRETTY COOL
        if (a >= 1e6)  return 1;   // 1M   SIMPLE
        return 0;
    }

    private static String fmt(double a) {
        if (a >= 1e9) return trim(a / 1e9) + "B";
        if (a >= 1e6) return trim(a / 1e6) + "M";
        if (a >= 1e3) return trim(a / 1e3) + "K";
        return trim(a);
    }
    private static String trim(double d) {
        return d == Math.floor(d) ? String.valueOf((long) d) : String.format("%.1f", d);
    }

    // ---------- effects ----------

    private static void trigger(double amount) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null) return;
        int tier = tierOf(amount);
        if (tier == 0) return;
        String money = "$" + fmt(amount);

        switch (tier) {
            case 1 -> { // SIMPLE
                title(mc, "§a+" + money, "§7Nice.");
                sound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.4f);
                burst(ParticleTypes.HAPPY_VILLAGER, 20, 1.5, 0.05);
            }
            case 2 -> { // PRETTY COOL
                title(mc, "§b" + money, "§3Pretty cool");
                sound(SoundEvents.ENTITY_PLAYER_LEVELUP, 1f, 1f);
                sound(SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, 1f, 1f);
                ring(ParticleTypes.FIREWORK, 40, 2.0);
                later(6, () -> sound(SoundEvents.ENTITY_FIREWORK_ROCKET_TWINKLE, 1f, 1f));
            }
            case 3 -> { // CRAZY
                title(mc, "§6§l" + money, "§eCRAZY");
                totem(mc);
                sound(SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 1f, 0.9f);
                burst(ParticleTypes.TOTEM_OF_UNDYING, 80, 2.0, 0.4);
                for (int i = 1; i <= 5; i++) {
                    int d = i * 5;
                    later(d, () -> {
                        sound(SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 0.8f, 0.8f + RNG.nextFloat() * 0.5f);
                        ring(ParticleTypes.FIREWORK, 30, 2.5);
                    });
                }
            }
            case 4 -> { // INSANE
                title(mc, "§c§l" + money, "§4§lINSANE");
                totem(mc);
                sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 1f, 1f);
                sound(SoundEvents.ENTITY_ENDER_DRAGON_GROWL, 1f, 1f);
                burst(ParticleTypes.TOTEM_OF_UNDYING, 150, 3.0, 0.6);
                for (int i = 1; i <= 10; i++) {
                    later(i * 4, () -> {
                        sound(SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 1f, 0.7f + RNG.nextFloat() * 0.6f);
                        ring(ParticleTypes.FLAME, 40, 3.0);
                        burst(ParticleTypes.FIREWORK, 30, 3.0, 0.3);
                    });
                }
                later(25, () -> sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 1f, 0.8f));
            }
            default -> { // EXTREMELY CRAZY
                title(mc, "§5§k|§d§l " + money + " §5§k|", "§d§lEXTREMELY CRAZY");
                totem(mc);
                sound(SoundEvents.ENTITY_WITHER_SPAWN, 1f, 1f);
                sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 1f, 0.7f);
                sound(SoundEvents.ENTITY_ENDER_DRAGON_GROWL, 1f, 0.8f);
                burst(ParticleTypes.EXPLOSION_EMITTER, 6, 3.0, 0);
                burst(ParticleTypes.TOTEM_OF_UNDYING, 300, 4.0, 0.8);
                for (int i = 1; i <= 30; i++) {
                    int d = i * 3;
                    later(d, () -> {
                        sound(SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 1f, 0.6f + RNG.nextFloat() * 0.8f);
                        ring(ParticleTypes.END_ROD, 50, 3.5);
                        burst(ParticleTypes.DRAGON_BREATH, 40, 3.5, 0.1);
                        burst(ParticleTypes.FIREWORK, 40, 4.0, 0.4);
                    });
                }
                for (int i = 1; i <= 4; i++) {
                    later(i * 20, () -> {
                        sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 1f, 0.6f + RNG.nextFloat() * 0.4f);
                        burst(ParticleTypes.EXPLOSION_EMITTER, 2, 4.0, 0);
                    });
                }
                later(70, () -> totem(mc));
                later(90, () -> sound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f));
            }
        }
    }

    private static void later(int ticks, Runnable r) { tasks.add(new Task(tick + ticks, r)); }

    private static void sound(SoundEvent s, float vol, float pitch) {
        ClientPlayerEntity p = MinecraftClient.getInstance().player;
        if (p != null) p.playSound(s, vol, pitch);
    }

    private static void title(MinecraftClient mc, String main, String sub) {
        mc.inGameHud.setTitleTicks(5, 50, 20);
        mc.inGameHud.setSubtitle(Text.literal(sub));
        mc.inGameHud.setTitle(Text.literal(main));
    }

    private static void totem(MinecraftClient mc) {
        mc.gameRenderer.showFloatingItem(new ItemStack(Items.TOTEM_OF_UNDYING));
        sound(SoundEvents.ITEM_TOTEM_USE, 1f, 1f);
    }

    private static void burst(ParticleEffect p, int count, double radius, double speed) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null) return;
        double x = mc.player.getX(), y = mc.player.getY() + 1.0, z = mc.player.getZ();
        for (int i = 0; i < count; i++) {
            double dx = (RNG.nextDouble() - 0.5) * 2 * radius;
            double dy = (RNG.nextDouble() - 0.2) * radius;
            double dz = (RNG.nextDouble() - 0.5) * 2 * radius;
            mc.world.addParticle(p, x + dx, y + dy, z + dz,
                    (RNG.nextDouble() - 0.5) * speed, RNG.nextDouble() * speed, (RNG.nextDouble() - 0.5) * speed);
        }
    }

    private static void ring(ParticleEffect p, int count, double radius) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null) return;
        double x = mc.player.getX(), y = mc.player.getY() + 0.5, z = mc.player.getZ();
        for (int i = 0; i < count; i++) {
            double a = (Math.PI * 2 * i) / count;
            mc.world.addParticle(p, x + Math.cos(a) * radius, y, z + Math.sin(a) * radius,
                    Math.cos(a) * 0.1, 0.25, Math.sin(a) * 0.1);
        }
    }
}
