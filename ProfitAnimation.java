package com.example.profitpop;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Profit popup. The bigger the profit, the bigger and flashier the animation:
 *  tier 0: under 10K      tier 3: 1M - 10M
 *  tier 1: 10K - 100K     tier 4: 10M - 100M
 *  tier 2: 100K - 1M      tier 5: 100M+
 */
public final class ProfitAnimation {

    private record Snd(long at, SoundEvent sound, float volume, float pitch) {}

    private static final class Popup {
        final long start;
        final double profit;
        final String item;
        final int tier;
        final long duration;
        final List<Snd> sounds;
        int nextSound = 0;

        Popup(long start, double profit, String item) {
            this.start = start;
            this.profit = profit;
            this.item = item;
            this.tier = tierOf(profit);
            this.duration = DURATION[tier];
            this.sounds = soundsFor(tier);
        }
    }

    // ---- per-tier settings (index = tier 0..5) ----
    private static final float[] SCALE     = {2.5f, 3.5f, 5f, 7f, 9f, 12f};
    /** Turn this DOWN (e.g. 0.5) if the game lags during big animations. 1.0 = full craziness. */
    private static final float DENSITY = 1.0f;

    private static final int[]   SPARKS    = {20, 50, 100, 180, 300, 450};
    private static final int[]   RINGS     = {0, 1, 3, 5, 8, 12};
    private static final int[]   CONFETTI  = {0, 0, 80, 200, 400, 700};
    private static final int[]   COINS     = {0, 0, 30, 80, 160, 300};
    private static final int[]   RAYS      = {0, 0, 10, 16, 24, 32};
    private static final int[]   FIREWORKS = {0, 0, 2, 5, 9, 16};
    private static final int[]   FLASH     = {0, 0, 60, 90, 130, 180};
    private static final long[]  DURATION  = {2400, 2800, 3400, 4200, 5000, 6500};
    private static final String[] LABELS   = {"", "NICE FLIP", "GREAT FLIP!", "HUGE FLIP!!", "INSANE FLIP!!!", "LEGENDARY FLIP!!!!"};

    private static final List<Popup> active = new ArrayList<>();

    private ProfitAnimation() {}

    private static int d(int n) {
        return (int) (n * DENSITY);
    }

    static int tierOf(double p) {
        if (p >= 100_000_000) return 5;
        if (p >= 10_000_000) return 4;
        if (p >= 1_000_000) return 3;
        if (p >= 100_000) return 2;
        if (p >= 10_000) return 1;
        return 0;
    }

    private static List<Snd> soundsFor(int tier) {
        return switch (tier) {
            case 0 -> List.of(
                    new Snd(0, SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0f, 1.2f));
            case 1 -> List.of(
                    new Snd(0, SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f),
                    new Snd(120, SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0f, 1.5f));
            case 2 -> List.of(
                    new Snd(0, SoundEvents.PLAYER_LEVELUP, 1.0f, 1.2f),
                    new Snd(150, SoundEvents.AMETHYST_BLOCK_CHIME, 1.0f, 1.3f));
            case 3 -> List.of(
                    new Snd(0, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f),
                    new Snd(100, SoundEvents.FIREWORK_ROCKET_BLAST, 1.0f, 1.0f),
                    new Snd(350, SoundEvents.FIREWORK_ROCKET_TWINKLE, 1.0f, 1.0f));
            case 4 -> List.of(
                    new Snd(0, SoundEvents.BEACON_ACTIVATE, 1.0f, 1.2f),
                    new Snd(0, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.1f),
                    new Snd(150, SoundEvents.FIREWORK_ROCKET_BLAST, 1.0f, 0.9f),
                    new Snd(300, SoundEvents.FIREWORK_ROCKET_BLAST, 1.0f, 1.1f),
                    new Snd(500, SoundEvents.FIREWORK_ROCKET_TWINKLE, 1.0f, 1.0f));
            default -> List.of(
                    new Snd(0, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.7f, 1.2f),
                    new Snd(0, SoundEvents.WITHER_SPAWN, 0.35f, 1.6f),
                    new Snd(200, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.2f),
                    new Snd(300, SoundEvents.FIREWORK_ROCKET_BLAST, 1.0f, 0.9f),
                    new Snd(450, SoundEvents.FIREWORK_ROCKET_BLAST, 1.0f, 1.1f),
                    new Snd(600, SoundEvents.FIREWORK_ROCKET_BLAST, 1.0f, 1.3f),
                    new Snd(700, SoundEvents.BEACON_ACTIVATE, 1.0f, 1.4f));
        };
    }

