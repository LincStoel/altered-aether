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
import com.linc.alteredaether.config.AACommonConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * What Create's goggles show on a solar receiver, read from its master's synced state. Its size and the heat it can
 * carry always; once a lens is near, the field's height, the farthest a lens may stand, and the lenses counted; then the
 * heat at full sun as Create's boiler heat bar (filled to 18, a boiler's most) with how many full boilers that is, and
 * the steam it makes now.
 */
public final class SolarGoggles {
    private static final String KEY = "goggles." + AlteredAether.MOD_ID + ".solar.";
    private static final String INDENT = "    ";
    /** A Create boiler's most heat. */
    public static final int BOILER_MAX = 18;

    private SolarGoggles() {
    }

    static void add(SolarReceiverBlockEntity here, List<Component> tooltip) {
        tooltip.add(Component.literal(INDENT).append(Component.translatable(KEY + "header")));
        SolarReceiverBlockEntity master = here.master();
        if (master == null) {
            line(tooltip, Component.translatable(KEY + "unformed").withStyle(ChatFormatting.GOLD));
            return;
        }
        int width = master.width();
        int cap = master.blocks() * AACommonConfig.SOLAR_HEAT_PER_CASING.get();
        line(tooltip, Component.translatable(KEY + "size", width, width, master.layers(), cap)
                .withStyle(ChatFormatting.GRAY));
        if (master.fieldY() == SolarReceiverBlockEntity.NO_FIELD) {
            line(tooltip, Component.translatable(KEY + "no_field").withStyle(ChatFormatting.GOLD));
            return;
        }
        line(tooltip, Component.translatable(KEY + "field", master.fieldY(), master.radius())
                .withStyle(ChatFormatting.GRAY));
        line(tooltip, Component.translatable(KEY + "mirrors", master.lenses()).withStyle(ChatFormatting.GRAY));
        if (master.radius() == 0) {
            line(tooltip, Component.translatable(KEY + "too_low").withStyle(ChatFormatting.GOLD));
        }

        // the heat at full sun, as the boiler draws it: bright for what the sun gives now, dark for the rest
        float max = master.maxHeat();
        int maxBars = Math.min(BOILER_MAX, (int) max);
        int nowBars = Math.min(maxBars, (int) master.heat());
        MutableComponent bar = Component.translatable(KEY + "heat").withStyle(ChatFormatting.GRAY).append(" ")
                .append(bars(nowBars, ChatFormatting.GREEN))
                .append(bars(maxBars - nowBars, ChatFormatting.DARK_GREEN))
                .append(bars(BOILER_MAX - maxBars, ChatFormatting.DARK_GRAY));
        line(tooltip, bar);
        line(tooltip, boilers((int) max).withStyle(ChatFormatting.GRAY));

        float sun = master.sun();
        if (sun < 0.999F) {
            line(tooltip, Component.translatable(KEY + "sun", Math.round(sun * 100)).withStyle(ChatFormatting.GRAY));
        }
        line(tooltip, Component.translatable(KEY + "steam", format(master.steamRate()))
                .withStyle(ChatFormatting.AQUA));
        if (master.dry() && master.heat() > 0) {
            line(tooltip, Component.translatable(KEY + "dry").withStyle(ChatFormatting.GOLD));
        }
    }

    /** "Heat 41: enough for 2 full boilers + 5", worded for none, some, and an exact number. */
    public static MutableComponent boilers(int heat) {
        int full = heat / BOILER_MAX;
        int rest = heat % BOILER_MAX;
        if (full == 0) {
            return Component.translatable(KEY + "boilers.none", heat);
        }
        String plural = full == 1 ? "one" : "many";
        if (rest == 0) {
            return Component.translatable(KEY + "boilers.exact." + plural, heat, full);
        }
        return Component.translatable(KEY + "boilers.more." + plural, heat, full, rest);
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
        lang.put(KEY + "header", "Solar Receiver:");
        lang.put(KEY + "unformed", "Not in a receiver: stand casings on a full layer of controllers");
        lang.put(KEY + "size", "Size %sx%sx%s, carries up to %s heat");
        lang.put(KEY + "no_field", "No zanite lenses nearby");
        lang.put(KEY + "field", "Mirror field at Y %s, lenses up to %s blocks out");
        lang.put(KEY + "mirrors", "Lenses counted: %s");
        lang.put(KEY + "too_low", "The receiver must stand above its mirror field");
        lang.put(KEY + "heat", "Max heat:");
        lang.put(KEY + "boilers.none", "Heat %s: not yet a full boiler");
        lang.put(KEY + "boilers.exact.one", "Heat %s: enough for %s full boiler");
        lang.put(KEY + "boilers.exact.many", "Heat %s: enough for %s full boilers");
        lang.put(KEY + "boilers.more.one", "Heat %s: enough for %s full boiler + %s");
        lang.put(KEY + "boilers.more.many", "Heat %s: enough for %s full boilers + %s");
        lang.put(KEY + "sun", "Sunlight: %s%%");
        lang.put(KEY + "steam", "Steam: %s mB/t");
        lang.put(KEY + "dry", "Out of water: pipe water in");
    }
}
