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
package com.linc.alteredaether.compat.create.solar;

import com.linc.alteredaether.AlteredAether;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import com.simibubi.create.infrastructure.ponder.AllCreatePonderTags;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.registration.PonderTagRegistrationHelper;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The solar plant's Ponder scenes: building a receiver, fielding lenses about it, and heating a boiler with a steam
 * coil. The schematics are tools/ponder/make_solar_scenes.py's; the words are {@link SolarPonderText}'s.
 */
public final class SolarPonder implements PonderPlugin {
    private static final ResourceLocation CASING = AlteredAether.id("solar_casing");
    private static final ResourceLocation CONTROLLER = AlteredAether.id("solar_receiver_controller");
    private static final ResourceLocation LENS = AlteredAether.id("zanite_lens");
    private static final ResourceLocation COIL = AlteredAether.id("steam_coil");

    @Override
    public String getModId() {
        return AlteredAether.MOD_ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(CASING, CONTROLLER, LENS)
                .addStoryBoard(SolarPonderText.RECEIVER.id(), SolarPonder::receiver, AllCreatePonderTags.FLUIDS)
                .addStoryBoard(SolarPonderText.LENS.id(), SolarPonder::field, AllCreatePonderTags.FLUIDS);
        helper.forComponents(COIL)
                .addStoryBoard(SolarPonderText.COIL.id(), SolarPonder::coil, AllCreatePonderTags.FLUIDS);
    }

    @Override
    public void registerTags(PonderTagRegistrationHelper<ResourceLocation> helper) {
        helper.addToTag(AllCreatePonderTags.FLUIDS).add(CONTROLLER).add(COIL);
    }

    /** Layout: a controller at (3,1,3) under casings to (3,5,3), pipes along x into its west and east faces. */
    private static void receiver(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        SolarPonderText.Scene text = SolarPonderText.RECEIVER;
        scene.title(text.id(), text.header());
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();
        scene.idle(10);

        BlockPos controller = util.grid().at(3, 1, 3);
        BlockPos top = util.grid().at(3, 5, 3);
        Selection column = util.select().fromTo(3, 1, 3, 3, 5, 3);
        line(scene, text, 0, util.vector().topOf(util.grid().at(3, 0, 3)), 60);
        scene.idle(70);

        scene.world().showSection(util.select().position(controller), Direction.DOWN);
        scene.idle(10);
        for (int y = 2; y <= 5; y++) {
            scene.world().showSection(util.select().position(3, y, 3), Direction.DOWN);
            scene.idle(4);
        }
        line(scene, text, 1, util.vector().blockSurface(controller, Direction.WEST), 80);
        scene.idle(90);
        line(scene, text, 2, util.vector().centerOf(top), 80);
        scene.idle(90);
        line(scene, text, 3, util.vector().blockSurface(util.grid().at(3, 3, 3), Direction.WEST), 70);
        scene.idle(80);

        scene.world().showSection(util.select().fromTo(0, 1, 3, 2, 1, 3), Direction.EAST);
        scene.idle(10);
        line(scene, text, 4, util.vector().blockSurface(controller, Direction.WEST), 60);
        scene.idle(70);
        scene.world().showSection(util.select().fromTo(4, 1, 3, 6, 1, 3), Direction.WEST);
        scene.idle(10);
        line(scene, text, 5, util.vector().blockSurface(controller, Direction.EAST), 60);
        scene.idle(70);

        for (int step = 1; step <= 3; step++) {
            int glow = step;
            scene.world().modifyBlocks(column, state -> state.hasProperty(SolarReceiverBlock.GLOW)
                    ? state.setValue(SolarReceiverBlock.GLOW, glow) : state, false);
            scene.idle(15);
        }
        line(scene, text, 6, util.vector().centerOf(top), 80);
        scene.idle(90);
        scene.markAsFinished();
    }

    /**
     * Layout: the receiver at (6,1..6,6) over a field at y1 (radius 10); a roofed lens at (1,1,6), one behind glass
     * at (11,1,6), one a step too high at (6,2,11).
     */
    private static void field(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        SolarPonderText.Scene text = SolarPonderText.LENS;
        scene.title(text.id(), text.header());
        scene.configureBasePlate(0, 0, 13);
        scene.scaleSceneView(0.7F);
        scene.showBasePlate();
        scene.idle(10);

        BlockPos top = util.grid().at(6, 6, 6);
        Vec3 aim = util.vector().centerOf(top);
        scene.world().showSection(util.select().fromTo(6, 1, 6, 6, 6, 6), Direction.DOWN);
        scene.idle(10);
        int[][] lenses = {{3, 6}, {9, 6}, {6, 3}, {6, 9}, {4, 4}, {8, 8}, {4, 8}, {8, 4}, {2, 3}, {10, 9}, {3, 10},
                {10, 2}};
        for (int[] lens : lenses) {
            scene.world().showSection(util.select().position(lens[0], 1, lens[1]), Direction.DOWN);
            scene.idle(3);
        }
        line(scene, text, 0, util.vector().topOf(util.grid().at(4, 1, 4)), 70);
        scene.idle(80);

        // the field's height: the nearest lens's
        BlockPos nearest = util.grid().at(6, 1, 3);
        scene.overlay().showLine(PonderPalette.GREEN, util.vector().centerOf(nearest), aim, 80);
        scene.world().showSection(util.select().fromTo(6, 1, 11, 6, 2, 11), Direction.DOWN);
        scene.idle(10);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.RED, "high", new AABB(util.grid().at(6, 2, 11)), 70);
        line(scene, text, 1, util.vector().topOf(util.grid().at(6, 2, 11)), 70);
        scene.idle(80);

