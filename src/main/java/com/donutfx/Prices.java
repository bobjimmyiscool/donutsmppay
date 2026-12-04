package com.donutfx;

import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Item value table (per item, e.g. highest order price). Saved to config/donutpayfx_prices.txt. */
public final class Prices {
    private static final Map<String, Double> map = new HashMap<>();

    private Prices() {}

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("donutpayfx_prices.txt"); }

    public static void load() {
        map.clear();
        try {
            Path p = file();
            if (!Files.exists(p)) return;
            for (String line : Files.readAllLines(p, StandardCharsets.UTF_8)) {
                String[] s = line.split("\t");
                if (s.length == 2) map.put(s[0], Double.parseDouble(s[1]));
            }
        } catch (Exception ignored) {
        }
    }

    public static Double get(String id) { return map.get(id); }

    public static void set(String id, double price) {
        map.put(id, price);
        try {
            List<String> lines = new ArrayList<>();
            for (Map.Entry<String, Double> e : map.entrySet()) lines.add(e.getKey() + "\t" + e.getValue());
            Files.write(file(), lines, StandardCharsets.UTF_8);
        } catch (Exception ignored) {
        }
    }
}
