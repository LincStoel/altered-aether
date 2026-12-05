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

import com.linc.alteredaether.compat.CreateSolar;
import com.linc.alteredaether.compat.create.solar.SolarReceiverBlockEntity;
import com.linc.alteredaether.compat.create.solar.LensAim;
import com.linc.alteredaether.compat.create.solar.SolarReceiverBlock;
import com.linc.alteredaether.compat.create.solar.SolarSun;
import net.minecraft.world.phys.Vec3;
import com.linc.alteredaether.compat.create.solar.ZaniteLensBlockEntity;
import net.minecraft.world.level.block.Blocks;
import com.linc.alteredaether.compat.create.solar.SteamFluidType;
import com.linc.alteredaether.config.AACommonConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import com.simibubi.create.content.fluids.tank.BoilerData;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** The Create side of {@link CreateSolarTests}; loaded only when Create is. */
final class CreateSolarCheck {
    private static final BlockPos TANK = new BlockPos(5, 3, 5);

    /** 30 mB of steam a tick into a boiler with no heater and no water runs it at heat 3, with water for 3. */
    static void boilerTakesSteam(GameTestHelper helper) {
        boiler(helper);
        feed(helper, 30, 1, 100);
        helper.runAfterDelay(80, () -> {
            BoilerData boiler = boilerData(helper);
            helper.assertTrue(boiler.isActive(), "the boiler runs an engine");
            helper.assertValueEqual(boiler.activeHeat, 3, "heat from 30 mB/t of steam");
            helper.assertTrue(boiler.waterSupply >= 30, "the steam counts as water: " + boiler.waterSupply);
            helper.assertTrue(boiler.getMaxHeatLevelForWaterSupply() >= 3, "water enough for its heat");
            helper.succeed();
        });
    }

    /** A seething blaze burner gives heat 2 until steam comes; then 10 mB/t of steam gives 1, and the burner none. */
    static void steamReplacesHeaters(GameTestHelper helper) {
        boiler(helper);
        BlockPos burner = TANK.below();
        helper.setBlock(burner, block("blaze_burner").defaultBlockState()
                .setValue(BlazeBurnerBlock.HEAT_LEVEL, BlazeBurnerBlock.HeatLevel.SEETHING));
        ((BlazeBurnerBlockEntity) helper.getBlockEntity(burner)).isCreative = true;
        helper.runAfterDelay(20, () ->
                helper.assertValueEqual(boilerData(helper).activeHeat, 2, "heat from the burner alone"));
        // scheduled now: a delay asked for from inside a scheduled task runs early
        feed(helper, 10, 21, 140);
        helper.runAfterDelay(110, () -> {
            helper.assertValueEqual(boilerData(helper).activeHeat, 1, "heat from the steam alone");
            helper.succeed();
        });
    }

    /** The boiler's pipes take steam and water, but no other fluid. */
    static void boilerTakesOnlySteamAndWater(GameTestHelper helper) {
        boiler(helper);
        helper.runAfterDelay(5, () -> {
            IFluidHandler pipe = boilerPipe(helper);
            helper.assertValueEqual(pipe.fill(steam(100), IFluidHandler.FluidAction.SIMULATE), 100, "steam piped in");
            helper.assertValueEqual(pipe.fill(new FluidStack(Fluids.WATER, 100), IFluidHandler.FluidAction.SIMULATE),
                    100, "water piped in");
            helper.assertValueEqual(pipe.fill(new FluidStack(Fluids.LAVA, 100), IFluidHandler.FluidAction.SIMULATE),
                    0, "lava piped in");
            helper.succeed();
        });
    }

    /** A one-block tank with a steam engine on its north side: a boiler. */
    private static void boiler(GameTestHelper helper) {
        helper.setBlock(TANK, block("fluid_tank"));
        helper.setBlock(TANK.north(), block("steam_engine").defaultBlockState()
                .setValue(BlockStateProperties.ATTACH_FACE, AttachFace.WALL)
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }

    /** Pipes {@code perTick} mB of steam into the boiler every tick from tick {@code from} to {@code to}. */
    private static void feed(GameTestHelper helper, int perTick, int from, int to) {
        for (int t = from; t <= to; t++) {
            helper.runAfterDelay(t, () -> boilerPipe(helper).fill(steam(perTick), IFluidHandler.FluidAction.EXECUTE));
        }
    }

    private static IFluidHandler boilerPipe(GameTestHelper helper) {
        IFluidHandler handler = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,
                helper.absolutePos(TANK), Direction.WEST);
        if (handler == null) {
            throw new net.minecraft.gametest.framework.GameTestAssertException("the boiler has no pipe handler");
        }
        return handler;
    }

