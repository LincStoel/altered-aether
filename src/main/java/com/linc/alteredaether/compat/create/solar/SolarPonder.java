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
import com.linc.alteredaether.compat.create.ReadingTime;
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
 * The solar plant's Ponder scenes: building a receiver, fielding lenses about it, how
 * much sunlight they give, and running a boiler on its
 * steam. The schematics are tools/ponder/make_solar_scenes.py's; the words are {@link SolarPonderText}'s.
 */
public final class SolarPonder implements PonderPlugin {
    private static final ResourceLocation RECEIVER = AlteredAether.id("solar_receiver");
    private static final ResourceLocation LENS = AlteredAether.id("zanite_lens");

    /** The lens field's plain lenses, as x and z. */
    private static final int[][] LENSES = {{3, 6}, {9, 6}, {6, 3}, {6, 9}, {4, 4}, {8, 8}, {4, 8}, {8, 4}, {2, 3},
            {10, 9}, {3, 10}, {10, 2}};

    @Override
    public String getModId() {
        return AlteredAether.MOD_ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(RECEIVER)
                .addStoryBoard(SolarPonderText.RECEIVER.id(), SolarPonder::receiver, AllCreatePonderTags.FLUIDS)
                .addStoryBoard(SolarPonderText.LENS.id(), SolarPonder::field, AllCreatePonderTags.FLUIDS)
                .addStoryBoard(SolarPonderText.LENS.id(), SolarPonder::power, AllCreatePonderTags.FLUIDS)
                .addStoryBoard(SolarPonderText.BOILER.id(), SolarPonder::boiler, AllCreatePonderTags.FLUIDS);
        // a lens opens on its field
        helper.forComponents(LENS)
                .addStoryBoard(SolarPonderText.LENS.id(), SolarPonder::field, AllCreatePonderTags.FLUIDS)
                .addStoryBoard(SolarPonderText.LENS.id(), SolarPonder::power, AllCreatePonderTags.FLUIDS)
                .addStoryBoard(SolarPonderText.RECEIVER.id(), SolarPonder::receiver, AllCreatePonderTags.FLUIDS);
    }

    @Override
    public void registerTags(PonderTagRegistrationHelper<ResourceLocation> helper) {
        helper.addToTag(AllCreatePonderTags.FLUIDS).add(RECEIVER);
    }

    /** Layout: a 2x2x3 receiver at (2..3, 2..4, 2..3), a pipe up into its bottom from the west, one out of its top east. */
    private static void receiver(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        SolarPonderText.Scene text = SolarPonderText.RECEIVER;
        scene.title(text.id(), text.header());
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();
        scene.idle(10);

        Selection body = util.select().fromTo(2, 2, 2, 3, 4, 3);
        BlockPos bottom = util.grid().at(2, 2, 2);
        BlockPos top = util.grid().at(3, 4, 3);
        scene.world().showSection(body, Direction.DOWN);
        scene.idle(15);
        scene.idle(line(scene, text, 0, util.vector().centerOf(util.grid().at(2, 3, 2))) + 10);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.WHITE, "body", new AABB(2, 2, 2, 4, 5, 4),
                reading(text, 1));
        scene.idle(line(scene, text, 1, util.vector().topOf(top)) + 10);
        scene.idle(line(scene, text, 2, util.vector().blockSurface(util.grid().at(2, 3, 2), Direction.WEST)) + 10);

        scene.world().showSection(util.select().fromTo(0, 1, 2, 2, 1, 2), Direction.EAST);
        scene.idle(10);
        scene.idle(line(scene, text, 3, util.vector().blockSurface(bottom, Direction.DOWN)) + 10);
        scene.world().showSection(util.select().fromTo(3, 5, 3, 6, 5, 3), Direction.WEST);
        scene.idle(10);
        scene.idle(line(scene, text, 4, util.vector().topOf(top)) + 10);

        glow(scene, body);
        scene.idle(line(scene, text, 5, util.vector().topOf(top)) + 10);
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
        for (int[] lens : LENSES) {
            scene.world().showSection(util.select().position(lens[0], 1, lens[1]), Direction.DOWN);
            scene.idle(3);
        }
        scene.idle(line(scene, text, 0, util.vector().topOf(util.grid().at(4, 1, 4))) + 10);

