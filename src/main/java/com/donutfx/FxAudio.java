package com.donutfx;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineEvent;
import java.util.Random;

/** Synthesizes custom sound effects at runtime (no sound files needed). */
public final class FxAudio {
    private static final int SR = 44100;
    private static final Random R = new Random();

    private FxAudio() {}

    private static float[] buf(double sec) { return new float[(int) (sec * SR)]; }

    private static void tone(float[] b, double start, double dur, double f0, double f1,
                            double amp, double decay, double harm) {
        int s = (int) (start * SR), n = (int) (dur * SR);
        double ph = 0;
        for (int i = 0; i < n; i++) {
            int k = s + i;
            if (k < 0 || k >= b.length) continue;
            double t = (double) i / n;
            ph += 2 * Math.PI * (f0 + (f1 - f0) * t) / SR;
            double env = Math.exp(-decay * t) * Math.min(1.0, i / 300.0) * Math.min(1.0, (n - i) / 300.0);
            b[k] += (float) ((Math.sin(ph) + harm * Math.sin(ph * 2.0)) * env * amp);
        }
    }

    private static void noise(float[] b, double start, double dur, double amp, double decay, double lp) {
        int s = (int) (start * SR), n = (int) (dur * SR);
        double y = 0;
        for (int i = 0; i < n; i++) {
            int k = s + i;
            if (k < 0 || k >= b.length) continue;
            double t = (double) i / n;
            y += lp * ((R.nextDouble() * 2 - 1) - y);
            double env = Math.exp(-decay * t) * Math.min(1.0, i / 200.0) * Math.min(1.0, (n - i) / 300.0);
            b[k] += (float) (y * env * amp);
        }
    }

    private static void play(float[] b, double gain) {
        float peak = 0.001f;
        for (float v : b) peak = Math.max(peak, Math.abs(v));
        double scale = gain * (peak > 0.95f ? 0.95 / peak : 1.0);
        byte[] pcm = new byte[b.length * 2];
        for (int i = 0; i < b.length; i++) {
            int v = (int) Math.max(-32767, Math.min(32767, b[i] * scale * 32767));
            pcm[i * 2] = (byte) (v & 0xFF);
            pcm[i * 2 + 1] = (byte) ((v >> 8) & 0xFF);
        }
        Thread th = new Thread(() -> {
            try {
                AudioFormat f = new AudioFormat(SR, 16, 1, true, false);
                Clip clip = AudioSystem.getClip();
                clip.open(f, pcm, 0, pcm.length);
                clip.addLineListener(ev -> {
                    if (ev.getType() == LineEvent.Type.STOP) clip.close();
                });
                clip.start();
            } catch (Throwable ignored) {
            }
        }, "donutfx-audio");
        th.setDaemon(true);
        th.start();
    }

    /** 1M: a clean coin ding. */
    public static void coin() {
        float[] b = buf(0.7);
        tone(b, 0.0, 0.55, 1318, 1318, 0.5, 6, 0.25);
        tone(b, 0.07, 0.55, 1760, 1760, 0.4, 6, 0.25);
        play(b, 0.7);
    }

    /** 10M: rising sparkle arpeggio. */
    public static void sparkle() {
        float[] b = buf(1.8);
        double[] n = {784, 988, 1175, 1568, 1976};
        for (int i = 0; i < n.length; i++) tone(b, i * 0.07, 0.9, n[i], n[i], 0.35, 4.5, 0.3);
        noise(b, 0, 0.5, 0.08, 4, 0.9);
        play(b, 0.8);
    }

