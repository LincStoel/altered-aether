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
package com.linc.alteredaether.mixin;

import com.linc.alteredaether.block.CampfireSpawn;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;

/**
 * With {@code any_campfire_sets_respawn} on, every campfire in {@code #minecraft:campfires} is a respawn point in the
 * Aether as the ambrosium campfire is (see {@link CampfireSpawn}). The tag can hold any mod's block of any class, so
 * this works on block states and only steps in where the block itself did nothing.
 */
public final class CampfireSpawnMixins {
    @Mixin(BlockBehaviour.BlockStateBase.class)
    public abstract static class Use {
        @ModifyReturnValue(method = "useWithoutItem", at = @At("RETURN"))
        private InteractionResult altered_aether$setSpawn(InteractionResult result, Level level, Player player,
                BlockHitResult hit) {
            BlockState state = (BlockState) (Object) this;
            if (result != InteractionResult.PASS || !CampfireSpawn.countsByConfig(state)) {
                return result;
            }
            return CampfireSpawn.use(state, level, hit.getBlockPos(), player);
        }
    }

    @Mixin(ServerPlayer.class)
    public abstract static class Respawn {
        @ModifyReturnValue(method = "findRespawnAndUseSpawnBlock", at = @At("RETURN"))
        private static Optional<ServerPlayer.RespawnPosAngle> altered_aether$wakeAtCampfire(
                Optional<ServerPlayer.RespawnPosAngle> found, ServerLevel level, BlockPos pos, float angle,
                boolean forced, boolean keepInventory) {
            if (found.isPresent() || forced) {
                return found;
            }
            BlockState state = level.getBlockState(pos);
            return CampfireSpawn.countsByConfig(state)
                    ? CampfireSpawn.respawnAt(state, EntityType.PLAYER, level, pos) : found;
        }
    }

    private CampfireSpawnMixins() {
    }
}