        // the field's height: the nearest lens's
        BlockPos nearest = util.grid().at(6, 1, 3);
        scene.overlay().showLine(PonderPalette.GREEN, util.vector().centerOf(nearest), aim, 10 + reading(text, 1));
        scene.world().showSection(util.select().fromTo(6, 1, 11, 6, 2, 11), Direction.DOWN);
        scene.idle(10);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.RED, "high", new AABB(util.grid().at(6, 2, 11)),
                reading(text, 1));
        scene.idle(line(scene, text, 1, util.vector().topOf(util.grid().at(6, 2, 11))) + 10);

        // the radius: twice the top's height over the field, 5, makes 10
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.WHITE, "radius",
                new AABB(6.5 - 10, 1, 6.5 - 10, 6.5 + 10, 1.05, 6.5 + 10), reading(text, 2));
        scene.idle(line(scene, text, 2, util.vector().centerOf(top)) + 10);

        scene.world().showSection(util.select().fromTo(1, 1, 6, 1, 4, 6), Direction.DOWN);
        scene.idle(10);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.RED, "roofed", new AABB(util.grid().at(1, 1, 6)),
                reading(text, 3));
        scene.idle(line(scene, text, 3, util.vector().topOf(util.grid().at(1, 4, 6))) + 10);
        scene.world().showSection(util.select().fromTo(10, 1, 6, 11, 2, 6), Direction.DOWN);
        scene.idle(10);
        scene.overlay().showLine(PonderPalette.GREEN, util.vector().centerOf(util.grid().at(11, 1, 6)), aim,
                reading(text, 4));
        scene.idle(line(scene, text, 4, util.vector().centerOf(util.grid().at(10, 2, 6))) + 10);

        scene.markAsFinished();
    }

    /** The lens field's layout again, its lenses all standing and its receiver warming. */
    private static void power(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        SolarPonderText.Scene text = SolarPonderText.POWER;
        scene.title(text.id(), text.header());
        scene.configureBasePlate(0, 0, 13);
        scene.scaleSceneView(0.7F);
        scene.showBasePlate();
        scene.idle(10);

        BlockPos top = util.grid().at(6, 6, 6);
        Selection receiver = util.select().fromTo(6, 1, 6, 6, 6, 6);
        scene.world().showSection(receiver, Direction.DOWN);
        scene.idle(5);
        for (int[] lens : LENSES) {
            scene.world().showSection(util.select().position(lens[0], 1, lens[1]), Direction.DOWN);
            scene.idle(2);
        }
        scene.idle(10);
        scene.idle(line(scene, text, 0, util.vector().topOf(util.grid().at(4, 1, 4))) + 10);
        glow(scene, receiver);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.WHITE, "receiver", new AABB(6, 1, 6, 7, 7, 7),
                reading(text, 1));
        scene.idle(line(scene, text, 1, util.vector().centerOf(util.grid().at(6, 4, 6))) + 10);
        scene.idle(line(scene, text, 2, util.vector().topOf(util.grid().at(6, 1, 3))) + 10);
        scene.overlay().showControls(util.vector().blockSurface(top, Direction.WEST), Pointing.LEFT, reading(text, 3))
                .withItem(new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                        ResourceLocation.fromNamespaceAndPath("create", "goggles"))));
        scene.idle(line(scene, text, 3, util.vector().blockSurface(top, Direction.WEST)) + 20);
        scene.markAsFinished();
    }

    /** Brightens a receiver a step at a time to its fullest. */
    private static void glow(CreateSceneBuilder scene, Selection receiver) {
        for (int step = 1; step <= 3; step++) {
            int glow = step;
            scene.world().modifyBlocks(receiver, state -> state.hasProperty(SolarReceiverBlock.GLOW)
                    ? state.setValue(SolarReceiverBlock.GLOW, glow) : state, false);
            scene.idle(15);
        }
    }

    /**
     * Layout: a 3x3x4 tank at (3..5, 2..5, 4..6) over nine blaze burners at y1, a steam engine on its north face at
     * (4,3,3) turning a shaft along x at (2..6,3,1); steam piped into its west face from (0..2,3,5). The camera sees the
     * north and west faces, so all of it is on those.
     */
    private static void boiler(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        SolarPonderText.Scene text = SolarPonderText.BOILER;
        scene.title(text.id(), text.header());
        scene.configureBasePlate(0, 0, 9);
        scene.scaleSceneView(0.85F);
        scene.showBasePlate();
        scene.idle(10);

        BlockPos inlet = util.grid().at(3, 3, 5);
        BlockPos top = util.grid().at(4, 5, 5);
        Selection shaft = util.select().fromTo(2, 3, 1, 6, 3, 1);
        scene.world().showSection(util.select().fromTo(3, 2, 4, 5, 5, 6), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().position(4, 3, 3), Direction.SOUTH);
        scene.idle(5);
        scene.world().showSection(shaft, Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(0, 3, 5, 2, 3, 5), Direction.EAST);
        scene.idle(10);
        scene.effects().emitParticles(util.vector().topOf(top),
                scene.effects().simpleParticleEmitter(ParticleTypes.WHITE_SMOKE, new Vec3(0, 0.05, 0)), 2, 440);
        scene.world().setKineticSpeed(shaft, 16);
        scene.idle(line(scene, text, 0, util.vector().blockSurface(inlet, Direction.WEST)) + 10);
        scene.idle(line(scene, text, 1, util.vector().blockSurface(util.grid().at(4, 5, 4), Direction.NORTH)) + 10);
        scene.idle(line(scene, text, 2, util.vector().topOf(util.grid().at(1, 3, 5))) + 10);

        BlockPos burner = util.grid().at(3, 1, 4);
        scene.world().showSection(util.select().fromTo(3, 1, 4, 5, 1, 6), Direction.SOUTH);
        scene.idle(10);
        scene.idle(line(scene, text, 3, util.vector().blockSurface(burner, Direction.NORTH)) + 10);
        scene.markAsFinished();
    }

    /** Shows the {@code index}th line, pointing at {@code at}, for as long as it takes to read; returns those ticks. */
    private static int line(CreateSceneBuilder scene, SolarPonderText.Scene text, int index, Vec3 at) {
        int ticks = reading(text, index);
        scene.overlay().showText(ticks).text(text.line(index)).pointAt(at).placeNearTarget().attachKeyFrame();
        return ticks;
    }

    private static int reading(SolarPonderText.Scene text, int index) {
        return ReadingTime.of(text.line(index));
    }
}
