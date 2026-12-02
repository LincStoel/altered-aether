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
package com.linc.alteredaether.block;

import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.registry.AARegistries;
import com.linc.alteredaether.registry.TabInserts;
import com.aetherteam.aether.block.AetherBlocks;
import com.aetherteam.aether.item.AetherCreativeTabs;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;

/** Mod-bus events for our blocks. */
@EventBusSubscriber(modid = AlteredAether.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class AABlockEvents {
    /** The campfire block entity cooks and smokes, so ours simply shares it. */
    @SubscribeEvent
    public static void onAddBlocks(BlockEntityTypeAddBlocksEvent event) {
        event.modify(BlockEntityType.CAMPFIRE, AARegistries.AMBROSIUM_CAMPFIRE.get());
    }

    /**
     * The campfire right after the soul campfire, gleamberries after glow berries wherever those are listed, and the
     * squall's and gravitite golem's spawn eggs with the others, and the whale whistle and storage pebble among the tools,
     * all through {@link TabInserts}, which another mod changing these tabs can't trip up.
     */
    @SubscribeEvent
    public static void onCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(CreativeModeTabs.FUNCTIONAL_BLOCKS)) {
            TabInserts.after(event, Items.SOUL_CAMPFIRE, AARegistries.AMBROSIUM_CAMPFIRE_ITEM.get());
        }
        if (event.getTabKey().equals(CreativeModeTabs.FOOD_AND_DRINKS) || event.getTabKey().equals(CreativeModeTabs.NATURAL_BLOCKS)) {
            TabInserts.after(event, Items.GLOW_BERRIES, AARegistries.GLEAMBERRIES.get());
        }
        if (event.getTabKey().equals(CreativeModeTabs.TOOLS_AND_UTILITIES)) {
            TabInserts.add(event, AARegistries.WHALE_WHISTLE.get());
            TabInserts.add(event, AARegistries.STORAGE_PEBBLE.get());
            TabInserts.add(event, AARegistries.GOLEM_TABLET_ITEM.get());
        }
        if (event.getTabKey().equals(CreativeModeTabs.SPAWN_EGGS)) {
            TabInserts.add(event, AARegistries.SQUALL_SPAWN_EGG.get());
            TabInserts.add(event, AARegistries.GRAVITITE_GOLEM_SPAWN_EGG.get());
        }
        stones(event);
    }

    /** The new stones follow holystone: the natural stone among the Aether's natural blocks, every block among its building blocks. */
    private static void stones(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(AetherCreativeTabs.AETHER_NATURAL_BLOCKS.getKey())) {
            ItemLike after = AetherBlocks.MOSSY_HOLYSTONE.get();
            for (StoneSet stone : StoneSet.ALL) {
                after = TabInserts.after(event, after, stone.natural.block().get());
            }
        }
        if (event.getTabKey().equals(AetherCreativeTabs.AETHER_BUILDING_BLOCKS.getKey())) {
            // the zanite glass follows the Aether's own quicksoil glass
            ItemLike glass = TabInserts.after(event, AetherBlocks.QUICKSOIL_GLASS_PANE.get(),
                    AARegistries.ZANITE_CRYSTAL_GLASS_ITEM.get());
            TabInserts.after(event, glass, AARegistries.ZANITE_CRYSTAL_GLASS_PANE_ITEM.get());
            ItemLike after = AetherBlocks.HOLYSTONE_BRICK_WALL.get();
            for (StoneSet stone : StoneSet.ALL) {
                for (DeferredBlock<? extends Block> block : stone.blocks()) {
                    after = TabInserts.after(event, after, block.get());
                }
            }
        }
    }

    private AABlockEvents() {
    }
}
