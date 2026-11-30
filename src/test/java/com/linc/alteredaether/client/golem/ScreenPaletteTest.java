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

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The golem screens stay readable in every dye colour. */
class ScreenPaletteTest {
    /** Each dye's texture colour (DyeColor.getTextureDiffuseColor in 1.21.1). */
    private static final Map<String, Integer> DYES = new LinkedHashMap<>();

    static {
        DYES.put("white", 0xF9FFFE);
        DYES.put("orange", 0xF9801D);
        DYES.put("magenta", 0xC74EBD);
        DYES.put("light_blue", 0x3AB3DA);
        DYES.put("yellow", 0xFED83D);
        DYES.put("lime", 0x80C71F);
        DYES.put("pink", 0xF38BAA);
        DYES.put("gray", 0x474F52);
        DYES.put("light_gray", 0x9D9D97);
        DYES.put("cyan", 0x169C9C);
        DYES.put("purple", 0x8932B8);
        DYES.put("blue", 0x3C44AA);
        DYES.put("brown", 0x835432);
        DYES.put("green", 0x5E7C16);
        DYES.put("red", 0xB02E26);
        DYES.put("black", 0x1D1D21);
    }

    @Test
    void textReadsOnEveryDye() {
        DYES.forEach((name, dye) -> {
            ScreenPalette p = ScreenPalette.of(dye);
            assertAtLeast(name + " window labels", p.text(), p.window(), 4.5);
            assertAtLeast(name + " card text", p.cardText(), p.slotTint(), 6.0);
            assertAtLeast(name + " card second line", p.cardDim(), p.slotTint(), 4.5);
        });
    }

    @Test
    void barReadsOnEveryDye() {
        DYES.forEach((name, dye) -> {
            ScreenPalette p = ScreenPalette.of(dye);
            assertAtLeast(name + " bar fill on its track", p.barFill(), p.barTrack(), 3.0);
            assertAtLeast(name + " bar track on the card", p.barTrack(), p.slotTint(), 1.3);
        });
    }

    @Test
    void cardsStandOffTheWindow() {
        DYES.forEach((name, dye) -> assertAtLeast(name + " card on window", ScreenPalette.of(dye).slotTint(),
                ScreenPalette.of(dye).window(), 1.9));
    }

    @Test
    void slotsStandOffTheWindow() {
        DYES.forEach((name, dye) -> {
            ScreenPalette p = ScreenPalette.of(dye);
            int face = ScreenPalette.multiply(ScreenPalette.SLOT_FACE, p.slotSprite());
            assertAtLeast(name + " slot face on window", face, p.window(), 1.9);
            assertAtLeast(name + " count on slot face", 0xFFFFFF, face, 4.5);
        });
    }

    @Test
    void searchHintReads() {
        DYES.forEach((name, dye) -> {
            ScreenPalette p = ScreenPalette.of(dye);
            assertAtLeast(name + " search hint", p.fieldHint(), p.field(), 4.5);
        });
    }

    @Test
    void buttonIconsRead() {
        DYES.forEach((name, dye) -> {
            int base = ScreenPalette.multiply(ScreenPalette.BUTTON_FACE, ScreenPalette.of(dye).buttonTint());
            assertAtLeast(name + " icon on button", 0x404040, base, 3.0);
            assertAtLeast(name + " faintest icon grey on button", 0x4B4B4B, base, 3.0);
        });
    }

    @Test
    void secondLineIsFadedWhereThereIsRoom() {
        ScreenPalette white = ScreenPalette.of(0xF9FFFE);
        assertTrue(white.cardDim() != white.cardText(), "white has room to fade the second line");
    }

    @Test
    void contrastRatioMatchesWcag() {
        assertEquals(21.0, ScreenPalette.ratio(0x000000, 0xFFFFFF), 0.01);
        assertEquals(1.0, ScreenPalette.ratio(0x777777, 0x777777), 0.0001);
        assertEquals(4.48, ScreenPalette.ratio(0x777777, 0xFFFFFF), 0.01);
    }

    private static void assertAtLeast(String what, int a, int b, double min) {
        double ratio = ScreenPalette.ratio(a, b);
        assertTrue(ratio >= min, String.format("%s: %06X on %06X is %.2f:1, want %.1f", what, a, b, ratio, min));
    }
}
