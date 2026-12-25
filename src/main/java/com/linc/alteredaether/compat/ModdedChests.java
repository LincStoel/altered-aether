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
package com.linc.alteredaether.compat;

import com.linc.alteredaether.AlteredAether;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

import java.util.Set;

/**
 * Gives the Aether add-ons' wooden chests the item handler they forget to register: Ascended Quark's (skyroot, and
 * Deep Aether's roseroot, yagroot, cruderoot, conberry and sunroot) and Beyond Parity's skyroot, plain and trapped.
 * NeoForge registers one for vanilla's two chests only, and without it a golem can't tell that the block holds
 * anything.
 *
 * <p>Only these mods' chests, not every chest that lacks one: Lootr's lack it on purpose, as their loot is each
 * player's own.
 */
@EventBusSubscriber(modid = AlteredAether.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class ModdedChests {
    private static final Set<String> MODS = Set.of("ascended_quark", "aether_beyond_parity");

    /** Last, so that a version of either mod that registers its own keeps it. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void register(RegisterCapabilitiesEvent event) {
        for (Block block : BuiltInRegistries.BLOCK) {
            if (block instanceof ChestBlock chest && MODS.contains(BuiltInRegistries.BLOCK.getKey(block).getNamespace())
                    && !event.isBlockRegistered(Capabilities.ItemHandler.BLOCK, block)) {
                event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, be, side) -> {
                    // both halves of a double chest, and with a block on top too, as vanilla's
                    Container container = ChestBlock.getContainer(chest, state, level, pos, true);
                    return container == null ? null : new InvWrapper(container);
                }, block);
            }
        }
    }

    private ModdedChests() {
    }
}
