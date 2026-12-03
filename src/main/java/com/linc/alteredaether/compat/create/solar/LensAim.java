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
package com.linc.alteredaether.compat.create.solar;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Where a zanite lens points: its face straight at its receiver's top. The frame turns about the upright
 * ({@link #yaw}) and the lens tilts in it about the frame's pivots ({@link #pitch}); at rest (no receiver, the sun
 * down, or something over it) it lies face up.
 */
public record LensAim(float yaw, float pitch) {
    public static final LensAim REST = new LensAim(0, 0);
    /** Height of the lens's pivots in the block, in blocks. */
    public static final float PIVOT = 8 / 16.0F;

    /** The aim of a lens at {@code pos} facing {@code target}, while the sun at {@code sunAngle} (radians, 0 at noon) is up. */
    public static LensAim of(BlockPos pos, @Nullable Vec3 target, float sunAngle) {
        if (target == null) {
            return REST;
        }
        if (Mth.cos(sunAngle) <= 0) {
            return REST;
        }
        Vec3 toTarget = target.subtract(pos.getX() + 0.5, pos.getY() + PIVOT, pos.getZ() + 0.5);
        if (toTarget.lengthSqr() < 1.0E-6) {
            return REST;
        }
        Vec3 normal = toTarget.normalize();
        float pitch = (float) Math.acos(Mth.clamp(normal.y, -1.0, 1.0));
        float yaw = pitch < 1.0E-4F ? 0 : (float) Mth.atan2(normal.x, normal.z);
        return new LensAim(yaw, pitch);
    }

    /**
     * The aim of {@code lens} now, in its own level's sky. Covered over, it rests at once, without waiting for its
     * receiver's next survey to let it go.
     */
    public static LensAim of(ZaniteLensBlockEntity lens, float partialTick) {
        Level level = lens.getLevel();
        if (level == null || !ZaniteLensBlock.underOpenSky(level, lens.getBlockPos())) {
            return REST;
        }
        return of(lens.getBlockPos(), lens.target(), level.getSunAngle(partialTick));
    }

    /** Whether this aim is more than about half a degree from {@code other}. */
    public boolean differs(LensAim other) {
        return Math.abs(yaw - other.yaw) > 0.009F || Math.abs(pitch - other.pitch) > 0.009F;
    }
}
