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

import com.linc.alteredaether.worldgen.tall.TallRemap;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.util.Optional;

/**
 * Tall-Aether Y remap, part 6: Integrated API's jigsaw structures (Integrated Aether's dungeons and outposts,
 * Integrated Villages' airship village) assemble their pieces themselves rather than through vanilla's
 * {@code JigsawPlacement}, so the hook in {@link TallRemapExclusionMixins.Jigsaw} never sees them.
 *
 * <p>A start projected onto a heightmap is an offset from the ground, not a height, so the remap its anchor went
 * through is undone: without this, Integrated Aether's bronze dungeon (25 under the ground) would start about 100
 * under it, and its outposts some 70 under. The sampled value is undone where it is read, as the structure also
 * hands it on as the offset its burying uses. Its {@code y_allowance} bounds are plain stock-Aether heights, checked
 * against the projected start, and are remapped like any other height.
 *
 * <p>Its terrain check reads those bounds again, against the ground under the 3x3 chunks round the start, along
 * with {@code allowed_terrain_height_range}, the most that ground may rise or fall: remapped there too, and the range
 * stretched by half like any height difference. Unchanged, Integrated Aether's outposts (at least Y 30, ground
 * within 4) found almost nowhere to stand in the tall Aether. Its burying reads them a third time, keeping only the
 * ground heights inside them for its average and falling back to the lowest when none are: unremapped, ground below
 * Y 30 was ignored and outposts were set as if on ground at 30, hovering over the real ground.
 *
 * <p>Only applies when Integrated API is loaded; {@code require = 0}, and its projection field is read reflectively
 * rather than shadowed, so an update to it can't stop the game starting (it then just goes unremapped).
 */
@Pseudo
@Mixin(targets = "com.craisinlord.integrated_api.world.structures.JigsawStructure")
public abstract class IntegratedJigsawHeightMixin {
    /** The structure's {@code projectStartToHeightmap}, or null if Integrated API no longer has it. */
    private static volatile VarHandle altered_aether$projection;
    private static volatile boolean altered_aether$looked;

    private boolean altered_aether$projected() {
        if (!altered_aether$looked) {
            try {
                // merged into JigsawStructure, this lookup is that class's own, with access to its private fields
                MethodHandles.Lookup lookup = MethodHandles.lookup();
                altered_aether$projection = lookup.findVarHandle(lookup.lookupClass(), "projectStartToHeightmap",
                        Optional.class);
            } catch (ReflectiveOperationException | RuntimeException e) {
                altered_aether$projection = null;
            }
            altered_aether$looked = true;
        }
        return altered_aether$projection != null
                // as Object: a VarHandle call's signature names its argument types, and this mixin class must not be named
                && altered_aether$projection.get((Object) this) instanceof Optional<?> projection && projection.isPresent();
    }

    @ModifyExpressionValue(method = "findGenerationPoint", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/heightproviders/HeightProvider;sample(Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/level/levelgen/WorldGenerationContext;)I"),
            require = 0)
    private int altered_aether$unmapProjectedStart(int y, @Local(argsOnly = true) Structure.GenerationContext context) {
        return TallRemap.active(context) && altered_aether$projected() ? TallRemap.unmap(y) : y;
    }

    @ModifyArg(method = "findGenerationPoint", at = @At(value = "INVOKE",
            target = "Lcom/craisinlord/integrated_api/world/structures/pieces/manager/PieceLimitedJigsawManager;assembleJigsawStructure(Lnet/minecraft/world/level/levelgen/structure/Structure$GenerationContext;Lnet/minecraft/core/Holder;ILnet/minecraft/resources/ResourceLocation;Lnet/minecraft/core/BlockPos;ZLjava/util/Optional;IILjava/util/Set;Ljava/util/Optional;Ljava/lang/String;Ljava/util/Optional;Lnet/minecraft/world/level/levelgen/structure/templatesystem/LiquidSettings;Ljava/util/function/BiConsumer;)Ljava/util/Optional;"),
            index = 7, require = 0)
    private int altered_aether$remapMaxAllowed(int y, @Local(argsOnly = true) Structure.GenerationContext context) {
        return y == Integer.MAX_VALUE || !TallRemap.active(context) ? y : TallRemap.remap(y);
    }

    @ModifyArg(method = "findGenerationPoint", at = @At(value = "INVOKE",
            target = "Lcom/craisinlord/integrated_api/world/structures/pieces/manager/PieceLimitedJigsawManager;assembleJigsawStructure(Lnet/minecraft/world/level/levelgen/structure/Structure$GenerationContext;Lnet/minecraft/core/Holder;ILnet/minecraft/resources/ResourceLocation;Lnet/minecraft/core/BlockPos;ZLjava/util/Optional;IILjava/util/Set;Ljava/util/Optional;Ljava/lang/String;Ljava/util/Optional;Lnet/minecraft/world/level/levelgen/structure/templatesystem/LiquidSettings;Ljava/util/function/BiConsumer;)Ljava/util/Optional;"),
            index = 8, require = 0)
    private int altered_aether$remapMinAllowed(int y, @Local(argsOnly = true) Structure.GenerationContext context) {
        return y == Integer.MIN_VALUE || !TallRemap.active(context) ? y : TallRemap.remap(y);
    }

    @ModifyExpressionValue(method = {"extraSpawningChecks", "postLayoutAdjustments", "offsetToNewHeight"},
            at = @At(value = "FIELD",
                    target = "Lcom/craisinlord/integrated_api/world/structures/codecs/YRangeAllowance;minYAllowed:Ljava/util/Optional;"),
            require = 0)
    private Optional<Integer> altered_aether$remapCheckedMinY(Optional<Integer> y,
                                                              @Local(argsOnly = true) Structure.GenerationContext context) {
        return TallRemap.active(context) ? y.map(TallRemap::remap) : y;
    }

    @ModifyExpressionValue(method = {"extraSpawningChecks", "postLayoutAdjustments", "offsetToNewHeight"},
            at = @At(value = "FIELD",
                    target = "Lcom/craisinlord/integrated_api/world/structures/codecs/YRangeAllowance;maxYAllowed:Ljava/util/Optional;"),
            require = 0)
    private Optional<Integer> altered_aether$remapCheckedMaxY(Optional<Integer> y,
                                                              @Local(argsOnly = true) Structure.GenerationContext context) {
        return TallRemap.active(context) ? y.map(TallRemap::remap) : y;
    }

    @ModifyExpressionValue(method = "extraSpawningChecks", at = @At(value = "FIELD",
            target = "Lcom/craisinlord/integrated_api/world/structures/JigsawStructure;allowedTerrainHeightRange:Ljava/util/Optional;"),
            require = 0)
    private Optional<Integer> altered_aether$stretchTerrainRange(Optional<Integer> range,
                                                                 @Local(argsOnly = true) Structure.GenerationContext context) {
        return TallRemap.active(context) ? range.map(TallRemap::remapOffset) : range;
    }
}
