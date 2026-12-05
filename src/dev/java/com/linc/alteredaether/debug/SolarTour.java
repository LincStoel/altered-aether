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

import com.aetherteam.aether.block.AetherBlocks;
import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.compat.CreateCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * A scripted look at the solar plant in a running client (needs Create), the parts a GameTest can't see: with the
 * system property {@code altered_aether.solar_tour} set (the client run's {@code -PaaSolarTour=<label>}), it
 * quick-plays the world "tour", builds a 64-lens field about a 2x2 receiver in open sky over the Aether's spawn, with
 * a boiler beside it fed steam, and shoots {@code screenshots/solar_<label>/NN_name.png}: the field, lenses close
 * up, the receiver's glow and joined casings, the goggles on it, the steam-fed boiler, and the three Ponder scenes. Then
 * it quits.
 */
public final class SolarTour {
    private static final String LABEL = System.getProperty("altered_aether.solar_tour", "");
    private static final ResourceKey<Level> THE_AETHER =
            ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("aether", "the_aether"));
    private static final int STAGE_Y = 285, STAGE_OFFSET = 1300;

    private static volatile BlockPos origin;

    static BlockPos origin() {
        return origin;
    }

    record Step(String name, Consumer<ServerLevel> setup, Vec3 cam, Vec3 look, int delay, boolean gui, Runnable client) {
    }

    private SolarTour() {
    }

    private static boolean on() {
        return !LABEL.isBlank() && ModList.get().isLoaded(CreateCompat.MOD);
    }

    static void log(String message, Object... args) {
        AlteredAether.LOGGER.info("Solar tour: " + message, args);
    }

    @EventBusSubscriber(modid = AlteredAether.MOD_ID)
    public static final class Server {
        @SubscribeEvent
        public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
            if (!on() || !(event.getEntity() instanceof ServerPlayer player)) {
                return;
            }
            MinecraftServer server = player.getServer();
            ServerLevel aether = server.getLevel(THE_AETHER);
            if (aether == null) {
                AlteredAether.LOGGER.error("Solar tour: no Aether");
                return;
            }
            BlockPos spawn = aether.getSharedSpawnPos();
            BlockPos o = new BlockPos(spawn.getX() + STAGE_OFFSET, STAGE_Y, spawn.getZ());
            aether.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
            player.getInventory().clearContent();
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.teleportTo(aether, o.getX() + 0.5, o.getY() + 12, o.getZ() + 22.5, 180, 30);
            clear(aether, o);
            aether.setBlockAndUpdate(o.below(), AetherBlocks.HOLYSTONE_BRICKS.get().defaultBlockState());
            SolarTourCreate.stage(aether, o, player);
            origin = o;
            log("stage at {}", o.toShortString());
        }

        private Server() {
        }
    }

    private static void clear(ServerLevel level, BlockPos o) {
        var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        for (BlockPos pos : BlockPos.betweenClosed(o.offset(-18, -2, -18), o.offset(18, 14, 18))) {
            if (!level.getBlockState(pos).isAir()) {
                level.setBlock(pos, air, 2 | 16);
            }
        }
    }

    private static List<Step> script() {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("field", SolarTourCreate::water, new Vec3(1, 14, 22), new Vec3(1, 2, 1), 40, false, null));
        steps.add(new Step("field_low", level -> { }, new Vec3(-12, 3, 12), new Vec3(1, 4, 1), 20, false, null));
        steps.add(new Step("lenses_close", level -> { }, new Vec3(5.5, 1.6, 7.5), new Vec3(4.5, 0.5, 4.5), 20, false,
                null));
        steps.add(new Step("lenses_east", level -> { }, new Vec3(9.5, 1.4, 1), new Vec3(6, 0.5, 1), 20, false, null));
        steps.add(new Step("receiver_glow", SolarTourCreate::log, new Vec3(1, 5, 6), new Vec3(1, 4, 1), 20, false, null));
        steps.add(new Step("goggles", level -> { }, new Vec3(1, 3.6, 3.8), new Vec3(1, 3.5, 1.2), 40, true, null));
        steps.add(new Step("boiler", SolarTourCreate::steamBoiler, new Vec3(-12.5, 2.6, 4.5), new Vec3(-12.5, 0.5, 0.5),
                80, false, null));
        steps.add(new Step("boiler_goggles", SolarTourCreate::log, new Vec3(-12.5, 1.6, 2.4), new Vec3(-12.5, 0.5, 0.5),
                40, true, null));
        steps.add(new Step("ponder_receiver", level -> { }, new Vec3(1, 14, 22), new Vec3(1, 2, 1), 260, true,
                () -> SolarTourCreate.ponder("solar_receiver")));
        steps.add(new Step("ponder_field", level -> { }, new Vec3(1, 14, 22), new Vec3(1, 2, 1), 300, true,
                () -> SolarTourCreate.ponder("zanite_lens")));
        steps.add(new Step("ponder_field_late", level -> { }, new Vec3(1, 14, 22), new Vec3(1, 2, 1), 260, true,
                () -> { }));
        steps.add(new Step("ponder_boiler", level -> { }, new Vec3(1, 14, 22), new Vec3(1, 2, 1), 200, true,
                () -> SolarTourCreate.ponder("solar_receiver")));
        return steps;
    }

    @EventBusSubscriber(modid = AlteredAether.MOD_ID, value = Dist.CLIENT)
    public static final class Client {
        private static List<Step> steps;
        private static int index = -1, waited, settled;
        private static int framesHere;
        private static Vec3 wanted;

        @SubscribeEvent
        public static void onRender(RenderLevelStageEvent event) {
            Vec3 want = wanted;
            if (want != null && event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL
                    && event.getCamera().getPosition().distanceToSqr(want) < 1.0E-4) {
                framesHere++;
            }
        }

        @SubscribeEvent
        public static void onTick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            BlockPos o = origin;
            if (!on() || o == null || mc.player == null || mc.level == null || !mc.level.dimension().equals(THE_AETHER)) {
                return;
            }
            MinecraftServer server = mc.getSingleplayerServer();
            if (steps == null) {
                steps = script();
            }
            if (index < 0) {
                boolean ready = mc.levelRenderer.hasRenderedAllSections() && mc.level.getBlockState(o.below()).isSolid();
                settled = ready ? settled + 1 : 0;
                mc.player.moveTo(o.getX() + 0.5, o.getY() + 12, o.getZ() + 22.5, 180, 30);
                if (settled < 100) {
                    return;
                }
                next(mc, server);
                return;
            }
            Step step = steps.get(index);
            Vec3 cam = Vec3.atLowerCornerOf(o).add(step.cam());
            Vec3 look = Vec3.atLowerCornerOf(o).add(step.look());
            double dx = look.x - cam.x, dy = look.y - cam.y, dz = look.z - cam.z;
            float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90;
            float pitch = (float) -(Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * Mth.RAD_TO_DEG);
            mc.player.moveTo(cam.x, cam.y - mc.player.getEyeHeight(), cam.z, yaw, pitch);
            mc.player.setYHeadRot(yaw);
            mc.player.setDeltaMovement(Vec3.ZERO);
            mc.options.hideGui = !step.gui();
            if (wanted == null || wanted.distanceToSqr(cam) > 1.0E-6) {
                wanted = cam;
                framesHere = 0;
            }
            if (++waited < step.delay()) {
                return;
            }
            if (step.client() != null && waited == step.delay()) {
                step.client().run();
            }
            if (waited < step.delay() + (step.client() != null ? 40 : 0)) {
                return;
            }
            if (mc.screen == null && framesHere < 3 && waited < step.delay() + 400) {
                return;
            }
            String dir = "solar_" + LABEL;
            new java.io.File(mc.gameDirectory, "screenshots/" + dir).mkdirs();
            String file = dir + "/" + String.format("%02d_%s.png", index, step.name());
            log("shooting {}", step.name());
            Screenshot.grab(mc.gameDirectory, file, mc.getMainRenderTarget(),
                    message -> AlteredAether.LOGGER.info("Solar tour: {}", message.getString()));
            next(mc, server);
        }

        private static void next(Minecraft mc, MinecraftServer server) {
            index++;
            waited = 0;
            if (index >= steps.size()) {
                log("done");
                origin = null;
                mc.stop();
                return;
            }
            Step step = steps.get(index);
            log("step {} {}", index, step.name());
            // a step that opens no screen of its own closes the last one
            if (step.client() == null) {
                mc.setScreen(null);
            }
            if (server != null) {
                server.execute(() -> {
                    ServerLevel aether = server.getLevel(THE_AETHER);
                    if (aether != null) {
                        try {
                            step.setup().accept(aether);
                        } catch (RuntimeException e) {
                            AlteredAether.LOGGER.error("Solar tour: step {} failed", step.name(), e);
                        }
                    }
                });
            }
        }

        private Client() {
        }
    }
}
