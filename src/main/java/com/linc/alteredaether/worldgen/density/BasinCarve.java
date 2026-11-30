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

import com.linc.alteredaether.worldgen.basin.BasinField;
import com.linc.alteredaether.worldgen.basin.BasinSite;
import com.linc.alteredaether.worldgen.basin.BasinType;
import com.linc.alteredaether.worldgen.basin.RiverField;
import com.linc.alteredaether.worldgen.basin.RiverSite;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;

import java.util.List;

/**
 * {@code argument} with every basin bowl and bank cut out of it. It wraps the whole final density, outside the
 * interpolation, so bowls are cut to the block and the water line the fill feature relies on is exact. The
 * {@link BasinField} that says where the bowls are is bound per world by {@link RegionBinding}, and validates each site
 * against this function's own argument: the terrain as it is before anything is carved.
 */
public final class BasinCarve implements DensityFunctions.TwoArgumentSimpleFunction {
    public static final MapCodec<BasinCarve> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("argument").forGetter(BasinCarve::argument),
            Codec.doubleRange(0.1, 4).optionalFieldOf("vertical_scale", 1.0).forGetter(BasinCarve::verticalScale)
    ).apply(i, (argument, vertical) -> new BasinCarve(argument, vertical, null, null)));
    public static final KeyDispatchDataCodec<BasinCarve> CODEC = KeyDispatchDataCodec.of(MAP_CODEC);

    private static final BasinSite[] NONE = new BasinSite[0];

    /** Shared by every copy made from one world's router; see {@link RegionMask#mapAll}. */
    public static final class Binding {
        private volatile BasinField field;
        private volatile RiverField rivers;
        private volatile com.linc.alteredaether.worldgen.basin.CreekField creeks;

        public void bind(BasinField field) {
            this.field = field;
        }

        /** The world's rivers, carved along with the basins; the tall Aether's alone. */
        public void bindRivers(RiverField rivers) {
            this.rivers = rivers;
        }

        /** The Highlands' creeks: their land is grown by the atoll function, their water carved here. */
        public void bindCreeks(com.linc.alteredaether.worldgen.basin.CreekField creeks) {
            this.creeks = creeks;
        }

        BasinField field() {
            return field;
        }

        @org.jetbrains.annotations.Nullable
        com.linc.alteredaether.worldgen.basin.CreekField creeks() {
            return creeks;
        }
    }

    /**
     * The basins reaching into the last chunk this thread asked about. The noise filler visits a chunk's blocks in
     * cell order, so the column changes almost every block but the chunk rarely does.
     */
    private static final class Column {
        /** Weak, so a worker thread doesn't keep a closed world's field (and all it reaches) alive. */
        java.lang.ref.WeakReference<BasinField> field = new java.lang.ref.WeakReference<>(null);
        int x = Integer.MIN_VALUE, z = Integer.MIN_VALUE;
        BasinSite[] sites = NONE;
        /**
         * The big lake's open run in each of the chunk's columns, {@code lo < y <= hi}, worked out once per chunk:
         * the lake's outline is noise, too dear to read for every block. Empty columns have {@code lo >= hi}. Lakes
         * keep clear of each other, so a chunk has at most one.
         */
        boolean lake;
        final int[] lo = new int[256], hi = new int[256];
        /** The rivers' open run in each column, likewise; a chunk may hold a river and the lake it runs into. */
        boolean river;
        final int[] riverLo = new int[256], riverHi = new int[256];
    }

    private static final ThreadLocal<Column> COLUMN = ThreadLocal.withInitial(Column::new);

    /**
     * The carve as a density of its own: -1 inside a bowl, effectively infinite elsewhere. {@code min(argument, cut)}
     * is the carve, and expressing it that way lets ByePregen's column evaluator read it as an ordinary minimum. As one
     * opaque function wrapping the interpolated final density it could not bind it, and fell back to the slow path
     * for every noise chunk.
     */
    private static final class Cut implements DensityFunction {
        private static final MapCodec<Cut> MAP_CODEC = MapCodec.unit(() -> new Cut(null));
        private static final KeyDispatchDataCodec<Cut> CODEC = KeyDispatchDataCodec.of(MAP_CODEC);

        private final Binding binding;

        private Cut(Binding binding) {
            this.binding = binding;
        }

        @Override
        public double compute(FunctionContext context) {
            BasinField field = binding == null ? null : binding.field;
            if (field == null) {
                return Double.MAX_VALUE;
            }
            int x = context.blockX(), y = context.blockY(), z = context.blockZ();
            return carved(field, binding.rivers, binding.creeks, x, y, z) ? -1 : Double.MAX_VALUE;
        }

        @Override
        public void fillArray(double[] array, ContextProvider provider) {
            provider.fillAllDirectly(array, this);
        }

        /** Leaf, so the visitor sees this very instance: ByePregen finds it again by identity. */
        @Override
        public DensityFunction mapAll(Visitor visitor) {
            return visitor.apply(this);
        }

        @Override
        public double minValue() {
            return -1;
        }

        @Override
        public double maxValue() {
            return Double.MAX_VALUE;
        }

        @Override
        public KeyDispatchDataCodec<? extends DensityFunction> codec() {
            return CODEC;
        }
    }

    private final DensityFunction argument;
    private final double verticalScale;
    private final Binding binding;
    private final DensityFunction cut;

    private BasinCarve(DensityFunction argument, double verticalScale, Binding binding, DensityFunction cut) {
        this.argument = argument;
        this.verticalScale = verticalScale;
        this.binding = binding;
        this.cut = cut;
    }

    @Override
    public Type type() {
        return Type.MIN;
    }

    @Override
    public DensityFunction argument1() {
        return argument;
    }

    @Override
    public DensityFunction argument2() {
        return cut;
    }

    public DensityFunction argument() {
        return argument;
    }

    public double verticalScale() {
        return verticalScale;
    }

    public Binding binding() {
        return binding;
    }

    @Override
    public double compute(FunctionContext context) {
        double density = argument.compute(context);
        // Carving only ever opens blocks, so air needs no lookup at all.
        if (density <= 0 || binding == null) {
            return density;
        }
        BasinField field = binding.field;
        if (field == null) {
            return density;
        }
        int x = context.blockX(), y = context.blockY(), z = context.blockZ();
        return carved(field, binding.rivers, binding.creeks, x, y, z) ? -1 : density;
    }

    private static boolean carved(BasinField field, RiverField rivers,
                                  com.linc.alteredaether.worldgen.basin.CreekField creeks, int x, int y, int z) {
        Column column = columnAt(field, rivers, creeks, x, z);
        if (column.lake || column.river) {
            int i = (x & 15) << 4 | (z & 15);
            if (column.lake && y > column.lo[i] && y <= column.hi[i]) {
                return true;
            }
            if (column.river && y > column.riverLo[i] && y <= column.riverHi[i]) {
                return true;
            }
        }
        for (BasinSite site : column.sites) {
            if (site.carves(x, y, z)) {
                return true;
            }
        }
        return false;
    }

    private static Column columnAt(BasinField field, RiverField rivers,
                                   com.linc.alteredaether.worldgen.basin.CreekField creeks, int x, int z) {
        Column column = COLUMN.get();
        int chunkX = x >> 4, chunkZ = z >> 4;
        if (column.field.get() != field || column.x != chunkX || column.z != chunkZ) {
            List<BasinSite> sites = field.sitesTouching(chunkX << 4, chunkZ << 4, (chunkX << 4) + 15, (chunkZ << 4) + 15);
            sites.removeIf(site -> site.type().atollShaped());
            BasinSite lake = null;
            for (BasinSite site : sites) {
                if (site.isLake()) {
                    lake = site;
                }
            }
            sites.removeIf(BasinSite::isLake);
            column.field = new java.lang.ref.WeakReference<>(field);
            column.x = chunkX;
            column.z = chunkZ;
            column.sites = sites.isEmpty() ? NONE : sites.toArray(BasinSite[]::new);
            column.lake = lake != null;
            column.river = false;
            if (rivers != null || creeks != null) {
                List<RiverSite> found = new java.util.ArrayList<>(1);
                if (rivers != null) {
                    found.addAll(rivers.riversInChunk(chunkX, chunkZ));
                }
                if (creeks != null) {
                    found.addAll(creeks.riversInChunk(chunkX, chunkZ));
                }
                if (!found.isEmpty()) {
                    column.river = true;
                    RiverSite.Column sample = new RiverSite.Column();
                    for (int i = 0; i < 256; i++) {
                        int lo = 0, hi = 0;
                        for (RiverSite river : found) {
                            if (river.column((chunkX << 4) + (i >> 4), (chunkZ << 4) + (i & 15), sample)) {
                                lo = sample.lo;
                                hi = sample.hi;
                                break;
                            }
                        }
                        column.riverLo[i] = lo;
                        column.riverHi[i] = hi;
                    }
                }
            }
            if (lake != null) {
                int[] run = new int[2];
                for (int i = 0; i < 256; i++) {
                    if (lake.lakeColumn((chunkX << 4) + (i >> 4), (chunkZ << 4) + (i & 15), run)) {
                        column.lo[i] = run[0];
                        column.hi[i] = run[1];
                    } else {
                        column.lo[i] = 0;
                        column.hi[i] = 0;
                    }
                }
            }
        }
        return column;
    }

    @Override
    public void fillArray(double[] array, ContextProvider provider) {
        provider.fillAllDirectly(array, this);
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        Binding bound = binding != null ? binding : new Binding();
        DensityFunction carve = cut != null ? cut : new Cut(bound);
        return visitor.apply(new BasinCarve(argument.mapAll(visitor), verticalScale, bound, carve.mapAll(visitor)));
    }

    @Override
    public double minValue() {
        return Math.min(-1, argument.minValue());
    }

    @Override
    public double maxValue() {
        return argument.maxValue();
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return CODEC;
    }
}
