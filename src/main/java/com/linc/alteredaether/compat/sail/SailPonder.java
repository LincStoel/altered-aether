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
package com.linc.alteredaether.compat.sail;

import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.compat.AetherSail;
import com.linc.alteredaether.compat.create.ReadingTime;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The Aether sail's Ponder scene: a sheet rigged on a small ship, its push, and stopping it. The schematic is
 * tools/ponder/make_sail_scene.py's; the words are {@link SailPonderText}'s.
 */
public final class SailPonder implements PonderPlugin {
    @Override
    public String getModId() {
        return AlteredAether.MOD_ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(AetherSail.SAIL.getId()).addStoryBoard(SailPonderText.ID, SailPonder::sail);
    }

    /**
     * Layout: a hull at (4..7, 2, 5..9), bow north, a lever on its deck at (4,3,7). The sails stand across it at
     * (4..7, 3..6, 8), facing north, and all but the first row are cleared until they're shown, as each joins its frame
     * to those beside it. (Ponder sets no blocks above a schematic's highest, so they're in it.) Ponder runs no server, so the scene lights them by hand.
     */
    private static void sail(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title(SailPonderText.ID, SailPonderText.HEADER);
        scene.configureBasePlate(0, 0, 12);
        scene.scaleSceneView(0.7F);
        scene.setSceneOffsetY(-1);
        scene.showBasePlate();
        scene.idle(10);

        BlockState still = AetherSail.SAIL.get().defaultBlockState().setValue(AetherSailBlock.FACING, Direction.NORTH);
        BlockPos lever = util.grid().at(4, 3, 7);
        Selection first = util.select().fromTo(4, 3, 8, 7, 3, 8);
        Selection second = util.select().fromTo(4, 4, 8, 7, 4, 8);
        Selection upper = util.select().fromTo(4, 5, 8, 7, 6, 8);
        Selection all = util.select().fromTo(4, 3, 8, 7, 6, 8);

        scene.world().setBlocks(util.select().fromTo(4, 4, 8, 7, 6, 8), Blocks.AIR.defaultBlockState(), false);
        ElementLink<WorldSectionElement> ship =
                scene.world().showIndependentSection(util.select().fromTo(4, 2, 5, 7, 2, 9), Direction.DOWN);
        scene.idle(15);
        scene.world().showSectionAndMerge(first, Direction.DOWN, ship);
        scene.idle(15);
        scene.idle(line(scene, 0, util.vector().centerOf(4, 3, 8)) + 10);

        int shown = line(scene, 1, util.vector().centerOf(4, 4, 8));
        scene.idle(20);
        scene.world().setBlocks(second, still, false);
        scene.world().showSectionAndMerge(second, Direction.DOWN, ship);
        scene.idle(20);
        light(scene, all, true);
        scene.idle(shown + 10 - 40);

        // under way, then faster with a second eight
        double gone = sailOn(scene, ship, 2, 0, 1, util.vector().centerOf(4, 4, 8));
        scene.world().setBlocks(upper, still.setValue(AetherSailBlock.LIT, true), false);
        scene.world().showSectionAndMerge(upper, Direction.DOWN, ship);
        scene.idle(20);
        gone = sailOn(scene, ship, 3, gone, 1.5, util.vector().centerOf(4, 6, 8));
        gone = sailOn(scene, ship, 4, gone, 2, util.vector().centerOf(4, 5, 8));

        scene.world().showSectionAndMerge(util.select().position(lever), Direction.DOWN, ship);
        scene.idle(15);
        Vec3 handle = util.vector().centerOf(lever).add(0, 0, -gone);
        scene.overlay().showControls(handle, Pointing.DOWN, 20).rightClick();
        scene.idle(10);
        scene.world().modifyBlock(lever, state -> state.setValue(LeverBlock.POWERED, true), false);
        scene.effects().indicateRedstone(BlockPos.containing(handle));
        light(scene, all, false);
        scene.idle(line(scene, 5, handle) + 10);
        scene.markAsFinished();
    }

    /**
     * Sails the ship {@code by} blocks north while the {@code index}th line is read, {@code gone} already behind it;
     * {@code at} is what the line points at before the ship moved at all. Returns how far it has now gone.
     */
    private static double sailOn(SceneBuilder scene, ElementLink<WorldSectionElement> ship, int index, double gone,
                                 double by, Vec3 at) {
        int shown = line(scene, index, at.add(0, 0, -gone - by / 2));
        scene.world().moveSection(ship, new Vec3(0, 0, -by), shown);
        scene.idle(shown + 10);
        return gone + by;
    }

    private static void light(SceneBuilder scene, Selection sails, boolean lit) {
        scene.world().modifyBlocks(sails, state -> state.hasProperty(AetherSailBlock.LIT)
                ? state.setValue(AetherSailBlock.LIT, lit) : state, false);
    }

    /** Shows the {@code index}th line, pointing at {@code at}, for as long as it takes to read; returns those ticks. */
    private static int line(SceneBuilder scene, int index, Vec3 at) {
        String line = SailPonderText.LINES.get(index);
        int ticks = ReadingTime.of(line);
        scene.overlay().showText(ticks).text(line).pointAt(at).placeNearTarget().attachKeyFrame();
        return ticks;
    }
}
