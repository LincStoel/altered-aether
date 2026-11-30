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
package com.linc.alteredaether.worldgen.density;

import com.linc.alteredaether.worldgen.basin.AtollSite;
import com.linc.alteredaether.worldgen.basin.BasinField;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;


/**
 * Atolls laid over {@code argument}, the tall Aether's Highlands: at each atoll site a ring of land around a lagoon is
 * set into an islet of its own, or a double atoll stands alone in a moat of open sky with small islets round it (see
 * {@link AtollSite}). Sites come from the world's {@link BasinField}; {@code level} is the Highlands' islet level, a 2D
 * function they take their height from.
 */
public final class Atoll implements DensityFunction {
    public static final MapCodec<Atoll> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("argument").forGetter(Atoll::argument),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("level").forGetter(Atoll::level),
            Codec.doubleRange(0.1, 4).optionalFieldOf("vertical_scale", 1.0).forGetter(Atoll::verticalScale)
    ).apply(i, (argument, level, vertical) -> new Atoll(argument, level, vertical, null)));
    public static final KeyDispatchDataCodec<Atoll> CODEC = KeyDispatchDataCodec.of(MAP_CODEC);

    private final DensityFunction argument;
    private final DensityFunction level;
    private final double verticalScale;
    private final BasinCarve.Binding binding;

    private Atoll(DensityFunction argument, DensityFunction level, double verticalScale, BasinCarve.Binding binding) {
        this.argument = argument;
        this.level = level;
        this.verticalScale = verticalScale;
        this.binding = binding;
    }

    public DensityFunction argument() {
        return argument;
    }

    public DensityFunction level() {
        return level;
    }

    public double verticalScale() {
        return verticalScale;
    }

    public BasinCarve.Binding binding() {
        return binding;
    }

    @Override
    public double compute(FunctionContext context) {
        double density = argument.compute(context);
        BasinField field = binding == null ? null : binding.field();
        if (field == null) {
            return density;
        }
        density = field.atollDensity(context.blockX(), context.blockY(), context.blockZ(), density);
        // The Highlands' creeks grow their islets here too.
        var creeks = binding.creeks();
        return creeks == null ? density : creeks.density(context.blockX(), context.blockY(), context.blockZ(), density);
    }

    @Override
    public void fillArray(double[] array, ContextProvider provider) {
        provider.fillAllDirectly(array, this);
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new Atoll(argument.mapAll(visitor), level.mapAll(visitor), verticalScale, binding != null ? binding : new BasinCarve.Binding()));
    }

    @Override
    public double minValue() {
        return Math.min(-1, argument.minValue());
    }

    @Override
    public double maxValue() {
        return Math.max(1, argument.maxValue());
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return CODEC;
    }
}
