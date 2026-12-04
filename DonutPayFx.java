package com.donutfx;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.option.Perspective;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class DonutPayFx implements ClientModInitializer {

    /**
     * Matches "Steve paid you $1,500,000" / "Steve sent you $10M" / "you received $2.5B".
     * Group 1 = payer name (if present), group 2 = number, group 3 = optional K/M/B/T suffix.
     * If real payments don't trigger it, edit this regex to match your chat.
     */
    private static final Pattern PAY = Pattern.compile(
            "(?i)(?:(\\w{1,16})\\s+(?:paid|sent|gave)\\s+you|you\\s+(?:received|got))\\s*\\$?\\s*([\\d,]+(?:\\.\\d+)?)\\s*([kmbt])?\\b");

    /** "Steve bid 5m" in a system message. */
    private static final Pattern BID_NAMED = Pattern.compile(
            "(?i)(\\w{1,16})\\s+(?:bid|bids|offered|offers)\\s*\\$?\\s*([\\d,]+(?:\\.\\d+)?)\\s*([kmbt])?\\b");
    /** "bid 5m" / "!bid 5m" typed in player chat (name comes from the sender). */
    private static final Pattern BID_CHAT = Pattern.compile(
            "(?i)^\\s*!?bid\\s*\\$?\\s*([\\d,]+(?:\\.\\d+)?)\\s*([kmbt])?\\s*$");

    private static final Pattern AMOUNT = Pattern.compile("(?i)\\$?([\\d,]+(?:\\.\\d+)?)([kmbt])?");

    private static final Random RNG = new Random();

    private static final class Task {
        long at; Runnable run;
        Task(long at, Runnable run) { this.at = at; this.run = run; }
    }
    private static final List<Task> tasks = new ArrayList<>();
    private static long tick = 0;

    private static boolean lbDown, setDown, auDown, hudDown;
    private static Perspective lastPerspective = Perspective.FIRST_PERSON;

    @Override
    public void onInitializeClient() {
        Settings.load();
        Prices.load();
        Leaderboard.load();
        CustomHud.load();

        HudRenderCallback.EVENT.register(FxOverlay::render);
        HudRenderCallback.EVENT.register(AuctionManager::render);
        HudRenderCallback.EVENT.register(CustomHud::render);

        ClientTickEvents.END_CLIENT_TICK.register(c -> {
            tick++;
            for (Task t : new ArrayList<>(tasks)) {
                if (tick >= t.at) { tasks.remove(t); t.run.run(); }
            }
            pollKeys(c);
        });

        // Payments + named bids arrive as system/game messages.
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (overlay) return;
            String text = message.getString();
            Matcher m = PAY.matcher(text);
            if (m.find()) {
                String name = m.group(1) == null ? "Someone" : m.group(1);
                double amt = parse(m.group(2), m.group(3));
                Leaderboard.add(name, amt);
                trigger(amt, name);
                return;
            }
            Matcher b = BID_NAMED.matcher(text);
            if (b.find()) AuctionManager.bid(b.group(1), parse(b.group(2), b.group(3)));
        });

        // Viewers bidding by typing "bid 5m" in chat (name = the real sender).
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, ts) -> {
            if (sender == null) return;
            Matcher b = BID_CHAT.matcher(signed != null ? signed.getSignedContent() : message.getString());
            if (b.find()) AuctionManager.bid(sender.getName(), parse(b.group(1), b.group(2)));
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommandManager.literal("reset")
                        .then(ClientCommandManager.literal("leaderboard").executes(ctx -> {
                            later(1, () -> MinecraftClient.getInstance().setScreen(new ConfirmResetScreen()));
                            return 1;
                        }))));

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommandManager.literal("money")
                        .then(ClientCommandManager.literal("donated")
                                .then(ClientCommandManager.literal("add")
                                        .then(ClientCommandManager.argument("name", StringArgumentType.word())
                                                .then(ClientCommandManager.argument("amount", StringArgumentType.word())
                                                        .executes(ctx -> {
                                                            String name = StringArgumentType.getString(ctx, "name");
                                                            Matcher am = AMOUNT.matcher(StringArgumentType.getString(ctx, "amount"));
                                                            if (!am.matches()) {
                                                                ctx.getSource().sendFeedback(Text.literal("§cTry /money donated add Steve 5m"));
                                                                return 0;
                                                            }
                                                            double amt = parse(am.group(1), am.group(2));
                                                            Leaderboard.add(name, amt);
                                                            ctx.getSource().sendFeedback(Text.literal("§aAdded $" + UiFx.money(amt) + " for " + name
                                                                    + " (total $" + UiFx.money(Leaderboard.get(name)) + ")"));
                                                            return 1;
                                                        })))))));

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommandManager.literal("fake")
                        // /fake pay <amount> [name]
                        .then(ClientCommandManager.literal("pay")
                                .then(ClientCommandManager.argument("amount", StringArgumentType.word())
                                        .executes(ctx -> fake(ctx, null))
                                        .then(ClientCommandManager.argument("name", StringArgumentType.word())
                                                .executes(ctx -> fake(ctx, StringArgumentType.getString(ctx, "name"))))))
                        // /fake bid <amount> [name]   (test the auction)
                        .then(ClientCommandManager.literal("bid")
                                .then(ClientCommandManager.argument("amount", StringArgumentType.word())
                                        .executes(ctx -> fakeBid(ctx, null))
                                        .then(ClientCommandManager.argument("name", StringArgumentType.word())
                                                .executes(ctx -> fakeBid(ctx, StringArgumentType.getString(ctx, "name"))))))
                        // /fake lb demo | real
                        .then(ClientCommandManager.literal("lb")
                                .then(ClientCommandManager.literal("demo").executes(ctx -> {
                                    Leaderboard.fillDemo();
                                    ctx.getSource().sendFeedback(Text.literal("§aLeaderboard shows 100 demo players. Use /fake lb real to go back."));
                                    return 1;
                                }))
                                .then(ClientCommandManager.literal("real").executes(ctx -> {
                                    Leaderboard.clearDemo();
                                    ctx.getSource().sendFeedback(Text.literal("§aLeaderboard shows your real payers again."));
                                    return 1;
                                })))));
    }

    // ---------- keys ----------

    private static boolean down(MinecraftClient mc, int key) {
        return GLFW.glfwGetKey(mc.getWindow().getHandle(), key) == GLFW.GLFW_PRESS;
    }

    private static void pollKeys(MinecraftClient mc) {
        if (mc.player == null) return;
        boolean lb = down(mc, Settings.leaderboardKey);
        boolean st = down(mc, GLFW.GLFW_KEY_RIGHT_SHIFT);
        boolean au = down(mc, Settings.auctionKey);
        boolean hd = down(mc, Settings.hudKey);

        if (mc.currentScreen == null) {
            if (lb && !lbDown) mc.setScreen(new LeaderboardScreen());
            else if (st && !setDown) mc.setScreen(new SettingsScreen());
            else if (au && !auDown) {
                // F5 also flips the camera in vanilla - put it back
                mc.options.setPerspective(lastPerspective);
                mc.setScreen(new AuctionScreen());
            }
            else if (hd && !hudDown) mc.setScreen(new CustomHudScreen());
        }
        if (mc.currentScreen == null && !au) lastPerspective = mc.options.getPerspective();
        lbDown = lb;
        setDown = st;
        auDown = au;
        hudDown = hd;
    }

    // ---------- commands ----------

    private static int fake(CommandContext<FabricClientCommandSource> ctx, String name) {
        String raw = StringArgumentType.getString(ctx, "amount");
        Matcher am = AMOUNT.matcher(raw);
        if (!am.matches()) {
            ctx.getSource().sendFeedback(Text.literal("§cTry /fake pay 1000000, /fake pay 10m, /fake pay 1.5b or /fake pay 1t"));
            return 0;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (name == null) name = mc.player != null ? mc.player.getName().getString() : "Someone";
        trigger(parse(am.group(1), am.group(2)), name);
        return 1;
    }

    private static int fakeBid(CommandContext<FabricClientCommandSource> ctx, String name) {
        Matcher am = AMOUNT.matcher(StringArgumentType.getString(ctx, "amount"));
        if (!am.matches()) {
            ctx.getSource().sendFeedback(Text.literal("§cTry /fake bid 5m Steve"));
            return 0;
        }
        if (!AuctionManager.isActive()) {
            ctx.getSource().sendFeedback(Text.literal("§cNo live auction. Press your auction key to start one."));
            return 0;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (name == null) name = mc.player != null ? mc.player.getName().getString() : "Someone";
        AuctionManager.bid(name, parse(am.group(1), am.group(2)));
        return 1;
    }

    // ---------- helpers ----------

    static double parse(String num, String suffix) {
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
        if (a >= 1e12) return 7;     // 1T    THE SUN EXPLODES
        if (a >= 100e9) return 6;    // 100B  THE HAMMER
        if (a >= 10e9) return 5;     // 10B   EXTREMELY CRAZY
        if (a >= 1e9)  return 4;     // 1B    INSANE (black hole)
        if (a >= 100e6) return 3;    // 100M  CRAZY
        if (a >= 10e6) return 2;     // 10M   PRETTY COOL
        if (a >= 1e6)  return 1;     // 1M    SIMPLE
        return 0;
    }

    static Identifier skinFor(MinecraftClient mc, String name) {
        try {
            if (mc.player != null && mc.player.getName().getString().equalsIgnoreCase(name)) {
                return mc.player.getSkinTextures().texture();
            }
            if (mc.getNetworkHandler() != null) {
                PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(name);
                if (entry != null) return entry.getSkinTextures().texture();
            }
        } catch (Throwable ignored) {
        }
        return Identifier.ofVanilla("textures/entity/player/wide/steve.png");
    }

    // ---------- trigger ----------

    static void trigger(double amount, String name) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null) return;
        int tier = tierOf(amount);
        if (tier == 0) return;

        FxOverlay.start(tier, name, "+$" + UiFx.money(amount), skinFor(mc, name));

        switch (tier) {
            case 1 -> FxAudio.coin();
            case 2 -> {
                FxAudio.sparkle();
                sound(SoundEvents.ENTITY_PLAYER_LEVELUP, 0.6f, 1.3f);
            }
            case 3 -> {
                FxAudio.nuke();
                later(32, () -> {
                    sound(SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 1f, 0.6f);
                    sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 1f, 0.6f);
                    burst(ParticleTypes.EXPLOSION_EMITTER, 5, 3.0, 0);
                });
                later(44, () -> sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 0.9f, 0.5f));
            }
            case 4 -> {
                FxAudio.blackHole();
                sound(SoundEvents.ENTITY_ENDER_DRAGON_GROWL, 0.8f, 0.5f);
                later(88, () -> sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 1f, 0.6f));
                later(92, () -> {
                    sound(SoundEvents.ENTITY_WITHER_SPAWN, 1f, 0.6f);
                    burst(ParticleTypes.EXPLOSION_EMITTER, 4, 3.0, 0);
                });
            }
            case 5 -> {
                FxAudio.supernova();
                sound(SoundEvents.ENTITY_ENDER_DRAGON_GROWL, 0.7f, 0.5f);
                later(48, () -> {
                    sound(SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 1f, 0.5f);
                    sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 1f, 0.5f);
                    sound(SoundEvents.ENTITY_WITHER_SPAWN, 0.9f, 0.7f);
                    sound(SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 1f, 0.6f);
                    burst(ParticleTypes.EXPLOSION_EMITTER, 6, 3.0, 0);
                });
                for (int i = 1; i <= 4; i++) {
                    later(48 + i * 12, () -> {
                        sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 1f, 0.5f + RNG.nextFloat() * 0.4f);
                        burst(ParticleTypes.EXPLOSION_EMITTER, 2, 4.0, 0);
                    });
                }
                later(70, () -> sound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f));
            }
            case 6 -> {
                FxAudio.hammer();
                later(26, () -> {
                    sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 1f, 0.5f);
                    sound(SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 1f, 0.5f);
                    burst(ParticleTypes.EXPLOSION_EMITTER, 5, 3.0, 0);
                });
                for (int i = 0; i < 5; i++) {
                    later(32 + i * 12, () -> sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 0.8f, 0.7f + RNG.nextFloat() * 0.5f));
                }
            }
            default -> {
                FxAudio.sun();
                sound(SoundEvents.ENTITY_ENDER_DRAGON_GROWL, 0.8f, 0.4f);
                later(86, () -> {
                    sound(SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 1f, 0.4f);
                    sound(SoundEvents.ENTITY_WITHER_SPAWN, 1f, 0.5f);
                    sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 1f, 0.5f);
                    burst(ParticleTypes.EXPLOSION_EMITTER, 8, 4.0, 0);
                });
                for (int i = 1; i <= 5; i++) {
                    later(86 + i * 14, () -> {
                        sound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 1f, 0.4f + RNG.nextFloat() * 0.4f);
                        burst(ParticleTypes.EXPLOSION_EMITTER, 2, 4.0, 0);
                    });
                }
            }
        }
    }

    /** Vanilla firework sounds for the on-screen rockets. */
    static void fireworkSound(boolean launch) {
        if (launch) sound(SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, 0.6f, 0.9f + RNG.nextFloat() * 0.3f);
        else {
            sound(SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 0.8f, 0.8f + RNG.nextFloat() * 0.5f);
            sound(SoundEvents.ENTITY_FIREWORK_ROCKET_TWINKLE, 0.7f, 0.9f + RNG.nextFloat() * 0.3f);
        }
    }

    private static void later(int ticks, Runnable r) { tasks.add(new Task(tick + ticks, r)); }

    private static void sound(SoundEvent s, float vol, float pitch) {
        ClientPlayerEntity p = MinecraftClient.getInstance().player;
        if (p != null) p.playSound(s, vol, pitch);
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
}
