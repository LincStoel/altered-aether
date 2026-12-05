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

import com.linc.alteredaether.essence.EssenceRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The solar receiver's item. Placed on the top or bottom of a receiver wider than one block, it fills the whole new
 * layer at once, as Create's fluid tanks and vaults do: only when every gap in the layer can be filled and the player
 * holds enough receivers (or is in creative). Sneaking places just the one block.
 */
public class SolarReceiverItem extends EssenceRegistries.TooltipBlockItem {
    public SolarReceiverItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        InteractionResult result = super.place(context);
        if (result.consumesAction()) {
            fillLayer(context);
        }
        return result;
    }

    private void fillLayer(BlockPlaceContext context) {
        Player player = context.getPlayer();
        Direction face = context.getClickedFace();
        if (player == null || player.isShiftKeyDown() || !face.getAxis().isVertical()) {
            return;
        }
        Level level = context.getLevel();
        BlockPos placed = context.getClickedPos();
        if (!(level.getBlockEntity(placed.relative(face.getOpposite())) instanceof SolarReceiverBlockEntity below)) {
            return;
        }
        // the block just placed hasn't joined yet (receivers re-form a tick later), so the master still has the old shape
        SolarReceiverBlockEntity master = below.master();
        if (master == null || master.width() <= 1) {
            return;
        }
        int width = master.width();
        BlockPos start = face == Direction.DOWN ? master.getBlockPos().below()
                : master.getBlockPos().above(master.layers());
        if (start.getY() != placed.getY()) {
            return;
        }
        int needed = 0;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                BlockState state = level.getBlockState(start.offset(x, 0, z));
                if (SolarReceiverBlock.isReceiver(state)) {
                    continue;
                }
                if (!state.canBeReplaced()) {
                    return;
                }
                needed++;
            }
        }
        if (!player.isCreative() && context.getItemInHand().getCount() < needed) {
            return;
        }
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                BlockPos at = start.offset(x, 0, z);
                if (!SolarReceiverBlock.isReceiver(level.getBlockState(at))) {
                    super.place(BlockPlaceContext.at(context, at, face));
                }
            }
        }
    }
}
