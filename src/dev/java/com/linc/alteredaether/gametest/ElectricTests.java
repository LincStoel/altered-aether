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
package com.linc.alteredaether.gametest;

import com.aetherteam.aether.block.AetherBlocks;
import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.config.AACommonConfig;
import com.linc.alteredaether.electric.AetherJarBlock;
import com.linc.alteredaether.electric.AetherJarBlockEntity;
import com.linc.alteredaether.electric.AetherJarItem;
import com.linc.alteredaether.electric.ElectricRegistries;
import com.linc.alteredaether.electric.SquallCapture;
import com.linc.alteredaether.electric.SquallGeneratorBlock;
import com.linc.alteredaether.electric.SquallGeneratorCore;
import com.linc.alteredaether.electric.SquallGeneratorHost;
import com.linc.alteredaether.electric.StaticBoots;
import com.linc.alteredaether.entity.Squall;
import com.linc.alteredaether.registry.AARegistries;
import com.mojang.authlib.GameProfile;
import io.wispforest.accessories.api.AccessoriesCapability;
import net.neoforged.fml.ModList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The Tempest Peaks electricity without Create: the Aether Jar's charge and its live copper, the Squall Generator's
 * fuel, jar charging, shocks and flash blasting, catching a squall both ways and the Static Boots.
 */
