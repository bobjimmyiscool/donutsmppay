package com.donutfx;

import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Tracks how much each player has paid you (saved to config/donutpayfx_leaderboard.txt). */
public final class Leaderboard {
    public record Entry(String name, double total) {}

    private static final Map<String, Double> totals = new LinkedHashMap<>();
    private static List<Entry> demo = null;

    private Leaderboard() {}

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("donutpayfx_leaderboard.txt"); }

    public static void load() {
        totals.clear();
        try {
            Path p = file();
            if (!Files.exists(p)) return;
            for (String line : Files.readAllLines(p, StandardCharsets.UTF_8)) {
                String[] s = line.split("\t");
                if (s.length == 2) totals.put(s[0], Double.parseDouble(s[1]));
            }
        } catch (Exception ignored) {
        }
    }

    private static void save() {
        try {
            List<String> lines = new ArrayList<>();
            for (Map.Entry<String, Double> e : totals.entrySet()) lines.add(e.getKey() + "\t" + e.getValue());
            Files.write(file(), lines, StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }

    public static synchronized void add(String name, double amount) {
        String key = name;
        for (String k : totals.keySet()) {
            if (k.equalsIgnoreCase(name)) { key = k; break; }
        }
        totals.merge(key, amount, Double::sum);
        save();
    }

    public static boolean isDemo() { return demo != null; }

    public static void clearDemo() { demo = null; }

    public static void fillDemo() {
        String[] a = {"Shadow", "Blaze", "Frost", "Void", "Nova", "Pixel", "Turbo", "Lunar", "Rogue", "Cosmic", "Neon", "Ghost", "Apex", "Viper", "Storm"};
        String[] b = {"Wolf", "Knight", "Gamer", "King", "Slayer", "Hunter", "Dragon", "Ninja", "Fox", "Titan"};
        Random r = new Random();
        List<Entry> list = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            double amt = 5e10 * Math.pow(0.93, i) * (0.85 + 0.3 * r.nextDouble());
            list.add(new Entry(a[i % a.length] + b[(i * 7) % b.length] + i, amt));
        }
        list.sort((x, y) -> Double.compare(y.total(), x.total()));
        demo = list;
    }

    public static List<Entry> top(int n) {
        List<Entry> src;
        if (demo != null) {
            src = new ArrayList<>(demo);
        } else {
            src = new ArrayList<>();
            for (Map.Entry<String, Double> e : totals.entrySet()) src.add(new Entry(e.getKey(), e.getValue()));
            src.sort((x, y) -> Double.compare(y.total(), x.total()));
        }
        return src.size() > n ? new ArrayList<>(src.subList(0, n)) : src;
    }

    public static double totalAmount() {
        double t = 0;
        for (Entry e : top(100000)) t += e.total();
        return t;
    }

    public static synchronized void reset() {
        totals.clear();
        demo = null;
        save();
    }

    public static synchronized double get(String name) {
        for (Map.Entry<String, Double> e : totals.entrySet()) {
            if (e.getKey().equalsIgnoreCase(name)) return e.getValue();
        }
        return 0;
    }
}
