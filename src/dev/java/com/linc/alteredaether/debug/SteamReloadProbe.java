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

import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.compat.create.solar.SolarReceiverBlockEntity;
import com.linc.alteredaether.compat.create.solar.SteamBoiler;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * -Daltered_aether.steam_reload=bx,by,bz,rx,ry,rz[,px,py,pz,side]: loads the Aether chunk round a boiler controller
 * (b) and a solar receiver master (r) in an existing world, logs both every second for a while, lets the chunk unload,
 * loads it again and logs again (eight times), then halts. p/side, if given, is a block and face whose fluid handler is logged too.
 */
@EventBusSubscriber(modid = AlteredAether.MOD_ID)
public final class SteamReloadProbe {
    private static final ResourceKey<Level> THE_AETHER =
            ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("aether", "the_aether"));
    private static final int WATCH = 200;

    private static BlockPos boiler, receiver, probe;
    private static Direction side;
    private static int phase = -1, ticks, reloads;
    private static final int RELOADS = 4;

    private SteamReloadProbe() {
    }

    @SubscribeEvent
    public static void onStarted(ServerStartedEvent event) {
        String spec = System.getProperty("altered_aether.steam_reload", "");
        if (spec.isBlank()) {
            return;
        }
        String[] p = spec.split(",");
        boiler = new BlockPos(i(p[0]), i(p[1]), i(p[2]));
        receiver = new BlockPos(i(p[3]), i(p[4]), i(p[5]));
        if (p.length >= 10) {
            probe = new BlockPos(i(p[6]), i(p[7]), i(p[8]));
            side = Direction.byName(p[9].trim());
        }
        phase = 0;
        ticks = 0;
    }

    /** Whether {@code tick} of a load falls in the dry spell -Daltered_aether.steam_reload.dry=from-to asks for. */
    private static boolean dry(int tick) {
        String spell = System.getProperty("altered_aether.steam_reload.dry", "");
        if (spell.isBlank()) {
            return false;
        }
        String[] p = spell.split("-");
        return tick >= i(p[0]) && tick < i(p[1]);
    }

    private static int i(String s) {
        return Integer.parseInt(s.trim());
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        if (phase < 0) {
            return;
        }
        MinecraftServer server = event.getServer();
        ServerLevel level = server.getLevel(THE_AETHER);
        ChunkPos at = new ChunkPos(boiler);
        switch (phase) {
            case 0, 2 -> {
                if (ticks == 0) {
                    // forced, not a plain ticket: a level with no players and no forced chunks stops ticking
                    // block entities after 300 ticks
                    level.setChunkForced(at.x, at.z, true);
                    AlteredAether.LOGGER.info("STEAMPROBE load {}", phase == 0 ? "first" : "again, " + (reloads + 1));
                }
                // the world's own water line is cut off: stand in for it (but not while a dry spell is asked for)
                if (!dry(ticks) && level.isLoaded(receiver) && level.getBlockEntity(receiver) instanceof SolarReceiverBlockEntity r
                        && r.fluids() != null) {
                    r.fluids().fill(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 200),
                            IFluidHandler.FluidAction.EXECUTE);
                }
                if ((ticks == 20 || ticks % 100 == 0) && level.isLoaded(boiler)) {
                    log(level);
                }
                if (++ticks > Integer.getInteger("altered_aether.steam_reload.watch", WATCH)) {
                    level.setChunkForced(at.x, at.z, false);
                    phase = phase == 0 || ++reloads < RELOADS ? 1 : 3;
                    ticks = 0;
                }
            }
            case 1 -> {
                ticks++;
                if (level.getChunkSource().getChunkNow(at.x, at.z) == null && ticks > Integer.getInteger("altered_aether.steam_reload.gap", 400)) {
                    AlteredAether.LOGGER.info("STEAMPROBE unloaded after {} ticks", ticks);
                    phase = 2;
                    ticks = 0;
                } else if (ticks > 2000) {
                    AlteredAether.LOGGER.info("STEAMPROBE chunk never unloaded");
                    phase = 2;
                    ticks = 0;
                }
            }
            default -> {
                AlteredAether.LOGGER.info("STEAMPROBE done; halting");
                phase = -1;
                server.halt(false);
            }
        }
    }

    private static void log(ServerLevel level) {
        String b = "no tank";
        if (level.getBlockEntity(boiler) instanceof FluidTankBlockEntity tank) {
            var data = tank.boiler;
            b = "active " + data.isActive() + " heat " + data.activeHeat + " passive " + data.passiveHeat
                    + " supply " + data.waterSupply + " steamHeat " + ((SteamBoiler) data).altered_aether$steamHeat()
                    + " tank " + tank.getTankInventory().getFluid().getHoverName().getString() + " "
                    + tank.getTankInventory().getFluidAmount();
        }
        String r = "no receiver";
        if (level.getBlockEntity(receiver) instanceof SolarReceiverBlockEntity master) {
            r = "master " + master.isMaster() + " water " + master.waterTank().getFluidAmount() + " steam "
                    + master.steamTank().getFluidAmount() + " dry " + master.dry() + " heat " + master.heat() + " lenses " + master.lenses();
        }
        String c = "";
        if (probe != null) {
            IFluidHandler h = level.getCapability(Capabilities.FluidHandler.BLOCK, probe, side);
            c = " | cap " + (h == null ? "null" : h.getClass().getSimpleName() + "@" + System.identityHashCode(h));
            IFluidHandler ch = level.getCapability(Capabilities.FluidHandler.BLOCK, boiler, side);
            c += " ctrlcap " + (ch == null ? "null" : ch.getClass().getSimpleName() + "@" + System.identityHashCode(ch));
            if (level.getBlockEntity(probe) instanceof FluidTankBlockEntity t) {
                FluidTankBlockEntity ctrl = t.getControllerBE();
                c += " probeIsCtrl " + t.isController() + " ctrl " + t.getController() + " ctrlBE "
                        + (ctrl == null ? "null" : System.identityHashCode(ctrl) + " same "
                        + (ctrl == level.getBlockEntity(boiler)) + " removed " + ctrl.isRemoved())
                        + " ctrlTank@" + (ctrl == null ? 0 : System.identityHashCode(ctrl.getTankInventory()))
                        + " ownTank@" + System.identityHashCode(t.getTankInventory());
            }
        }
        for (BlockPos face : new BlockPos[]{receiver.offset(0, 2, 1), receiver.offset(1, 2, 0), receiver.offset(1, 2, 2)}) {
            IFluidHandler h = level.getCapability(Capabilities.FluidHandler.BLOCK, face, Direction.UP);
            c += " rcap" + face.getX() + "," + face.getZ() + " " + (h == null ? "null" : h.getClass().getSimpleName());
        }
        String t = " | ticking " + level.shouldTickBlocksAt(ChunkPos.asLong(boiler));
        var chunk = level.getChunkSource().getChunkNow(boiler.getX() >> 4, boiler.getZ() >> 4);
        t += " status " + (chunk == null ? "none" : chunk.getFullStatus());
        if (level.getBlockEntity(boiler) instanceof FluidTankBlockEntity tank) {
            try {
                var f = com.simibubi.create.foundation.blockEntity.SmartBlockEntity.class.getDeclaredField("initialized");
                f.setAccessible(true);
                t += " initialized " + f.get(tank) + " chunkUnloaded " + tank.isChunkUnloaded() + " removed "
                        + tank.isRemoved() + " inChunk " + (chunk != null && chunk.getBlockEntity(boiler) == tank);
            } catch (ReflectiveOperationException e) {
                t += " " + e;
            }
        }
        AlteredAether.LOGGER.info("STEAMPROBE t{} boiler [{}] receiver [{}]{}{}", ticks, b, r, c, t);
    }
}