    private static BoilerData boilerData(GameTestHelper helper) {
        return ((FluidTankBlockEntity) helper.getBlockEntity(TANK)).getControllerBE().boiler;
    }

    private static Block block(String name) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", name));
    }

    // -- the receiver --

    private static final BlockPos BASE = new BlockPos(4, 2, 4);

    /**
     * Three receiver blocks stacked: one receiver three high, its master the bottom block. Pipes join at the top of the
     * top block and the bottom of the bottom block, each taking water in; nowhere else.
     */
    static void oneWideReceiver(GameTestHelper helper) {
        column(helper, BASE, 1, 3);
        helper.succeedWhen(() -> {
            SolarReceiverBlockEntity master = receiver(helper, BASE);
            helper.assertTrue(master.isMaster(), "the bottom block leads");
            helper.assertValueEqual(master.width(), 1, "width");
            helper.assertValueEqual(master.layers(), 3, "layers");
            IFluidHandler top = receiver(helper, BASE.above(2)).port(Direction.UP);
            helper.assertTrue(top != null, "the top takes pipes");
            helper.assertValueEqual(top.fill(new FluidStack(Fluids.WATER, 100), IFluidHandler.FluidAction.EXECUTE),
                    100, "water piped into the top");
            IFluidHandler bottom = master.port(Direction.DOWN);
            helper.assertTrue(bottom != null, "the bottom takes pipes");
            helper.assertValueEqual(bottom.fill(new FluidStack(Fluids.WATER, 100), IFluidHandler.FluidAction.EXECUTE),
                    100, "water piped into the bottom");
            helper.assertValueEqual(master.waterTank().getFluidAmount(), 200, "water at the master");
            helper.assertTrue(master.port(Direction.NORTH) == null, "no pipe on a side");
            helper.assertTrue(master.port(Direction.UP) == null, "no pipe between blocks");
            helper.assertTrue(receiver(helper, BASE.above()).port(Direction.UP) == null, "none in the middle");
            helper.assertTrue(receiver(helper, BASE.above(2)).port(Direction.EAST) == null, "none on the top's side");
            helper.assertValueEqual(master.waterTank().getCapacity(), 3 * SolarReceiverBlockEntity.CAPACITY_PER_BLOCK,
                    "the tank grows with the receiver");
        });
    }

    /** A 3x3 two high: one receiver, three wide and two high. */
    static void threeWideReceiver(GameTestHelper helper) {
        column(helper, BASE, 3, 2);
        helper.succeedWhen(() -> {
            SolarReceiverBlockEntity master = receiver(helper, BASE);
            helper.assertValueEqual(master.width(), 3, "width");
            helper.assertValueEqual(master.layers(), 2, "layers");
            helper.assertValueEqual(receiver(helper, BASE.offset(2, 1, 2)).masterPos(), helper.absolutePos(BASE),
                    "the far top corner's master");
            helper.assertTrue(receiver(helper, BASE.offset(2, 1, 2)).port(Direction.UP) != null, "every top face pipes");
        });
    }

    /** One block on its own is a receiver one block big. */
    static void lone(GameTestHelper helper) {
        helper.setBlock(BASE, CreateSolar.SOLAR_RECEIVER.get());
        helper.succeedWhen(() -> {
            SolarReceiverBlockEntity master = receiver(helper, BASE);
            helper.assertTrue(master.isMaster(), "it leads itself");
            helper.assertValueEqual(master.blocks(), 1, "one block");
            helper.assertTrue(master.port(Direction.UP) != null && master.port(Direction.DOWN) != null,
                    "piped top and bottom");
        });
    }

    /** A 2x2 with a corner missing can't be one wide receiver: each block stands alone. */
    static void raggedBottom(GameTestHelper helper) {
        helper.setBlock(BASE, CreateSolar.SOLAR_RECEIVER.get());
        helper.setBlock(BASE.east(), CreateSolar.SOLAR_RECEIVER.get());
        helper.setBlock(BASE.south(), CreateSolar.SOLAR_RECEIVER.get());
        helper.succeedWhen(() -> {
            helper.assertValueEqual(receiver(helper, BASE).width(), 1, "the corner's width");
            helper.assertTrue(receiver(helper, BASE.east()).isMaster(), "the east block leads its own");
            helper.assertTrue(receiver(helper, BASE.south()).isMaster(), "the south block leads its own");
        });
    }

    /**
     * Breaking one top block of a 2x2x2 receiver leaves it one layer high; the three blocks left over stand alone, and
     * the water is shared out by size, none lost.
     */
    static void breakTop(GameTestHelper helper) {
        column(helper, BASE, 2, 2);
        helper.runAfterDelay(5, () -> {
            receiver(helper, BASE).fluids().fill(new FluidStack(Fluids.WATER, 700), IFluidHandler.FluidAction.EXECUTE);
            helper.setBlock(BASE.above(), net.minecraft.world.level.block.Blocks.AIR);
            helper.runAfterDelay(5, () -> {
                SolarReceiverBlockEntity master = receiver(helper, BASE);
                helper.assertValueEqual(master.width(), 2, "width");
                helper.assertValueEqual(master.layers(), 1, "layers");
                helper.assertValueEqual(master.waterTank().getFluidAmount(), 400, "its share of the water");
                SolarReceiverBlockEntity left = receiver(helper, BASE.offset(1, 1, 1));
                helper.assertTrue(left.isMaster(), "a block left over leads its own");
                helper.assertValueEqual(left.waterTank().getFluidAmount(), 100, "and has its share");
                helper.succeed();
            });
        });
    }

    /**
     * Adding a block beside a 2x2x3 receiver and taking one off its top re-tiles it, but never invalidates the
     * capability a pipe under its bottom holds: Create's pumps keep the capability cache they found and, once it is
     * invalidated, never look again, so the pump would stop for good. The cache still drains steam afterwards.
     */
    static void reshapeKeepsCapability(GameTestHelper helper) {
        column(helper, BASE, 2, 3);
        boolean[] invalidated = {false};
        net.neoforged.neoforge.capabilities.BlockCapabilityCache<IFluidHandler, Direction>[] cache =
                new net.neoforged.neoforge.capabilities.BlockCapabilityCache[1];
        helper.runAfterDelay(5, () -> {
            cache[0] = net.neoforged.neoforge.capabilities.BlockCapabilityCache.create(
                    Capabilities.FluidHandler.BLOCK, helper.getLevel(), helper.absolutePos(BASE), Direction.DOWN,
                    () -> true, () -> invalidated[0] = true);
            helper.assertTrue(cache[0].getCapability() != null, "the bottom takes a pipe");
            receiver(helper, BASE).steamTank().fill(steam(1200), IFluidHandler.FluidAction.EXECUTE);
            helper.setBlock(BASE.offset(2, 0, 0), CreateSolar.SOLAR_RECEIVER.get());
        });
        helper.runAfterDelay(10, () -> helper.setBlock(BASE.offset(2, 0, 0), Blocks.AIR));
        helper.runAfterDelay(15, () -> helper.setBlock(BASE.offset(1, 2, 1), Blocks.AIR));
        helper.runAfterDelay(20, () -> {
            helper.assertFalse(invalidated[0], "re-tiling invalidated the pipe's capability");
            IFluidHandler port = cache[0].getCapability();
            helper.assertTrue(port != null, "the bottom still takes a pipe");
            helper.assertTrue(port.drain(100, IFluidHandler.FluidAction.EXECUTE).getAmount() > 0,
                    "steam still drains from the bottom");
            helper.assertTrue(receiver(helper, BASE).port(Direction.NORTH) == null
                    && receiver(helper, BASE).capability(Direction.NORTH) == null, "still no pipe on a side");
            helper.succeed();
        });
    }

    /**
     * A receiver placed on top of a 2x2 receiver fills the whole layer when the player holds enough (taking one each),
     * and only its own block when they hold too few.
     */
    static void placeLayer(GameTestHelper helper, int held, int expectedPlaced) {
        column(helper, BASE, 2, 1);
        helper.runAfterDelay(5, () -> {
            net.minecraft.world.entity.player.Player player =
                    net.neoforged.neoforge.common.util.FakePlayerFactory.get(helper.getLevel(),
                            new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "solar_placer"));
            net.minecraft.world.item.ItemStack stack = new net.minecraft.world.item.ItemStack(
                    CreateSolar.SOLAR_RECEIVER_ITEM.get(), held);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
            BlockPos top = helper.absolutePos(BASE.offset(1, 0, 1));
            stack.useOn(new net.minecraft.world.item.context.UseOnContext(player,
                    net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(
                            Vec3.atCenterOf(top).add(0, 0.5, 0), Direction.UP, top, false)));
            int placed = 0;
            for (int x = 0; x < 2; x++) {
                for (int z = 0; z < 2; z++) {
                    if (SolarReceiverBlock.isReceiver(helper.getBlockState(BASE.offset(x, 1, z)))) {
                        placed++;
                    }
                }
            }
            helper.assertValueEqual(placed, expectedPlaced, "receiver blocks placed in the new layer");
            helper.assertValueEqual(stack.getCount(), held - expectedPlaced, "receivers taken from the stack");
            helper.runAfterDelay(5, () -> {
                if (expectedPlaced == 4) {
                    helper.assertValueEqual(receiver(helper, BASE).layers(), 2, "the receiver grows a layer");
                }
                helper.succeed();
            });
        });
    }

    // -- the field --

    static void sunRamp(GameTestHelper helper) {
        helper.assertValueEqual(SolarSun.ramp(-5, 30), 0.0F, "below the horizon");
        helper.assertValueEqual(SolarSun.ramp(0, 30), 0.0F, "at the horizon");
        helper.assertValueEqual(SolarSun.ramp(15, 30), 0.5F, "halfway up the ramp");
        helper.assertValueEqual(SolarSun.ramp(60, 30), 1.0F, "high sun");
        helper.assertTrue(Math.abs(SolarSun.elevation(0) - 90) < 0.01F, "noon is overhead");
        helper.assertTrue(Math.abs(SolarSun.elevation((float) Math.PI / 2)) < 0.01F, "sunset is on the horizon");
        helper.succeed();
    }

    static void heatFormula(GameTestHelper helper) {
        // the defaults: 16 lenses a heat level, 6 heat a block, 18 a receiver
        helper.assertValueEqual(SolarReceiverBlockEntity.heatFor(288, 3), 18.0F, "288 lenses, 3 blocks");
        helper.assertValueEqual(SolarReceiverBlockEntity.heatFor(288, 1), 6.0F, "288 lenses capped by 1 block");
        helper.assertValueEqual(SolarReceiverBlockEntity.heatFor(144, 10), 9.0F, "144 lenses");
        helper.assertValueEqual(SolarReceiverBlockEntity.heatFor(1_000, 18), 18.0F, "1000 lenses capped at 18 heat");
        helper.assertValueEqual(SolarReceiverBlockEntity.heatFor(0, 10), 0.0F, "no lenses");
        helper.succeed();
    }

    /** A receiver whose top is 6 above the field (y2 to y8) counts lenses out to 12 blocks, not 13. */
    static void fieldRadius(GameTestHelper helper) {
        noon(helper);
        BlockPos tower = new BlockPos(24, 2, 24);
        column(helper, tower, 1, 7);
        lens(helper, tower.offset(3, 0, 0));
        lens(helper, tower.offset(0, 0, -7));
        lens(helper, tower.offset(12, 0, 0));
        lens(helper, tower.offset(-13, 0, 0));
        helper.succeedWhen(() -> {
            SolarReceiverBlockEntity master = receiver(helper, tower);
            helper.assertValueEqual(master.fieldY(), helper.absolutePos(tower).getY(), "the field's height");
            helper.assertValueEqual(master.radius(), 12, "the radius");
            helper.assertValueEqual(master.lenses(), 3, "lenses counted");
            helper.assertTrue(aimed(helper, tower.offset(12, 0, 0)), "the edge lens aims");
            helper.assertTrue(!aimed(helper, tower.offset(-13, 0, 0)), "the lens past the edge rests");
        });
    }

    /** A lens under a roof, and one behind a wall, don't count; one in the open, behind glass, does. */
    static void fieldBlocked(GameTestHelper helper) {
        noon(helper);
        BlockPos tower = new BlockPos(24, 2, 24);
        column(helper, tower, 1, 9);
        lens(helper, tower.offset(4, 0, 0));
        lens(helper, tower.offset(-4, 0, 0));
        helper.setBlock(tower.offset(-4, 3, 0), Blocks.STONE);
        lens(helper, tower.offset(0, 0, 6));
        helper.setBlock(tower.offset(0, 1, 5), Blocks.STONE);
        helper.setBlock(tower.offset(0, 2, 5), Blocks.STONE);
        lens(helper, tower.offset(0, 0, -6));
        helper.setBlock(tower.offset(0, 1, -5), Blocks.GLASS);
        helper.succeedWhen(() -> helper.assertValueEqual(receiver(helper, tower).lenses(), 2, "lenses counted"));
    }

    /**
     * The lens nearest the receiver sets the field's height; lenses at another height don't count. Nearer lenses that
     * could never count, one under a roof and one level with the receiver's top, don't set it.
     */
    static void fieldHeight(GameTestHelper helper) {
        noon(helper);
        BlockPos tower = new BlockPos(24, 2, 24);
        column(helper, tower, 1, 11);
        lens(helper, tower.offset(2, 1, 0));
        helper.setBlock(tower.offset(2, 0, 0), Blocks.STONE);
        lens(helper, tower.offset(5, 1, 0));
        helper.setBlock(tower.offset(5, 0, 0), Blocks.STONE);
        lens(helper, tower.offset(4, 0, 4));
        helper.setBlock(tower.offset(1, 2, 1), Blocks.STONE);
        lens(helper, tower.offset(1, 3, 1));
        helper.setBlock(tower.offset(1, 5, 1), Blocks.STONE);
        helper.setBlock(tower.offset(-1, 10, 0), Blocks.STONE);
        lens(helper, tower.offset(-1, 11, 0));
        helper.succeedWhen(() -> {
            SolarReceiverBlockEntity master = receiver(helper, tower);
            helper.assertValueEqual(master.fieldY(), helper.absolutePos(tower).getY() + 1, "the field's height");
            helper.assertValueEqual(master.radius(), 18, "the radius (9 high)");
            helper.assertValueEqual(master.lenses(), 2, "lenses counted");
        });
    }

    /** Sixteen lenses (1 heat at the default lenses_per_heat) and water piped in: the receiver fills with steam. */
    static void boils(GameTestHelper helper) {
        noon(helper);
        BlockPos tower = new BlockPos(24, 2, 24);
        column(helper, tower, 1, 7);
        for (int i = 0; i < 8; i++) {
            lens(helper, tower.offset(2 + i, 0, 3));
            lens(helper, tower.offset(2 + i, 0, -3));
        }
        // piped in at 25 mB a tick, more than it boils: it makes steam as fast as the sun allows
        int[] piped = new int[1];
        for (int t = 5; t < 150; t++) {
            helper.runAfterDelay(t, () -> piped[0] += receiver(helper, tower).fluids()
                    .fill(new FluidStack(Fluids.WATER, 25), IFluidHandler.FluidAction.EXECUTE));
        }
        helper.succeedWhen(() -> {
            SolarReceiverBlockEntity master = receiver(helper, tower);
            helper.assertValueEqual(master.lenses(), 16, "lenses counted");
            helper.assertTrue(Math.abs(master.maxHeat() - 1.0F) < 0.001F, "heat at full sun");
            helper.assertTrue(master.steamTank().getFluidAmount() >= 200, "steam made");
            helper.assertTrue(master.steamTank().getFluid().is(SteamFluidType.STEAM), "it is steam");
            helper.assertValueEqual(master.waterTank().getFluidAmount() + master.steamTank().getFluidAmount(),
                    piped[0], "water boiled one for one");
            for (int y = 0; y < 6; y++) {
                helper.assertBlockProperty(tower.above(y), SolarReceiverBlock.GLOW, 1);
            }
        });
    }

    /**
     * A lens faces its receiver: one level with it due south stands upright facing south, one due east faces east, one
     * straight under it lies flat; at night, or with no receiver, it rests flat.
     */
    static void aim(GameTestHelper helper) {
        BlockPos at = BlockPos.ZERO;
        LensAim south = LensAim.of(at, new Vec3(0.5, LensAim.PIVOT, 100.5), 0);
        helper.assertTrue(Math.abs(south.pitch() - Math.PI / 2) < 1.0E-3, "upright toward a receiver level with it");
        helper.assertTrue(Math.abs(south.yaw()) < 1.0E-3, "turned south");
        LensAim east = LensAim.of(at, new Vec3(100.5, LensAim.PIVOT, 0.5), 0);
        helper.assertTrue(Math.abs(east.yaw() - Math.PI / 2) < 1.0E-3, "turned east");
        LensAim up = LensAim.of(at, new Vec3(0.5, 50, 0.5), 0);
        helper.assertTrue(up.pitch() < 1.0E-3, "flat under its receiver");
        LensAim slant = LensAim.of(at, new Vec3(10.5, LensAim.PIVOT + 10, 0.5), 0);
        helper.assertTrue(Math.abs(slant.pitch() - Math.PI / 4) < 1.0E-3, "45 degrees to one as high as it is far");
        helper.assertValueEqual(LensAim.of(at, new Vec3(0.5, LensAim.PIVOT, 100.5), (float) Math.PI), LensAim.REST,
                "resting at midnight");
        helper.assertValueEqual(LensAim.of(at, null, 0), LensAim.REST, "resting with no receiver");
        helper.assertValueEqual(SolarReceiverBlock.glowFor(0), 0, "dark without heat");
        helper.assertValueEqual(SolarReceiverBlock.glowFor(18), 3, "brightest at a full boiler");
        helper.succeed();
    }

    /** At midnight the lenses still count, but nothing boils. */
    static void night(GameTestHelper helper) {
        helper.getLevel().setDayTime(18_000);
        helper.getLevel().setWeatherParameters(6_000, 0, false, false);
        BlockPos tower = new BlockPos(24, 2, 24);
        column(helper, tower, 1, 7);
        lens(helper, tower.offset(3, 0, 0));
        helper.runAfterDelay(5, () -> receiver(helper, tower).fluids()
                .fill(new FluidStack(Fluids.WATER, 1_000), IFluidHandler.FluidAction.EXECUTE));
        helper.runAfterDelay(60, () -> {
            SolarReceiverBlockEntity master = receiver(helper, tower);
            helper.assertValueEqual(master.lenses(), 1, "lenses counted");
            helper.assertValueEqual(master.sun(), 0.0F, "the sun's share");
            helper.assertValueEqual(master.steamTank().getFluidAmount(), 0, "steam made");
            helper.getLevel().setDayTime(6_000);
            helper.succeed();
        });
    }

    private static void noon(GameTestHelper helper) {
        helper.getLevel().setDayTime(6_000);
        helper.getLevel().setWeatherParameters(6_000, 0, false, false);
    }

    /**
     * Sets a lens and opens the sky over it: the GameTest framework roofs every test with barriers, which would
     * shade it.
     */
    private static void lens(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, CreateSolar.ZANITE_LENS.get());
        BlockPos above = helper.absolutePos(pos).above();
        while (above.getY() < helper.getLevel().getMaxBuildHeight()) {
            if (helper.getLevel().getBlockState(above).is(Blocks.BARRIER)) {
                helper.getLevel().setBlock(above, Blocks.AIR.defaultBlockState(), 3);
            }
            above = above.above();
        }
    }

    private static boolean aimed(GameTestHelper helper, BlockPos pos) {
        return ((ZaniteLensBlockEntity) helper.getBlockEntity(pos)).target() != null;
    }

    /** Receiver blocks filling a {@code width} square at {@code corner}, {@code layers} high. */
    private static void column(GameTestHelper helper, BlockPos corner, int width, int layers) {
        for (int y = 0; y < layers; y++) {
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    helper.setBlock(corner.offset(x, y, z), CreateSolar.SOLAR_RECEIVER.get());
                }
            }
        }
    }

    private static SolarReceiverBlockEntity receiver(GameTestHelper helper, BlockPos pos) {
        return (SolarReceiverBlockEntity) helper.getBlockEntity(pos);
    }

    private static FluidStack steam(int amount) {
        return new FluidStack(CreateSolar.STEAM.get(), amount);
    }

    private CreateSolarCheck() {
    }
}
