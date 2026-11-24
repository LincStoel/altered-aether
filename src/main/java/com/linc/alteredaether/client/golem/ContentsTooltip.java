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

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * What a chest holds, drawn in a tooltip as a bundle's (and so a shulker box's, with Integrated UI) contents are: each
 * kind of item in its own slot, nine to a row, with how many there are in short (1.2k).
 */
public record ContentsTooltip(List<ItemStack> items) implements TooltipComponent {
    /** The most kinds drawn: five rows. */
    static final int MAX = 45;

    /** The client side: the grid. */
    public static final class Client implements ClientTooltipComponent {
        private static final ResourceLocation BACKGROUND = ResourceLocation.withDefaultNamespace("container/bundle/background");
        private static final ResourceLocation SLOT = ResourceLocation.withDefaultNamespace("container/bundle/slot");
        private static final int COLUMNS = 9, CELL_W = 18, CELL_H = 20;

        private final List<ItemStack> items;

        public Client(ContentsTooltip tooltip) {
            this.items = tooltip.items();
        }

        private int columns() {
            return Math.max(1, Math.min(COLUMNS, items.size()));
        }

        private int rows() {
            return (items.size() + columns() - 1) / columns();
        }

        @Override
        public int getHeight() {
            return rows() * CELL_H + 2 + 4;
        }

        @Override
        public int getWidth(Font font) {
            return columns() * CELL_W + 2;
        }

        @Override
        public void renderImage(Font font, int x, int y, GuiGraphics graphics) {
            graphics.blitSprite(BACKGROUND, x, y, getWidth(font), rows() * CELL_H + 2);
            for (int i = 0; i < items.size(); i++) {
                int cx = x + i % columns() * CELL_W + 1;
                int cy = y + i / columns() * CELL_H + 1;
                graphics.blitSprite(SLOT, cx, cy, 0, CELL_W, CELL_H);
                ItemStack stack = items.get(i);
                graphics.renderItem(stack, cx + 1, cy + 1, i);
                graphics.renderItemDecorations(font, stack, cx + 1, cy + 1,
                        stack.getCount() > 1 ? GolemNetworkScreen.count(stack.getCount()) : null);
            }
        }
    }
}
