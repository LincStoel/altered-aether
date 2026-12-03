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
package com.linc.alteredaether.compat.create.solar;

import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.config.AAServerConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * What Create's goggles show on a solar receiver, read from its master's synced state, laid out like Create's boiler:
 * the mirror field and the lenses linked, then dotted rows for its size, water and heat bars and the steam it makes.
 * The water bar is green for the water piped in and red out to what the lenses' full heat would boil; the heat bar is
 * green for the lenses' full heat and red out to what the water piped in could carry. Both bars count heat levels (a
 * level is the water one heat boils), shrunk to fit {@link #BOILER_MAX} bars, and end in {@link #SPARE_BARS} gray.
 */
public final class SolarGoggles {
    private static final String KEY = "goggles." + AlteredAether.MOD_ID + ".solar.";
    private static final String INDENT = "    ";
    /** A Create boiler's most heat, and the longest bar drawn. */
    public static final int BOILER_MAX = 18;
    /** Gray bars past the end of the water and heat bars. */
    private static final int SPARE_BARS = 2;

    private SolarGoggles() {
    }

    static void add(SolarReceiverBlockEntity here, List<Component> tooltip) {
        SolarReceiverBlockEntity master = here.master();
        // the heat it's putting to work now, in whole levels: none while it has no water
        int level = master != null && master.steamMade() > 0 ? (int) master.heat() : 0;
        tooltip.add(Component.literal(INDENT).append(Component.translatable(KEY + "header", level)));
        if (master == null) {
            line(tooltip, Component.translatable(KEY + "unformed").withStyle(ChatFormatting.GOLD));
            return;
        }
        if (master.fieldY() == SolarReceiverBlockEntity.NO_FIELD) {
            line(tooltip, Component.translatable(KEY + "no_field").withStyle(ChatFormatting.GOLD));
        } else {
            line(tooltip, Component.translatable(KEY + "field", master.fieldY(), master.radius())
                    .withStyle(ChatFormatting.GRAY));
            line(tooltip, Component.translatable(KEY + "mirrors", master.lenses()).withStyle(ChatFormatting.GRAY));
            if (master.radius() == 0) {
                line(tooltip, Component.translatable(KEY + "too_low").withStyle(ChatFormatting.GOLD));
            }
        }
        int width = master.width();
        line(tooltip, label("size").append(Component.literal(width + "x" + master.layers() + "x" + width)
                .withStyle(ChatFormatting.GOLD)));

        // water and heat in heat levels: the water piped in is what it would boil at that heat
        float perHeat = AAServerConfig.get(AAServerConfig.SOLAR_STEAM_PER_HEAT);
        float heat = master.maxHeat();
        float flow = master.waterFlow();
        // full water means the pipes give all it boils, so water isn't what holds it back
        float water = flow < 0 ? heat : flow / perHeat;
        float unit = Math.max(1, Math.max(heat, water) / BOILER_MAX);
        int heatBars = Math.min(BOILER_MAX, Math.round(heat / unit));
        int waterBars = Math.min(BOILER_MAX, Math.round(water / unit));
        line(tooltip, label("water").append(bar(waterBars, heatBars)));
        line(tooltip, label("heat").append(bar(heatBars, waterBars)));
        line(tooltip, label("steam").append(Component.literal(format(master.steamMade()) + " mB/t")
                .withStyle(ChatFormatting.GOLD)));
    }

    /** What the goggles show on a zanite lens: only a warning, when something over it keeps the sunlight off. */
    static boolean addLens(Level level, BlockPos pos, List<Component> tooltip) {
        if (ZaniteLensBlock.underOpenSky(level, pos)) {
            return false;
        }
        tooltip.add(Component.literal(INDENT).append(Component.translatable(KEY + "lens_header")));
        line(tooltip, Component.translatable(KEY + "lens_unlit").withStyle(ChatFormatting.GOLD));
        return true;
    }

    /** A row's label as Create's boiler draws it: gray, padded with dark gray dots so the rows line up. */
    private static MutableComponent label(String row) {
        return Component.translatable(KEY + row).withStyle(ChatFormatting.GRAY)
                .append(Component.translatable(KEY + row + "_dots").withStyle(ChatFormatting.DARK_GRAY));
    }

    /** Green out to {@code own}, red on out to {@code other} if it's further, then the spare gray bars. */
    private static MutableComponent bar(int own, int other) {
        return Component.empty()
                .append(bars(own, ChatFormatting.GREEN))
                .append(bars(other - own, ChatFormatting.RED))
                .append(bars(SPARE_BARS, ChatFormatting.DARK_GRAY));
    }

    private static void line(List<Component> tooltip, Component text) {
        tooltip.add(Component.literal(INDENT).append(text));
    }

    private static MutableComponent bars(int count, ChatFormatting colour) {
        return Component.literal("|".repeat(Math.max(0, count))).withStyle(colour);
    }

    private static String format(float value) {
        return value == Math.floor(value) ? Integer.toString((int) value) : String.format(Locale.ROOT, "%.1f", value);
    }

    public static void language(Map<String, String> lang) {
        lang.put(KEY + "header", "Solar Receiver Status: Lvl %s");
        lang.put(KEY + "unformed", "Not yet joined into a receiver");
        lang.put(KEY + "no_field", "No zanite lenses nearby");
        lang.put(KEY + "field", "Mirror field at Y %s, lenses up to %s blocks away");
        lang.put(KEY + "mirrors", "Linked lenses: %s");
        lang.put(KEY + "lens_header", "Zanite Lens:");
        lang.put(KEY + "lens_unlit", "Lens unreachable by sunlight");
        lang.put(KEY + "too_low", "The receiver must stand above its mirror field");
        // dots as Create's boiler pads its rows, to the same width in the default font
        lang.put(KEY + "size", "Size");
        lang.put(KEY + "size_dots", "....... ");
        lang.put(KEY + "water", "Water");
        lang.put(KEY + "water_dots", "... ");
        lang.put(KEY + "heat", "Heat");
        lang.put(KEY + "heat_dots", "...... ");
        lang.put(KEY + "steam", "Steam");
        lang.put(KEY + "steam_dots", "... ");
    }
}
