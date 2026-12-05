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
import com.linc.alteredaether.compat.CreateCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.io.File;
import java.lang.reflect.Method;

/**
 * Shoots chosen Ponder scenes of one item closely as they play, in a running client with Create: with the system
 * property {@code altered_aether.scene_tour} set (the client run's {@code -PaaSceneTour=<label>}), it quick-plays the
 * world "tour", opens the Ponder of {@code altered_aether.scene_tour_item} (the client run's {@code -PaaSceneTourItem},
 * default aether_jar), steps to each scene numbered in {@code altered_aether.scene_tour_scenes} (from 0,
 * comma-separated; {@code -PaaSceneTourScenes}) and shoots {@code screenshots/scenes_<label>/<scene>_<tick>.png} every
 * {@code altered_aether.scene_tour_every} ticks ({@code -PaaSceneTourEvery}, default 20) for
 * {@code altered_aether.scene_tour_ticks} ticks a scene ({@code -PaaSceneTourTicks}, default 1000). Then it quits.
 * {@link PonderTour} plays only each item's first scene.
 */
@EventBusSubscriber(modid = AlteredAether.MOD_ID, value = Dist.CLIENT)
public final class SceneTour {
    private static final String LABEL = System.getProperty("altered_aether.scene_tour", "");
    private static final String ITEM = System.getProperty("altered_aether.scene_tour_item", "aether_jar");
    private static final String[] SCENES = System.getProperty("altered_aether.scene_tour_scenes", "0").split(",");
    private static final int EVERY = Integer.getInteger("altered_aether.scene_tour_every", 20);
    private static final int TICKS = Integer.getInteger("altered_aether.scene_tour_ticks", 1000);

    private static int scene = -1, ticks, settled;

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (LABEL.isBlank() || !ModList.get().isLoaded(CreateCompat.MOD)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || scene >= SCENES.length) {
            return;
        }
        if (scene < 0) {
            settled = mc.levelRenderer.hasRenderedAllSections() ? settled + 1 : 0;
            if (settled >= 60) {
                open(mc, 0);
            }
            return;
        }
        ticks++;
        if (ticks % EVERY == 0) {
            String dir = "scenes_" + LABEL;
            new File(mc.gameDirectory, "screenshots/" + dir).mkdirs();
            Screenshot.grab(mc.gameDirectory, String.format("%s/%s_%04d.png", dir, SCENES[scene].trim(), ticks),
                    mc.getMainRenderTarget(), message -> { });
        }
        if (ticks >= TICKS) {
            open(mc, scene + 1);
        }
    }

    private static void open(Minecraft mc, int next) {
        scene = next;
        ticks = 0;
        if (scene >= SCENES.length) {
            AlteredAether.LOGGER.info("Scene tour: done");
            mc.stop();
            return;
        }
        int index = Integer.parseInt(SCENES[scene].trim());
        AlteredAether.LOGGER.info("Scene tour: {} scene {}", ITEM, index);
        Create.open(new ItemStack(BuiltInRegistries.ITEM.get(AlteredAether.id(ITEM.trim()))), index);
    }

    /** Ponder's classes, kept out of SceneTour so runs without Create (the data run) can load the subscriber. */
    private static final class Create {
        static void open(ItemStack stack, int index) {
            var ui = net.createmod.ponder.foundation.ui.PonderUI.of(stack);
            net.createmod.catnip.gui.ScreenOpener.open(ui);
            try {
                // PonderUI.scroll is protected: each call begins the next scene
                Method scroll = net.createmod.ponder.foundation.ui.PonderUI.class.getDeclaredMethod("scroll",
                        boolean.class);
                scroll.setAccessible(true);
                for (int i = 0; i < index; i++) {
                    scroll.invoke(ui, true);
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    private SceneTour() {
    }
}
