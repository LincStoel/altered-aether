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

import com.aetherteam.aether.world.structure.SilverDungeonStructure;
import com.linc.alteredaether.worldgen.AABiomes;
import com.linc.alteredaether.worldgen.tall.TallRemap;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * In the tall Aether the silver dungeon floats 30 to 75 blocks above the highest ground or water anywhere under it,
 * and over open void takes a height from the band 100..135. The stock Aether is left as the Aether places it.
 *
 * <p>The dungeon's own plain-number heights are replaced in the tall Aether as they are read (maxY 135, minY 100,
 * rangeY 36, the terrain offsets scaled by 1.5), the values the tall pack's copy of its file once held: they still
 * decide the random draws the Aether makes before the height is floated, so worlds made with that copy generate the
 * same. See {@link AetherDungeonHeightMixins} for why the copy went.
 *
 * <p>The dungeon's rotation isn't chosen until its pieces are built, and it reaches about 60 blocks from its origin, so
 * the ground is sampled over a square that covers every rotation. Trees and other features don't exist yet when the
 * height is chosen; the 30-block floor is what keeps it clear of ordinary canopies. Over the giant-tree biomes it
 * rises higher, clear of the giants: 70 to 110 blocks over Nurselog Hollow's snags, 140 to 175 over the Skyroot
 * Cathedral's crowns. It always stays low enough to fit under the build limit.
 */
@Mixin(SilverDungeonStructure.class)
public abstract class SilverDungeonStructureMixin {
    private static final int REACH = 64;
    private static final int STEP = 32;
    private static final int MIN_CLEARANCE = 30;
    private static final int MAX_CLEARANCE = 75;
    private static final int NURSELOG_MIN_CLEARANCE = 70;
    private static final int NURSELOG_MAX_CLEARANCE = 110;
    private static final int CATHEDRAL_MIN_CLEARANCE = 140;
    private static final int CATHEDRAL_MAX_CLEARANCE = 175;
    /** Room under the build limit for the dungeon itself. */
    private static final int HEADROOM = 48;
    /** The tall Aether's band for a dungeon over open void, and its highest start. */
    private static final int TALL_MIN_Y = 100;
    private static final int TALL_RANGE_Y = 36;
    private static final int TALL_MAX_Y = 135;

    @ModifyExpressionValue(method = "findGenerationPoint", at = @At(value = "FIELD",
            target = "Lcom/aetherteam/aether/world/structure/SilverDungeonStructure;maxY:I", opcode = Opcodes.GETFIELD))
    private int altered_aether$tallMaxY(int y, @Local(argsOnly = true) Structure.GenerationContext context) {
        return TallRemap.active(context) ? TALL_MAX_Y : y;
    }

    @ModifyExpressionValue(method = "findGenerationPoint", at = @At(value = "FIELD",
            target = "Lcom/aetherteam/aether/world/structure/SilverDungeonStructure;minY:I", opcode = Opcodes.GETFIELD))
    private int altered_aether$tallMinY(int y, @Local(argsOnly = true) Structure.GenerationContext context) {
        return TallRemap.active(context) ? TALL_MIN_Y : y;
    }

    @ModifyExpressionValue(method = "findGenerationPoint", at = @At(value = "FIELD",
            target = "Lcom/aetherteam/aether/world/structure/SilverDungeonStructure;rangeY:I", opcode = Opcodes.GETFIELD))
    private int altered_aether$tallRangeY(int range, @Local(argsOnly = true) Structure.GenerationContext context) {
        return TallRemap.active(context) ? TALL_RANGE_Y : range;
    }

    @ModifyExpressionValue(method = "findGenerationPoint", at = {
            @At(value = "FIELD", target = "Lcom/aetherteam/aether/world/structure/SilverDungeonStructure;belowTerrain:I",
                    opcode = Opcodes.GETFIELD),
            @At(value = "FIELD", target = "Lcom/aetherteam/aether/world/structure/SilverDungeonStructure;aboveTerrain:I",
                    opcode = Opcodes.GETFIELD)})
    private int altered_aether$stretchOffset(int offset, @Local(argsOnly = true) Structure.GenerationContext context) {
        return TallRemap.active(context) ? TallRemap.remapOffset(offset) : offset;
    }

    @ModifyArg(method = "findGenerationPoint", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;<init>(III)V"), index = 1)
    private int altered_aether$floatAboveGround(int y, @Local(argsOnly = true) Structure.GenerationContext context) {
        int bottom = context.heightAccessor().getMinBuildHeight();
        if (bottom >= 0) {
            return y;
        }
        int x = context.chunkPos().getMiddleBlockX(), z = context.chunkPos().getMiddleBlockZ();
        int ground = bottom;
        boolean nurselog = false, cathedral = false;
        for (int dx = -REACH; dx <= REACH; dx += STEP) {
            for (int dz = -REACH; dz <= REACH; dz += STEP) {
                int height = context.chunkGenerator().getBaseHeight(x + dx, z + dz, Heightmap.Types.WORLD_SURFACE_WG,
                        context.heightAccessor(), context.randomState());
                if (height <= bottom) {
                    continue;
                }
                ground = Math.max(ground, height);
                Holder<Biome> biome = context.biomeSource().getNoiseBiome(QuartPos.fromBlock(x + dx),
                        QuartPos.fromBlock(height), QuartPos.fromBlock(z + dz), context.randomState().sampler());
                cathedral |= biome.is(AABiomes.SKYROOT_CATHEDRAL);
                nurselog |= biome.is(AABiomes.NURSELOG_HOLLOW);
            }
        }
        if (ground <= bottom) {
            return TALL_MIN_Y + context.random().nextInt(TALL_RANGE_Y);
        }
        int min = cathedral ? CATHEDRAL_MIN_CLEARANCE : nurselog ? NURSELOG_MIN_CLEARANCE : MIN_CLEARANCE;
        int max = cathedral ? CATHEDRAL_MAX_CLEARANCE : nurselog ? NURSELOG_MAX_CLEARANCE : MAX_CLEARANCE;
        int floated = ground + min + context.random().nextInt(max - min + 1);
        return Math.min(floated, context.heightAccessor().getMaxBuildHeight() - HEADROOM);
    }
}
