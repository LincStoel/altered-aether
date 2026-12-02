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

import com.linc.alteredaether.compat.CreateCompat;
import com.linc.alteredaether.compat.CreateFunnels;
import com.mojang.datafixers.util.Either;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

import java.util.ArrayList;
import java.util.List;

/**
 * What a chest's pin lets through, under the "Holds only" line of a tooltip: a Create list filter's items in a grid, as
 * a shulker box's contents show, and an attribute filter's (or a blacklist's) lines as Create's own tooltip lists them.
 * A plain item pin needs nothing more than its name.
 */
public final class PinTooltip {
    private PinTooltip() {
    }

    /** The elements to add after the pin's line; none for a plain item. */
    public static List<Either<FormattedText, TooltipComponent>> of(ItemStack pin) {
        List<Either<FormattedText, TooltipComponent>> out = new ArrayList<>();
        if (pin.isEmpty() || !ModList.get().isLoaded(CreateCompat.MOD) || !CreateFunnels.isFilter(pin)) {
            return out;
        }
        if (CreateFunnels.namesItems(pin)) {
            List<ItemStack> listed = new ArrayList<>();
            for (ItemStack stack : CreateFunnels.listed(pin)) {
                if (listed.size() < ContentsTooltip.MAX) {
                    listed.add(stack.copyWithCount(1));
                }
            }
            if (!listed.isEmpty()) {
                out.add(Either.right(new ContentsTooltip(listed)));
                return out;
            }
        }
        for (Component line : CreateFunnels.summary(pin)) {
            out.add(Either.left(line.copy().withStyle(line.getStyle().getColor() == null
                    ? line.getStyle().withColor(ChatFormatting.GRAY) : line.getStyle())));
        }
        return out;
    }

    /** {@code lines} as tooltip elements. */
    public static List<Either<FormattedText, TooltipComponent>> lines(List<Component> lines) {
        List<Either<FormattedText, TooltipComponent>> out = new ArrayList<>(lines.size());
        lines.forEach(line -> out.add(Either.left(line)));
        return out;
    }
}
