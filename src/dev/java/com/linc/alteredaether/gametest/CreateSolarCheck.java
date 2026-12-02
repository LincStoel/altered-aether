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
import com.linc.alteredaether.compat.create.solar.SteamCoilBlock;
import com.linc.alteredaether.compat.create.solar.SteamCoilBlockEntity;
import com.linc.alteredaether.config.AACommonConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import com.simibubi.create.api.boiler.BoilerHeater;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** The Create side of {@link CreateSolarTests}; loaded only when Create is. */
final class CreateSolarCheck {
    private static final BlockPos COIL = new BlockPos(5, 2, 5);

    /** A coil with plenty of steam under a tank runs at heat 2, the boiler reads it as 2, and water comes back. */
    static void coilHeatsBoiler(GameTestHelper helper) {
        SteamCoilBlockEntity coil = coil(helper, true);
        coil.fluids().fill(steam(1_000), IFluidHandler.FluidAction.EXECUTE);
        helper.succeedWhen(() -> {
            helper.assertBlockProperty(COIL, SteamCoilBlock.HEAT, 2);
            float heat = BoilerHeater.findHeat(helper.getLevel(), helper.absolutePos(COIL),
                    helper.getBlockState(COIL));
            helper.assertValueEqual(heat, 2.0F, "the boiler heater's heat");
            helper.assertTrue(coil.waterTank().getFluidAmount() > 0, "the burnt steam comes back as water");
            helper.assertTrue(coil.fluids().drain(1, IFluidHandler.FluidAction.SIMULATE).is(Fluids.WATER),
                    "the water can be drawn off");
        });
    }

    /** Enough steam for one level but not two gives heat 1. */
    static void coilHalfSteam(GameTestHelper helper) {
        SteamCoilBlockEntity coil = coil(helper, true);
        int perLevel = AACommonConfig.SOLAR_STEAM_PER_HEAT.get() * 20;
        coil.fluids().fill(steam(perLevel + perLevel / 2), IFluidHandler.FluidAction.EXECUTE);
        helper.succeedWhen(() -> helper.assertBlockProperty(COIL, SteamCoilBlock.HEAT, 1));
    }

    /** With no tank over it the coil stays cold and keeps its steam. */
    static void coilWithoutBoiler(GameTestHelper helper) {
        SteamCoilBlockEntity coil = coil(helper, false);
        coil.fluids().fill(steam(1_000), IFluidHandler.FluidAction.EXECUTE);
        helper.runAfterDelay(60, () -> {
            helper.assertBlockProperty(COIL, SteamCoilBlock.HEAT, 0);
            helper.assertValueEqual(coil.steamTank().getFluidAmount(), 1_000, "the steam it holds");
            helper.assertValueEqual(BoilerHeater.findHeat(helper.getLevel(), helper.absolutePos(COIL),
                    helper.getBlockState(COIL)), (float) BoilerHeater.NO_HEAT, "a cold coil's heat");
            helper.succeed();
        });
    }

    /** Steam goes in, water does not, and nothing comes out but water. */
    static void coilTakesOnlySteam(GameTestHelper helper) {
        SteamCoilBlockEntity coil = coil(helper, false);
        helper.assertValueEqual(coil.fluids().fill(new FluidStack(Fluids.WATER, 100), IFluidHandler.FluidAction.EXECUTE),
                0, "water poured in");
        helper.assertValueEqual(coil.fluids().fill(steam(100), IFluidHandler.FluidAction.EXECUTE), 100, "steam poured in");
        helper.assertTrue(coil.fluids().drain(100, IFluidHandler.FluidAction.EXECUTE).isEmpty(),
                "steam can't be drawn back out");
        helper.succeed();
    }

    // -- the receiver --

    private static final BlockPos BASE = new BlockPos(4, 2, 4);

    /** A controller and two casings: one receiver three high, master at the controller, piped at any block. */
    static void oneWideReceiver(GameTestHelper helper) {
        column(helper, BASE, 1, 2);
        helper.succeedWhen(() -> {
            SolarReceiverBlockEntity master = receiver(helper, BASE);
            helper.assertTrue(master.isMaster(), "the controller leads");
            helper.assertValueEqual(master.width(), 1, "width");
            helper.assertValueEqual(master.layers(), 3, "layers");
            IFluidHandler top = receiver(helper, BASE.above(2)).fluids();
            helper.assertTrue(top != null, "the top casing takes pipes");
            helper.assertValueEqual(top.fill(new FluidStack(Fluids.WATER, 500), IFluidHandler.FluidAction.EXECUTE),
                    500, "water piped into the top");
            helper.assertValueEqual(master.waterTank().getFluidAmount(), 500, "water at the master");
            helper.assertValueEqual(master.waterTank().getCapacity(), 3 * SolarReceiverBlockEntity.CAPACITY_PER_BLOCK,
                    "the tank grows with the receiver");
        });
    }