        // the radius: twice the top's height over the field, 5, makes 10
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.WHITE, "radius",
                new AABB(6.5 - 10, 1, 6.5 - 10, 6.5 + 10, 1.05, 6.5 + 10), 80);
        line(scene, text, 2, util.vector().centerOf(top), 80);
        scene.idle(90);

        scene.world().showSection(util.select().fromTo(1, 1, 6, 1, 4, 6), Direction.DOWN);
        scene.idle(10);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.RED, "roofed", new AABB(util.grid().at(1, 1, 6)), 60);
        line(scene, text, 3, util.vector().topOf(util.grid().at(1, 4, 6)), 60);
        scene.idle(70);
        scene.world().showSection(util.select().fromTo(10, 1, 6, 11, 2, 6), Direction.DOWN);
        scene.idle(10);
        scene.overlay().showLine(PonderPalette.GREEN, util.vector().centerOf(util.grid().at(11, 1, 6)), aim, 70);
        line(scene, text, 4, util.vector().centerOf(util.grid().at(10, 2, 6)), 70);
        scene.idle(80);

        line(scene, text, 5, util.vector().centerOf(top), 90);
        scene.idle(100);
        line(scene, text, 6, util.vector().topOf(util.grid().at(9, 1, 6)), 90);
        scene.idle(100);
        scene.overlay().showControls(util.vector().blockSurface(top, Direction.WEST), Pointing.LEFT, 70)
                .withItem(new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                        ResourceLocation.fromNamespaceAndPath("create", "goggles"))));
        line(scene, text, 7, util.vector().blockSurface(top, Direction.WEST), 70);
        scene.idle(80);
        scene.markAsFinished();
    }

    /** Layout: the coil at (3,1,3) under a tank with an engine on its east side; steam in from the west, water out south. */
    private static void coil(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        SolarPonderText.Scene text = SolarPonderText.COIL;
        scene.title(text.id(), text.header());
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();
        scene.idle(10);

        BlockPos coil = util.grid().at(3, 1, 3);
        scene.world().showSection(util.select().position(coil), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(3, 2, 3, 4, 2, 3), Direction.DOWN);
        scene.idle(10);
        line(scene, text, 0, util.vector().blockSurface(coil, Direction.NORTH), 70);
        scene.idle(80);

        scene.world().showSection(util.select().fromTo(0, 1, 3, 2, 1, 3), Direction.EAST);
        scene.idle(10);
        scene.world().modifyBlock(coil, state -> state.setValue(SteamCoilBlock.HEAT, 2), false);
        scene.effects().emitParticles(util.vector().blockSurface(coil, Direction.NORTH),
                scene.effects().simpleParticleEmitter(ParticleTypes.WHITE_SMOKE, new Vec3(0, 0.05, -0.02)), 2, 60);
        line(scene, text, 1, util.vector().blockSurface(coil, Direction.WEST), 80);
        scene.idle(90);
        line(scene, text, 2, util.vector().topOf(util.grid().at(1, 1, 3)), 60);
        scene.idle(70);

        scene.world().showSection(util.select().fromTo(3, 1, 4, 3, 1, 6), Direction.NORTH);
        scene.idle(10);
        line(scene, text, 3, util.vector().blockSurface(coil, Direction.SOUTH), 80);
        scene.idle(90);

        scene.world().hideSection(util.select().fromTo(3, 2, 3, 4, 2, 3), Direction.UP);
        scene.world().modifyBlock(coil, state -> state.setValue(SteamCoilBlock.HEAT, 0), false);
        scene.idle(10);
        line(scene, text, 4, util.vector().topOf(coil), 70);
        scene.idle(80);
        scene.markAsFinished();
    }

    /** The {@code index}th line of {@code text}, pointing at {@code at}. */
    private static void line(CreateSceneBuilder scene, SolarPonderText.Scene text, int index, Vec3 at, int ticks) {
        scene.overlay().showText(ticks).text(text.line(index)).pointAt(at).placeNearTarget().attachKeyFrame();
    }
}
