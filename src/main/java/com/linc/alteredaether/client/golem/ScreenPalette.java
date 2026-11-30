/*
 * Altered Aether
 * Copyright (C) 2026 Linc Stoel
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public
 * License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later
 * version.
 *
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program. If not, see
 * <https://www.gnu.org/licenses/>.
 */
package com.linc.alteredaether.client.golem;

import java.util.function.IntPredicate;

/**
 * The golem screens' colours worked out from a network's dye colour, and the contrast sums that keep their text
 * readable on every dye (WCAG relative luminance and contrast ratio; 4.5:1 for text, 3:1 for bars). Plain {@code int}
 * RGB, no Minecraft classes, so it can be tested on its own.
 *
 * @param tint        the window's tint (it multiplies the grey window sprite)
 * @param window      the window as drawn: its sprite's grey times the tint
 * @param slotTint    a card's or tile's face, lighter than the window
 * @param text        labels on the window
 * @param cardText    a card's first line
 * @param cardDim     a card's second line: its first line's colour faded as far into the card as 4.5:1 allows
 * @param barFill     a card's fill bar, the full part
 * @param barTrack    a card's fill bar, the empty part
 * @param slotSprite  the tint for the grid's slot sprite (its 8B face): the window's tint, darkened until the face
 *                    stands off the window at {@link #SLOT_ON_WINDOW}, as vanilla's slots do
 * @param buttonTint  the tint for a small button's base (its C6 face): the card face, lightened until the faintest
 *                    icon grey ({@link #ICON_FAINTEST}) reads on it at 3:1
 * @param field       the search field as drawn, sunk into the window
 * @param fieldHint   the search field's hint text: white faded into the field as far as 4.5:1 allows
 */