    /** 100M: fanfare + firework boom + glitter. */
    public static void gold() {
        float[] b = buf(3.4);
        tone(b, 0, 1.4, 90, 35, 0.9, 2.5, 0.5);
        noise(b, 0, 0.6, 0.35, 6, 0.3);
        double[] n = {523, 659, 784, 1047, 1319, 1568};
        for (int i = 0; i < n.length; i++) tone(b, 0.05 + i * 0.09, 1.4, n[i], n[i], 0.28, 3, 0.35);
        for (int i = 0; i < 14; i++)
            tone(b, 0.3 + R.nextDouble() * 1.2, 0.5, 1800 + R.nextDouble() * 2200, 1800, 0.12, 6, 0.2);
        play(b, 0.9);
    }

    /** 1B: building drone + inward suck, then a huge collapse boom at 4.6s. */
    public static void blackHole() {
        float[] b = buf(8.0);
        tone(b, 0, 4.6, 40, 26, 0.5, 0.2, 0.3);
        tone(b, 0, 4.6, 43, 28, 0.4, 0.2, 0.3);
        tone(b, 0, 4.5, 160, 1500, 0.02, -2.8, 0.1);
        noise(b, 0, 4.5, 0.02, -2.5, 0.25);
        tone(b, 4.6, 2.6, 120, 20, 1.0, 2.2, 0.5);
        noise(b, 4.6, 1.6, 0.7, 3.5, 0.3);
        noise(b, 4.6, 0.2, 0.6, 10, 0.9);
        tone(b, 4.6, 3.0, 2400, 300, 0.12, 3, 0.1);
        play(b, 0.95);
    }

    /** 10B: nuclear boom, aftershocks, rumble, victory chord. */
    public static void massive() {
        float[] b = buf(9.0);
        tone(b, 0, 3.2, 95, 18, 1.0, 1.5, 0.5);
        noise(b, 0, 2.8, 0.7, 2, 0.3);
        noise(b, 0, 0.25, 0.9, 10, 1.0);
        tone(b, 0, 7.0, 36, 20, 0.5, 0.6, 0.3);
        for (int i = 0; i < 10; i++) {
            double tt = 0.35 + i * 0.2;
            tone(b, tt, 1.0, 70 + R.nextDouble() * 40, 25, 0.4, 3.5, 0.4);
            noise(b, tt, 0.6, 0.3, 5, 0.4);
        }
        tone(b, 0, 3.5, 2400, 200, 0.12, 2, 0.1);
        double[] chord = {262, 330, 392, 523};
        for (double f : chord) tone(b, 3.0, 4.5, f, f, 0.18, 1.2, 0.3);
        play(b, 0.95);
    }

    /** 100B: storm build-up, hammer impact at 1.3s, metal clang, lightning zaps. */
    public static void hammer() {
        float[] b = buf(9.0);
        noise(b, 0, 1.3, 0.05, -3.0, 0.5);
        tone(b, 0, 1.3, 100, 900, 0.03, -3, 0.1);
        for (double tt : new double[]{0.15, 0.45, 0.75, 1.0}) noise(b, tt, 0.15, 0.4, 6, 0.9);
        tone(b, 1.3, 2.5, 80, 18, 1.0, 2, 0.6);
        noise(b, 1.3, 1.8, 0.8, 3, 0.35);
        noise(b, 1.3, 0.15, 1.0, 8, 1.0);
        double[] mult = {1, 2.76, 5.4, 8.9};
        for (double mlt : mult) tone(b, 1.3, 2.0, 220 * mlt, 220 * mlt, 0.25, 4, 0.0);
        for (int i = 0; i < 8; i++) noise(b, 1.4 + R.nextDouble() * 2.5, 0.12, 0.6, 6, 0.95);
        tone(b, 1.3, 5.0, 40, 22, 0.5, 0.7, 0.2);
        play(b, 0.95);
    }

