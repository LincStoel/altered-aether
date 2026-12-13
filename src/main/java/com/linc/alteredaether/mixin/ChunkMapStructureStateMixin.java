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

import com.linc.alteredaether.worldgen.NearbyTries;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hands {@link NearbyTries} each level's structure state, under the random state that both chunk generation and
 * structure checks (locate, map searches) carry in their generation contexts, so a nearby try can be held to its
 * structure set's exclusion zones however it is reached.
 */
@Mixin(ChunkMap.class)
public abstract class ChunkMapStructureStateMixin {
    @Shadow
    @Final
    private RandomState randomState;

    @Shadow
    @Final
    private ChunkGeneratorStructureState chunkGeneratorState;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void altered_aether$rememberStructureState(CallbackInfo ci) {
        NearbyTries.remember(randomState, chunkGeneratorState);
    }
}
