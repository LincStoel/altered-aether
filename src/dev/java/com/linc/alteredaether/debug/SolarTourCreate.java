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
package com.linc.alteredaether.debug;

import com.aetherteam.aether.block.AetherBlocks;
import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.compat.CreateSolar;
import com.linc.alteredaether.compat.create.solar.SolarReceiverBlockEntity;
import com.linc.alteredaether.compat.create.solar.SteamCoilBlockEntity;
import net.createmod.catnip.gui.ScreenOpener;
import net.createmod.ponder.foundation.ui.PonderUI;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The Create side of {@link SolarTour}: a 2x2 receiver eight high on the field's floor (its top 7 over the field, so
 * lenses count 14 out), the 64 nearest lenses of a grid about it, water in it, and a steam coil under a boiler west of it.
 */
final class SolarTourCreate {
    static final BlockPos COIL = new BlockPos(-13, 0, 0);

    static void stage(ServerLevel level, BlockPos o, ServerPlayer player) {
        var bricks = AetherBlocks.HOLYSTONE_BRICKS.get().defaultBlockState();
        for (int x = -16; x <= 16; x++) {
            for (int z = -16; z <= 16; z++) {
                level.setBlockAndUpdate(o.offset(x, -1, z), bricks);
            }
        }
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 2; x++) {
                for (int z = 0; z < 2; z++) {
                    level.setBlockAndUpdate(o.offset(x, y, z), CreateSolar.SOLAR_RECEIVER.get().defaultBlockState());
                }
            }
        }
        List<BlockPos> spots = new ArrayList<>();
        for (int x = -12; x <= 13; x += 2) {
            for (int z = -12; z <= 13; z += 2) {
                double dx = x + 0.5 - 1, dz = z + 0.5 - 1;
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d >= 2.5 && d <= 13) {
                    spots.add(new BlockPos(x, 0, z));
                }
            }
        }
        spots.sort(Comparator.comparingDouble(p -> p.distSqr(new BlockPos(1, 0, 1))));
        for (BlockPos spot : spots.subList(0, Math.min(64, spots.size()))) {
            level.setBlockAndUpdate(o.offset(spot), CreateSolar.ZANITE_LENS.get().defaultBlockState());
        }
        SolarTour.log("{} lens spots, 64 placed", spots.size());

        BlockPos coil = o.offset(COIL);
        level.setBlockAndUpdate(coil, CreateSolar.STEAM_COIL.get().defaultBlockState());
        level.setBlockAndUpdate(coil.above(), block("fluid_tank").defaultBlockState());
        level.setBlockAndUpdate(coil.above().north(), block("steam_engine").defaultBlockState()
                .setValue(BlockStateProperties.ATTACH_FACE, AttachFace.WALL)
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));

        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(BuiltInRegistries.ITEM.get(
                ResourceLocation.fromNamespaceAndPath("create", "goggles"))));
    }

    /** Waters the receiver (formed a tick after it was built, so long before the tour's first step), then logs it. */
    static void water(ServerLevel level) {
        BlockPos o = SolarTour.origin();
        if (level.getBlockEntity(o) instanceof SolarReceiverBlockEntity receiver && receiver.master() != null) {
            int filled = receiver.fluids().fill(new FluidStack(Fluids.WATER, 32_000), IFluidHandler.FluidAction.EXECUTE);
            SolarTour.log("receiver took {} mB of water", filled);
        } else {
            SolarTour.log("receiver not formed");
        }
        log(level);
    }

    /** Fills the coil with steam, so it heats the boiler and wisps. */
    static void steamCoil(ServerLevel level) {
        BlockPos coil = SolarTour.origin().offset(COIL);
        if (level.getBlockEntity(coil) instanceof SteamCoilBlockEntity entity) {
            int filled = entity.fluids().fill(new FluidStack(CreateSolar.STEAM.get(), 1000),
                    IFluidHandler.FluidAction.EXECUTE);
            SolarTour.log("coil took {} mB of steam", filled);
        }
    }

    static void log(ServerLevel level) {
        BlockPos o = SolarTour.origin();
        if (level.getBlockEntity(o) instanceof SolarReceiverBlockEntity receiver && receiver.master() != null) {
            SolarReceiverBlockEntity m = receiver.master();
            SolarTour.log("receiver {}x{}x{}: field y{} radius {}, {} lenses, max heat {}, sun {}, steam {} mB/t, "
                            + "water {} steam {}, glow {}", m.width(), m.width(), m.layers(), m.fieldY() - o.getY(),
                    m.radius(), m.lenses(), m.maxHeat(), m.sun(), m.steamRate(), m.waterTank().getFluidAmount(),
                    m.steamTank().getFluidAmount(), level.getBlockState(o).getValue(
                            com.linc.alteredaether.compat.create.solar.SolarReceiverBlock.GLOW));
        }
        BlockPos coil = o.offset(COIL);
        SolarTour.log("coil {}", level.getBlockState(coil));
    }

    static void ponder(String item) {
        ScreenOpener.open(PonderUI.of(new ItemStack(BuiltInRegistries.ITEM.get(AlteredAether.id(item)))));
    }

    private static Block block(String name) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", name));
    }

    private SolarTourCreate() {
    }
}
