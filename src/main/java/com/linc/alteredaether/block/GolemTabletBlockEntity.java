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
package com.linc.alteredaether.block;

import com.linc.alteredaether.entity.golem.GolemNetworks;
import com.linc.alteredaether.entity.golem.GolemSorter;
import com.linc.alteredaether.registry.AARegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.Objects;
import java.util.UUID;

/**
 * A golem tablet's look, kept up to date on the server and sent to clients: the colour of the network it is linked to
 * (none while unlinked) and how the network is doing, which sets the pace of its glyphs. Nothing is saved: both follow
 * from the network, looked up again every half second.
 */
public class GolemTabletBlockEntity extends BlockEntity {
    /** Ticks between looks at the network. */
    private static final int CHECK_INTERVAL = 10;

    @Nullable
    private DyeColor color;
    private GolemSorter.Activity activity = GolemSorter.Activity.IDLE;
    @Nullable
    private UUID net;

    public GolemTabletBlockEntity(BlockPos pos, BlockState state) {
        super(AARegistries.GOLEM_TABLET_BLOCK_ENTITY.get(), pos, state);
    }

    /** The colour of the network it is linked to, or null while unlinked. */
    @Nullable
    public DyeColor color() {
        return color;
    }

    public GolemSorter.Activity activity() {
        return activity;
    }

    static void serverTick(ServerLevel level, BlockPos pos, GolemTabletBlockEntity tablet) {
        if (Math.floorMod(level.getGameTime() + pos.hashCode(), CHECK_INTERVAL) != 0) {
            return;
        }
        tablet.refresh(level);
    }

    /** Looks at the network again now, telling clients and comparators if anything changed. */
    public void refresh(ServerLevel level) {
        GolemNetworks.Net linked = GolemNetworks.get(level).netOfTablet(worldPosition);
        DyeColor newColor = linked == null ? null : linked.color();
        GolemSorter.Activity newActivity = linked == null ? GolemSorter.Activity.IDLE : GolemSorter.activity(level, linked);
        UUID newNet = linked == null ? null : linked.id;
        if (!Objects.equals(newNet, net)) {
            net = newNet;
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
        if (newColor != color || newActivity != activity) {
            color = newColor;
            activity = newActivity;
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        color = tag.contains("color") ? DyeColor.byId(tag.getByte("color")) : null;
        int a = tag.getByte("activity");
        activity = a >= 0 && a < GolemSorter.Activity.values().length ? GolemSorter.Activity.values()[a]
                : GolemSorter.Activity.IDLE;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        if (color != null) {
            tag.putByte("color", (byte) color.getId());
        }
        tag.putByte("activity", (byte) activity.ordinal());
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
