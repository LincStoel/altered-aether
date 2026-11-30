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
package com.linc.alteredaether.debug;

import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.registry.AARegistries;
import net.minecraft.world.item.CreativeModeTab.TabVisibility;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

/**
 * For {@link TabCheck}'s {@code hostile} label: another mod's changes to the tabs, made before the mod's own listener
 * runs. Glow berries are gone from Natural Blocks and from Food & Drinks' search list only, the soul campfire is gone,
 * and the whale whistle and gleamberries are already listed.
 *
 * <p>It is its own class because the tabs are built on a dedicated server too (a GameTest run rebuilds them), and
 * TabCheck is full of client classes that a server can't load.
 */
@EventBusSubscriber(modid = AlteredAether.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class TabCheckHostile {
    private static final boolean ON = "hostile".equals(System.getProperty("altered_aether.tab_check", ""));

    private TabCheckHostile() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (!ON) {
            return;
        }
        var key = event.getTabKey();
        if (key.equals(CreativeModeTabs.NATURAL_BLOCKS)) {
            event.remove(new ItemStack(Items.GLOW_BERRIES), TabVisibility.PARENT_AND_SEARCH_TABS);
            event.accept(AARegistries.GLEAMBERRIES.get());
        }
        if (key.equals(CreativeModeTabs.FOOD_AND_DRINKS)) {
            event.remove(new ItemStack(Items.GLOW_BERRIES), TabVisibility.SEARCH_TAB_ONLY);
        }
        if (key.equals(CreativeModeTabs.FUNCTIONAL_BLOCKS)) {
            event.remove(new ItemStack(Items.SOUL_CAMPFIRE), TabVisibility.PARENT_AND_SEARCH_TABS);
        }
        if (key.equals(CreativeModeTabs.TOOLS_AND_UTILITIES)) {
            event.accept(AARegistries.WHALE_WHISTLE.get());
        }
    }
}