@GameTestHolder(AlteredAether.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ElectricTests {
    // -- the jar --

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void lightningOnARodChargesTheJarUnderIt(GameTestHelper helper) {
        BlockPos jarPos = floor(helper, new BlockPos(5, 2, 5));
        helper.setBlock(jarPos.above(), Blocks.LIGHTNING_ROD);
        AetherJarBlockEntity jar = jar(helper, jarPos);
        // a rod takes a bolt at the block over it, as ServerLevel.findLightningRod aims it
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(helper.getLevel());
        bolt.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(jarPos.above(2))));
        helper.getLevel().addFreshEntity(bolt);
        helper.succeedWhen(() -> helper.assertValueEqual(jar.energy(), AACommonConfig.JAR_STRIKE_CHARGE.get(),
                "the jar's charge after one strike"));
    }

    @GameTest(template = "arena")
    public static void fourStrikesFillAJar(GameTestHelper helper) {
        BlockPos jarPos = floor(helper, new BlockPos(5, 2, 5));
        AetherJarBlockEntity jar = jar(helper, jarPos);
        for (int i = 0; i < 4; i++) {
            jar.strike();
        }
        helper.assertValueEqual(jar.energy(), AetherJarBlockEntity.capacity(), "a jar after four strikes");
        jar.strike();
        helper.assertValueEqual(jar.energy(), AetherJarBlockEntity.capacity(), "a full jar struck again");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void cablesPutPowerInAtTheBottomAndTakeItOutAtTheTop(GameTestHelper helper) {
        BlockPos jarPos = floor(helper, new BlockPos(5, 2, 5));
        AetherJarBlockEntity jar = jar(helper, jarPos, Direction.EAST);
        jar.charge(10_000);
        BlockPos at = helper.absolutePos(jarPos);
        for (Direction side : new Direction[]{Direction.UP, Direction.DOWN, Direction.NORTH}) {
            helper.assertTrue(helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, at, side) == null,
                    "a jar on its side has energy on its " + side + " face");
        }
        IEnergyStorage top = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, at, Direction.EAST);
        IEnergyStorage bottom = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, at, Direction.WEST);
        helper.assertTrue(top != null && bottom != null, "no energy on the jar's top or bottom");
        helper.assertValueEqual(top.receiveEnergy(1_000, false), 0, "FE in at the top");
        helper.assertValueEqual(bottom.extractEnergy(1_000, false), 0, "FE out at the bottom");
        int first = top.extractEnergy(1_000_000, false);
        int second = top.extractEnergy(1_000, false);
        helper.assertValueEqual(first, Math.min(10_000, AACommonConfig.JAR_OUTPUT.get()), "FE out in one go");
        helper.assertValueEqual(second, 0, "FE out a second time in the same tick");
        helper.assertTrue(bottom.receiveEnergy(1_000, false) > 0, "the bottom took no FE in");
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void aJarPushesOutOfItsTop(GameTestHelper helper) {
        // (a jar on another jar's top, facing the same way, would merge with it; a generator's back takes FE)
        BlockPos first = floor(helper, new BlockPos(5, 2, 5));
        floor(helper, new BlockPos(6, 2, 5));
        AetherJarBlockEntity from = jar(helper, first, Direction.EAST);
        generator(helper, first.east(), Direction.EAST);
        from.charge(AetherJarBlockEntity.capacity());
        helper.succeedWhen(() -> helper.assertTrue(from.energy() < AetherJarBlockEntity.capacity(),
                "the jar gave the generator nothing"));
    }

    /**
     * A cable caches the face it found. When a second jar merges on top, the lower jar's top is no longer a face, and
     * a cable on it must see that without waiting for the chunk to reload.
     */
    @GameTest(template = "arena", timeoutTicks = 60)
    public static void aCableSeesAJarsTopGoWhenAnotherJarMergesOnIt(GameTestHelper helper) {
        BlockPos lower = floor(helper, new BlockPos(5, 2, 5));
        jar(helper, lower, Direction.UP);
        BlockCapabilityCache<IEnergyStorage, Direction> cable = BlockCapabilityCache.create(
                Capabilities.EnergyStorage.BLOCK, helper.getLevel(), helper.absolutePos(lower), Direction.UP);
        helper.assertTrue(cable.getCapability() != null, "a single jar has no top face");
        jar(helper, lower.above(), Direction.UP);
        helper.runAfterDelay(3, () -> {
            helper.assertValueEqual(((AetherJarBlockEntity) helper.getBlockEntity(lower)).volume(), 2,
                    "the two jars' volume once merged");
            helper.assertTrue(cable.getCapability() == null, "the cable still sees the old top on the lower jar");
            helper.succeed();
        });
    }

    /** Turning a generator moves its front, which takes no power; a cable at the old front must find a port now. */
    @GameTest(template = "arena")
    public static void aCableSeesAGeneratorsFrontMoveWhenItTurns(GameTestHelper helper) {
        BlockPos pos = generator(helper, floor(helper, new BlockPos(5, 2, 5)), Direction.EAST);
        BlockCapabilityCache<IEnergyStorage, Direction> cable = BlockCapabilityCache.create(
                Capabilities.EnergyStorage.BLOCK, helper.getLevel(), helper.absolutePos(pos), Direction.EAST);
        helper.assertTrue(cable.getCapability() == null, "the generator takes power at its front");
        helper.setBlock(pos, helper.getBlockState(pos).setValue(SquallGeneratorBlock.FACING, Direction.NORTH));
        helper.assertTrue(cable.getCapability() != null, "the cable still sees the old front after turning");
        helper.succeed();
    }

    // -- large jars --
    // (jars merge a tick after they are set down, so each test looks a couple of ticks later)

    @GameTest(template = "arena")
    public static void jarsInACubeMergeIntoOneLargeJar(GameTestHelper helper) {
        BlockPos corner = floor(helper, new BlockPos(4, 2, 4));
        jar(helper, corner, Direction.UP).charge(100_000);
        List<BlockPos> cube = new ArrayList<>();
        for (int y = 0; y < 2; y++) {
            for (int x = 0; x < 2; x++) {
                for (int z = 0; z < 2; z++) {
                    BlockPos at = corner.offset(x, y, z);
                    cube.add(at);
                    if (!at.equals(corner)) {
                        jar(helper, at, Direction.UP).charge(1_000);
                    }
                }
            }
        }
        int cap = AetherJarBlockEntity.capacity();
        helper.runAfterDelay(2, () -> {
            for (BlockPos at : cube) {
                AetherJarBlockEntity jar = (AetherJarBlockEntity) helper.getBlockEntity(at);
                helper.assertValueEqual(jar.energy(), 107_000, "the large jar's charge at " + at);
                helper.assertValueEqual(jar.maxEnergy(), cap * 8, "the large jar's capacity at " + at);
                helper.assertValueEqual(jar.owner().getBlockPos(), helper.absolutePos(corner), "the controller of " + at);
                BlockState state = helper.getBlockState(at);
                helper.assertValueEqual(state.getValue(AetherJarBlock.TOP), at.getY() > corner.getY(), "top at " + at);
                helper.assertValueEqual(state.getValue(AetherJarBlock.BOTTOM), at.getY() == corner.getY(),
                        "bottom at " + at);
                helper.assertTrue(!AetherJarBlock.single(state), "a block of the large jar drawn single at " + at);
            }
            // upright, the model's north is the world's north: the corner has walls north and west, none east or south
            BlockState first = helper.getBlockState(corner);
            helper.assertTrue(first.getValue(AetherJarBlock.WALLS[0]) && first.getValue(AetherJarBlock.WALLS[3])
                    && !first.getValue(AetherJarBlock.WALLS[1]) && !first.getValue(AetherJarBlock.WALLS[2]),
                    "the corner's walls: " + first);
            helper.succeed();
        });
    }

    @GameTest(template = "arena")
    public static void onlyJarsFacingOneWayInASquareMerge(GameTestHelper helper) {
        // a flat row of upright jars is no square; a column is; a turned jar on the column stays apart
        BlockPos row = floor(helper, new BlockPos(2, 2, 2));
        floor(helper, new BlockPos(3, 2, 2));
        jar(helper, row, Direction.UP);
        jar(helper, row.east(), Direction.UP);
        BlockPos column = floor(helper, new BlockPos(6, 2, 6));
        for (int y = 0; y < 3; y++) {
            jar(helper, column.above(y), Direction.UP);
        }
        jar(helper, column.above(3), Direction.NORTH);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(AetherJarBlock.single(helper.getBlockState(row)), "a jar in a flat row merged");
            AetherJarBlockEntity bottom = (AetherJarBlockEntity) helper.getBlockEntity(column);
            helper.assertValueEqual(bottom.maxEnergy(), AetherJarBlockEntity.capacity() * 3, "a column of three");
            helper.assertTrue(AetherJarBlock.single(helper.getBlockState(column.above(3))), "the turned jar merged");
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 60)
    public static void aLargeJarKeepsTogetherWhenJarsAreAddedBesideIt(GameTestHelper helper) {
        // JJ    JJ|J and J|JJ beside it on either side, never pivoting; once one of the old four is broken, the
        // JJ    rest re-form freely
        BlockPos old = new BlockPos(4, 3, 4);
        for (int x = -1; x <= 2; x++) {
            for (int z = 0; z <= 1; z++) {
                floor(helper, new BlockPos(4 + x, 2, 4 + z));
            }
        }
        for (int x = 0; x <= 1; x++) {
            for (int z = 0; z <= 1; z++) {
                jar(helper, old.offset(x, 0, z), Direction.UP);
            }
        }
        helper.runAfterDelay(2, () -> {
            jar(helper, old.offset(-1, 0, 0), Direction.UP);
            jar(helper, old.offset(-1, 0, 1), Direction.UP);
            jar(helper, old.offset(2, 0, 0), Direction.UP);
            jar(helper, old.offset(2, 0, 1), Direction.UP);
        });
        helper.runAfterDelay(4, () -> {
            AetherJarBlockEntity corner = (AetherJarBlockEntity) helper.getBlockEntity(old);
            helper.assertValueEqual(corner.maxEnergy(), 4 * AetherJarBlockEntity.capacity(), "the old 2x2 after jars beside it");
            helper.assertValueEqual(((AetherJarBlockEntity) helper.getBlockEntity(old.offset(1, 0, 1))).owner(), corner,
                    "the old 2x2's far corner");
            for (int x : new int[]{-1, 2}) {
                helper.assertTrue(AetherJarBlock.single(helper.getBlockState(old.offset(x, 0, 0))),
                        "a jar added beside the 2x2 merged, at x " + x);
            }
            helper.getLevel().destroyBlock(helper.absolutePos(old.offset(0, 0, 1)), false);
        });
        helper.runAfterDelay(6, () -> {
            // left: J  J|JJ   the old right column and the added one now make a 2x2
            //       J   |JJ
            AetherJarBlockEntity right = (AetherJarBlockEntity) helper.getBlockEntity(old.offset(1, 0, 0));
            helper.assertValueEqual(right.maxEnergy(), 4 * AetherJarBlockEntity.capacity(), "the re-formed 2x2");
            helper.assertValueEqual(((AetherJarBlockEntity) helper.getBlockEntity(old.offset(2, 0, 1))).owner(), right,
                    "the re-formed 2x2's far corner");
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void aJarStoodOnAnotherFeedsTheOneBelow(GameTestHelper helper) {
        // a 2x2 on a single jar: they can't merge, so the 2x2 charges the jar under its corner
        BlockPos corner = new BlockPos(4, 4, 4);
        for (int x = 0; x <= 1; x++) {
            for (int z = 0; z <= 1; z++) {
                jar(helper, corner.offset(x, 0, z), Direction.UP).charge(100_000);
            }
        }
        helper.runAfterDelay(2, () -> jar(helper, corner.below(), Direction.UP));
        helper.runAfterDelay(4, () -> {
            AetherJarBlockEntity below = (AetherJarBlockEntity) helper.getBlockEntity(corner.below());
            helper.assertTrue(AetherJarBlock.single(helper.getBlockState(corner.below())), "the jar below merged");
            helper.assertValueEqual(((AetherJarBlockEntity) helper.getBlockEntity(corner)).maxEnergy(),
                    4 * AetherJarBlockEntity.capacity(), "the 2x2 above");
        });
        helper.runAfterDelay(10, () -> {
            AetherJarBlockEntity below = (AetherJarBlockEntity) helper.getBlockEntity(corner.below());
            AetherJarBlockEntity above = (AetherJarBlockEntity) helper.getBlockEntity(corner);
            helper.assertTrue(below.energy() > 0, "the jar below got nothing");
            helper.assertTrue(above.energy() < 400_000, "the jar above gave nothing");
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 60)
    public static void aLargeJarGrowsWhenJarsMakeItBigger(GameTestHelper helper) {
        BlockPos corner = floor(helper, new BlockPos(4, 2, 4));
        for (int x = 0; x <= 2; x++) {
            for (int z = 0; z <= 2; z++) {
                floor(helper, new BlockPos(4 + x, 2, 4 + z));
            }
        }
        for (int x = 0; x <= 1; x++) {
            for (int z = 0; z <= 1; z++) {
                jar(helper, corner.offset(x, 0, z), Direction.UP);
            }
        }
        helper.runAfterDelay(2, () -> {
            for (int x = 0; x <= 2; x++) {
                for (int z = 0; z <= 2; z++) {
                    if (x == 2 || z == 2) {
                        jar(helper, corner.offset(x, 0, z), Direction.UP);
                    }
                }
            }
        });
        helper.runAfterDelay(4, () -> {
            AetherJarBlockEntity jar = (AetherJarBlockEntity) helper.getBlockEntity(corner);
            helper.assertValueEqual(jar.maxEnergy(), 9 * AetherJarBlockEntity.capacity(), "the 2x2 filled out to 3x3");
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 60)
    public static void aJarBrokenOutOfALargeJarTakesItsShare(GameTestHelper helper) {
        BlockPos base = floor(helper, new BlockPos(5, 2, 5));
        jar(helper, base, Direction.UP);
        jar(helper, base.above(), Direction.UP).charge(300_000);
        helper.runAfterDelay(2, () -> {
            helper.getLevel().destroyBlock(helper.absolutePos(base), true);
            AetherJarBlockEntity left = (AetherJarBlockEntity) helper.getBlockEntity(base.above());
            helper.assertValueEqual(left.energy(), 150_000, "the jar left behind");
            helper.assertTrue(AetherJarBlock.single(helper.getBlockState(base.above())), "the jar left isn't single");
        });
        helper.runAfterDelay(4, () -> {
            List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                    new AABB(helper.absolutePos(base)).inflate(2));
            helper.assertTrue(!drops.isEmpty(), "the jar dropped nothing");
            helper.assertValueEqual(AetherJarItem.energy(drops.get(0).getItem()), 150_000, "the broken jar's share");
            helper.succeed();
        });
    }

    @GameTest(template = "arena")
    public static void aChargedJarSetIntoALargeJarAddsItsCharge(GameTestHelper helper) {
        BlockPos base = floor(helper, new BlockPos(5, 2, 5));
        jar(helper, base, Direction.UP).charge(10_000);
        AetherJarBlockEntity top = jar(helper, base.above(), Direction.UP);
        // as a jar item set down: its charge goes in right after the block is placed
        ItemStack item = new ItemStack(ElectricRegistries.AETHER_JAR_ITEM.get());
        item.set(ElectricRegistries.STORED_ENERGY.get(), 5_000);
        top.applyComponentsFromItemStack(item);
        helper.runAfterDelay(2, () -> {
            helper.assertValueEqual(top.maxEnergy(), 2 * AetherJarBlockEntity.capacity(), "the jars didn't merge");
            helper.assertValueEqual(top.energy(), 15_000, "the large jar after a charged jar joined it");
            helper.succeed();
        });
    }

    @GameTest(template = "arena")
    public static void aRodOnALargeJarShowsItsNeckAndChargesTheWhole(GameTestHelper helper) {
        BlockPos corner = floor(helper, new BlockPos(4, 2, 4));
        floor(helper, new BlockPos(5, 2, 4));
        floor(helper, new BlockPos(4, 2, 5));
        floor(helper, new BlockPos(5, 2, 5));
        for (int x = 0; x < 2; x++) {
            for (int z = 0; z < 2; z++) {
                jar(helper, corner.offset(x, 0, z), Direction.UP);
            }
        }
        BlockPos far = corner.offset(1, 0, 1);
        helper.runAfterDelay(2, () -> {
            helper.setBlock(far.above(), Blocks.LIGHTNING_ROD);
            helper.assertTrue(helper.getBlockState(far).getValue(AetherJarBlock.ROD), "no neck under the rod");
            helper.assertTrue(!helper.getBlockState(corner).getValue(AetherJarBlock.ROD), "a neck with no rod");
            helper.assertValueEqual(AetherJarBlock.jarUnder(helper.getLevel(), helper.absolutePos(far.above())),
                    helper.absolutePos(far), "the jar under the rod");
            ((AetherJarBlockEntity) helper.getBlockEntity(far)).strike();
            AetherJarBlockEntity controller = (AetherJarBlockEntity) helper.getBlockEntity(corner);
            helper.assertValueEqual(controller.maxEnergy(), 4 * AetherJarBlockEntity.capacity(), "the jars didn't merge");
            helper.assertValueEqual(controller.energy(), AACommonConfig.JAR_STRIKE_CHARGE.get(), "the whole jar's charge");
            helper.setBlock(far.above(), Blocks.AIR);
            helper.assertTrue(!helper.getBlockState(far).getValue(AetherJarBlock.ROD), "the neck stayed with no rod");
            helper.succeed();
        });
    }

    @GameTest(template = "arena")
    public static void aLargeJarsFacesAndLimitsScale(GameTestHelper helper) {
        BlockPos first = floor(helper, new BlockPos(4, 2, 5));
        floor(helper, new BlockPos(5, 2, 5));
        AetherJarBlockEntity bottom = jar(helper, first, Direction.EAST);
        jar(helper, first.east(), Direction.EAST);
        bottom.charge(100_000);
        helper.runAfterDelay(2, () -> {
            var level = helper.getLevel();
            BlockPos a = helper.absolutePos(first), b = helper.absolutePos(first.east());
            helper.assertTrue(level.getCapability(Capabilities.EnergyStorage.BLOCK, a, Direction.EAST) == null,
                    "the bottom block gives out where the next block is");
            helper.assertTrue(level.getCapability(Capabilities.EnergyStorage.BLOCK, b, Direction.WEST) == null,
                    "the top block takes in where the bottom block is");
            IEnergyStorage out = level.getCapability(Capabilities.EnergyStorage.BLOCK, b, Direction.EAST);
            helper.assertValueEqual(out.extractEnergy(1_000_000, false), 2 * AACommonConfig.JAR_OUTPUT.get(),
                    "FE out of a jar two long in one tick");
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void theCreativeJarIsEndless(GameTestHelper helper) {
        BlockPos jarPos = floor(helper, new BlockPos(5, 2, 5));
        helper.setBlock(jarPos, ElectricRegistries.CREATIVE_AETHER_JAR.get());
        AetherJarBlockEntity creative = (AetherJarBlockEntity) helper.getBlockEntity(jarPos);
        AetherJarBlockEntity above = jar(helper, jarPos.above(), Direction.UP);
        IEnergyStorage top = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                helper.absolutePos(jarPos), Direction.UP);
        helper.assertValueEqual(top.extractEnergy(5_000_000, false), 5_000_000, "FE out of a creative jar");
        helper.assertValueEqual(top.extractEnergy(5_000_000, false), 5_000_000, "FE out of it again");
        helper.assertValueEqual(creative.draw(1_000_000, false), 1_000_000, "FE drawn directly");
        helper.assertValueEqual(creative.energy(), AetherJarBlockEntity.capacity(), "the creative jar's charge");
        helper.succeedWhen(() -> helper.assertTrue(above.energy() > 0, "the jar on it got nothing"));
    }

    @GameTest(template = "arena")
    public static void aRodIsOnAJarOnlyFootToTop(GameTestHelper helper) {
        BlockPos jarPos = floor(helper, new BlockPos(5, 2, 5));
        jar(helper, jarPos, Direction.EAST);
        BlockPos rod = jarPos.east();
        for (Direction pointing : Direction.values()) {
            helper.setBlock(rod, Blocks.LIGHTNING_ROD.defaultBlockState().setValue(LightningRodBlock.FACING, pointing));
            BlockPos found = AetherJarBlock.jarUnder(helper.getLevel(), helper.absolutePos(rod));
            helper.assertTrue(pointing == Direction.EAST ? helper.absolutePos(jarPos).equals(found) : found == null,
                    "a rod pointing " + pointing + " against the jar's top: " + found);
        }
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 400)
    public static void aLiveRodOnAJarShocksWhatTouchesIt(GameTestHelper helper) {
        BlockPos jarPos = floor(helper, new BlockPos(5, 2, 5));
        jar(helper, jarPos, Direction.UP).charge(AetherJarBlockEntity.capacity());
        BlockPos rod = jarPos.above();
        helper.setBlock(rod, Blocks.LIGHTNING_ROD);
        // a pen round the rod's top, so the pig stays on it
        for (Direction side : Direction.Plane.HORIZONTAL) {
            helper.setBlock(rod.above().relative(side), Blocks.GLASS);
            helper.setBlock(rod.above(2).relative(side), Blocks.GLASS);
        }
        Pig pig = helper.spawn(EntityType.PIG, Vec3.atBottomCenterOf(rod.above()));
        pig.setPersistenceRequired();
        float health = pig.getHealth();
        helper.succeedWhen(() -> helper.assertTrue(pig.getHealth() < health, "the pig on the live rod wasn't shocked"));
    }

    @GameTest(template = "arena", timeoutTicks = 40)
    public static void aBrokenJarKeepsItsCharge(GameTestHelper helper) {
        BlockPos jarPos = floor(helper, new BlockPos(5, 2, 5));
        jar(helper, jarPos).charge(123_456);
        helper.getLevel().destroyBlock(helper.absolutePos(jarPos), true);
        helper.succeedWhen(() -> {
            List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                    new AABB(helper.absolutePos(jarPos)).inflate(2));
            helper.assertTrue(!drops.isEmpty(), "the jar dropped nothing");
            helper.assertValueEqual(AetherJarItem.energy(drops.get(0).getItem()), 123_456, "the dropped jar's charge");
        });
    }

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void aJarOnCopperElectrifiesUpToTheCap(GameTestHelper helper) {
        int cap = AACommonConfig.COPPER_MAX_BLOCKS.get();
        for (int x = 0; x < 40; x++) {
            for (int z = 0; z < 3; z++) {
                helper.setBlock(new BlockPos(2 + x, 2, 2 + z), Blocks.CUT_COPPER);
            }
        }
        BlockPos jarPos = new BlockPos(2, 3, 2);
        helper.setBlock(jarPos, ElectricRegistries.AETHER_JAR.get());
        AetherJarBlockEntity jar = jar(helper, jarPos);
        jar.charge(AetherJarBlockEntity.capacity());
        helper.succeedWhen(() -> helper.assertValueEqual(jar.liveCopper(), cap, "copper blocks live"));
    }

    /**
     * A jar that runs dry on copper keeps the floor it found, dead until it is charged again, so a jar drained as fast
     * as it fills doesn't search its floor out again every tick.
     */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void aJarRunDryOnCopperKeepsItsFloor(GameTestHelper helper) {
        for (int x = 0; x < 4; x++) {
            helper.setBlock(new BlockPos(2 + x, 2, 2), Blocks.CUT_COPPER);
        }
        BlockPos jarPos = new BlockPos(2, 3, 2);
        AetherJarBlockEntity jar = jar(helper, jarPos);
        jar.charge(1_000);
        helper.runAfterDelay(5, () -> {
            helper.assertValueEqual(jar.liveCopper(), 4, "copper blocks live");
            jar.draw(jar.energy(), false);
        });
        helper.runAfterDelay(8, () -> {
            helper.assertFalse(jar.live(), "a dry jar still electrifies its copper");
            helper.assertValueEqual(jar.liveCopper(), 4, "copper blocks kept by the dry jar");
            jar.charge(1_000);
            // live again at once, with no search for the floor in between
            helper.assertTrue(jar.live(), "the jar charged again is not live at once");
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void liveCopperShocksWhatStandsOnIt(GameTestHelper helper) {
        for (int x = 0; x < 5; x++) {
            helper.setBlock(new BlockPos(2 + x, 2, 2), Blocks.COPPER_BLOCK);
        }
        BlockPos jarPos = new BlockPos(2, 3, 2);
        helper.setBlock(jarPos, ElectricRegistries.AETHER_JAR.get());
        AetherJarBlockEntity jar = jar(helper, jarPos);
        jar.charge(AetherJarBlockEntity.capacity());
        Pig pig = helper.spawn(EntityType.PIG, new Vec3(6.5, 3, 2.5));
        pig.setPersistenceRequired();
        float health = pig.getHealth();
        FakePlayer insulated = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "insulated"));
        insulated.moveTo(helper.absoluteVec(new Vec3(4.5, 3, 2.5)));
        insulated.setOnGround(true);
        insulated.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
        helper.getLevel().addNewPlayer(insulated);
        float playerHealth = insulated.getHealth();
        helper.succeedWhen(() -> {
            helper.assertTrue(pig.getHealth() < health, "the pig on live copper wasn't shocked");
            helper.assertValueEqual(insulated.getHealth(), playerHealth, "the player in leather boots' health");
            helper.assertTrue(jar.energy() < AetherJarBlockEntity.capacity(), "the copper drew nothing");
            helper.getLevel().removePlayerImmediately(insulated, Entity.RemovalReason.DISCARDED);
        });
    }

    // -- the generator --

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void aGeneratorChargesAJarThroughARodOnItsTop(GameTestHelper helper) {
        // facing north at a rod four out, the rod on the top of a jar lying on its side beyond it
        BlockPos generatorPos = generator(helper, floor(helper, new BlockPos(5, 2, 10)), Direction.NORTH);
        BlockPos rod = generatorPos.north(4);
        floor(helper, rod.below());
        helper.setBlock(rod, Blocks.LIGHTNING_ROD.defaultBlockState().setValue(LightningRodBlock.FACING, Direction.SOUTH));
        floor(helper, rod.north().below());
        AetherJarBlockEntity jar = jar(helper, rod.north(), Direction.SOUTH);
        // a jar behind the generator, as it used to be charged, now gets nothing
        floor(helper, generatorPos.south().below());
        AetherJarBlockEntity behind = jar(helper, generatorPos.south(), Direction.NORTH);
        host(helper, generatorPos).core().insert(new ItemStack(AetherBlocks.BLUE_AERCLOUD.get()));
        int perShock = com.linc.alteredaether.electric.SquallGeneratorCore.chargePerShock();
        helper.assertValueEqual(perShock, (int) Math.round(AACommonConfig.GENERATOR_ZAP_INTERVAL.get()
                * AACommonConfig.GENERATOR_FE_COST.get() * 0.75), "FE a shock puts in");
        helper.runAfterDelay(101, () -> {
            helper.assertTrue(jar.energy() >= 4 * perShock && jar.energy() <= 5 * perShock
                    && jar.energy() % perShock == 0, "the jar's charge: " + jar.energy());
            helper.assertValueEqual(behind.energy(), 0, "the charge of the jar behind it");
            int burn = host(helper, generatorPos).core().burnTime();
            helper.assertTrue(burn >= 800 - 103 && burn <= 800 - 98, "aercloud left: " + burn);
            helper.assertTrue(helper.getBlockState(generatorPos).getValue(SquallGeneratorBlock.LIT), "it isn't lit");
            helper.assertValueEqual(helper.getBlockState(generatorPos).getValue(SquallGeneratorBlock.HEAT),
                    SquallGeneratorBlock.Heat.HEATED, "its heat");
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void aGeneratorScrapesCopperAndPulsesRedstone(GameTestHelper helper) {
        BlockPos generatorPos = generator(helper, floor(helper, new BlockPos(5, 2, 5)), Direction.NORTH);
        BlockPos copper = generatorPos.north();
        helper.setBlock(copper, Blocks.OXIDIZED_COPPER);
        BlockPos lamp = floor(helper, new BlockPos(8, 2, 5));
        BlockPos second = generator(helper, lamp.south(), Direction.NORTH);
        helper.setBlock(lamp, Blocks.REDSTONE_LAMP);
        fuel(helper, generatorPos);
        fuel(helper, second);
        boolean[] lit = {false};
        helper.onEachTick(() -> lit[0] |= helper.getBlockState(lamp).getValue(RedstoneLampBlock.LIT));
        helper.succeedWhen(() -> {
            helper.assertBlockPresent(Blocks.WEATHERED_COPPER, copper);
            helper.assertTrue(lit[0], "the lamp it faces never lit");
        });
    }

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void aGeneratorFlashBlastsWhatLiesInFrontOfIt(GameTestHelper helper) {
        BlockPos generatorPos = generator(helper, floor(helper, new BlockPos(5, 2, 5)), Direction.NORTH);
        floor(helper, new BlockPos(5, 2, 4));
        fuel(helper, generatorPos);
        BlockPos front = generatorPos.north();
        ItemEntity iron = new ItemEntity(helper.getLevel(), 0, 0, 0, new ItemStack(Items.RAW_IRON, 3));
        iron.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(front)));
        iron.setDeltaMovement(Vec3.ZERO);
        helper.getLevel().addFreshEntity(iron);
        ItemEntity sand = new ItemEntity(helper.getLevel(), 0, 0, 0, new ItemStack(Items.SAND, 2));
        sand.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(front)));
        sand.setDeltaMovement(Vec3.ZERO);
        helper.getLevel().addFreshEntity(sand);
        helper.succeedWhen(() -> {
            helper.assertItemEntityCountIs(Items.IRON_INGOT, front, 1.5, 3);
            helper.assertItemEntityCountIs(Items.GLASS, front, 1.5, 2);
        });
    }

    /**
     * Like a blaze burner, the generator holds no stack of fuel: a hopper feeds it aerclouds one at a time, straight into
     * the fire, only while what is burning is under the cap, and the rest stays in the hopper.
     */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void aGeneratorTakesFuelOneAtATimeUpToItsCap(GameTestHelper helper) {
        BlockPos pos = generator(helper, floor(helper, new BlockPos(5, 2, 5)), Direction.EAST);
        helper.setBlock(pos.above(), net.minecraft.world.level.block.Blocks.HOPPER.defaultBlockState()
                .setValue(net.minecraft.world.level.block.HopperBlock.FACING, Direction.DOWN));
        ((net.minecraft.world.level.block.entity.HopperBlockEntity) helper.getBlockEntity(pos.above()))
                .setItem(0, new ItemStack(AetherBlocks.BLUE_AERCLOUD.get(), 16));
        int cloud = SquallGeneratorCore.fuelTicks(new ItemStack(AetherBlocks.BLUE_AERCLOUD.get()));
        helper.assertValueEqual(cloud, 800, "a blue aercloud's burn time");
        int most = SquallGeneratorCore.MAX_BURN / cloud;
        helper.runAfterDelay(140, () -> {
            SquallGeneratorCore core = host(helper, pos).core();
            int left = ((net.minecraft.world.level.block.entity.HopperBlockEntity) helper.getBlockEntity(pos.above()))
                    .getItem(0).getCount();
            helper.assertValueEqual(16 - left, most, "aerclouds the generator took");
            helper.assertTrue(core.burnTime() <= SquallGeneratorCore.MAX_BURN, "burn time over the cap");
            helper.assertTrue(core.items().getStackInSlot(SquallGeneratorCore.FUEL_SLOT).isEmpty(),
                    "the generator holds a stack of fuel");
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void aGeneratorShocksTwoBlocksOutButNoFurther(GameTestHelper helper) {
        BlockPos near = generator(helper, floor(helper, new BlockPos(3, 2, 8)), Direction.NORTH);
        BlockPos far = generator(helper, floor(helper, new BlockPos(7, 2, 8)), Direction.NORTH);
        helper.setBlock(near.north(2), Blocks.OXIDIZED_COPPER);
        helper.setBlock(far.north(3), Blocks.OXIDIZED_COPPER);
        fuel(helper, near);
        fuel(helper, far);
        // both shock on the same tick, so once the near copper is scraped the far one has been shocked at too
        helper.succeedWhen(() -> {
            helper.assertFalse(helper.getBlockState(near.north(2)).is(Blocks.OXIDIZED_COPPER), "copper two out unscraped");
            helper.assertBlockPresent(Blocks.OXIDIZED_COPPER, far.north(3));
        });
    }

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void aGeneratorArcsToALightningRodEightBlocksOut(GameTestHelper helper) {
        BlockPos generatorPos = generator(helper, floor(helper, new BlockPos(5, 2, 10)), Direction.NORTH);
        BlockPos rod = generatorPos.north(8);
        helper.setBlock(rod, Blocks.LIGHTNING_ROD);
        Pig pig = helper.spawn(EntityType.PIG, Vec3.atBottomCenterOf(generatorPos.north(6)));
        pig.setPersistenceRequired();
        pig.setNoAi(true);
        pig.setNoGravity(true);
        float health = pig.getHealth();
        fuel(helper, generatorPos);
        boolean[] powered = {false};
        helper.onEachTick(() -> powered[0] |= helper.getBlockState(rod).getValue(LightningRodBlock.POWERED));
        helper.succeedWhen(() -> {
            helper.assertTrue(pig.getHealth() < health, "the pig between the generator and the rod wasn't shocked");
            helper.assertTrue(powered[0], "the rod was never powered");
        });
    }

    // -- catching a squall --

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void aSquallsBoltBesideAnInsulatorCatchesIt(GameTestHelper helper) {
        BlockPos bowl = floor(helper, new BlockPos(10, 2, 10));
        helper.setBlock(bowl, ElectricRegistries.SQUALL_INSULATOR.get());
        Squall squall = helper.spawn(AARegistries.SQUALL.get(), new Vec3(10.5, 14, 10.5));
        squall.setPersistenceRequired();
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(helper.getLevel());
        // on the ground beside the bowl, where a target standing next to it would be struck
        floor(helper, new BlockPos(11, 2, 10));
        bolt.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(11, 3, 10))));
        SquallCapture.called(bolt, squall);
        helper.getLevel().addFreshEntity(bolt);
        helper.succeedWhen(() -> {
            helper.assertBlockPresent(ElectricRegistries.SQUALL_GENERATOR.get(), bowl);
            helper.assertTrue(squall.isRemoved(), "the squall is still out");
        });
    }

    /** Aerclouds are the fuel, the cold one poor and the golden one best; ambrosium no longer burns. */
    @GameTest(template = "arena")
    public static void aercloudsAreTheGeneratorsFuel(GameTestHelper helper) {
        helper.assertValueEqual(SquallGeneratorCore.fuelTicks(new ItemStack(AetherBlocks.COLD_AERCLOUD.get())), 100,
                "a cold aercloud's burn time");
        helper.assertValueEqual(SquallGeneratorCore.fuelTicks(new ItemStack(AetherBlocks.GOLDEN_AERCLOUD.get())), 4_800,
                "a golden aercloud's burn time");
        helper.assertFalse(SquallGeneratorCore.isFuel(new ItemStack(com.aetherteam.aether.item.AetherItems.AMBROSIUM_SHARD.get())),
                "ambrosium is still fuel");
        helper.assertFalse(SquallGeneratorCore.isFuel(new ItemStack(Items.COAL)), "coal is fuel");
        BlockPos pos = generator(helper, floor(helper, new BlockPos(5, 2, 5)), Direction.UP);
        ItemStack shard = new ItemStack(com.aetherteam.aether.item.AetherItems.AMBROSIUM_SHARD.get());
        helper.assertValueEqual(host(helper, pos).core().insert(shard).getCount(), 1, "ambrosium left after feeding it");
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void aSquallIsCaughtByHandAtAnyHealth(GameTestHelper helper) {
        floor(helper, new BlockPos(10, 2, 10));
        Squall squall = helper.spawn(AARegistries.SQUALL.get(), new Vec3(10.5, 6, 10.5));
        squall.setPersistenceRequired();
        FakePlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "catcher"));
        player.moveTo(helper.absoluteVec(new Vec3(12.5, 3, 10.5)));
        helper.getLevel().addNewPlayer(player);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ElectricRegistries.SQUALL_INSULATOR_ITEM.get()));
        helper.assertFalse(squall.isSpent(), "the fresh squall is spent");
        helper.assertTrue(player.getMainHandItem().interactLivingEntity(player, squall, InteractionHand.MAIN_HAND)
                .consumesAction(), "a fresh squall wasn't caught");
        helper.assertTrue(squall.isRemoved(), "the caught squall is still out");
        helper.assertTrue(player.getMainHandItem().is(ElectricRegistries.SQUALL_GENERATOR_ITEM.get()),
                "the bowl in hand didn't become a generator");
        helper.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void aSpentSquallIsCaughtByHand(GameTestHelper helper) {
        floor(helper, new BlockPos(10, 2, 10));
        Squall squall = helper.spawn(AARegistries.SQUALL.get(), new Vec3(10.5, 6, 10.5));
        squall.setPersistenceRequired();
        FakePlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "catcher"));
        player.moveTo(helper.absoluteVec(new Vec3(12.5, 3, 10.5)));
        helper.getLevel().addNewPlayer(player);
        ItemStack bowl = new ItemStack(ElectricRegistries.SQUALL_INSULATOR_ITEM.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, bowl);
        squall.setHealth(squall.getMaxHealth() * 0.2F);
        helper.succeedWhen(() -> {
            helper.assertTrue(squall.isSpent(), "the worn-down squall isn't spent");
            player.getMainHandItem().interactLivingEntity(player, squall, InteractionHand.MAIN_HAND);
            helper.assertTrue(squall.isRemoved(), "the spent squall wasn't caught");
            helper.assertTrue(player.getMainHandItem().is(ElectricRegistries.SQUALL_GENERATOR_ITEM.get()),
                    "the bowl in hand didn't become a generator");
            helper.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
        });
    }

    /**
     * With Deep Aether, its sterling aercloud superheats a generator, and its chromatic one for half as long; without
     * it, nothing superheats.
     */
    @GameTest(template = "arena")
    public static void sterlingAercloudSuperheatsWithDeepAether(GameTestHelper helper) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("deep_aether", "sterling_aercloud");
        if (!ModList.get().isLoaded("deep_aether")) {
            helper.assertTrue(BuiltInRegistries.ITEM.getDataMap(SquallGeneratorCore.SUPERHEAT).isEmpty(),
                    "superheaters without Deep Aether");
            helper.succeed();
            return;
        }
        ItemStack sterling = new ItemStack(BuiltInRegistries.ITEM.get(id));
        ItemStack chromatic = new ItemStack(BuiltInRegistries.ITEM.get(
                ResourceLocation.fromNamespaceAndPath("deep_aether", "chromatic_aercloud")));
        helper.assertValueEqual(SquallGeneratorCore.superheatTicks(sterling), 3_200, "the sterling aercloud's superheat");
        helper.assertValueEqual(SquallGeneratorCore.superheatTicks(chromatic), 1_600, "the chromatic aercloud's superheat");
        BlockPos pos = generator(helper, floor(helper, new BlockPos(5, 2, 5)), Direction.UP);
        fuel(helper, pos);
        ItemStack left = host(helper, pos).core().insert(sterling);
        helper.assertTrue(left.isEmpty(), "the generator took the sterling aercloud");
        helper.assertTrue(host(helper, pos).core().superheat() > 0, "the generator is superheated");
        helper.succeed();
    }

    // -- boots --

    @GameTest(template = "arena")
    public static void staticBootsCapBoostedJumpsOnly(GameTestHelper helper) {
        helper.assertValueEqual(StaticBoots.jumpSpeed(0.42, 0.42, 0.5), 0.42, "a plain jump");
        helper.assertTrue(Math.abs(StaticBoots.jumpSpeed(0.62, 0.42, 0.5) - 0.62 * Math.sqrt(0.5)) < 1.0E-9,
                "a boosted jump, halved in height");
        helper.assertValueEqual(StaticBoots.jumpSpeed(0.5, 0.42, 0.5), 0.42, "a small boost, kept at a plain jump");
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 40)
    public static void staticBootsResistKnockbackAndStopTheBounce(GameTestHelper helper) {
        BlockPos cloud = floor(helper, new BlockPos(5, 2, 5));
        helper.setBlock(cloud, AetherBlocks.BLUE_AERCLOUD.get());
        FakePlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "grounded"));
        player.moveTo(helper.absoluteVec(Vec3.atBottomCenterOf(cloud)));
        helper.getLevel().addNewPlayer(player);
        BlockState blue = helper.getBlockState(cloud);
        player.setDeltaMovement(0, -0.5, 0);
        blue.entityInside(helper.getLevel(), helper.absolutePos(cloud), player);
        helper.assertTrue(player.getDeltaMovement().y > 1, "a blue aercloud didn't bounce a bare-footed player");
        AccessoriesCapability.get(player).attemptToEquipAccessory(new ItemStack(ElectricRegistries.STATIC_BOOTS.get()));
        helper.succeedWhen(() -> {
            helper.assertTrue(StaticBoots.wearing(player), "the boots aren't on");
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)
                    - com.linc.alteredaether.config.AAServerConfig.STATIC_BOOTS_KNOCKBACK.get()) < 1.0E-6, "knockback resistance with the boots");
            player.setDeltaMovement(0, -0.5, 0);
            blue.entityInside(helper.getLevel(), helper.absolutePos(cloud), player);
            helper.assertTrue(player.getDeltaMovement().y <= 0, "a blue aercloud bounced a player in Static Boots");
            helper.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
        });
    }

    // -- helpers --

    /** Stone under {@code pos}, which is returned one up: where to stand a block on the floor. */
    private static BlockPos floor(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, Blocks.STONE);
        return pos.above();
    }

    private static AetherJarBlockEntity jar(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, ElectricRegistries.AETHER_JAR.get().defaultBlockState().setValue(AetherJarBlock.FACING, facing));
        return (AetherJarBlockEntity) helper.getBlockEntity(pos);
    }

    private static AetherJarBlockEntity jar(GameTestHelper helper, BlockPos pos) {
        if (!helper.getBlockState(pos).is(ElectricRegistries.AETHER_JAR.get())) {
            helper.setBlock(pos, ElectricRegistries.AETHER_JAR.get());
        }
        return (AetherJarBlockEntity) helper.getBlockEntity(pos);
    }

    private static BlockPos generator(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, ElectricRegistries.SQUALL_GENERATOR.get().defaultBlockState()
                .setValue(SquallGeneratorBlock.FACING, facing));
        return pos;
    }

    private static SquallGeneratorHost host(GameTestHelper helper, BlockPos pos) {
        return (SquallGeneratorHost) helper.getBlockEntity(pos);
    }

    private static void fuel(GameTestHelper helper, BlockPos pos) {
        host(helper, pos).core().insert(new ItemStack(AetherBlocks.BLUE_AERCLOUD.get(), 4));
    }

    private ElectricTests() {
    }
}
