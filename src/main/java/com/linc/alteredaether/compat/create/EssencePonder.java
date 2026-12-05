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
import com.linc.alteredaether.essence.CapstoneGem;
import com.linc.alteredaether.essence.EssenceCapstoneBlock;
import com.linc.alteredaether.essence.EssenceOrbBlockEntity;
import com.linc.alteredaether.essence.EssencePlinthBlockEntity;
import com.linc.alteredaether.essence.EssencePonderText;
import com.linc.alteredaether.essence.EssenceRegistries;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The essence circle's Ponder scenes, opened on a capstone (and the plinth): Channels and Wellsprings, where capstones
 * stand, the gems that pair them, and charging jars on the plinth and under rods. The schematics are
 * tools/ponder/make_essence_scenes.py's; the words are {@link EssencePonderText}'s.
 *
 * <p>Ponder runs no server, so the orb never scans its circle there: the scenes hand it the circle the server would
 * have sent ({@link #circle}), from which it draws its rings and motes, and set the capstones' glow by hand.
 */
public final class EssencePonder implements PonderPlugin {
    private static final ResourceLocation CAPSTONE = AlteredAether.id("essence_capstone");
    private static final ResourceLocation PLINTH = AlteredAether.id("essence_plinth");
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
                .addStoryBoard(EssencePonderText.CHARGING.id(), EssencePonder::charging);
        helper.forComponents(PLINTH)
                .addStoryBoard(EssencePonderText.CHARGING.id(), EssencePonder::charging);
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
        BlockPos[] stones = {util.grid().at(6, 2, 2), util.grid().at(9, 2, 3), util.grid().at(11, 2, 6),
                util.grid().at(9, 2, 9), util.grid().at(6, 2, 10), util.grid().at(3, 2, 9), util.grid().at(1, 2, 6),
                util.grid().at(3, 2, 3)};
        Selection orbSel = util.select().position(orb);
        scene.world().showSection(orbSel, Direction.DOWN);
        scene.idle(15);
        line(scene, text, 0, util.vector().centerOf(orb), 90);
        scene.idle(100);

        // the north capstone, then where the others may stand
        scene.world().showSection(column(util, stones[0]), Direction.DOWN);
        scene.idle(10);
        line(scene, text, 1, util.vector().topOf(stones[0]), 70);
        scene.idle(80);
        for (int point = 0; point < 8; point++) {
            boolean diagonal = (point & 1) == 1;
            int min = diagonal ? EssenceOrbBlockEntity.DIAGONAL_MIN : EssenceOrbBlockEntity.CARDINAL_MIN;
            int max = diagonal ? EssenceOrbBlockEntity.DIAGONAL_MAX : EssenceOrbBlockEntity.CARDINAL_MAX;
            for (int r = min; r <= max; r++) {
                BlockPos at = orb.offset(EssenceOrbBlockEntity.DX[point] * r, 0, EssenceOrbBlockEntity.DZ[point] * r);
                scene.overlay().chaseBoundingBoxOutline(PonderPalette.WHITE, "reach" + point + "_" + r, new AABB(at),
                        110);
            }
        }
        line(scene, text, 2, util.vector().topOf(stones[2]), 110);
        scene.idle(30);
        for (int point = 1; point < 8; point++) {
            scene.world().showSection(column(util, stones[point]), Direction.DOWN);
            scene.idle(5);
        }
        scene.idle(55);
        scene.overlay().showLine(PonderPalette.GREEN, util.vector().centerOf(orb), util.vector().centerOf(stones[0]),
                70);
        line(scene, text, 3, util.vector().centerOf(util.grid().at(6, 2, 4)), 70);
        scene.idle(80);

        // gems: one alone stays dim, its opposite lights the pair
        ItemStack zanite = item("aether:zanite_gemstone");
        ItemStack gravitite = item("altered_aether:enchanted_gravitite_ingot");
        ItemStack ambrosium = item("aether:ambrosium_shard");
        setGem(scene, util, stones[0], zanite, CapstoneGem.ZANITE, false);
        line(scene, text, 4, util.vector().topOf(stones[0]), 90);
        scene.idle(100);
        line(scene, text, 5, util.vector().topOf(stones[0]), 70);
        scene.idle(80);
        setGem(scene, util, stones[4], zanite, CapstoneGem.ZANITE, true);
        glow(scene, stones[0], true);
        circle(scene, util, orb, stones, N | S, null, List.of());
        line(scene, text, 6, util.vector().centerOf(orb), 90);
        scene.idle(100);

        // the east-west pair: a mismatch, then put right
        setGem(scene, util, stones[2], gravitite, CapstoneGem.GRAVITITE, false);
        setGem(scene, util, stones[6], ambrosium, CapstoneGem.AMBROSIUM, false);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.RED, "east", new AABB(stones[2]), 70);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.RED, "west", new AABB(stones[6]), 70);
        line(scene, text, 7, util.vector().topOf(stones[6]), 70);
        scene.idle(80);
        scene.overlay().showControls(util.vector().topOf(stones[6]), Pointing.DOWN, 20).rightClick();
        scene.idle(25);
        setGem(scene, util, stones[6], gravitite, CapstoneGem.GRAVITITE, true);
        glow(scene, stones[2], true);
        circle(scene, util, orb, stones, N | S | E | W, null, List.of());
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, "east", new AABB(stones[2]), 90);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, "west", new AABB(stones[6]), 90);
        line(scene, text, 8, util.vector().topOf(stones[2]), 90);
        scene.idle(100);

        // the diagonals, all ambrosium: a full circle
        for (int point : new int[]{1, 5, 3, 7}) {
            scene.overlay().showControls(util.vector().topOf(stones[point]), Pointing.DOWN, 15).rightClick()
                    .withItem(ambrosium);
            scene.idle(8);
            scene.world().modifyBlock(stones[point], state -> state.setValue(EssenceCapstoneBlock.GEM,
                    CapstoneGem.AMBROSIUM).setValue(EssenceCapstoneBlock.MATCHED, (point & 4) == 4), false);
            if ((point & 4) == 4) {
                glow(scene, stones[point - 4], true);
                circle(scene, util, orb, stones, N | S | E | W | (point == 5 ? NE | SW : NE | SW | SE | NW), null,
                        List.of());
            }
            scene.idle(10);
        }
        line(scene, text, 9, util.vector().centerOf(orb), 90);
        scene.idle(100);

        // a Wellspring in its place: gold rings
        scene.world().setBlock(orb, EssenceRegistries.ESSENCE_WELLSPRING.get().defaultBlockState(), true);
        circle(scene, util, orb, stones, 0xFF, null, List.of());
        scene.idle(10);
        line(scene, text, 10, util.vector().centerOf(orb), 90);
        scene.idle(100);
        line(scene, text, 11, util.vector().centerOf(orb), 110);
        scene.idle(120);
        line(scene, text, 12, util.vector().centerOf(orb), 90);
        scene.idle(100);

        // a gem taken back: its pair goes out
        scene.overlay().showControls(util.vector().topOf(stones[1]), Pointing.DOWN, 30).rightClick();
        scene.idle(10);
        scene.world().modifyBlock(stones[1], state -> state.setValue(EssenceCapstoneBlock.GEM, CapstoneGem.NONE)
                .setValue(EssenceCapstoneBlock.MATCHED, false), false);
        glow(scene, stones[5], false);
        circle(scene, util, orb, stones, 0xFF & ~(NE | SW), null, List.of());
        line(scene, text, 13, util.vector().topOf(stones[1]), 90);
        scene.idle(100);
        scene.markAsFinished();
    }

    /**
     * Layout: the orb at (5,4,5) in a full circle of capstones on three-block pillars (cardinals 3 out, diagonals 2), a
     * plinth under it at (5,1,5), jars with rods at (9,1,8) and (1,1,2) in reach and at (10,1,10) beyond it.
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
        BlockPos near = util.grid().at(9, 1, 8), far = util.grid().at(1, 1, 2), out = util.grid().at(10, 1, 10);

        circle(scene, util, orb, stones, 0xFF, null, List.of());
        scene.world().showSection(util.select().position(orb), Direction.DOWN);
        for (BlockPos stone : stones) {
            scene.world().showSection(util.select().fromTo(stone.getX(), 1, stone.getZ(), stone.getX(), 4,
                    stone.getZ()), Direction.DOWN);
        }
        scene.idle(15);
        line(scene, text, 0, util.vector().centerOf(orb), 70);
        scene.idle(80);

        scene.world().showSection(util.select().position(plinth), Direction.DOWN);
        scene.idle(10);
        circle(scene, util, orb, stones, 0xFF, plinth, List.of());
        line(scene, text, 1, util.vector().topOf(plinth), 80);
        scene.idle(90);
        ItemStack jar = new ItemStack(BuiltInRegistries.ITEM.get(AlteredAether.id("aether_jar")));
        scene.overlay().showControls(util.vector().topOf(plinth), Pointing.DOWN, 30).rightClick().withItem(jar);
        scene.idle(10);
        scene.world().modifyBlockEntityNBT(util.select().position(plinth), EssencePlinthBlockEntity.class,
                tag -> tag.put("work", stackTag("altered_aether:aether_jar")));
        circle(scene, util, orb, stones, 0xFF, plinth, List.of(), true);
        line(scene, text, 2, util.vector().topOf(plinth), 90);
        scene.idle(100);

        // jars under rods in reach charge; the one beyond doesn't
        scene.world().showSection(column(util, near.above()), Direction.DOWN);
        scene.idle(10);
        circle(scene, util, orb, stones, 0xFF, plinth, List.of(near), true);
        line(scene, text, 3, util.vector().topOf(near.above()), 90);
        charge(scene, near);
        scene.world().showSection(column(util, far.above()), Direction.DOWN);
        scene.idle(10);
        circle(scene, util, orb, stones, 0xFF, plinth, List.of(near, far), true);
        charge(scene, far);
        scene.idle(30);
        scene.world().showSection(column(util, out.above()), Direction.DOWN);
        scene.idle(10);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.RED, "out", new AABB(out).expandTowards(0, 1, 0), 70);
        line(scene, text, 4, util.vector().centerOf(out), 70);
        scene.idle(80);
        line(scene, text, 5, util.vector().centerOf(orb), 100);
        scene.idle(110);
        line(scene, text, 6, util.vector().topOf(plinth), 80);
        scene.idle(90);
        scene.markAsFinished();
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

    /** Raises a jar's charge a step at a time to full. */
    private static void charge(SceneBuilder scene, BlockPos jar) {
        for (int charge = 1; charge <= 4; charge++) {
            int level = charge;
            scene.idle(12);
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
        CompoundTag tag = new CompoundTag();
        tag.putString("id", id);
        tag.putInt("count", 1);
        return tag;
    }

    private static ItemStack item(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
    }

    /** The {@code index}th line of {@code text}, pointing at {@code at}. */
    private static void line(SceneBuilder scene, EssencePonderText.Scene text, int index, Vec3 at, int ticks) {
        scene.overlay().showText(ticks).text(text.line(index)).pointAt(at).placeNearTarget().attachKeyFrame();
    }
}
