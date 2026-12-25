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

/**
 * Shoots Ponder scenes as they play, in a running client with Create: with the system property
 * {@code altered_aether.ponder_tour} set (the client run's {@code -PaaPonderTour=<label>}), it quick-plays the world
 * "tour", opens the Ponder of each item in {@code altered_aether.ponder_items} (our ids, comma-separated; the client
 * run's {@code -PaaPonderItems}) and shoots {@code screenshots/ponder_<label>/<item>_NN.png} every
 * {@value #EVERY} ticks for {@code altered_aether.ponder_shots} shots each. Then it quits. With
 * {@code altered_aether.ponder_keyframes} (the client run's {@code -PaaPonderKeyframes=true}) it jumps through every scene
 * of each item instead, shooting {@code <scene>_<keyframe>.png} once each keyframe's bubble is up.
 */
@EventBusSubscriber(modid = AlteredAether.MOD_ID, value = Dist.CLIENT)
public final class PonderTour {
    private static final String LABEL = System.getProperty("altered_aether.ponder_tour", "");
    private static final String[] ITEMS = System.getProperty("altered_aether.ponder_items",
            "essence_capstone,essence_plinth").split(",");
    private static final int SHOTS = Integer.getInteger("altered_aether.ponder_shots", 24);
    private static final int EVERY = 80;

    private static final boolean KEYFRAMES = Boolean.getBoolean("altered_aether.ponder_keyframes");

    private static int item = -1, ticks, settled;

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (LABEL.isBlank() || !ModList.get().isLoaded(CreateCompat.MOD)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || item >= ITEMS.length) {
            return;
        }
        if (item < 0) {
            settled = mc.levelRenderer.hasRenderedAllSections() ? settled + 1 : 0;
            if (settled >= 60) {
                open(mc, 0);
            }
            return;
        }
        ticks++;
        if (KEYFRAMES) {
            if (!Create.keyframes(mc, ticks)) {
                open(mc, item + 1);
            }
            return;
        }
        if (ticks % EVERY != 0) {
            return;
        }
        int shot = ticks / EVERY;
        String dir = "ponder_" + LABEL;
        new File(mc.gameDirectory, "screenshots/" + dir).mkdirs();
        Screenshot.grab(mc.gameDirectory, String.format("%s/%s_%02d.png", dir, ITEMS[item], shot),
                mc.getMainRenderTarget(), message -> AlteredAether.LOGGER.info("Ponder tour: {}", message.getString()));
        if (shot >= SHOTS) {
            open(mc, item + 1);
        }
    }

    private static void open(Minecraft mc, int next) {
        item = next;
        ticks = 0;
        if (item >= ITEMS.length) {
            AlteredAether.LOGGER.info("Ponder tour: done");
            mc.stop();
            return;
        }
        AlteredAether.LOGGER.info("Ponder tour: {}", ITEMS[item]);
        Create.open(new ItemStack(BuiltInRegistries.ITEM.get(AlteredAether.id(ITEMS[item].trim()))));
    }

    /** Ponder's classes, kept out of PonderTour so runs without Create (the data run) can load the subscriber. */
    private static final class Create {
        static void open(ItemStack stack) {
            net.createmod.catnip.gui.ScreenOpener.open(net.createmod.ponder.foundation.ui.PonderUI.of(stack));
            keyframe = 0;
            from = 0;
        }

        /** Ticks for a scene to slide in; into a keyframe's beat to shoot; and for the picture to settle after a jump. */
        private static final int SLIDE = 30, INTO = 35, SETTLE = 6;
        /** Scenes shot already: some items share them. */
        private static final java.util.Set<String> SHOT = new java.util.HashSet<>();
        private static int keyframe, from;

        /** Steps through the open item's scenes a keyframe at a time; false once they're all shot. */
        static boolean keyframes(Minecraft mc, int ticks) {
            if (!(mc.screen instanceof net.createmod.ponder.foundation.ui.PonderUI ui) || ticks - from < SLIDE) {
                return true;
            }
            var scene = ui.getActiveScene();
            String id = scene.getId().getPath();
            int step = (ticks - from - SLIDE) % (SETTLE + 1);
            if (keyframe >= scene.getKeyframeCount() || keyframe == 0 && step == 0 && SHOT.contains(id)) {
                SHOT.add(id);
                keyframe = 0;
                from = ticks;
                return next(ui);
            }
            if (step == 0) {
                ui.seekToTime(scene.getKeyframeTime(keyframe) + INTO);
            } else if (step == SETTLE) {
                String dir = "ponder_" + LABEL;
                new File(mc.gameDirectory, "screenshots/" + dir).mkdirs();
                Screenshot.grab(mc.gameDirectory, String.format("%s/%s_%02d.png", dir, id, keyframe + 1),
                        mc.getMainRenderTarget(), message -> { });
                keyframe++;
            }
            return true;
        }

        /** Goes on to the item's next scene; false at the last. */
        private static boolean next(net.createmod.ponder.foundation.ui.PonderUI ui) {
            try {
                var before = ui.getActiveScene();
                var scroll = net.createmod.ponder.foundation.ui.PonderUI.class.getDeclaredMethod("scroll", boolean.class);
                scroll.setAccessible(true);
                scroll.invoke(ui, true);
                return ui.getActiveScene() != before;
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    private PonderTour() {
    }
}
