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
package com.linc.alteredaether.compat.create.solar;

import com.linc.alteredaether.compat.CreateSolar;
import com.linc.alteredaether.config.AACommonConfig;
import com.simibubi.create.content.fluids.tank.FluidTankBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/**
 * A steam coil's two tanks and its burn. Any {@code c:steam} goes in on any side, and the water it condenses to comes
 * out of any side. Every {@link #PERIOD} ticks it settles its heat for the next period from the steam it holds: two
 * levels if it has two levels' worth (each level burns {@code steam_per_heat} mB a tick), one if it has one, and none
 * otherwise. Settling by the period lets the tank smooth out a pipe's uneven flow. It burns nothing without a tank
 * over it. Water nobody draws off is let out as vapour, so a full water tank never stops the boiler.
 */
public class SteamCoilBlockEntity extends BlockEntity {
    public static final TagKey<Fluid> STEAM = TagKey.create(Registries.FLUID,
            ResourceLocation.fromNamespaceAndPath("c", "steam"));
    /** Ticks between the coil's heat checks. */
    static final int PERIOD = 20;
    private static final int CAPACITY = 1_000;

    private final FluidTank steam = new FluidTank(CAPACITY, stack -> stack.is(STEAM)) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final FluidTank water = new FluidTank(CAPACITY, stack -> stack.is(Fluids.WATER)) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final IFluidHandler handler = new Handler();
    private int clock;

    public SteamCoilBlockEntity(BlockPos pos, BlockState state) {
        super(CreateSolar.STEAM_COIL_BLOCK_ENTITY.get(), pos, state);
    }

    public IFluidHandler fluids() {
        return handler;
    }

    /** The steam and water it holds, for tests and the Ponder. */
    public FluidTank steamTank() {
        return steam;
    }

    public FluidTank waterTank() {
        return water;
    }

    void serverTick() {
        if (level == null) {
            return;
        }
        int heat = getBlockState().getValue(SteamCoilBlock.HEAT);
        if (++clock >= PERIOD) {
            clock = 0;
            heat = settle();
        }
        if (heat > 0) {
            burn(heat * AACommonConfig.SOLAR_STEAM_PER_HEAT.get());
        }
    }

    /** Picks the heat for the next period: the most the steam in hand can carry through it, if a tank is over it. */
    private int settle() {
        int perLevel = AACommonConfig.SOLAR_STEAM_PER_HEAT.get() * PERIOD;
        boolean boiler = FluidTankBlock.isTank(level.getBlockState(worldPosition.above()));
        int heat = !boiler ? 0 : steam.getFluidAmount() >= 2 * perLevel ? 2 : steam.getFluidAmount() >= perLevel ? 1 : 0;
        BlockState state = getBlockState();
        if (state.getValue(SteamCoilBlock.HEAT) != heat) {
            level.setBlockAndUpdate(worldPosition, state.setValue(SteamCoilBlock.HEAT, heat));
        }
        return heat;
    }

    /** Burns {@code amount} mB of steam into as much water. */
    private void burn(int amount) {
        FluidStack burnt = steam.drain(amount, IFluidHandler.FluidAction.EXECUTE);
        if (!burnt.isEmpty()) {
            water.fill(new FluidStack(Fluids.WATER, burnt.getAmount()), IFluidHandler.FluidAction.EXECUTE);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Steam", steam.writeToNBT(registries, new CompoundTag()));
        tag.put("Water", water.writeToNBT(registries, new CompoundTag()));
        tag.putInt("Clock", clock);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        steam.readFromNBT(registries, tag.getCompound("Steam"));
        water.readFromNBT(registries, tag.getCompound("Water"));
        clock = tag.getInt("Clock");
    }

    /** Steam in, water out, on every side. */
    private final class Handler implements IFluidHandler {
        @Override
        public int getTanks() {
            return 2;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return tank == 0 ? steam.getFluid() : water.getFluid();
        }

        @Override
        public int getTankCapacity(int tank) {
            return CAPACITY;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return tank == 0 && stack.is(STEAM);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return steam.fill(resource, action);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return water.drain(resource, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return water.drain(maxDrain, action);
        }
    }
}
