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
package com.linc.alteredaether.compat.create;

import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.electric.AetherJarBlock;
import com.linc.alteredaether.electric.ElectricRegistries;
import com.linc.alteredaether.electric.WheelPonderText;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import com.simibubi.create.infrastructure.ponder.AllCreatePonderTags;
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
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.phys.Vec3;

/**
 * The Aerogel Wheel's Ponder scene: the frame of jars and rods going up, a jar turned on its side, lightning charging the jars, the wheel turning,
 * and the wheel stopping when a jar runs dry. The schematic is tools/ponder/make_wheel_scene.py's.
 */
public final class WheelPonder implements PonderPlugin {
    private static final ResourceLocation WHEEL = AlteredAether.id("aerogel_wheel");

    @Override
    public String getModId() {
        return AlteredAether.MOD_ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(WHEEL).addStoryBoard(WheelPonderText.SCENE, WheelPonder::wheel,
                AllCreatePonderTags.KINETIC_SOURCES);
    }

    @Override
    public void registerTags(PonderTagRegistrationHelper<ResourceLocation> helper) {
        helper.addToTag(AllCreatePonderTags.KINETIC_SOURCES).add(WHEEL);
    }

    /** Layout (see the schematic): the wheel at (3,2,3), jars at (1,1,3) and (5,1,3), rods on them, a millstone over it. */
    private static void wheel(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title(WheelPonderText.SCENE, WheelPonderText.HEADER);
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();
        scene.idle(10);

        BlockPos wheel = util.grid().at(3, 2, 3);
        BlockPos westJar = util.grid().at(1, 1, 3), eastJar = util.grid().at(5, 1, 3);
        BlockPos westRod = westJar.above(), eastRod = eastJar.above();
        Selection wheelSel = util.select().position(wheel);
        Selection shafts = util.select().fromTo(3, 3, 3, 3, 4, 3);
        Selection kinetic = util.select().fromTo(3, 2, 3, 3, 4, 3);

        scene.world().showSection(wheelSel, Direction.DOWN);
        scene.idle(10);
        scene.idle(line(scene, 0, util.vector().topOf(wheel)) + 10);

        scene.world().showSection(util.select().position(westJar), Direction.DOWN);
        scene.world().showSection(util.select().position(eastJar), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().position(westRod), Direction.DOWN);
        scene.world().showSection(util.select().position(eastRod), Direction.DOWN);
        scene.idle(10);
        scene.idle(line(scene, 1, util.vector().centerOf(westJar)) + 10);
        // a rotated jar: the west jar lies on its side behind the rod, its top facing the rod's foot
        BlockPos sideJar = westRod.west();
        scene.world().hideSection(util.select().position(westJar), Direction.UP);
        scene.idle(15);
        scene.world().modifyBlock(westRod, state -> state.setValue(LightningRodBlock.FACING, Direction.EAST), false);
        scene.world().setBlock(sideJar, ElectricRegistries.AETHER_JAR.get().defaultBlockState()
                .setValue(AetherJarBlock.FACING, Direction.EAST), false);
        scene.world().showSection(util.select().position(sideJar), Direction.DOWN);
        scene.idle(10);
        scene.idle(line(scene, 2, util.vector().centerOf(sideJar)) + 10);
        scene.world().hideSection(util.select().position(sideJar), Direction.UP);
        scene.idle(15);
        scene.world().modifyBlock(westRod, state -> state.setValue(LightningRodBlock.FACING, Direction.UP), false);
        scene.world().showSection(util.select().position(westJar), Direction.DOWN);
        scene.idle(15);

        // lightning on the rods: a flash of sparks, and the jars light up
        for (BlockPos rod : new BlockPos[]{westRod, eastRod}) {
            scene.effects().emitParticles(util.vector().topOf(rod),
                    scene.effects().simpleParticleEmitter(ParticleTypes.ELECTRIC_SPARK, new Vec3(0, -0.1, 0)), 6, 4);
        }
        scene.world().modifyBlock(westJar, state -> state.setValue(AetherJarBlock.CHARGE, 4), false);
        scene.world().modifyBlock(eastJar, state -> state.setValue(AetherJarBlock.CHARGE, 4), false);
        scene.idle(line(scene, 3, util.vector().centerOf(eastJar)) + 10);

        scene.world().showSection(shafts, Direction.DOWN);
        scene.idle(10);
        scene.world().setKineticSpeed(kinetic, AerogelWheelBlockEntity.RPM);
        scene.idle(10);
        scene.idle(line(scene, 4, util.vector().topOf(util.grid().at(3, 4, 3))) + 10);

        scene.world().modifyBlock(westJar, state -> state.setValue(AetherJarBlock.CHARGE, 0), false);
        scene.world().setKineticSpeed(kinetic, 0);
        scene.idle(line(scene, 5, util.vector().centerOf(westJar)) + 10);
        scene.markAsFinished();
    }

    /** Shows the {@code index}th line, pointing at {@code at}, for as long as it takes to read; returns those ticks. */
    private static int line(CreateSceneBuilder scene, int index, Vec3 at) {
        int ticks = reading(index);
        scene.overlay().showText(ticks).text(WheelPonderText.LINES.get(index)).pointAt(at).placeNearTarget().attachKeyFrame();
        return ticks;
    }

    private static int reading(int index) {
        return ReadingTime.of(WheelPonderText.LINES.get(index));
    }
}
