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

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.Optional;

/**
 * A campfire of skyroot logs burning with ambrosium's golden flame. It is a campfire in every way that matters: it
 * cooks, smokes, signals and burns what stands in it, and takes the vanilla campfire's block entity (it is added to
 * that block entity type's valid blocks in AABlockEvents), so cooking recipes and hoppers see nothing unusual.
 *
 * <p>In the Aether a lit one is also a place to come back to: using it sets the player's respawn point, and they wake
 * beside it (never in it, since it still burns). Put out or broken, it is gone like a broken bed.
 */
public final class AmbrosiumCampfireBlock extends CampfireBlock {
    public static final MapCodec<CampfireBlock> CODEC = simpleCodec(AmbrosiumCampfireBlock::new);
    private static final ResourceKey<Level> THE_AETHER =
            ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("aether", "the_aether"));

    public AmbrosiumCampfireBlock(Properties properties) {
        super(true, 1, properties);
    }

    @Override
    public MapCodec<CampfireBlock> codec() {
        return CODEC;
    }

    /** Whether a campfire in this level can hold a respawn point: only the Aether's do. */
    public static boolean canSetSpawnIn(Level level) {
        return level.dimension().equals(THE_AETHER);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        if (!isLitCampfire(state) || !canSetSpawnIn(level)) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            // Not forced: on respawn the campfire is asked again, so one put out since gives no spawn point.
            serverPlayer.setRespawnPosition(level.dimension(), pos, player.getYRot(), false, true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public Optional<ServerPlayer.RespawnPosAngle> getRespawnPosition(BlockState state, EntityType<?> type,
            LevelReader level, BlockPos pos, float orientation) {
        if (!isLitCampfire(state)) {
            return Optional.empty();
        }
        // The anchor's search: a safe standing spot on the ring around the block, facing it.
        return RespawnAnchorBlock.findStandUpPosition(type, level, pos)
                .map(standAt -> ServerPlayer.RespawnPosAngle.of(standAt, pos));
    }
}
