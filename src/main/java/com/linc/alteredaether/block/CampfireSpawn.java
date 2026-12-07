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

import com.linc.alteredaether.config.AAServerConfig;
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

import java.util.Optional;

/**
 * A lit campfire in the Aether as a place to come back to. The ambrosium campfire always is one; the server config's
 * {@code any_campfire_sets_respawn} makes every block in {@code #minecraft:campfires} one (see CampfireSpawnMixins).
 */
public final class CampfireSpawn {
    private static final ResourceKey<Level> THE_AETHER =
            ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("aether", "the_aether"));

    /** Whether a campfire in this level can hold a respawn point: only the Aether's do. */
    public static boolean canSetSpawnIn(Level level) {
        return level.dimension().equals(THE_AETHER);
    }

    /** Whether this is a lit campfire that only counts because the config says every campfire does. */
    public static boolean countsByConfig(BlockState state) {
        return CampfireBlock.isLitCampfire(state) && AAServerConfig.get(AAServerConfig.ANY_CAMPFIRE_SETS_RESPAWN);
    }

    /** Sets the player's respawn point at the campfire they used, if it is lit and in the Aether. */
    public static InteractionResult use(BlockState state, Level level, BlockPos pos, Player player) {
        if (!CampfireBlock.isLitCampfire(state) || !canSetSpawnIn(level)) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            // Not forced: on respawn the campfire is asked again, so one put out since gives no spawn point.
            serverPlayer.setRespawnPosition(level.dimension(), pos, player.getYRot(), false, true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Where someone respawning at the campfire wakes: beside it, or nowhere once it is out. */
    public static Optional<ServerPlayer.RespawnPosAngle> respawnAt(BlockState state, EntityType<?> type,
            LevelReader level, BlockPos pos) {
        if (!CampfireBlock.isLitCampfire(state)) {
            return Optional.empty();
        }
        // The anchor's search: a safe standing spot on the ring around the block, facing it.
        return RespawnAnchorBlock.findStandUpPosition(type, level, pos)
                .map(standAt -> ServerPlayer.RespawnPosAngle.of(standAt, pos));
    }

    private CampfireSpawn() {
    }
}