    /** Nine controllers under nine casings: one receiver, three wide and two high. */
    static void threeWideReceiver(GameTestHelper helper) {
        column(helper, BASE, 3, 1);
        helper.succeedWhen(() -> {
            SolarReceiverBlockEntity master = receiver(helper, BASE);
            helper.assertValueEqual(master.width(), 3, "width");
            helper.assertValueEqual(master.layers(), 2, "layers");
            helper.assertValueEqual(receiver(helper, BASE.offset(2, 1, 2)).masterPos(), helper.absolutePos(BASE),
                    "the far top corner's master");
        });
    }

    /** Casings alone join nothing and take no pipes. */
    static void noController(GameTestHelper helper) {
        helper.setBlock(BASE, CreateSolar.SOLAR_CASING.get());
        helper.setBlock(BASE.above(), CreateSolar.SOLAR_CASING.get());
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(receiver(helper, BASE).masterPos() == null, "no master");
            helper.assertTrue(receiver(helper, BASE).fluids() == null, "no pipes");
            helper.succeed();
        });
    }

    /** A 2x2 bottom with a casing in one corner can't be one wide receiver: each controller stands alone. */
    static void raggedBottom(GameTestHelper helper) {
        helper.setBlock(BASE, CreateSolar.SOLAR_RECEIVER_CONTROLLER.get());
        helper.setBlock(BASE.east(), CreateSolar.SOLAR_RECEIVER_CONTROLLER.get());
        helper.setBlock(BASE.south(), CreateSolar.SOLAR_RECEIVER_CONTROLLER.get());
        helper.setBlock(BASE.south().east(), CreateSolar.SOLAR_CASING.get());
        helper.succeedWhen(() -> {
            helper.assertValueEqual(receiver(helper, BASE).width(), 1, "the corner's width");
            helper.assertTrue(receiver(helper, BASE.east()).isMaster(), "the east controller leads its own");
            helper.assertTrue(receiver(helper, BASE.south()).isMaster(), "the south controller leads its own");
            helper.assertTrue(receiver(helper, BASE.south().east()).masterPos() == null, "the casing is in none");
        });
    }

    /** Breaking one top casing of a 2x2 receiver leaves it one layer high, with its water. */
    static void breakTop(GameTestHelper helper) {
        column(helper, BASE, 2, 1);
        helper.runAfterDelay(5, () -> {
            receiver(helper, BASE).fluids().fill(new FluidStack(Fluids.WATER, 2_000), IFluidHandler.FluidAction.EXECUTE);
            helper.setBlock(BASE.above(), net.minecraft.world.level.block.Blocks.AIR);
            helper.runAfterDelay(5, () -> {
                SolarReceiverBlockEntity master = receiver(helper, BASE);
                helper.assertValueEqual(master.width(), 2, "width");
                helper.assertValueEqual(master.layers(), 1, "layers");
                helper.assertValueEqual(master.waterTank().getFluidAmount(), 2_000, "water kept");
                helper.assertTrue(receiver(helper, BASE.offset(1, 1, 1)).masterPos() == null,
                        "the casings left over are in none");
                helper.succeed();
            });
        });
    }

    /** A {@code width} square of controllers at {@code corner} with {@code casings} layers of casings on it. */
    private static void column(GameTestHelper helper, BlockPos corner, int width, int casings) {
        for (int y = 0; y <= casings; y++) {
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    helper.setBlock(corner.offset(x, y, z), y == 0 ? CreateSolar.SOLAR_RECEIVER_CONTROLLER.get()
                            : CreateSolar.SOLAR_CASING.get());
                }
            }
        }
    }

    private static SolarReceiverBlockEntity receiver(GameTestHelper helper, BlockPos pos) {
        return (SolarReceiverBlockEntity) helper.getBlockEntity(pos);
    }

    private static SteamCoilBlockEntity coil(GameTestHelper helper, boolean boiler) {
        helper.setBlock(COIL, CreateSolar.STEAM_COIL.get());
        if (boiler) {
            helper.setBlock(COIL.above(), BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "fluid_tank")));
        }
        return (SteamCoilBlockEntity) helper.getBlockEntity(COIL);
    }

    private static FluidStack steam(int amount) {
        return new FluidStack(CreateSolar.STEAM.get(), amount);
    }

    private CreateSolarCheck() {
    }
}
