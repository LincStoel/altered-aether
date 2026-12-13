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

import com.aetherteam.aether.world.structure.BronzeDungeonStructure;
import com.aetherteam.aether.world.structure.GoldDungeonStructure;
import com.linc.alteredaether.worldgen.tall.TallRemap;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Tall-Aether Y remap, part 5: the Aether's bronze and gold dungeons take their heights as plain numbers, which the
 * anchor remap can't reach, so they are stretched here as they are read: heights mapped like the terrain, spans and
 * offsets scaled by 1.5. (The silver dungeon's are in {@link SilverDungeonStructureMixin}.)
 *
 * <p>This used to be done by copies of the Aether's structure files in the tall pack. Those sat on top of every other
 * mod's data, so a mod that rebuilds the dungeons as its own structures (Integrated Aether) was overridden and the
 * Aether's old dungeons generated instead. Done here, a dungeon that is no longer the Aether's own type is left alone.
 * The values are the ones the tall pack held, so worlds made with it generate the same.
 */
public final class AetherDungeonHeightMixins {
    @Mixin(BronzeDungeonStructure.class)
    public abstract static class Bronze {
        @ModifyExpressionValue(method = "findGenerationPoint", at = {
                @At(value = "FIELD", target = "Lcom/aetherteam/aether/world/structure/BronzeDungeonStructure;aboveBottom:I",
                        opcode = Opcodes.GETFIELD),
                @At(value = "FIELD", target = "Lcom/aetherteam/aether/world/structure/BronzeDungeonStructure;belowTop:I",
                        opcode = Opcodes.GETFIELD)})
        private int altered_aether$stretchSpan(int span, @Local(argsOnly = true) Structure.GenerationContext context) {
            return TallRemap.active(context) ? TallRemap.remapOffset(span) : span;
        }
    }

    @Mixin(GoldDungeonStructure.class)
    public abstract static class Gold {
        @ModifyExpressionValue(method = "findGenerationPoint", at = {
                @At(value = "FIELD", target = "Lcom/aetherteam/aether/world/structure/GoldDungeonStructure;belowTerrain:I",
                        opcode = Opcodes.GETFIELD),
                @At(value = "FIELD", target = "Lcom/aetherteam/aether/world/structure/GoldDungeonStructure;rangeY:I",
                        opcode = Opcodes.GETFIELD)})
        private int altered_aether$stretchSpan(int span, @Local(argsOnly = true) Structure.GenerationContext context) {
            return TallRemap.active(context) ? TallRemap.remapOffset(span) : span;
        }

        @ModifyExpressionValue(method = "findGenerationPoint", at = @At(value = "FIELD",
                target = "Lcom/aetherteam/aether/world/structure/GoldDungeonStructure;minY:I", opcode = Opcodes.GETFIELD))
        private int altered_aether$remapHeight(int y, @Local(argsOnly = true) Structure.GenerationContext context) {
            return TallRemap.active(context) ? TallRemap.remap(y) : y;
        }
    }

    private AetherDungeonHeightMixins() {
    }
}