    public static void trigger(double profit, String item) {
        active.add(new Popup(System.currentTimeMillis(), profit, item));
    }

    public static void extract(GuiGraphicsExtractor ctx, DeltaTracker tickCounter) {
        if (active.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) return;
        Font font = mc.font;
        long now = System.currentTimeMillis();

        // play any sounds that are due
        for (Popup p : active) {
            while (p.nextSound < p.sounds.size() && now - p.start >= p.sounds.get(p.nextSound).at()) {
                Snd s = p.sounds.get(p.nextSound++);
                if (mc.player != null) mc.player.playSound(s.sound(), s.volume(), s.pitch());
            }
        }
        active.removeIf(p -> now - p.start > p.duration);

        int W = ctx.guiWidth();
        int H = ctx.guiHeight();

        int slot = 0;
        for (Popup p : active) {
            int tier = p.tier;
            float t = (now - p.start) / (float) p.duration;
            float fade = t > 0.75f ? 1f - (t - 0.75f) / 0.25f : 1f;
            int alpha = Math.max(5, (int) (255 * fade));

            int cx = W / 2;
            int cy = H / 3 + slot * (100 + tier * 25);

            // screen shake for the big ones
            if (tier >= 3 && t < 0.3f) {
                Random sr = new Random(now / 35);
                float amp = (1f - t / 0.3f) * (tier - 1) * 3f;
                cx += (int) ((sr.nextFloat() - 0.5f) * 2 * amp);
                cy += (int) ((sr.nextFloat() - 0.5f) * 2 * amp);
            }

            int y = (int) (cy - t * 20f);

            // text size (grows to nearly the full width of the screen)
            String main = "+$" + formatMoney(p.profit);
            int tw = Math.max(1, font.width(main));
            float pop = t < 0.12f ? easeOutBack(t / 0.12f) : 1f;
            float base = Math.min(SCALE[tier], W * 0.95f / tw);
            float scale = base * pop * (tier >= 3 ? 1f + 0.04f * (float) Math.sin(now / 90.0) : 1f);

            // white flash across the screen
            if (FLASH[tier] > 0 && t < 0.15f) {
                int fa = (int) ((1f - t / 0.15f) * FLASH[tier]);
                if (fa >= 5) ctx.fill(0, 0, W, H, (fa << 24) | 0xFFFFFF);
            }

            // glowing rainbow border around the whole screen
            if (tier >= 4) {
                int depth = 28;
                for (int i = 0; i < depth; i++) {
                    int ea = (int) (alpha * 0.5f * (1f - i / (float) depth));
                    if (ea < 5) continue;
                    int c = (ea << 24) | hsv(now / 900f + i * 0.01f);
                    ctx.fill(0, i, W, i + 1, c);
                    ctx.fill(0, H - 1 - i, W, H - i, c);
                    ctx.fill(0, i, i + 1, H, c);
                    ctx.fill(W - 1 - i, i, W - i, H, c);
                }
            }

            // pulsing color tint over the whole screen
            if (tier >= 3) {
                float pulse = 0.5f + 0.5f * (float) Math.sin(now / 110.0);
                int ta = (int) (pulse * (tier - 2) * 14 * fade);
                if (ta >= 5) ctx.fill(0, 0, W, H, (ta << 24) | hsv(now / 800f));
            }

            // beam of light through the text
            if (tier >= 4) {
                float bw = W * (0.04f + 0.03f * (float) Math.sin(now / 130.0)) * Math.min(1f, t / 0.1f);
                int beam = hsv(now / 500f);
                for (int i = 0; i < 6; i++) {
                    int hw = (int) (bw * (6 - i) / 6f * 2f);
                    int ba = Math.max(5, (int) (alpha * 0.12f * (i + 1)));
                    ctx.fill(cx - hw, 0, cx + hw, H, (ba << 24) | (i >= 4 ? 0xFFFFFF : beam));
                }
            }

            // meteors streaking across the screen
            if (tier >= 4) {
                int mn = d(tier == 4 ? 8 : 16);
                for (int k = 0; k < mn; k++) {
                    float mt = (t * 2.2f + k * 0.137f) % 1f;
                    float sx0 = ((k * 173) % 100) / 100f;
                    float hx = W * sx0 + mt * W * 0.45f;
                    float hy = -20 + mt * H * 1.15f;
                    for (int i = 0; i < 14; i++) {
                        int mx = (int) (hx - i * 2.2f);
                        int my = (int) (hy - i * 5f);
                        int ma = Math.max(5, (int) (alpha * (1f - i / 14f)));
                        ctx.fill(mx, my, mx + 3, my + 3, (ma << 24) | (i < 3 ? 0xFFFFFF : hsv(k * 0.07f)));
                    }
                }
            }

            // lightning bolts crashing down onto the text
            if (tier >= 3 && t < 0.85f) {
                int bolts = tier - 1;
                for (int b = 0; b < bolts; b++) {
                    if (((now / 90) + b) % 3 == 0) continue; // flicker
                    Random lr = new Random((now / 90) * 31L + b * 977L);
                    float px = W * (0.1f + lr.nextFloat() * 0.8f);
                    float py = 0;
                    float tx = cx + (lr.nextFloat() - 0.5f) * W * 0.3f;
                    int segs = 14;
                    float segH = Math.max(10, y) / (float) segs;
                    for (int sg = 0; sg < segs; sg++) {
                        float nx = px + (tx - px) / (segs - sg) + (lr.nextFloat() - 0.5f) * 34f;
                        float ny = py + segH;
                        for (int st = 0; st < 8; st++) {
                            int dx = (int) (px + (nx - px) * st / 8f);
                            int dy = (int) (py + (ny - py) * st / 8f);
                            ctx.fill(dx - 3, dy - 3, dx + 4, dy + 4, (Math.max(5, alpha / 5) << 24) | 0x88CCFF);
                            ctx.fill(dx - 1, dy - 1, dx + 2, dy + 2, (alpha << 24) | 0xFFFFFF);
                        }
                        px = nx;
                        py = ny;
                    }
                }
            }

            // rotating light rays
            if (RAYS[tier] > 0) {
                float rl = easeOut(Math.min(1f, t / 0.35f)) * H * 0.55f;
                int rn = Math.max(1, d(RAYS[tier]));
                for (int i = 0; i < rn; i++) {
                    double a = Math.PI * 2 * i / rn + t * 0.9;
                    for (float d = 24; d < rl; d += 6) {
                        int px = (int) (cx + Math.cos(a) * d * 1.4);
                        int py = (int) (y + Math.sin(a) * d);
                        int ra = Math.max(5, (int) (alpha * 0.45f * (1f - d / rl)));
                        int rgb = tier >= 3 ? hsv(i / (float) rn + now / 1500f) : 0xFFE680;
                        ctx.fill(px, py, px + 3, py + 3, (ra << 24) | rgb);
                    }
                }
            }

            // dark banner behind the text with glowing edges
            if (tier >= 2) {
                int half = (int) (5 * scale) + 8;
                float in = Math.min(1f, t / 0.1f);
                int ba = Math.max(5, (int) (alpha * 0.45f * in));
                ctx.fill(0, y - half, W, y + half, ba << 24);
                int la = Math.max(5, (int) (alpha * in));
                int lc = (la << 24) | (tier >= 3 ? hsv(now / 600f) : 0xFFD700);
                ctx.fill(0, y - half, W, y - half + 2, lc);
                ctx.fill(0, y + half - 2, W, y + half, lc);
            }

            // shockwave rings
            for (int r = 0; r < RINGS[tier]; r++) {
                float rt = (t - r * 0.07f) / 0.5f;
                if (rt <= 0f || rt >= 1f) continue;
                float radius = easeOut(rt) * (90 + tier * 60);
                int ra = Math.max(5, (int) (alpha * (1f - rt)));
                int rgb = tier >= 3 ? hsv(rt + r * 0.2f) : 0xFFD700;
                int color = (ra << 24) | rgb;
                int thick = 2 + tier / 2;
                for (int i = 0; i < 96; i++) {
                    double a = Math.PI * 2 * i / 96;
                    int px = (int) (cx + Math.cos(a) * radius * 1.7);
                    int py = (int) (y + Math.sin(a) * radius * 0.7);
                    ctx.fill(px, py, px + thick, py + thick, color);
                }
            }

            // fireworks exploding around the screen
            for (int k = 0; k < FIREWORKS[tier]; k++) {
                float ft = (t - (0.12f + k * 0.07f)) / 0.35f;
                if (ft <= 0f || ft >= 1f) continue;
                Random fr = new Random(p.start + k * 7919L);
                int fx = (int) (cx + (fr.nextFloat() - 0.5f) * W * 0.8f);
                int fy = (int) (y + (fr.nextFloat() - 0.5f) * H * 0.4f - 20);
                float hue = fr.nextFloat();
                int fa = Math.max(5, (int) (alpha * (1f - ft)));
                for (int i = 0; i < 36; i++) {
                    double a = Math.PI * 2 * i / 36;
                    float dist = easeOut(ft) * (50 + fr.nextFloat() * 40);
                    int px = (int) (fx + Math.cos(a) * dist);
                    int py = (int) (fy + Math.sin(a) * dist + ft * ft * 25);
                    ctx.fill(px, py, px + 2, py + 2, (fa << 24) | hsv(hue + i * 0.004f));
                }
            }

            // sparks bursting outward
            Random rnd = new Random(p.start);
            float burst = easeOut(Math.min(1f, t / 0.6f));
            int n = Math.max(1, d(SPARKS[tier]));
            for (int i = 0; i < n; i++) {
                double angle = (Math.PI * 2 * i / n) + rnd.nextDouble() * 0.4;
                double dist = burst * (60 + rnd.nextDouble() * (80 + tier * 50));
                int sx = (int) (cx + Math.cos(angle) * dist * 1.6);
                int sy = (int) (y + Math.sin(angle) * dist * 0.8);
                int size = 2 + rnd.nextInt(2) + tier / 2;
                int sparkAlpha = Math.max(5, (int) (alpha * (1f - burst * 0.5f)));
                int rgb = tier >= 3 ? hsv(rnd.nextFloat()) : (rnd.nextBoolean() ? 0xFFD700 : 0xFFF2A0);
                ctx.fill(sx, sy, sx + size, sy + size, (sparkAlpha << 24) | rgb);
            }

            // falling confetti
            if (d(CONFETTI[tier]) > 0) {
                Random cr = new Random(p.start ^ 0x9E3779B9L);
                for (int i = 0; i < d(CONFETTI[tier]); i++) {
                    float fx = (cr.nextFloat() - 0.5f) * W * 0.9f;
                    float delay = cr.nextFloat() * 0.3f;
                    float speed = 0.6f + cr.nextFloat() * 0.8f;
                    float sway = cr.nextFloat() * 6.28f;
                    float hue = cr.nextFloat();
                    float ct = t - delay;
                    if (ct <= 0f) continue;
                    int px = (int) (cx + fx + Math.sin(ct * 8 + sway) * 10);
                    int py = (int) (cy - 60 + ct * speed * H * 1.1f);
                    if (py > H) continue;
                    ctx.fill(px, py, px + 4, py + 3, (alpha << 24) | hsv(hue));
                }
            }

            // gold coins raining down
            if (d(COINS[tier]) > 0) {
                Random kr = new Random(p.start ^ 0x51ED270BL);
                for (int i = 0; i < d(COINS[tier]); i++) {
                    float fx = (kr.nextFloat() - 0.5f) * W;
                    float delay = kr.nextFloat() * 0.4f;
                    float speed = 0.5f + kr.nextFloat() * 0.7f;
                    float ph = kr.nextFloat() * 6.28f;
                    float ct = t - delay;
                    if (ct <= 0f) continue;
                    int px = (int) (cx + fx);
                    int py = (int) (-10 + ct * speed * H * 1.3f);
                    if (py > H) continue;
                    int cwid = 2 + (int) (4 * Math.abs(Math.cos(ct * 12 + ph)));
                    ctx.fill(px - cwid, py, px + cwid, py + 8, (alpha << 24) | 0xFFC800);
                    ctx.fill(px - cwid + 1, py + 1, px + cwid - 1, py + 7, (alpha << 24) | 0xFFE866);
                }
            }

            // stars orbiting the text
            if (tier >= 2) {
                int stars = 6 + tier * 4;
                float rx = tw * scale / 2f + 30f;
                float ry = 5 * scale + 24f;
                for (int i = 0; i < stars; i++) {
                    double a = Math.PI * 2 * i / stars + now / 600.0 * (i % 2 == 0 ? 1 : -1);
                    int sx = (int) (cx + Math.cos(a) * rx);
                    int sy = (int) (y + Math.sin(a) * ry);
                    int sc = (alpha << 24) | (tier >= 3 ? hsv(i * 0.09f + now / 900f) : 0xFFFFFF);
                    ctx.fill(sx - 1, sy - 4, sx + 2, sy + 5, sc);
                    ctx.fill(sx - 4, sy - 1, sx + 5, sy + 2, sc);
                }
            }

            // main text
            ctx.pose().pushMatrix();
            ctx.pose().translate((float) cx, (float) y);
            ctx.pose().scale(scale, scale);
            if (tier >= 2) {
                // glow behind the text
                int ga = Math.max(5, alpha / 3);
                int gc = (ga << 24) | (tier >= 3 ? hsv(now / 600f + 0.5f) : 0xFFAA00);
                centered(ctx, font, main, -2, -4, gc);
                centered(ctx, font, main, 2, -4, gc);
                centered(ctx, font, main, 0, -6, gc);
                centered(ctx, font, main, 0, -2, gc);
            }
            if (tier >= 3) {
                // rainbow, one letter at a time
                float x = -tw / 2f;
                for (int i = 0; i < main.length(); i++) {
                    String ch = String.valueOf(main.charAt(i));
                    int cw = font.width(ch);
                    int color = (alpha << 24) | hsv(now / 700f + i * 0.08f);
                    centered(ctx, font, ch, (int) (x + cw / 2f), -4 + (int) (Math.sin(now / 150.0 + i * 0.6) * 3), color);
                    x += cw;
                }
            } else {
                int rgb = tier == 2 ? 0xFFD700 : 0x55FF55;
                centered(ctx, font, main, 0, -4, (alpha << 24) | rgb);
            }
            ctx.pose().popMatrix();

            // label ("HUGE FLIP!!") and caption
            int nextY = y + (int) (5 * scale) + 12;
            if (tier >= 1) {
                String label = "\u00A7l" + LABELS[tier];
                float ls = Math.min(1.5f + tier * 0.4f, W * 0.9f / Math.max(1, font.width(label)));
                int rgb = tier >= 3 ? hsv(now / 500f) : (tier == 2 ? 0xFFD700 : 0xFFFFFF);
                ctx.pose().pushMatrix();
                ctx.pose().translate((float) cx, (float) nextY);
                ctx.pose().scale(ls, ls);
                centered(ctx, font, label, 0, 0, (alpha << 24) | rgb);
                ctx.pose().popMatrix();
                nextY += (int) (10 * ls) + 6;
            }
            centered(ctx, font, "PROFIT on " + p.item, cx, nextY, (alpha << 24) | 0xFFFFFF);

            slot++;
        }
    }

    private static void centered(GuiGraphicsExtractor g, Font font, String s, int x, int y, int color) {
        g.text(font, Component.literal(s), x - font.width(s) / 2, y, color, true);
    }

    private static float easeOut(float x) {
        return 1f - (1f - x) * (1f - x);
    }

    private static float easeOutBack(float x) {
        float c1 = 1.70158f, c3 = c1 + 1f;
        float a = x - 1f;
        return 1f + c3 * a * a * a + c1 * a * a;
    }

    /** Hue 0..1 (wraps around) to 0xRRGGBB. */
    private static int hsv(float h) {
        h = h - (float) Math.floor(h);
        float s = h * 6f;
        int i = (int) s;
        float f = s - i, q = 1f - f;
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

    static String formatMoney(double v) {
        if (v >= 1_000_000_000) return String.format("%.2fB", v / 1_000_000_000);
        if (v >= 1_000_000) return String.format("%.2fM", v / 1_000_000);
        if (v >= 1_000) return String.format("%.1fK", v / 1_000);
        return String.format("%.0f", v);
    }
}
