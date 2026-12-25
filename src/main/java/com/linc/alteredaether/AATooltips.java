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
package com.linc.alteredaether;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.List;

/** What an item does, on its tooltip: {@code tooltip.altered_aether.<name>}, a line for each line of the translation. */
public final class AATooltips {
    public static void add(List<Component> tooltip, String name, Object... args) {
        // a tooltip draws a line break inside a component as a missing character, so each line is its own component
        Component.translatable("tooltip." + AlteredAether.MOD_ID + "." + name, args).getString().lines()
                .forEach(line -> tooltip.add(Component.literal(line).withStyle(ChatFormatting.GRAY)));
    }

    private AATooltips() {
    }
}
