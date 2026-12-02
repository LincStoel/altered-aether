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
import com.aetherteam.aether.item.AetherItems;
import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.electric.AetherJarBlock;
import com.linc.alteredaether.electric.AetherJarBlockEntity;
import com.linc.alteredaether.electric.AetherJarItem;
import com.linc.alteredaether.electric.ElectricRegistries;
import com.linc.alteredaether.essence.CapstoneGem;
import com.linc.alteredaether.essence.EssenceCapstoneBlock;
import com.linc.alteredaether.essence.EssenceCapstoneBlockEntity;
import com.linc.alteredaether.essence.EssenceKind;
import com.linc.alteredaether.essence.EssenceOrbBlockEntity;
import com.linc.alteredaether.essence.EssencePlinthBlockEntity;
import com.linc.alteredaether.essence.EssenceRegistries;
import com.linc.alteredaether.essence.QuintessencePhialItem;
import com.linc.alteredaether.registry.AARegistries;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Essence sources: what counts as a capstone of the circle, rod jars charging at the full flow each, the plinth filling
 * one jar at a time and infusing, the phial keeping its source, the orb staying put, hoppers on the plinth, and the
 * circle's healing.
 */
@GameTestHolder(AlteredAether.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EssenceTests {
    private static final BlockPos ORB = new BlockPos(24, 10, 24);

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void onlyGemmedCapstonesInSightCount(GameTestHelper helper) {
        EssenceOrbBlockEntity orb = orb(helper, ORB, EssenceKind.CHANNEL);
        capstone(helper, ORB.north(4), true);                 // N, gemmed
        capstone(helper, ORB.offset(1, 0, -1).offset(1, 0, -1), true); // NE two out, gemmed
        capstone(helper, ORB.east(3), true);                  // E, gemmed
        capstone(helper, ORB.south(6), false);                // S, no gem
        capstone(helper, ORB.west(5), true);                  // W, gemmed but walled off
        helper.setBlock(ORB.west(2), Blocks.STONE);
        capstone(helper, ORB.offset(-5, 0, -5), true);        // NW five out: too far
        capstone(helper, ORB.offset(3, 1, 3), true);          // SE but a block high
        helper.runAfterDelay(45, () -> {
            helper.assertValueEqual(orb.gems(), 0b0000_0111, "the gemmed capstones seen");
            // N, NE and E have no gemmed partner opposite (S is bare, SW empty, W walled off): none of them works
            helper.assertValueEqual(orb.pairedGems(), 0, "the working pairs");
            helper.assertValueEqual(orb.capture(), 0.0, "the capture");
            helper.assertTrue(orb.capstone(4) != null, "the ungemmed southern capstone isn't part of the circle");
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void capstonesWorkInOppositePairs(GameTestHelper helper) {
        EssenceOrbBlockEntity orb = orb(helper, ORB, EssenceKind.CHANNEL);
        capstone(helper, ORB.north(4), true);                 // N, paired with S four out
        capstone(helper, ORB.south(4), true);                 // S
        capstone(helper, ORB.east(3), true);                  // E, alone: W is bare
        capstone(helper, ORB.west(3), false);                 // W, no gem
        capstone(helper, ORB.offset(2, 0, -2), true);         // NE, alone: nothing at SW
        capstone(helper, ORB.offset(3, 0, 3), true);          // SE three out, paired with NW three out
        capstone(helper, ORB.offset(-3, 0, -3), true);        // NW (a pair at its own distance)
        capstone(helper, ORB.offset(-2, 0, 2), true);         // SW two out: NE is two out too, so they pair
        helper.runAfterDelay(45, () -> {
            helper.assertValueEqual(orb.gems(), 0b1111_1111 & ~(1 << 6), "the gemmed capstones seen");
            helper.assertValueEqual(orb.pairedGems(), 0b1011_1011, "the working pairs");
            helper.assertValueEqual(orb.capture(), 6 / 8.0, "the capture");
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void pairedCapstonesMustHoldTheSameGem(GameTestHelper helper) {
        EssenceOrbBlockEntity orb = orb(helper, ORB, EssenceKind.CHANNEL);
        capstone(helper, ORB.north(4), AetherItems.ZANITE_GEMSTONE.get());     // N zanite
        capstone(helper, ORB.south(4), AetherItems.AMBROSIUM_SHARD.get());     // S ambrosium: no match
        capstone(helper, ORB.east(4), AetherItems.AMBROSIUM_SHARD.get());      // E ambrosium
        capstone(helper, ORB.west(4), AetherItems.AMBROSIUM_SHARD.get());      // W ambrosium: a pair
        capstone(helper, ORB.offset(3, 0, -3), AARegistries.ENCHANTED_GRAVITITE_INGOT.get()); // NE
        capstone(helper, ORB.offset(-3, 0, 3), AARegistries.ENCHANTED_GRAVITITE_INGOT.get()); // SW, a pair of its own gem
        helper.runAfterDelay(45, () -> {
            helper.assertValueEqual(orb.gems(), 0b0111_0111, "the gemmed capstones seen");
            helper.assertValueEqual(orb.pairedGems(), 0b0110_0110, "the working pairs");
            helper.assertValueEqual(orb.capture(), 4 / 8.0, "the capture");
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void pairedCapstonesMustStandTheSameDistanceOut(GameTestHelper helper) {
        EssenceOrbBlockEntity orb = orb(helper, ORB, EssenceKind.CHANNEL);
        capstone(helper, ORB.north(4), true);                 // N four out
        capstone(helper, ORB.south(5), true);                 // S five out: no match
        capstone(helper, ORB.east(6), true);                  // E six out
        capstone(helper, ORB.west(6), true);                  // W six out: a pair
        capstone(helper, ORB.offset(2, 0, -2), true);         // NE two out
        capstone(helper, ORB.offset(-4, 0, 4), true);         // SW four out: no match
        helper.runAfterDelay(45, () -> {
            helper.assertValueEqual(orb.gems(), 0b0111_0111, "the gemmed capstones seen");
            helper.assertValueEqual(orb.pairedGems(), 0b0100_0100, "the working pair");
            helper.assertValueEqual(orb.capture(), 2 / 8.0, "the capture");
            helper.succeed();
        });
    }

    /**
     * The orb marks a working pair's capstones matched (they glow), and can say why each other capstone isn't: a
     * different gem opposite, a different distance, or nothing opposite.
     */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void capstonesKnowWhetherAndWhyTheyMatch(GameTestHelper helper) {
        EssenceOrbBlockEntity orb = orb(helper, ORB, EssenceKind.CHANNEL);
        Item zanite = AetherItems.ZANITE_GEMSTONE.get(), ambrosium = AetherItems.AMBROSIUM_SHARD.get();
        BlockPos north = ORB.offset(0, 0, -4), south = ORB.offset(0, 0, 4);
        BlockPos east = ORB.offset(4, 0, 0), west = ORB.offset(-4, 0, 0);
        BlockPos northEast = ORB.offset(3, 0, -3), southWest = ORB.offset(-2, 0, 2), southEast = ORB.offset(3, 0, 3);
        capstone(helper, north, zanite);
        capstone(helper, south, zanite);
        capstone(helper, east, zanite);
        capstone(helper, west, ambrosium);
        capstone(helper, northEast, zanite);
        capstone(helper, southWest, zanite);
        capstone(helper, southEast, zanite);
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(matched(helper, north) && matched(helper, south), "the north-south pair isn't lit");
            helper.assertFalse(matched(helper, east) || matched(helper, west), "a mismatched gem is lit");
            BlockPos origin = helper.absolutePos(BlockPos.ZERO);
            helper.assertValueEqual(orb.status(origin.offset(north)).status(),
                    EssenceOrbBlockEntity.CapstoneStatus.MATCHED, "the north capstone");
            helper.assertValueEqual(orb.status(origin.offset(east)).status(),
                    EssenceOrbBlockEntity.CapstoneStatus.OTHER_GEM, "the east capstone");
            helper.assertValueEqual(orb.status(origin.offset(northEast)).status(),
                    EssenceOrbBlockEntity.CapstoneStatus.OTHER_DISTANCE, "the north-east capstone");
            helper.assertValueEqual(orb.status(origin.offset(southEast)).status(),
                    EssenceOrbBlockEntity.CapstoneStatus.NO_PARTNER, "the south-east capstone");
            // taking a matched gem out puts its partner out too, at the orb's next look
            capstone(helper, south, (Item) null);
        });
        helper.runAfterDelay(60, () -> {
            helper.assertFalse(matched(helper, north), "the north capstone still lit with its partner's gem gone");
            helper.succeed();
        });
    }

    /**
     * Capstones two out on the cardinals count, and an unmatched one the circle counts goes dim (near and unmatched),
     * while a gemmed capstone far from any source stays bright as decoration.
     */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void capstonesCountFromTwoOutAndDimOnlyBesideASource(GameTestHelper helper) {
        EssenceOrbBlockEntity orb = orb(helper, ORB, EssenceKind.WELLSPRING);
        BlockPos north = ORB.north(2), south = ORB.south(2), east = ORB.east(2), lone = ORB.offset(-16, 0, -16);
        capstone(helper, north, true);
        capstone(helper, south, true);
        capstone(helper, east, true);                         // E, nothing opposite: dim
        capstone(helper, lone, true);                         // far from any source: decoration
        helper.runAfterDelay(30, () -> {
            helper.assertValueEqual(orb.pairedGems(), 0b0001_0001, "the pair two out");
            helper.assertTrue(EssenceCapstoneBlock.bright(helper.getBlockState(north)), "the matched capstone isn't lit");
            helper.assertFalse(EssenceCapstoneBlock.bright(helper.getBlockState(east)), "the lone eastern capstone isn't dim");
            helper.assertTrue(EssenceCapstoneBlock.bright(helper.getBlockState(lone)), "a decorative capstone went dim");
            helper.succeed();
        });
    }

    private static boolean matched(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).getValue(EssenceCapstoneBlock.MATCHED);
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void rodJarsInReachShareTheFlowAlike(GameTestHelper helper) {
        orb(helper, ORB, EssenceKind.CHANNEL);
        circle(helper, ORB);
        AetherJarBlockEntity near = rodJar(helper, ORB.offset(2, -3, 0));
        AetherJarBlockEntity far = rodJar(helper, ORB.offset(-4, -6, 4));
        AetherJarBlockEntity outside = rodJar(helper, ORB.offset(7, -3, 0));
        AetherJarBlockEntity tooLow = rodJar(helper, ORB.offset(0, -8, 2));
        AetherJarBlockEntity bare = jar(helper, ORB.offset(-2, -2, 0), Direction.UP);
        helper.runAfterDelay(120, () -> {
            helper.assertTrue(near.energy() > 0, "the near jar has no charge");
            helper.assertValueEqual(far.energy(), near.energy(), "the far jar's charge against the near one's");
            helper.assertValueEqual(outside.energy(), 0, "the charge of a jar seven out");
            helper.assertValueEqual(tooLow.energy(), 0, "the charge of a jar eight down");
            helper.assertValueEqual(bare.energy(), 0, "the charge of a jar without a rod");
            helper.succeed();
        });
    }

    /**
     * An orb's flow is shared among the rods it charges: two jars together take what one alone would, and a large jar
     * with a rod on each of its four tops takes no more than that either (four shares of the same flow). Each orb's flow
     * breathes on its own phase, so it is all one orb, measured a stage at a time over windows of ten pours, where its
     * breath hardly moves.
     */
    @GameTest(template = "arena", timeoutTicks = 520)
    public static void oneOrbsFlowIsSharedAmongItsRods(GameTestHelper helper) {
        orb(helper, ORB, EssenceKind.CHANNEL).setFlow(40);
        circle(helper, ORB);
        BlockPos aPos = ORB.offset(2, -3, 0), bPos = ORB.offset(-2, -3, 0), corner = ORB.offset(1, -3, 1);
        AetherJarBlockEntity a = rodJar(helper, aPos);
        int[] at = new int[3];
        double[] alone = new double[1];
        // the orb finds its circle and jars on its own schedule, within two seconds
        helper.runAfterDelay(60, () -> at[0] = a.energy());
        helper.runAfterDelay(160, () -> {
            alone[0] = a.energy() - at[0];
            helper.assertTrue(alone[0] > 0, "the lone jar gained no charge");
            rodJar(helper, bPos);
        });
        helper.runAfterDelay(220, () -> {
            at[0] = a.energy();
            at[1] = ((AetherJarBlockEntity) helper.getBlockEntity(bPos)).energy();
        });
        helper.runAfterDelay(320, () -> {
            double gainA = a.energy() - at[0];
            double gainB = ((AetherJarBlockEntity) helper.getBlockEntity(bPos)).energy() - at[1];
            helper.assertTrue(Math.abs(gainA + gainB - alone[0]) <= alone[0] * 0.05,
                    "two jars gained " + (gainA + gainB) + " where one alone gained " + alone[0]);
            helper.assertTrue(Math.abs(gainA - gainB) <= alone[0] * 0.02,
                    "the pair split unevenly: " + gainA + " and " + gainB);
            for (BlockPos jar : new BlockPos[]{aPos, bPos}) {
                helper.setBlock(jar.above(), Blocks.AIR);
                helper.setBlock(jar, Blocks.AIR);
            }
            for (int x = 0; x <= 1; x++) {
                for (int z = 0; z <= 1; z++) {
                    rodJar(helper, corner.offset(x, 0, z));
                }
            }
        });
        helper.runAfterDelay(380, () -> {
            AetherJarBlockEntity big = (AetherJarBlockEntity) helper.getBlockEntity(corner);
            helper.assertValueEqual(big.volume(), 4, "the large jar's size");
            at[2] = big.energy();
        });
        helper.runAfterDelay(480, () -> {
            double gained = ((AetherJarBlockEntity) helper.getBlockEntity(corner)).energy() - at[2];
            helper.assertTrue(Math.abs(gained - alone[0]) <= alone[0] * 0.05,
                    "the large jar gained " + gained + " where one alone gained " + alone[0]);
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 300)
    public static void thePlinthFillsOneJarAtATime(GameTestHelper helper) {
        orb(helper, ORB, EssenceKind.WELLSPRING);
        circle(helper, ORB);
        EssencePlinthBlockEntity plinth = plinth(helper, ORB.below(4));
        ItemStack jars = new ItemStack(ElectricRegistries.AETHER_JAR_ITEM.get(), 2);
        jars.set(ElectricRegistries.STORED_ENERGY.get(), AetherJarBlockEntity.capacity() - 200);
        helper.assertTrue(plinth.insert(jars, false).isEmpty(), "the plinth took the jars");
        helper.assertValueEqual(plinth.work().getCount(), 1, "jars worked at once");
        helper.assertValueEqual(plinth.input().getCount(), 1, "jars waiting");
        helper.succeedWhen(() -> {
            helper.assertValueEqual(plinth.output().getCount(), 2, "full jars");
            helper.assertValueEqual(AetherJarItem.energy(plinth.output()), AetherJarBlockEntity.capacity(),
                    "their charge");
            helper.assertTrue(plinth.work().isEmpty() && plinth.input().isEmpty(), "jars left behind");
        });
    }

    @GameTest(template = "arena", timeoutTicks = 400)
    public static void aCircleInfusesHolystoneIntoCelezite(GameTestHelper helper) {
        EssenceOrbBlockEntity orb = orb(helper, ORB, EssenceKind.CHANNEL);
        orb.setGrade(0.99);
        circle(helper, ORB);
        EssencePlinthBlockEntity plinth = plinth(helper, ORB.below(2));
        plinth.insert(new ItemStack(AetherBlocks.HOLYSTONE.get(), 3), false);
        helper.succeedWhen(() -> {
            helper.assertTrue(plinth.output().is(AARegistries.CELEZITE.natural.block().get().asItem()),
                    "the output: " + plinth.output());
            helper.assertValueEqual(plinth.output().getCount(), 3, "celezite made");
        });
    }

    @GameTest(template = "arena", timeoutTicks = 40)
    public static void infusionCostsWhatTheRecipeSays(GameTestHelper helper) {
        EssencePlinthBlockEntity plinth = plinth(helper, new BlockPos(10, 2, 10));
        plinth.insert(new ItemStack(AetherBlocks.HOLYSTONE.get(), 2), false);
        plinth.feed(249, EssenceKind.CHANNEL);
        helper.assertTrue(plinth.output().isEmpty(), "holystone infused short of its cost");
        plinth.feed(1, EssenceKind.CHANNEL);
        helper.assertValueEqual(plinth.output().getCount(), 1, "celezite after the full cost");
        // a phial remembers where it was drawn
        EssencePlinthBlockEntity bottles = plinth(helper, new BlockPos(14, 2, 10));
        bottles.insert(new ItemStack(Items.GLASS_BOTTLE), false);
        bottles.feed(100_000, EssenceKind.WELLSPRING);
        helper.assertTrue(bottles.output().is(EssenceRegistries.QUINTESSENCE_PHIAL.get()), "no phial: " + bottles.output());
        helper.assertValueEqual(QuintessencePhialItem.source(bottles.output()), EssenceKind.WELLSPRING, "its source");
        // the plinth turns away what it can't work
        helper.assertTrue(!plinth.accepts(new ItemStack(Items.DIRT)), "the plinth took dirt");
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void hoppersFeedAndEmptyThePlinth(GameTestHelper helper) {
        BlockPos plinthPos = new BlockPos(10, 3, 10);
        helper.setBlock(plinthPos.below(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        EssencePlinthBlockEntity plinth = plinth(helper, plinthPos);
        helper.setBlock(plinthPos.above(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        ((HopperBlockEntity) helper.getBlockEntity(plinthPos.above())).setItem(0,
                new ItemStack(AetherBlocks.HOLYSTONE.get(), 2));
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(!plinth.work().isEmpty(), "the hopper put nothing in");
            plinth.feed(250, EssenceKind.CHANNEL);
        });
        helper.runAfterDelay(60, () -> {
            HopperBlockEntity below = (HopperBlockEntity) helper.getBlockEntity(plinthPos.below());
            boolean got = false;
            for (int i = 0; i < below.getContainerSize(); i++) {
                got |= below.getItem(i).is(AARegistries.CELEZITE.natural.block().get().asItem());
            }
            helper.assertTrue(got, "the hopper below took no celezite");
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 60)
    public static void theOrbCannotBeMovedOrBroken(GameTestHelper helper) {
        BlockPos at = new BlockPos(10, 3, 10);
        helper.setBlock(at.below(), Blocks.STONE);
        orb(helper, at, EssenceKind.WELLSPRING);
        helper.assertTrue(helper.getBlockState(at).getDestroySpeed(helper.getLevel(), helper.absolutePos(at)) < 0,
                "the orb can be broken");
        helper.setBlock(at.west(), Blocks.PISTON.defaultBlockState().setValue(DirectionalBlock.FACING, Direction.EAST));
        helper.setBlock(at.west(2), Blocks.REDSTONE_BLOCK);
        helper.runAfterDelay(20, () -> {
            helper.assertBlockPresent(EssenceRegistries.ESSENCE_WELLSPRING.get(), at);
            helper.assertTrue(!helper.getBlockState(at.west()).getValue(PistonBaseBlock.EXTENDED),
                    "the piston pushed the orb");
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void theCircleHealsPlayersInIt(GameTestHelper helper) {
        orb(helper, ORB, EssenceKind.WELLSPRING);
        circle(helper, ORB);
        helper.setBlock(ORB.below(3), Blocks.STONE);
        FakePlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "pilgrim"));
        player.moveTo(helper.absoluteVec(new Vec3(ORB.getX() + 0.5, ORB.getY() - 2, ORB.getZ() + 0.5)));
        helper.getLevel().addNewPlayer(player);
        player.setHealth(10);
        helper.runAfterDelay(150, () -> {
            float health = player.getHealth();
            helper.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
            helper.assertTrue(health > 10, "the circle healed nothing: " + health);
            helper.succeed();
        });
    }

    // -- helpers --

    private static EssenceOrbBlockEntity orb(GameTestHelper helper, BlockPos pos, EssenceKind kind) {
        helper.setBlock(pos, kind == EssenceKind.CHANNEL ? EssenceRegistries.ESSENCE_CHANNEL.get()
                : EssenceRegistries.ESSENCE_WELLSPRING.get());
        return (EssenceOrbBlockEntity) helper.getBlockEntity(pos);
    }

    /** A capstone at {@code pos}, with a zanite gem if {@code gem}. */
    private static void capstone(GameTestHelper helper, BlockPos pos, boolean gem) {
        capstone(helper, pos, gem ? AetherItems.ZANITE_GEMSTONE.get() : null);
    }

    private static void capstone(GameTestHelper helper, BlockPos pos, @Nullable Item gem) {
        ItemStack stack = gem == null ? ItemStack.EMPTY : new ItemStack(gem);
        helper.setBlock(pos, EssenceRegistries.ESSENCE_CAPSTONE.get().defaultBlockState()
                .setValue(EssenceCapstoneBlock.GEM, CapstoneGem.of(stack)));
        if (gem != null) {
            ((EssenceCapstoneBlockEntity) helper.getBlockEntity(pos)).setGem(stack);
        }
    }

    /** All eight capstones, gemmed: four out on the cardinals, three each way on the diagonals. */
    private static void circle(GameTestHelper helper, BlockPos orb) {
        for (int point = 0; point < 8; point++) {
            int r = (point & 1) == 0 ? 4 : 3;
            capstone(helper, orb.offset(EssenceOrbBlockEntity.DX[point] * r, 0, EssenceOrbBlockEntity.DZ[point] * r),
                    true);
        }
    }

    private static EssencePlinthBlockEntity plinth(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, EssenceRegistries.ESSENCE_PLINTH.get());
        return (EssencePlinthBlockEntity) helper.getBlockEntity(pos);
    }

    private static AetherJarBlockEntity jar(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, ElectricRegistries.AETHER_JAR.get().defaultBlockState().setValue(AetherJarBlock.FACING, facing));
        return (AetherJarBlockEntity) helper.getBlockEntity(pos);
    }

    /** An upright jar with a lightning rod on its top. */
    private static AetherJarBlockEntity rodJar(GameTestHelper helper, BlockPos pos) {
        AetherJarBlockEntity jar = jar(helper, pos, Direction.UP);
        helper.setBlock(pos.above(), Blocks.LIGHTNING_ROD);
        return jar;
    }

    private EssenceTests() {
    }
}
