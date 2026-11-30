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
package com.linc.alteredaether.compat;

import com.simibubi.create.content.logistics.vault.ItemVaultBlock;
import com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.inventory.VersionedInventoryWrapper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.items.IItemHandler;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Create's item vaults to the gravitite golem: a vault is many blocks but one inventory, which every one of its blocks
 * hands out. The golem keys and links a vault at its controller (the low corner, from which the vault runs
 * {@code width} wide and high and {@code length} along its axis). Works on either side; only called with Create loaded.
 */
public final class CreateVaults {
    /** The most blocks a vault can have (3 × 3 across, 9 long), as a guard against a bad size. */
    private static final int MAX_BLOCKS = 81;

    private CreateVaults() {
    }

    @Nullable
    private static ItemVaultBlockEntity vault(BlockGetter level, BlockPos pos) {
        // a vault reaching into a chunk that isn't loaded: that part isn't looked at, rather than loading it
        if (level instanceof LevelReader reader && !reader.hasChunkAt(pos)) {
            return null;
        }
        if (!ItemVaultBlock.isVault(level.getBlockState(pos))) {
            return null;
        }
        BlockEntity be = level.getBlockEntity(pos);
        return be instanceof ItemVaultBlockEntity vault ? vault : null;
    }

    /** The controller of the vault {@code pos} is part of; null if it isn't a vault block. */
    @Nullable
    public static BlockPos controller(BlockGetter level, BlockPos pos) {
        ItemVaultBlockEntity vault = vault(level, pos);
        if (vault == null) {
            return null;
        }
        BlockPos controller = vault.getController();
        return controller == null ? pos : controller;
    }

    /**
     * Every block of the vault {@code pos} is part of, controller first; empty if it isn't a vault block. Laid out from
     * the controller's size, without asking each block (as Create's packagers know a vault by its box; theirs,
     * InventoryIdentifier.Bounds, runs a block past the vault on every side, so ours is worked out here).
     */
    public static List<BlockPos> blocks(BlockGetter level, BlockPos pos) {
        BlockPos at = controller(level, pos);
        if (at == null) {
            return List.of();
        }
        ItemVaultBlockEntity controller = vault(level, at);
        if (controller == null || !controller.isController()) {
            return List.of(pos.immutable());
        }
        BoundingBox box = box(at, controller);
        if (box == null || !box.isInside(pos)) {
            // a bad size, or its blocks haven't agreed on their controller yet: just this one
            return List.of(pos.immutable());
        }
        List<BlockPos> blocks = new ArrayList<>(box.getXSpan() * box.getYSpan() * box.getZSpan());
        blocks.add(at.immutable());
        for (int y = box.minY(); y <= box.maxY(); y++) {
            for (int x = box.minX(); x <= box.maxX(); x++) {
                for (int z = box.minZ(); z <= box.maxZ(); z++) {
                    if (x != at.getX() || y != at.getY() || z != at.getZ()) {
                        blocks.add(new BlockPos(x, y, z));
                    }
                }
            }
        }
        return blocks;
    }

    /** The box the whole vault {@code pos} is part of fills, or null if it isn't a vault block. */
    @Nullable
    public static AABB bounds(BlockGetter level, BlockPos pos) {
        BlockPos at = controller(level, pos);
        ItemVaultBlockEntity controller = at == null ? null : vault(level, at);
        if (controller == null || !controller.isController()) {
            return at == null ? null : new AABB(pos);
        }
        BoundingBox box = box(at, controller);
        return box != null && box.isInside(pos) ? AABB.of(box) : new AABB(pos);
    }

    /** The vault's blocks as a box from its controller's corner; null for a size past {@link #MAX_BLOCKS}. */
    @Nullable
    private static BoundingBox box(BlockPos at, ItemVaultBlockEntity controller) {
        int[] size = size(controller);
        if (size[0] * size[1] * size[2] > MAX_BLOCKS) {
            return null;
        }
        return BoundingBox.fromCorners(at, at.offset(size[0] - 1, size[1] - 1, size[2] - 1));
    }

    /**
     * A version of what the inventory {@code handler} holds that changes whenever its contents do, or -1 if it keeps
     * none. Create's vaults hand out an inventory that counts its own changes (as its stock tickers rely on): while that
     * count stands, the vault needn't be read again. Its id goes in too, as a vault re-formed gets a new one.
     */
    public static long version(IItemHandler handler) {
        return handler instanceof VersionedInventoryWrapper versioned
                ? (long) versioned.getId() << 32 | (versioned.getVersion() & 0xFFFFFFFFL) : -1;
    }

    /** The vault's size in x, y and z, from its controller. */
    private static int[] size(ItemVaultBlockEntity controller) {
        int width = Math.max(1, controller.getWidth()), length = Math.max(1, controller.getHeight());
        Direction.Axis axis = controller.getMainConnectionAxis();
        return new int[]{axis == Direction.Axis.X ? length : width, width, axis == Direction.Axis.Z ? length : width};
    }
}
