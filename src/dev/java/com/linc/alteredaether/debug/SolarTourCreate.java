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
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The Create side of {@link SolarTour}: a 2x2 receiver eight high on the field's floor (its top 7 over the field, so
 * lenses count 14 out), the 64 nearest lenses of a grid about it, water in it, and a boiler west of it
 * that the tour pipes steam into each tick once its step comes.
 */
final class SolarTourCreate {
    static final BlockPos BOILER = new BlockPos(-13, 0, 0);
    /** Steam piped into the boiler each tick once {@link #steamBoiler} has run. */
    private static final int STEAM_PER_TICK = 30;
    private static volatile ServerLevel feeding;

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

        BlockPos boiler = o.offset(BOILER);
        level.setBlockAndUpdate(boiler, block("fluid_tank").defaultBlockState());
        level.setBlockAndUpdate(boiler.north(), block("steam_engine").defaultBlockState()
                .setValue(BlockStateProperties.ATTACH_FACE, AttachFace.WALL)
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));

        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(BuiltInRegistries.ITEM.get(
                ResourceLocation.fromNamespaceAndPath("create", "goggles"))));
    }

    /**
     * The extra blocks for the looks tour: an idle 3x3x3 receiver up off the ground to the east, past every lens's
     * nearest receiver; to the west a sheet of sails showing its front, one showing its back, a lone sail and a campfire.
     */
    static void looksStage(ServerLevel level, BlockPos o, ServerPlayer player) {
        for (BlockPos pos : BlockPos.betweenClosed(o.offset(34, 4, 0), o.offset(36, 6, 2))) {
            level.setBlockAndUpdate(pos, CreateSolar.SOLAR_RECEIVER.get().defaultBlockState());
        }
        var sail = BuiltInRegistries.BLOCK.get(AlteredAether.id("aether_sail")).defaultBlockState();
        for (BlockPos pos : BlockPos.betweenClosed(o.offset(-26, 1, 0), o.offset(-23, 4, 0))) {
            level.setBlockAndUpdate(pos, sail.setValue(BlockStateProperties.FACING, Direction.SOUTH));
            level.setBlockAndUpdate(pos.west(6), sail.setValue(BlockStateProperties.FACING, Direction.NORTH));
        }
        level.setBlockAndUpdate(o.offset(-20, 2, 0), sail.setValue(BlockStateProperties.FACING, Direction.SOUTH));
        level.setBlockAndUpdate(o.offset(-20, 0, 5), AetherBlocks.HOLYSTONE_BRICKS.get().defaultBlockState());
        level.setBlockAndUpdate(o.offset(-20, 1, 5),
                BuiltInRegistries.BLOCK.get(AlteredAether.id("ambrosium_campfire")).defaultBlockState());
        for (String item : List.of("solar_receiver", "zanite_lens", "aether_sail", "zanite_crystal_glass",
                "ambrosium_campfire")) {
            player.getInventory().add(new ItemStack(BuiltInRegistries.ITEM.get(AlteredAether.id(item))));
        }
    }

    /**
     * The models tour's row, up south of the field: the aerogel wheel on edge, a jar and a two-high jar under a rod, the
     * insulator and generator, the plinth, a lens and a lone receiver; and past it a saddled aerwhale with bags.
     */
    static void modelsStage(ServerLevel level, BlockPos o, ServerPlayer player) {
        BlockPos row = o.offset(0, 20, 30);
        for (BlockPos pos : BlockPos.betweenClosed(row.offset(-5, 0, 0), row.offset(9, 3, 0))) {
            level.removeBlock(pos, false);
        }
        level.setBlockAndUpdate(row.offset(-8, 1, 0), ours("aerogel_wheel").defaultBlockState()
                .setValue(BlockStateProperties.AXIS, Direction.Axis.Z));
        level.setBlockAndUpdate(row.offset(-5, 0, 0), ours("aether_jar").defaultBlockState());
        level.setBlockAndUpdate(row.offset(-3, 0, 0), ours("aether_jar").defaultBlockState());
        level.setBlockAndUpdate(row.offset(-3, 1, 0), ours("aether_jar").defaultBlockState());
        level.setBlockAndUpdate(row.offset(-3, 2, 0),
                net.minecraft.world.level.block.Blocks.LIGHTNING_ROD.defaultBlockState());
        level.setBlockAndUpdate(row.offset(-1, 0, 0), ours("squall_insulator").defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.UP));
        level.setBlockAndUpdate(row.offset(1, 0, 0), ours("squall_generator").defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.UP));
        level.setBlockAndUpdate(row.offset(4, 0, 0), ours("essence_plinth").defaultBlockState());
        level.setBlockAndUpdate(row.offset(6, 0, 0), CreateSolar.ZANITE_LENS.get().defaultBlockState());
        level.setBlockAndUpdate(row.offset(8, 0, 0), CreateSolar.SOLAR_RECEIVER.get().defaultBlockState());

        var at = net.minecraft.world.phys.Vec3.atBottomCenterOf(o.offset(-7, 22, 50));
        level.getEntitiesOfClass(com.linc.alteredaether.entity.TamedAerwhale.class,
                new net.minecraft.world.phys.AABB(o).inflate(96)).forEach(net.minecraft.world.entity.Entity::discard);
        var whale = com.linc.alteredaether.registry.AARegistries.TAMED_AERWHALE.get().create(level);
        whale.moveTo(at.x, at.y, at.z, 0, 0);
        whale.setYRotData(0);
        whale.setNoAi(true);
        whale.setOwnerUUID(player.getUUID());
        whale.equipSaddle(new ItemStack(net.minecraft.world.item.Items.SADDLE), null);
        whale.setChest(true);
        level.addFreshEntity(whale);
    }

    private static Block ours(String name) {
        return BuiltInRegistries.BLOCK.get(AlteredAether.id(name));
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

    /** Starts piping steam into the boiler every server tick, as a receiver's pipe would. */
    static void steamBoiler(ServerLevel level) {
        if (feeding == null) {
            NeoForge.EVENT_BUS.addListener(SolarTourCreate::feed);
        }
        feeding = level;
        SolarTour.log("piping {} mB/t of steam into the boiler", STEAM_PER_TICK);
    }

    private static void feed(ServerTickEvent.Post event) {
        ServerLevel level = feeding;
        BlockPos o = SolarTour.origin();
        if (level == null || o == null) {
            return;
        }
        IFluidHandler pipe = level.getCapability(Capabilities.FluidHandler.BLOCK, o.offset(BOILER), Direction.WEST);
        if (pipe != null) {
            pipe.fill(new FluidStack(CreateSolar.STEAM.get(), STEAM_PER_TICK), IFluidHandler.FluidAction.EXECUTE);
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
        if (level.getBlockEntity(o.offset(BOILER)) instanceof com.simibubi.create.content.fluids.tank.FluidTankBlockEntity tank) {
            var boiler = tank.getControllerBE().boiler;
            SolarTour.log("boiler heat {} passive {} water {} mB/t", boiler.activeHeat, boiler.passiveHeat,
                    boiler.waterSupply);
        }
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
