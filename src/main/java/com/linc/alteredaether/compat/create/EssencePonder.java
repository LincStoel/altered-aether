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

import com.aetherteam.aether.block.AetherBlocks;
import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.electric.AetherJarBlock;
import com.linc.alteredaether.essence.CapstoneGem;
import com.linc.alteredaether.essence.EssenceCapstoneBlock;
import com.linc.alteredaether.essence.EssenceOrbBlockEntity;
import com.linc.alteredaether.essence.EssencePlinthBlockEntity;
import com.linc.alteredaether.essence.EssencePonderText;
import com.linc.alteredaether.essence.EssenceRegistries;
import com.linc.alteredaether.registry.AARegistries;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The essence circle's Ponder scenes, opened on a capstone (and the plinth): Channels and Wellsprings, where capstones
 * stand, the gems that pair them, charging jars on the plinth and under rods, and infusion on the plinth. With them,
 * opened on the Skyroot Quintessence Bucket, how Liquid Quintessence sets into stone against water
 * ({@link com.linc.alteredaether.essence.QuintessenceFluid}). The schematics are tools/ponder/make_essence_scenes.py's;
 * the words are {@link EssencePonderText}'s.
 *
 * <p>Ponder runs no server, so the orb never scans its circle there: the scenes hand it the circle the server would
 * have sent ({@link #circle}), from which it draws its rings and motes, and set the capstones' glow by hand.
 */
public final class EssencePonder implements PonderPlugin {
    private static final ResourceLocation CAPSTONE = AlteredAether.id("essence_capstone");
    private static final ResourceLocation PLINTH = AlteredAether.id("essence_plinth");
    private static final ResourceLocation SKYROOT_QUINTESSENCE_BUCKET = AlteredAether.id("skyroot_quintessence_bucket");
    /** The compass points' bits, as {@link EssenceOrbBlockEntity#DX} numbers them. */
    private static final int N = 1, NE = 1 << 1, E = 1 << 2, SE = 1 << 3, S = 1 << 4, SW = 1 << 5, W = 1 << 6,
            NW = 1 << 7;

    @Override
    public String getModId() {
        return AlteredAether.MOD_ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(CAPSTONE)
                .addStoryBoard(EssencePonderText.CIRCLE.id(), EssencePonder::circle)
                .addStoryBoard(EssencePonderText.CIRCLE.id(), EssencePonder::gems)
                .addStoryBoard(EssencePonderText.CIRCLE.id(), EssencePonder::flow)
                .addStoryBoard(EssencePonderText.CHARGING.id(), EssencePonder::charging);
        helper.forComponents(PLINTH)
                .addStoryBoard(EssencePonderText.CHARGING.id(), EssencePonder::charging)
                .addStoryBoard(EssencePonderText.INFUSION.id(), EssencePonder::infusion)
                .addStoryBoard(EssencePonderText.INFUSION.id(), EssencePonder::phials);
        helper.forComponents(SKYROOT_QUINTESSENCE_BUCKET)
                .addStoryBoard(EssencePonderText.GENERATORS.id(), EssencePonder::generators)
                .addStoryBoard(EssencePonderText.GENERATORS.id(), EssencePonder::stones);
    }

    /**
     * Layout: the orb at (6,2,6); capstones on celezite blocks, N (6,2,2) and S (6,2,10) 4 out, E (11,2,6) and
     * W (1,2,6) 5 out, the diagonals 3 out each way.
     */
    private static void circle(SceneBuilder scene, SceneBuildingUtil util) {
        EssencePonderText.Scene text = EssencePonderText.CIRCLE;
        scene.title(text.id(), text.header());
        scene.configureBasePlate(0, 0, 13);
        scene.scaleSceneView(0.75F);
        scene.showBasePlate();
        scene.idle(10);

        BlockPos orb = util.grid().at(6, 2, 6);
        BlockPos[] stones = circleStones(util);
        Selection orbSel = util.select().position(orb);
        scene.world().showSection(orbSel, Direction.DOWN);
        scene.idle(15);
        scene.idle(line(scene, text, 0, util.vector().centerOf(orb)) + 10);

        // the north capstone, then where the others may stand
        scene.world().showSection(column(util, stones[0]), Direction.DOWN);
        scene.idle(10);
        scene.idle(line(scene, text, 1, util.vector().topOf(stones[0])) + 10);
        for (int point = 0; point < 8; point++) {
            boolean diagonal = (point & 1) == 1;
            int min = diagonal ? EssenceOrbBlockEntity.DIAGONAL_MIN : EssenceOrbBlockEntity.CARDINAL_MIN;
            int max = diagonal ? EssenceOrbBlockEntity.DIAGONAL_MAX : EssenceOrbBlockEntity.CARDINAL_MAX;
            for (int r = min; r <= max; r++) {
                BlockPos at = orb.offset(EssenceOrbBlockEntity.DX[point] * r, 0, EssenceOrbBlockEntity.DZ[point] * r);
                scene.overlay().chaseBoundingBoxOutline(PonderPalette.WHITE, "reach" + point + "_" + r, new AABB(at),
                        reading(text, 2));
            }
        }
        int shown = line(scene, text, 2, util.vector().topOf(stones[2]));
        scene.idle(30);
        for (int point = 1; point < 8; point++) {
            scene.world().showSection(column(util, stones[point]), Direction.DOWN);
            scene.idle(5);
        }
        scene.idle(shown + 10 - 30 - 7 * 5);
        scene.overlay().showLine(PonderPalette.GREEN, util.vector().centerOf(orb), util.vector().centerOf(stones[0]),
                reading(text, 3));
        scene.idle(line(scene, text, 3, util.vector().centerOf(util.grid().at(6, 2, 4))) + 10);

        scene.markAsFinished();
    }

    /** The circle's layout again, its capstones standing empty for their gems. */
    private static void gems(SceneBuilder scene, SceneBuildingUtil util) {
        EssencePonderText.Scene text = EssencePonderText.GEMS;
        BlockPos orb = util.grid().at(6, 2, 6);
        BlockPos[] stones = circleStones(util);
        standing(scene, util, text, orb, stones);

        // gems: one alone stays dim, its opposite lights the pair
        ItemStack zanite = item("aether:zanite_gemstone");
        ItemStack gravitite = item("altered_aether:enchanted_gravitite_ingot");
        ItemStack ambrosium = item("aether:ambrosium_shard");
        setGem(scene, util, stones[0], zanite, CapstoneGem.ZANITE, false);
        scene.idle(line(scene, text, 0, util.vector().topOf(stones[0])) + 10);
        scene.idle(line(scene, text, 1, util.vector().topOf(stones[0])) + 10);
        setGem(scene, util, stones[4], zanite, CapstoneGem.ZANITE, true);
        glow(scene, stones[0], true);
        circle(scene, util, orb, stones, N | S, null, List.of());
        scene.idle(line(scene, text, 2, util.vector().centerOf(orb)) + 10);

        // the east-west pair: a mismatch, then put right
        setGem(scene, util, stones[2], gravitite, CapstoneGem.GRAVITITE, false);
        setGem(scene, util, stones[6], ambrosium, CapstoneGem.AMBROSIUM, false);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.RED, "east", new AABB(stones[2]), reading(text, 3));
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.RED, "west", new AABB(stones[6]), reading(text, 3));
        scene.idle(line(scene, text, 3, util.vector().topOf(stones[6])) + 10);
        scene.overlay().showControls(util.vector().topOf(stones[6]), Pointing.DOWN, 20).rightClick();
        scene.idle(25);
        setGem(scene, util, stones[6], gravitite, CapstoneGem.GRAVITITE, true);
        glow(scene, stones[2], true);
        circle(scene, util, orb, stones, N | S | E | W, null, List.of());
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, "east", new AABB(stones[2]), reading(text, 4));
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, "west", new AABB(stones[6]), reading(text, 4));
        scene.idle(line(scene, text, 4, util.vector().topOf(stones[2])) + 10);

        // a gem taken back: its pair goes out
        scene.overlay().showControls(util.vector().topOf(stones[6]), Pointing.DOWN, 30).rightClick();
        scene.idle(10);
        scene.world().modifyBlock(stones[6], state -> state.setValue(EssenceCapstoneBlock.GEM, CapstoneGem.NONE)
                .setValue(EssenceCapstoneBlock.MATCHED, false), false);
        glow(scene, stones[2], false);
        circle(scene, util, orb, stones, N | S, null, List.of());
        scene.idle(line(scene, text, 5, util.vector().topOf(stones[6])) + 10);
        scene.markAsFinished();
    }

    /** The circle's layout again, every pair matched, at a Channel and then at a Wellspring. */
    private static void flow(SceneBuilder scene, SceneBuildingUtil util) {
        EssencePonderText.Scene text = EssencePonderText.FLOW;
        BlockPos orb = util.grid().at(6, 2, 6);
        BlockPos[] stones = circleStones(util);
        for (int point = 0; point < 8; point++) {
            CapstoneGem gem = (point & 1) == 1 ? CapstoneGem.AMBROSIUM
                    : (point & 3) == 0 ? CapstoneGem.ZANITE : CapstoneGem.GRAVITITE;
            scene.world().modifyBlock(stones[point], state -> state.setValue(EssenceCapstoneBlock.GEM, gem)
                    .setValue(EssenceCapstoneBlock.MATCHED, true), false);
        }
        circle(scene, util, orb, stones, 0xFF, null, List.of());
        standing(scene, util, text, orb, stones);
        scene.idle(line(scene, text, 0, util.vector().centerOf(orb)) + 10);

        // a Wellspring in its place: gold rings
        scene.world().setBlock(orb, EssenceRegistries.ESSENCE_WELLSPRING.get().defaultBlockState(), true);
        circle(scene, util, orb, stones, 0xFF, null, List.of());
        scene.idle(10);
        for (int i = 1; i <= 3; i++) {
            scene.idle(line(scene, text, i, util.vector().centerOf(orb)) + 10);
        }
        scene.markAsFinished();
    }

    /** The circle's capstones, from the north round by the east. */
    private static BlockPos[] circleStones(SceneBuildingUtil util) {
        return new BlockPos[]{util.grid().at(6, 2, 2), util.grid().at(9, 2, 3), util.grid().at(11, 2, 6),
                util.grid().at(9, 2, 9), util.grid().at(6, 2, 10), util.grid().at(3, 2, 9), util.grid().at(1, 2, 6),
                util.grid().at(3, 2, 3)};
    }

    /** Opens a scene on the circle already built. */
    private static void standing(SceneBuilder scene, SceneBuildingUtil util, EssencePonderText.Scene text, BlockPos orb,
                                 BlockPos[] stones) {
        scene.title(text.id(), text.header());
        scene.configureBasePlate(0, 0, 13);
        scene.scaleSceneView(0.75F);
        scene.showBasePlate();
        scene.idle(5);
        scene.world().showSection(util.select().position(orb), Direction.DOWN);
        for (BlockPos stone : stones) {
            scene.world().showSection(column(util, stone), Direction.DOWN);
        }
        scene.idle(20);
    }

    /**
     * Layout: the orb at (5,4,5) in a full circle of capstones on three-block pillars (cardinals 3 out, diagonals 2), a
     * plinth under it at (5,1,5), jars with rods at (8,1,1) and (0,1,4) in reach and at (0,1,0) beyond it: all on the two
     * sides nearest the camera, whose own pillar, in front of the plinth, stands aside until the end.
     */
    private static void charging(SceneBuilder scene, SceneBuildingUtil util) {
        EssencePonderText.Scene text = EssencePonderText.CHARGING;
        scene.title(text.id(), text.header());
        scene.configureBasePlate(0, 0, 11);
        scene.scaleSceneView(0.8F);
        scene.showBasePlate();
        scene.idle(10);

        BlockPos orb = util.grid().at(5, 4, 5);
        BlockPos plinth = util.grid().at(5, 1, 5);
        BlockPos[] stones = {util.grid().at(5, 4, 2), util.grid().at(7, 4, 3), util.grid().at(8, 4, 5),
                util.grid().at(7, 4, 7), util.grid().at(5, 4, 8), util.grid().at(3, 4, 7), util.grid().at(2, 4, 5),
                util.grid().at(3, 4, 3)};
        BlockPos near = util.grid().at(8, 1, 1), far = util.grid().at(0, 1, 4), out = util.grid().at(0, 1, 0);
        BlockPos front = stones[7];
        Selection frontSel = util.select().fromTo(front.getX(), 1, front.getZ(), front.getX(), 4, front.getZ());

        circle(scene, util, orb, stones, 0xFF, null, List.of());
        scene.world().showSection(util.select().position(orb), Direction.DOWN);
        for (BlockPos stone : stones) {
            scene.world().showSection(util.select().fromTo(stone.getX(), 1, stone.getZ(), stone.getX(), 4,
                    stone.getZ()), Direction.DOWN);
        }
        scene.idle(15);
        scene.idle(line(scene, text, 0, util.vector().centerOf(orb)) + 10);

        scene.world().hideSection(frontSel, Direction.UP);
        scene.idle(20);
        scene.world().showSection(util.select().position(plinth), Direction.DOWN);
        scene.idle(10);
        circle(scene, util, orb, stones, 0xFF, plinth, List.of());
        scene.idle(line(scene, text, 1, util.vector().topOf(plinth)) + 10);
        ItemStack jar = new ItemStack(BuiltInRegistries.ITEM.get(AlteredAether.id("aether_jar")));
        scene.overlay().showControls(util.vector().topOf(plinth), Pointing.DOWN, 30).rightClick().withItem(jar);
        scene.idle(10);
        scene.world().modifyBlockEntityNBT(util.select().position(plinth), EssencePlinthBlockEntity.class,
                tag -> tag.put("work", stackTag("altered_aether:aether_jar")));
        circle(scene, util, orb, stones, 0xFF, plinth, List.of(), true);
        scene.idle(line(scene, text, 2, util.vector().topOf(plinth)) + 10);

        // jars under rods in reach charge; the one beyond doesn't
        scene.world().showSection(column(util, near.above()), Direction.DOWN);
        scene.idle(10);
        circle(scene, util, orb, stones, 0xFF, plinth, List.of(near), true);
        int shown = line(scene, text, 3, util.vector().topOf(near.above()));
        charge(scene, near);
        scene.world().showSection(column(util, far.above()), Direction.DOWN);
        scene.idle(10);
        circle(scene, util, orb, stones, 0xFF, plinth, List.of(near, far), true);
        charge(scene, far);
        scene.idle(Math.max(30, shown + 10 - 10 - 2 * CHARGE_TICKS));
        scene.world().showSection(column(util, out.above()), Direction.DOWN);
        scene.idle(10);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.RED, "out", new AABB(out).expandTowards(0, 1, 0),
                reading(text, 4));
        scene.idle(line(scene, text, 4, util.vector().centerOf(out)) + 10);
        scene.idle(line(scene, text, 5, util.vector().centerOf(orb)) + 10);
        scene.idle(line(scene, text, 6, util.vector().topOf(plinth)) + 10);
        scene.world().showSection(frontSel, Direction.DOWN);
        scene.idle(30);
        scene.markAsFinished();
    }

    /**
     * Layout: the orb at (5,5,5) in a full circle of capstones holding enchanted gravitite, on four-block pillars
     * (cardinals 4 out, diagonals 3), and a plinth four blocks below it at (5,1,5). The north-west pillar, nearest the
     * camera, hides the plinth, so it stands aside until the end.
     */
    private static void infusion(SceneBuilder scene, SceneBuildingUtil util) {
        EssencePonderText.Scene text = EssencePonderText.INFUSION;
        BlockPos orb = util.grid().at(5, 5, 5);
        BlockPos plinth = util.grid().at(5, 1, 5);
        BlockPos[] stones = pillars(util);
        infusionCircle(scene, util, text, orb, stones);

        scene.world().showSection(util.select().position(plinth), Direction.DOWN);
        scene.idle(10);
        circle(scene, util, orb, stones, 0xFF, plinth, List.of());
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.WHITE, "drop",
                new AABB(plinth.above()).expandTowards(0, orb.getY() - plinth.getY() - 2, 0), reading(text, 0));
        scene.idle(line(scene, text, 0, util.vector().topOf(plinth)) + 10);

        // a stack of holystone, worked a block at a time
        scene.overlay().showControls(util.vector().topOf(plinth), Pointing.DOWN, 30).rightClick()
                .withItem(item("aether:holystone").copyWithCount(8));
        scene.idle(10);
        int stack = 8;
        plinthItems(scene, util, plinth, stackTag("aether:holystone", stack - 1), stackTag("aether:holystone", 1),
                null);
        circle(scene, util, orb, stones, 0xFF, plinth, List.of(), true);
        scene.idle(line(scene, text, 1, util.vector().topOf(plinth)) + 10);
        scene.idle(line(scene, text, 2, util.vector().topOf(plinth)) + 10);
        int shown = line(scene, text, 3, util.vector().topOf(plinth));
        for (int done = 1; done <= stack; done++) {
            scene.idle(10);
            int left = stack - done;
            plinthItems(scene, util, plinth, left > 1 ? stackTag("aether:holystone", left - 1) : null,
                    left > 0 ? stackTag("aether:holystone", 1) : null, stackTag("altered_aether:celezite", done));
        }
        circle(scene, util, orb, stones, 0xFF, plinth, List.of(), false);
        scene.idle(Math.max(20, shown + 10 - stack * 10));

        takeBack(scene, util, plinth);
        scene.idle(line(scene, text, 4, util.vector().topOf(plinth)) + 10);
        scene.world().showSection(pillar(util, stones[7]), Direction.DOWN);
        scene.idle(30);
        scene.markAsFinished();
    }

    /** The infusion's layout again, its plinth in place: a bottle, a Wellspring, and a bucket. */
    private static void phials(SceneBuilder scene, SceneBuildingUtil util) {
        EssencePonderText.Scene text = EssencePonderText.PHIALS;
        BlockPos orb = util.grid().at(5, 5, 5);
        BlockPos plinth = util.grid().at(5, 1, 5);
        BlockPos[] stones = pillars(util);
        infusionCircle(scene, util, text, orb, stones);
        scene.world().showSection(util.select().position(plinth), Direction.DOWN);
        scene.idle(15);

        scene.overlay().showControls(util.vector().topOf(plinth), Pointing.DOWN, 30).rightClick()
                .withItem(item("minecraft:glass_bottle"));
        scene.idle(10);
        plinthItems(scene, util, plinth, null, stackTag("minecraft:glass_bottle", 1), null);
        circle(scene, util, orb, stones, 0xFF, plinth, List.of(), true);
        scene.idle(line(scene, text, 0, util.vector().topOf(plinth)) + 10);
        scene.idle(line(scene, text, 1, util.vector().centerOf(orb)) + 10);
        plinthItems(scene, util, plinth, null, null, stackTag("altered_aether:quintessence_phial", 1));
        circle(scene, util, orb, stones, 0xFF, plinth, List.of(), false);
        scene.idle(20);

        // a Wellspring in its place
        scene.world().setBlock(orb, EssenceRegistries.ESSENCE_WELLSPRING.get().defaultBlockState(), true);
        circle(scene, util, orb, stones, 0xFF, plinth, List.of(), false);
        scene.idle(10);
        scene.idle(line(scene, text, 2, util.vector().centerOf(orb)) + 10);

        takeBack(scene, util, plinth);
        scene.overlay().showControls(util.vector().topOf(plinth), Pointing.DOWN, 30).rightClick()
                .withItem(item("aether:skyroot_bucket"));
        scene.idle(10);
        plinthItems(scene, util, plinth, null, stackTag("aether:skyroot_bucket", 1), null);
        circle(scene, util, orb, stones, 0xFF, plinth, List.of(), true);
        scene.idle(line(scene, text, 3, util.vector().topOf(plinth)) + 10);
        plinthItems(scene, util, plinth, null, null, stackTag("altered_aether:skyroot_quintessence_bucket", 1));
        circle(scene, util, orb, stones, 0xFF, plinth, List.of(), false);
        scene.idle(10);
        scene.idle(line(scene, text, 4, util.vector().topOf(plinth)) + 10);
        scene.world().showSection(pillar(util, stones[7]), Direction.DOWN);
        scene.idle(30);
        scene.markAsFinished();
    }

    /** The infusion circle's capstones, from the north round by the east. */
    private static BlockPos[] pillars(SceneBuildingUtil util) {
        return new BlockPos[]{util.grid().at(5, 5, 1), util.grid().at(8, 5, 2), util.grid().at(9, 5, 5),
                util.grid().at(8, 5, 8), util.grid().at(5, 5, 9), util.grid().at(2, 5, 8), util.grid().at(1, 5, 5),
                util.grid().at(2, 5, 2)};
    }

    private static Selection pillar(SceneBuildingUtil util, BlockPos top) {
        return util.select().fromTo(top.getX(), 1, top.getZ(), top.getX(), top.getY(), top.getZ());
    }

    /** Opens a scene on the infusion circle, all but the pillar in front of the plinth. */
    private static void infusionCircle(SceneBuilder scene, SceneBuildingUtil util, EssencePonderText.Scene text,
                                       BlockPos orb, BlockPos[] stones) {
        scene.title(text.id(), text.header());
        scene.configureBasePlate(0, 0, 11);
        scene.scaleSceneView(0.75F);
        scene.showBasePlate();
        scene.idle(5);
        circle(scene, util, orb, stones, 0xFF, null, List.of());
        scene.world().showSection(util.select().position(orb), Direction.DOWN);
        for (int point = 0; point < 7; point++) {
            scene.world().showSection(pillar(util, stones[point]), Direction.DOWN);
        }
        scene.idle(20);
    }

    /** What lies on the plinth, taken by hand. */
    private static void takeBack(SceneBuilder scene, SceneBuildingUtil util, BlockPos plinth) {
        scene.overlay().showControls(util.vector().topOf(plinth), Pointing.DOWN, 20).rightClick();
        scene.idle(10);
        plinthItems(scene, util, plinth, null, null, null);
        scene.idle(15);
    }

    /**
     * Layout: a two-layer skyroot floor with a one-wide channel along z=2 from x=1 to x=5. Quintessence is poured in at
     * (1,1,2) and water at (5,1,2); the stone sets at (3,1,2), over the block at (3,0,2), which the scene swaps and a
     * notch in front shows from the side. A pillar at (3,2..3,3), shown last, is poured from. Every flow and every set
     * block is placed by hand, as the game would make them.
     */
    private static void generators(SceneBuilder scene, SceneBuildingUtil util) {
        EssencePonderText.Scene text = EssencePonderText.GENERATORS;
        scene.title(text.id(), text.header());
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(0, 1, 0, 6, 1, 6), Direction.DOWN);
        // the air the poured column falls through, shown now so the fluid set there later draws
        scene.world().showSection(util.select().fromTo(3, 2, 2, 3, 3, 2), Direction.DOWN);
        scene.idle(15);

        BlockPos source = util.grid().at(1, 1, 2), middle = util.grid().at(2, 1, 2), set = util.grid().at(3, 1, 2),
                under = util.grid().at(3, 0, 2), waterEnd = util.grid().at(4, 1, 2), spring = util.grid().at(5, 1, 2);
        ItemStack bucket = item("altered_aether:skyroot_quintessence_bucket");
        ItemStack waterBucket = item("aether:skyroot_water_bucket");

        // the bucket poured: a source, and its flow down the channel
        scene.overlay().showControls(util.vector().topOf(source), Pointing.DOWN, 30).rightClick().withItem(bucket);
        scene.idle(10);
        scene.world().setBlock(source, quintessence(0), false);
        scene.idle(5);
        scene.world().setBlock(middle, quintessence(1), false);
        scene.idle(5);
        scene.world().setBlock(set, quintessence(2), false);
        scene.idle(line(scene, text, 0, util.vector().centerOf(source)) + 10);

        // water from the other end: where they meet, the flowing quintessence sets
        scene.overlay().showControls(util.vector().topOf(spring), Pointing.DOWN, 30).rightClick().withItem(waterBucket);
        scene.idle(10);
        scene.world().setBlock(spring, water(0), false);
        scene.idle(5);
        scene.world().setBlock(waterEnd, water(1), false);
        scene.idle(5);
        scene.world().setBlock(set, AetherBlocks.HOLYSTONE.get().defaultBlockState(), true);
        scene.idle(line(scene, text, 1, util.vector().centerOf(set)) + 10);
        scene.idle(line(scene, text, 2, util.vector().topOf(set)) + 10);

        // mined, it comes back
        scene.overlay().showControls(util.vector().topOf(set), Pointing.DOWN, 20).leftClick();
        scene.idle(10);
        reset(scene, set, AetherBlocks.HOLYSTONE.get().defaultBlockState());
        scene.idle(line(scene, text, 3, util.vector().topOf(set)) + 10);

        // a source poured straight against the water sets itself
        scene.overlay().showControls(util.vector().topOf(waterEnd), Pointing.DOWN, 30).rightClick().withItem(bucket);
        scene.idle(10);
        scene.world().setBlock(waterEnd, quintessence(0), false);
        scene.idle(5);
        scene.world().setBlock(waterEnd, AARegistries.NADIRITE.natural.block().get().defaultBlockState(), true);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.RED, "nadirite", new AABB(waterEnd), reading(text, 4));
        scene.idle(line(scene, text, 4, util.vector().topOf(waterEnd)) + 10);

        // the source scooped up
        scene.overlay().showControls(util.vector().topOf(source), Pointing.DOWN, 30).rightClick()
                .withItem(item("aether:skyroot_bucket"));
        scene.idle(10);
        scene.world().setBlock(source, Blocks.AIR.defaultBlockState(), false);
        scene.world().setBlock(middle, Blocks.AIR.defaultBlockState(), false);
        scene.idle(line(scene, text, 5, util.vector().centerOf(source)) + 10);
        scene.markAsFinished();
    }

    /** The generator's layout again, already running over plain blocks. */
    private static void stones(SceneBuilder scene, SceneBuildingUtil util) {
        EssencePonderText.Scene text = EssencePonderText.STONES;
        scene.title(text.id(), text.header());
        scene.configureBasePlate(0, 0, 7);
        BlockPos source = util.grid().at(1, 1, 2), middle = util.grid().at(2, 1, 2), set = util.grid().at(3, 1, 2),
                under = util.grid().at(3, 0, 2);
        ItemStack bucket = item("altered_aether:skyroot_quintessence_bucket");
        scene.world().setBlock(source, quintessence(0), false);
        scene.world().setBlock(middle, quintessence(1), false);
        scene.world().setBlock(set, AetherBlocks.HOLYSTONE.get().defaultBlockState(), false);
        scene.world().setBlock(util.grid().at(4, 1, 2), water(1), false);
        scene.world().setBlock(util.grid().at(5, 1, 2), water(0), false);
        scene.showBasePlate();
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(0, 1, 0, 6, 1, 6), Direction.DOWN);
        // the air the poured column falls through, shown now so the fluid set there later draws
        scene.world().showSection(util.select().fromTo(3, 2, 2, 3, 3, 2), Direction.DOWN);
        scene.idle(15);

        // the block below chooses the stone
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.WHITE, "under", new AABB(under), reading(text, 0));
        scene.idle(line(scene, text, 0, util.vector().centerOf(under)) + 10);
        swap(scene, util, set, under, AetherBlocks.ENCHANTED_GRAVITITE.get().defaultBlockState(),
                AARegistries.CELEZITE.natural.block().get().defaultBlockState());
        scene.idle(line(scene, text, 1, util.vector().topOf(set)) + 10);
        swap(scene, util, set, under, AetherBlocks.AMBROSIUM_BLOCK.get().defaultBlockState(),
                AARegistries.SYLICITE.natural.block().get().defaultBlockState());
        scene.idle(line(scene, text, 2, util.vector().topOf(set)) + 10);
        swap(scene, util, set, under, Blocks.ICE.defaultBlockState(), AetherBlocks.ICESTONE.get().defaultBlockState());
        scene.idle(line(scene, text, 3, util.vector().topOf(set)) + 10);

        // the source scooped up and the icestone mined, so the water runs over the ice
        scene.overlay().showControls(util.vector().topOf(source), Pointing.DOWN, 20).rightClick()
                .withItem(item("aether:skyroot_bucket"));
        scene.idle(10);
        scene.world().setBlock(source, Blocks.AIR.defaultBlockState(), false);
        scene.world().setBlock(middle, Blocks.AIR.defaultBlockState(), false);
        scene.idle(10);
        scene.overlay().showControls(util.vector().topOf(set), Pointing.DOWN, 20).leftClick();
        scene.idle(10);
        scene.world().destroyBlock(set);
        scene.idle(5);
        scene.world().setBlock(set, water(2), false);
        scene.idle(5);
        scene.world().setBlock(middle, water(3), false);
        scene.world().setBlock(source, water(4), false);
        scene.idle(10);

        // poured from above, it sets the water below
        scene.world().showSection(util.select().fromTo(3, 2, 3, 3, 3, 3), Direction.DOWN);
        scene.idle(15);
        BlockPos high = set.above(2);
        scene.overlay().showControls(util.vector().topOf(high), Pointing.DOWN, 30).rightClick().withItem(bucket);
        scene.idle(10);
        scene.world().setBlock(high, quintessence(0), false);
        scene.idle(5);
        scene.world().setBlock(set.above(), quintessence(8), false);
        scene.idle(5);
        scene.world().setBlock(set, AetherBlocks.ICESTONE.get().defaultBlockState(), true);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.WHITE, "under", new AABB(under), reading(text, 4));
        scene.idle(line(scene, text, 4, util.vector().centerOf(set)) + 10);
        scene.markAsFinished();
    }

    /** The stone at {@code set} mined, the quintessence flowing back in, and setting into {@code stone} again. */
    private static void reset(SceneBuilder scene, BlockPos set, BlockState stone) {
        scene.world().destroyBlock(set);
        scene.idle(10);
        scene.world().setBlock(set, quintessence(2), false);
        scene.idle(10);
        scene.world().setBlock(set, stone, true);
        scene.idle(10);
    }

    /** The block under the setting spot changed to {@code below}, and the stone there mined and set again. */
    private static void swap(SceneBuilder scene, SceneBuildingUtil util, BlockPos set, BlockPos under, BlockState below,
                             BlockState stone) {
        scene.overlay().showControls(util.vector().topOf(set), Pointing.DOWN, 20).leftClick();
        scene.idle(10);
        scene.world().destroyBlock(set);
        scene.idle(10);
        scene.world().setBlock(under, below, true);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, "under", new AABB(under), 40);
        scene.idle(15);
        scene.world().setBlock(set, quintessence(2), false);
        scene.idle(10);
        scene.world().setBlock(set, stone, true);
        scene.idle(10);
    }

    /** Liquid Quintessence at {@code level}, as {@link LiquidBlock#LEVEL} counts it (0 a source, 8 falling). */
    private static BlockState quintessence(int level) {
        return EssenceRegistries.LIQUID_QUINTESSENCE.get().defaultBlockState().setValue(LiquidBlock.LEVEL, level);
    }

    private static BlockState water(int level) {
        return Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, level);
    }

    /** Sets what lies on the plinth: its waiting stack, the item worked and what is done (null for none). */
    private static void plinthItems(SceneBuilder scene, SceneBuildingUtil util, BlockPos plinth,
                                    @Nullable CompoundTag input, @Nullable CompoundTag work,
                                    @Nullable CompoundTag output) {
        scene.world().modifyBlockEntityNBT(util.select().position(plinth), EssencePlinthBlockEntity.class, tag -> {
            putOrRemove(tag, "input", input);
            putOrRemove(tag, "work", work);
            putOrRemove(tag, "output", output);
        });
    }

    private static void putOrRemove(CompoundTag tag, String key, @Nullable CompoundTag value) {
        if (value == null) {
            tag.remove(key);
        } else {
            tag.put(key, value);
        }
    }

    /** A capstone with the block it stands on. */
    private static Selection column(SceneBuildingUtil util, BlockPos top) {
        return util.select().fromTo(top.getX(), top.getY() - 1, top.getZ(), top.getX(), top.getY(), top.getZ());
    }

    /** A player sets {@code gem} into the capstone at {@code at}; it glows if {@code matched}, else it stays dim. */
    private static void setGem(SceneBuilder scene, SceneBuildingUtil util, BlockPos at, ItemStack item, CapstoneGem gem,
                               boolean matched) {
        scene.overlay().showControls(util.vector().topOf(at), Pointing.DOWN, 30).rightClick().withItem(item);
        scene.idle(10);
        scene.world().modifyBlock(at, state -> state.setValue(EssenceCapstoneBlock.GEM, gem)
                .setValue(EssenceCapstoneBlock.MATCHED, matched), false);
        scene.idle(10);
    }

    private static void glow(SceneBuilder scene, BlockPos at, boolean matched) {
        scene.world().modifyBlock(at, state -> state.setValue(EssenceCapstoneBlock.MATCHED, matched), false);
    }

    private static final int CHARGE_TICKS = 48;

    /** Raises a jar's charge a step at a time to full, over {@link #CHARGE_TICKS}. */
    private static void charge(SceneBuilder scene, BlockPos jar) {
        for (int charge = 1; charge <= 4; charge++) {
            int level = charge;
            scene.idle(CHARGE_TICKS / 4);
            scene.world().modifyBlock(jar, state -> state.setValue(AetherJarBlock.CHARGE, level), false);
        }
    }

    private static void circle(SceneBuilder scene, SceneBuildingUtil util, BlockPos orb, BlockPos[] stones, int paired,
                               @Nullable BlockPos plinth, List<BlockPos> charging) {
        circle(scene, util, orb, stones, paired, plinth, charging, false);
    }

    /**
     * Hands the orb the circle the server would send it: the capstones, the working pairs ({@code paired}, which are
     * all gemmed here), the plinth and whether it is busy, and the jars charging.
     */
    private static void circle(SceneBuilder scene, SceneBuildingUtil util, BlockPos orb, BlockPos[] stones, int paired,
                               @Nullable BlockPos plinth, List<BlockPos> charging, boolean active) {
        scene.world().modifyBlockEntityNBT(util.select().position(orb),
                EssenceOrbBlockEntity.class, tag -> {
                    tag.putInt("gems", paired);
                    tag.putInt("paired", paired);
                    long[] at = new long[8];
                    for (int i = 0; i < 8; i++) {
                        at[i] = stones[i].asLong();
                    }
                    tag.putLongArray("capstones", at);
                    if (plinth != null) {
                        tag.putLong("plinth", plinth.asLong());
                    } else {
                        tag.remove("plinth");
                    }
                    tag.putBoolean("active", active);
                    tag.putLongArray("charging", charging.stream().mapToLong(BlockPos::asLong).toArray());
                });
    }

    /** One of item {@code id}, saved as an item stack is. */
    private static CompoundTag stackTag(String id) {
        return stackTag(id, 1);
    }

    /** {@code count} of item {@code id}, saved as an item stack is. */
    private static CompoundTag stackTag(String id, int count) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", id);
        tag.putInt("count", count);
        return tag;
    }

    private static ItemStack item(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
    }

    /** Shows the {@code index}th line, pointing at {@code at}, for as long as it takes to read; returns those ticks. */
    private static int line(SceneBuilder scene, EssencePonderText.Scene text, int index, Vec3 at) {
        int ticks = reading(text, index);
        scene.overlay().showText(ticks).text(text.line(index)).pointAt(at).placeNearTarget().attachKeyFrame();
        return ticks;
    }

    private static int reading(EssencePonderText.Scene text, int index) {
        return ReadingTime.of(text.line(index));
    }
}
