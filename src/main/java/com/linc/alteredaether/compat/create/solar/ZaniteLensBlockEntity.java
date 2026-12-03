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
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A zanite lens. It never ticks: it puts itself in the {@link SolarIndex} while loaded, and the receiver that counts it
 * tells it where to aim ({@link #target}), which the client draws it turned toward. A lens no receiver counts has no
 * target and rests face up. Create's goggles on a lens with something over it say sunlight can't reach it.
 */
public class ZaniteLensBlockEntity extends BlockEntity implements IHaveGoggleInformation {
    @Nullable
    private Vec3 target;
    /** The client's swing toward its aim. */
    private final LensMotion motion = new LensMotion();

    public ZaniteLensBlockEntity(BlockPos pos, BlockState state) {
        super(CreateSolar.ZANITE_LENS_BLOCK_ENTITY.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel server) {
            SolarIndex.of(server).addLens(worldPosition);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level instanceof ServerLevel server) {
            SolarIndex.of(server).removeLens(worldPosition);
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (level instanceof ServerLevel server) {
            SolarIndex.of(server).removeLens(worldPosition);
        }
    }

    /** The point it reflects sunlight to (a receiver's top), or null if no receiver counts it. */
    @Nullable
    public Vec3 target() {
        return target;
    }

    /** The aim to draw at {@code time} (render ticks): swinging slowly toward {@link LensAim#of}. Client only. */
    LensAim shownAim(float partialTick, float time) {
        return motion.at(LensAim.of(this, partialTick), time);
    }

    /** Whether the drawn lens is still swinging at {@code time} (render ticks). Client only. */
    boolean swinging(float time) {
        return motion.moving(time);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        return level != null && SolarGoggles.addLens(level, worldPosition, tooltip);
    }

    /** Aims it, telling the clients if that changed. */
    void aim(@Nullable Vec3 target) {
        if (target == null ? this.target == null : target.equals(this.target)) {
            return;
        }
        this.target = target;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        writeTarget(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        target = tag.contains("TargetX")
                ? new Vec3(tag.getDouble("TargetX"), tag.getDouble("TargetY"), tag.getDouble("TargetZ")) : null;
    }

    private void writeTarget(CompoundTag tag) {
        if (target != null) {
            tag.putDouble("TargetX", target.x);
            tag.putDouble("TargetY", target.y);
            tag.putDouble("TargetZ", target.z);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        writeTarget(tag);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
