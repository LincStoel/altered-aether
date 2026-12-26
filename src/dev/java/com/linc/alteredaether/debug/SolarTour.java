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
 *
 * <p>With {@code altered_aether.solar_looks} true ({@code -PaaSolarLooks=true}) it shoots how the textures look
 * instead: that receiver and its lenses, an idle 3x3 receiver, sheets of Aether sails, the ambrosium campfire and the
 * items in the hotbar, all with the shaderpack on (names in {@code _shaders}) and again with it off. Set to
 * {@code models}, it shoots the electric machines, the plinth, a lens and a receiver close up and a saddled aerwhale with
 * bags in both the Aether's model settings, from the same cameras each run, to compare two versions of the models.
 */
public final class SolarTour {
    private static final String LABEL = System.getProperty("altered_aether.solar_tour", "");
    private static final String LOOK = System.getProperty("altered_aether.solar_looks", "false");
    private static final boolean MODELS = LOOK.equals("models"), LOOKS = MODELS || LOOK.equals("true");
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
            if (MODELS) {
                SolarTourCreate.modelsStage(aether, o, player);
            } else if (LOOKS) {
                SolarTourCreate.looksStage(aether, o, player);
            }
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

    private static List<Step> looks() {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("start", SolarTourCreate::water, new Vec3(1, 14, 22), new Vec3(1, 2, 1), 60, false,
                () -> shaders(true)));
        for (String pass : List.of("shaders", "plain")) {
            if (pass.equals("plain")) {
                steps.add(new Step("switch", level -> { }, new Vec3(1, 14, 22), new Vec3(1, 2, 1), 5, false,
                        () -> shaders(false)));
            }
            look(steps, "lit_" + pass, new Vec3(-3.5, 5.5, 6), new Vec3(1, 5, 1));
            look(steps, "lit_top_" + pass, new Vec3(-2.5, 11, 4.5), new Vec3(1, 7.5, 1));
            look(steps, "idle_" + pass, new Vec3(30, 9.5, 7), new Vec3(35.5, 5.5, 1.5));
            look(steps, "idle_under_" + pass, new Vec3(31, 0.5, 6), new Vec3(35.5, 4.5, 1.5));
            look(steps, "lens_near_" + pass, new Vec3(5.6, 1.9, 8), new Vec3(4.5, 0.5, 5));
            look(steps, "lens_few_blocks_" + pass, new Vec3(-7, 3, 15.5), new Vec3(-4, 0.5, 9));
            look(steps, "sail_front_" + pass, new Vec3(-23, 4, 6), new Vec3(-24, 3, 0.5));
            look(steps, "sail_back_" + pass, new Vec3(-29, 4, 6), new Vec3(-30, 3, 0.5));
            look(steps, "sail_edge_" + pass, new Vec3(-18.4, 3.2, 2.2), new Vec3(-19.5, 2.5, 0.5));
            look(steps, "campfire_" + pass, new Vec3(-18, 2.2, 7.5), new Vec3(-19.5, 1.3, 5.5));
        }
        steps.add(new Step("hotbar", level -> { }, new Vec3(1, 14, 22), new Vec3(1, 2, 1), 60, true, null));
        return steps;
    }

    private static List<Step> models() {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("start", level -> { }, new Vec3(0, 24, 38), new Vec3(0, 21, 30), 60, false,
                () -> shaders(false)));
        look(steps, "wheel", new Vec3(-7, 22.2, 33.4), new Vec3(-7.5, 21.5, 30.5));
        look(steps, "jar", new Vec3(-3.7, 21.4, 32.2), new Vec3(-4, 20.8, 30.5));
        look(steps, "bowls", new Vec3(0.2, 22.2, 32.6), new Vec3(0.4, 20.3, 30.5));
        look(steps, "bowls_below", new Vec3(0.2, 19.6, 32.8), new Vec3(0.4, 20.6, 30.5));
        look(steps, "plinth", new Vec3(4.6, 21.4, 32.4), new Vec3(4.5, 20.4, 30.5));
        look(steps, "lens", new Vec3(7.4, 21.3, 32.2), new Vec3(6.5, 20.4, 30.5));
        look(steps, "receiver", new Vec3(9.5, 21.6, 32.8), new Vec3(8.5, 20.4, 30.5));
        for (boolean classic : new boolean[]{false, true}) {
            String tag = classic ? "_classic" : "";
            steps.add(new Step("switch" + tag, level -> { }, new Vec3(-7, 30, 62), new Vec3(-7, 24, 50), 5, false,
                    () -> com.aetherteam.aether.AetherConfig.CLIENT.legacy_models.set(classic)));
            look(steps, "whale_side" + tag, new Vec3(1, 24.5, 50.6), new Vec3(-7, 23.5, 50.5));
            look(steps, "whale_front" + tag, new Vec3(-1.5, 28, 56.5), new Vec3(-7, 24, 50.5));
            look(steps, "whale_strap" + tag, new Vec3(-3.5, 25, 53.5), new Vec3(-7, 23.8, 51));
            look(steps, "whale_top" + tag, new Vec3(-7, 33, 51), new Vec3(-7, 24, 50.5));
            look(steps, "whale_under" + tag, new Vec3(-2.5, 19.5, 54), new Vec3(-7, 23, 50.5));
        }
        steps.add(new Step("restore", level -> { }, new Vec3(0, 24, 38), new Vec3(0, 21, 30), 5, false,
                () -> com.aetherteam.aether.AetherConfig.CLIENT.legacy_models.set(false)));
        return steps;
    }

    private static void look(List<Step> steps, String name, Vec3 cam, Vec3 look) {
        steps.add(new Step(name, SolarTourCreate::log, cam, look, 40, false, null));
    }

    /** Turns Iris's shaderpack on or off, by reflection as Iris isn't on the compile classpath. */
    private static void shaders(boolean on) {
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object config = api.getMethod("getConfig").invoke(api.getMethod("getInstance").invoke(null));
            Class.forName("net.irisshaders.iris.api.v0.IrisApiConfig")
                    .getMethod("setShadersEnabledAndApply", boolean.class).invoke(config, on);
            log("shaders {}", on);
        } catch (ReflectiveOperationException e) {
            AlteredAether.LOGGER.error("Solar tour: couldn't switch shaders", e);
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
                steps = MODELS ? models() : LOOKS ? looks() : script();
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
                if (LOOKS) {
                    shaders(true);
                }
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
