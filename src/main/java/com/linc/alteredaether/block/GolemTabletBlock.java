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

import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.entity.golem.GolemNetworks;
import com.linc.alteredaether.entity.golem.GolemSorter;
import com.linc.alteredaether.entity.golem.GolemTabletMenu;
import com.linc.alteredaether.registry.AARegistries;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.EnumMap;
import java.util.Map;

/**
 * A golem tablet: a slab of polished nadirite hung on any face of a block, as an item frame is. Linked to a golem network
 * with its storage pebble, it shows the network's priority list (see {@link GolemTabletMenu}) and glows with glyphs in
 * the network's colour (see client/golem/GolemTabletRenderer). A comparator behind it reads how full the network is.
 */
public class GolemTabletBlock extends FaceAttachedHorizontalDirectionalBlock implements EntityBlock, SimpleWaterloggedBlock {
    public static final MapCodec<GolemTabletBlock> CODEC = simpleCodec(GolemTabletBlock::new);
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    /** Hung on a wall facing north: the slab and its frame against the south side of the block. */
    private static final VoxelShape NORTH = Block.box(2, 1, 13.5, 14, 15, 16);
    private static final Map<Direction, VoxelShape> WALL = new EnumMap<>(Direction.class);
    private static final Map<Direction, VoxelShape> FLOOR = new EnumMap<>(Direction.class);
    private static final Map<Direction, VoxelShape> CEILING = new EnumMap<>(Direction.class);

    static {
        WALL.put(Direction.NORTH, NORTH);
        WALL.put(Direction.SOUTH, Block.box(2, 1, 0, 14, 15, 2.5));
        WALL.put(Direction.WEST, Block.box(13.5, 1, 2, 16, 15, 14));
        WALL.put(Direction.EAST, Block.box(0, 1, 2, 2.5, 15, 14));
        // lying down, its top towards where it faces: 12 across, 14 along
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            boolean alongZ = facing.getAxis() == Direction.Axis.Z;
            FLOOR.put(facing, alongZ ? Block.box(2, 0, 1, 14, 2.5, 15) : Block.box(1, 0, 2, 15, 2.5, 14));
            CEILING.put(facing, alongZ ? Block.box(2, 13.5, 1, 14, 16, 15) : Block.box(1, 13.5, 2, 15, 16, 14));
        }
    }

    public GolemTabletBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(FACE, AttachFace.WALL)
                .setValue(WATERLOGGED, false));
    }

    @Override
    protected MapCodec<? extends FaceAttachedHorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACE, FACING, WATERLOGGED);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (state == null) {
            return null;
        }
        return state.setValue(WATERLOGGED, context.getLevel().getFluidState(context.getClickedPos()).getType() == Fluids.WATER);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        if (state.getValue(WATERLOGGED)) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Direction facing = state.getValue(FACING);
        return switch (state.getValue(FACE)) {
            case FLOOR -> FLOOR.get(facing);
            case CEILING -> CEILING.get(facing);
            case WALL -> WALL.get(facing);
        };
    }

    /** The way the tablet's face looks out: its facing on a wall, up on a floor, down from a ceiling. */
    public static Direction front(BlockState state) {
        return switch (state.getValue(FACE)) {
            case FLOOR -> Direction.UP;
            case CEILING -> Direction.DOWN;
            case WALL -> state.getValue(FACING);
        };
    }

    /** The way the top of its glyphs points: up on a wall; on a floor or ceiling, the way it was placed facing. */
    public static Direction up(BlockState state) {
        return state.getValue(FACE) == AttachFace.WALL ? Direction.UP : state.getValue(FACING);
    }

    // ---------------------------------------------------------------------------------------------------------------

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer server && level instanceof ServerLevel serverLevel) {
            open(server, serverLevel, pos);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        // anything in hand opens it too (the storage pebble is handled first, by the pebble)
        if (stack.is(AARegistries.STORAGE_PEBBLE.get())) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer server && level instanceof ServerLevel serverLevel) {
            open(server, serverLevel, pos);
        }
        return ItemInteractionResult.CONSUME;
    }

    private static void open(ServerPlayer player, ServerLevel level, BlockPos pos) {
        GolemNetworks.Net net = GolemNetworks.get(level).netOfTablet(pos);
        if (net == null) {
            player.displayClientMessage(Component.translatable("message." + AlteredAether.MOD_ID + ".golem.tablet_dark"), true);
            level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_OFF, SoundSource.BLOCKS, 0.4F, 0.6F);
            return;
        }
        GolemTabletMenu.open(player, level, pos, net);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel server) {
            GolemNetworks networks = GolemNetworks.get(server);
            GolemNetworks.Net net = networks.removeTablet(pos);
            if (net != null && !net.hasTablet()) {
                // without a tablet, the network sorts as if it never had a priority list
                GolemSorter.requestFullSort(server, net);
            }
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    /** How full the network's storage is, as a comparator reads a chest; nothing while unlinked. */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server)) {
            return 0;
        }
        GolemNetworks.Net net = GolemNetworks.get(server).netOfTablet(pos);
        return net == null ? 0 : GolemSorter.signal(server, net);
    }

    @Override
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GolemTabletBlockEntity(pos, state);
    }

    @Override
    @Nullable
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != AARegistries.GOLEM_TABLET_BLOCK_ENTITY.get()) {
            return null;
        }
        return (l, p, s, be) -> GolemTabletBlockEntity.serverTick((ServerLevel) l, p, (GolemTabletBlockEntity) be);
    }
}
