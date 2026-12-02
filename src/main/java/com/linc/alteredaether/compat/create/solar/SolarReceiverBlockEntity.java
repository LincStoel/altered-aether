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
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

/**
 * One block of a solar receiver. Every block knows its receiver's master, the controller at the bottom north-west
 * corner, and hands its fluid face to it; the master holds the water and steam tanks for the whole receiver
 * ({@link #CAPACITY_PER_BLOCK} each per block) and does the receiver's work. A block in no receiver (a casing with no
 * controllers under it, say) holds nothing and takes no pipes.
 */
public class SolarReceiverBlockEntity extends BlockEntity {
    public static final int CAPACITY_PER_BLOCK = 1_000;

    @Nullable
    private BlockPos master;
    /** On the master: its receiver's width (1 to 3) and its layers, the controller layer included. */
    private int width;
    private int layers;
    private final FluidTank water = new FluidTank(0, stack -> stack.is(Fluids.WATER)) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final FluidTank steam = new FluidTank(0, stack -> stack.is(SteamCoilBlockEntity.STEAM)) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final IFluidHandler handler = new Handler();

    public SolarReceiverBlockEntity(BlockPos pos, BlockState state) {
        super(CreateSolar.SOLAR_RECEIVER_BLOCK_ENTITY.get(), pos, state);
    }

    void serverTick() {
    }

    // -- the receiver it belongs to --

    @Nullable
    public BlockPos masterPos() {
        return master;
    }

    public boolean isMaster() {
        return worldPosition.equals(master);
    }

    /** Its receiver's master, if it is in a loaded receiver. */
    @Nullable
    public SolarReceiverBlockEntity master() {
        if (master == null || level == null) {
            return null;
        }
        if (isMaster()) {
            return this;
        }
        return level.isLoaded(master) && level.getBlockEntity(master) instanceof SolarReceiverBlockEntity found
                && found.isMaster() ? found : null;
    }

    public int width() {
        return width;
    }

    public int layers() {
        return layers;
    }

    /** Blocks in the master's receiver. */
    public int blocks() {
        return width * width * layers;
    }

    /** The receiver's top block's Y, from the master. */
    public int topY() {
        return worldPosition.getY() + layers - 1;
    }

    /** What pipes see on this block: water in and steam out at the master, or nothing outside a receiver. */
    @Nullable
    public IFluidHandler fluids() {
        SolarReceiverBlockEntity owner = master();
        return owner == null ? null : owner.handler;
    }

    public FluidTank waterTank() {
        return water;
    }

    public FluidTank steamTank() {
        return steam;
    }

    /** Joins a receiver ({@code master} null: none). A master sizes its tanks; anything over the new size is lost. */
    void join(@Nullable BlockPos master, int width, int layers) {
        this.master = master == null ? null : master.immutable();
        boolean leads = worldPosition.equals(master);
        this.width = leads ? width : 0;
        this.layers = leads ? layers : 0;
        int capacity = leads ? CAPACITY_PER_BLOCK * width * width * layers : 0;
        resize(water, capacity);
        resize(steam, capacity);
        setChanged();
        if (level != null) {
            level.invalidateCapabilities(worldPosition);
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private static void resize(FluidTank tank, int capacity) {
        tank.setCapacity(capacity);
        if (tank.getFluidAmount() > capacity) {
            FluidStack kept = tank.getFluid().copy();
            kept.setAmount(capacity);
            tank.setFluid(capacity == 0 ? FluidStack.EMPTY : kept);
        }
    }

    // -- saving and syncing --

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        writeShared(tag);
        if (isMaster()) {
            tag.put("Water", water.writeToNBT(registries, new CompoundTag()));
            tag.put("Steam", steam.writeToNBT(registries, new CompoundTag()));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        master = tag.contains("Master") ? NbtUtils.readBlockPos(tag, "Master").orElse(null) : null;
        width = tag.getInt("Width");
        layers = tag.getInt("Layers");
        int capacity = isMaster() ? CAPACITY_PER_BLOCK * blocks() : 0;
        water.setCapacity(capacity);
        steam.setCapacity(capacity);
        water.readFromNBT(registries, tag.getCompound("Water"));
        steam.readFromNBT(registries, tag.getCompound("Steam"));
    }

    private void writeShared(CompoundTag tag) {
        if (master != null) {
            tag.put("Master", NbtUtils.writeBlockPos(master));
        }
        tag.putInt("Width", width);
        tag.putInt("Layers", layers);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        writeShared(tag);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** Water in, steam out, on every face of the receiver. */
    private final class Handler implements IFluidHandler {
        @Override
        public int getTanks() {
            return 2;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return tank == 0 ? water.getFluid() : steam.getFluid();
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank == 0 ? water.getCapacity() : steam.getCapacity();
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return tank == 0 && stack.is(Fluids.WATER);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return water.fill(resource, action);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return steam.drain(resource, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return steam.drain(maxDrain, action);
        }
    }
}