    /** 1T: heat rumble builds for 4.3s, then the sun detonates. */
    public static void sun() {
        float[] b = buf(13.0);
        tone(b, 0, 4.3, 50, 90, 0.3, 0.0, 0.2);
        tone(b, 0, 4.3, 30, 45, 0.35, 0.0, 0.3);
        noise(b, 0, 4.3, 0.03, -2.5, 0.15);
        for (int i = 0; i < 40; i++) {
            double tt = Math.sqrt(R.nextDouble()) * 4.2;
            noise(b, tt, 0.05, 0.15, 5, 0.9);
        }
        tone(b, 4.3, 4.0, 70, 12, 1.0, 1.3, 0.6);
        noise(b, 4.3, 4.5, 0.8, 1.2, 0.2);
        noise(b, 4.3, 0.3, 1.0, 8, 1.0);
        tone(b, 4.3, 6.0, 40, 15, 0.6, 0.5, 0.4);
        tone(b, 4.3, 5.0, 3000, 200, 0.1, 1.5, 0.1);
        tone(b, 5.5, 6.0, 110, 110, 0.15, 0.6, 0.5);
        play(b, 0.95);
    }

    /** 100M: falling whistle (1.6s), then a nuclear boom with aftershocks. */
    public static void nuke() {
        float[] b = buf(9.0);
        tone(b, 0, 1.6, 2400, 600, 0.18, -1.5, 0.1);
        tone(b, 0, 1.6, 120, 240, 0.12, -1.0, 0.2);
        tone(b, 1.6, 3.2, 95, 18, 1.0, 1.5, 0.5);
        noise(b, 1.6, 2.8, 0.7, 2, 0.3);
        noise(b, 1.6, 0.25, 0.9, 10, 1.0);
        tone(b, 1.6, 6.0, 36, 20, 0.5, 0.7, 0.3);
        for (int i = 0; i < 8; i++) {
            double tt = 1.95 + i * 0.22;
            tone(b, tt, 1.0, 70 + R.nextDouble() * 40, 25, 0.35, 3.5, 0.4);
            noise(b, tt, 0.6, 0.25, 5, 0.4);
        }
        tone(b, 1.6, 3.5, 2400, 200, 0.12, 2, 0.1);
        play(b, 0.95);
    }

    /** 10B: rising charge, huge detonation, prismatic shimmer, choir, aftershocks and sparkles. */
    public static void supernova() {
        float[] b = buf(10.5);
        tone(b, 0, 2.4, 220, 2800, 0.22, -2.0, 0.3);
        tone(b, 0, 2.4, 110, 1400, 0.15, -2.0, 0.4);
        noise(b, 0, 2.4, 0.10, -2.5, 0.6);
        for (int i = 0; i < 16; i++) {
            double tt = 2.3 * Math.pow(i / 16.0, 0.55);
            tone(b, tt, 0.2, 60, 40, 0.35, 5, 0.3);
        }
        tone(b, 2.4, 3.5, 110, 16, 1.0, 1.4, 0.6);
        noise(b, 2.4, 3.2, 0.8, 1.8, 0.3);
        noise(b, 2.4, 0.3, 1.0, 9, 1.0);
        noise(b, 2.4, 2.5, 0.35, 2.5, 0.98);
        double[] arp = {523, 659, 784, 1047, 1319, 1568, 2093};
        for (int i = 0; i < arp.length; i++) tone(b, 2.4 + i * 0.06, 2.8, arp[i], arp[i], 0.2, 2.2, 0.35);
        double[] chord = {262, 330, 392, 523, 659};
        for (double f : chord) tone(b, 2.5, 5.5, f, f, 0.14, 0.9, 0.3);
        for (int i = 0; i < 5; i++) {
            tone(b, 3.0 + i * 0.5, 1.0, 70 + R.nextDouble() * 40, 25, 0.4, 3.5, 0.4);
            noise(b, 3.0 + i * 0.5, 0.5, 0.3, 6, 0.4);
        }
        for (int i = 0; i < 40; i++) tone(b, 2.8 + R.nextDouble() * 5, 0.35, 2000 + R.nextDouble() * 3000, 1800, 0.1, 6, 0.2);
        play(b, 1.0);
    }
}