public record ScreenPalette(int tint, int window, int slotTint, int text, int cardText, int cardDim, int barFill,
                            int barTrack, int slotSprite, int buttonTint, int field, int fieldHint) {
    /** The grey of the window sprite, which the tint multiplies. */
    static final int WINDOW_GREY = 0xC6;
    /** Text greys: the usual dark and light, and how far each may go to reach 4.5:1 on a mid-toned surface. */
    static final int DARK = 0x202020, DARKEST = 0x000000, LIGHT = 0xF0F0F0, LIGHTEST = 0xFFFFFF;
    /** The least contrast text is allowed against what it is drawn on. */
    static final double TEXT = 4.5;
    /** How far a bar's empty track stands from the card: faint, so the full part (text-dark) is what reads. */
    static final double TRACK = 1.4;
    /** The slot sprite's face grey, and how far it stands off the window (vanilla's: 1.99:1). */
    static final int SLOT_FACE = 0x8B8B8B;
    static final double SLOT_ON_WINDOW = 1.9;
    /** The button sprite's face grey, the faintest grey any icon on it uses, and the contrast that icon needs. */
    static final int BUTTON_FACE = 0xC6C6C6, ICON_FAINTEST = 0x4B4B4B;
    static final double ICON = 3.0;
    /** The search field's grey, which the tint multiplies. */
    static final int FIELD_GREY = 0x6E6E6E;

    public static ScreenPalette of(int dye) {
        int tint = mix(dye, 0xB4B4B4, 0.62F);
        int slotTint = mix(dye, 0xE6E6E6, 0.70F);
        int window = multiply(WINDOW_GREY << 16 | WINDOW_GREY << 8 | WINDOW_GREY, tint);
        int cardText = readable(slotTint);
        int slotSprite = until(tint, 0x000000, t -> ratio(multiply(SLOT_FACE, t), window) >= SLOT_ON_WINDOW);
        int buttonTint = until(slotTint, 0xFFFFFF, t -> ratio(multiply(BUTTON_FACE, t), ICON_FAINTEST) >= ICON);
        int field = multiply(FIELD_GREY, tint);
        return new ScreenPalette(tint, window, slotTint, readable(window), cardText, fade(cardText, slotTint, TEXT),
                cardText, fade(cardText, slotTint, TRACK), slotSprite, buttonTint, field, fade(LIGHTEST, field, TEXT));
    }

    /** The first of {@code from} blended towards {@code to} in hundredths that {@code good} accepts, else {@code to}. */
    private static int until(int from, int to, IntPredicate good) {
        for (int i = 0; i <= 100; i++) {
            int candidate = blend(from, to, i / 100F);
            if (good.test(candidate)) {
                return candidate;
            }
        }
        return to;
    }

    /**
     * Text for {@code background}: dark or light, whichever stands out more; a dark that still falls short of 4.5:1 is
     * taken darker, as far as {@link #DARKEST}.
     */
    static int readable(int background) {
        // pure, and asked every frame for some cards: worked out once per background (render thread only)
        return READABLE.computeIfAbsent(background, ScreenPalette::pickReadable);
    }

    private static final java.util.Map<Integer, Integer> READABLE = new java.util.HashMap<>();

    private static int pickReadable(int background) {
        boolean preferLight = ratio(LIGHT, background) > ratio(DARK, background);
        int dark = toward(DARK, DARKEST, background);
        int light = toward(LIGHT, LIGHTEST, background);
        boolean darkReads = ratio(dark, background) >= TEXT, lightReads = ratio(light, background) >= TEXT;
        if (darkReads && lightReads) {
            return preferLight ? light : dark;
        }
        if (darkReads || lightReads) {
            return darkReads ? dark : light;
        }
        return ratio(light, background) > ratio(dark, background) ? light : dark;
    }

    /** The first grey from {@code from} towards {@code to} that reads at 4.5:1 on {@code background}, else {@code to}. */
    private static int toward(int from, int to, int background) {
        int start = from & 0xFF, end = to & 0xFF, step = end > start ? 1 : -1;
        for (int grey = start; grey != end + step; grey += step) {
            int candidate = grey << 16 | grey << 8 | grey;
            if (ratio(candidate, background) >= TEXT) {
                return candidate;
            }
        }
        return to;
    }

    /** {@code text} faded towards {@code background} as far as it can go and keep {@code min} contrast. */
    static int fade(int text, int background, double min) {
        float low = 0, high = 1;
        for (int i = 0; i < 16; i++) {
            float mid = (low + high) / 2;
            if (ratio(blend(text, background, mid), background) >= min) {
                low = mid;
            } else {
                high = mid;
            }
        }
        return blend(text, background, low);
    }

    /** The WCAG contrast ratio of two colours, 1 to 21. */
    public static double ratio(int a, int b) {
        double la = luminance(a), lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    /** WCAG relative luminance, 0 to 1. */
    static double luminance(int rgb) {
        return 0.2126 * channel(rgb >> 16 & 0xFF) + 0.7152 * channel(rgb >> 8 & 0xFF) + 0.0722 * channel(rgb & 0xFF);
    }

    private static double channel(int value) {
        double v = value / 255.0;
        return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }

    /** {@code from} taken {@code amount} of the way to {@code to}. */
    static int blend(int from, int to, float amount) {
        int r = Math.round((from >> 16 & 0xFF) + amount * ((to >> 16 & 0xFF) - (from >> 16 & 0xFF)));
        int g = Math.round((from >> 8 & 0xFF) + amount * ((to >> 8 & 0xFF) - (from >> 8 & 0xFF)));
        int b = Math.round((from & 0xFF) + amount * ((to & 0xFF) - (from & 0xFF)));
        return r << 16 | g << 8 | b;
    }

    /** {@code color} mixed into {@code grey} by {@code amount} of the grey (truncating, as the screens always have). */
    static int mix(int color, int grey, float amount) {
        int r = (int) ((color >> 16 & 0xFF) + amount * ((grey >> 16 & 0xFF) - (color >> 16 & 0xFF)));
        int g = (int) ((color >> 8 & 0xFF) + amount * ((grey >> 8 & 0xFF) - (color >> 8 & 0xFF)));
        int b = (int) ((color & 0xFF) + amount * ((grey & 0xFF) - (color & 0xFF)));
        return r << 16 | g << 8 | b;
    }

    static int multiply(int a, int b) {
        int r = (a >> 16 & 0xFF) * (b >> 16 & 0xFF) / 255;
        int g = (a >> 8 & 0xFF) * (b >> 8 & 0xFF) / 255;
        int bl = (a & 0xFF) * (b & 0xFF) / 255;
        return r << 16 | g << 8 | bl;
    }
}
