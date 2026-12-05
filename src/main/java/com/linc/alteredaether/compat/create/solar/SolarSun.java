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

import com.aetherteam.aether.data.resources.registries.AetherDimensions;
import com.linc.alteredaether.config.AAServerConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.lang.reflect.Method;

/** How much of the solar plant's output the sky allows. */
public final class SolarSun {
    private SolarSun() {
    }

    /**
     * The share of full output, 0 to 1. Nothing with the sun below the horizon, rising evenly to full at
     * {@code full_sun_angle} degrees up, as at dawn and dusk. The Aether's eternal day (until the Sun Spirit falls) is
     * always full sun, and weather never dims it there; elsewhere rain and thunder cut it. A dimension with no sky (the
     * End, the Nether) has no sun to focus: nothing at all.
     */
    public static float factor(Level level) {
        if (!level.dimensionType().hasSkyLight()) {
            return 0.0F;
        }
        boolean aether = level.dimension().equals(AetherDimensions.AETHER_LEVEL);
        if (aether && eternalDay(level)) {
            return 1.0F;
        }
        float sun = ramp(elevation(level.getSunAngle(1.0F)), (float) AAServerConfig.get(AAServerConfig.SOLAR_FULL_SUN_ANGLE));
        if (!aether) {
            if (level.isThundering()) {
                sun *= (float) AAServerConfig.get(AAServerConfig.SOLAR_THUNDER_FACTOR);
            } else if (level.isRaining()) {
                sun *= (float) AAServerConfig.get(AAServerConfig.SOLAR_RAIN_FACTOR);
            }
        }
        return sun;
    }

    /**
     * Whether the Aether's eternal day holds in {@code level}: read from the Aether's time attachment by reflection,
     * as its class extends a Nitrogen type this build doesn't compile against. False if it can't be read.
     */
    @SuppressWarnings("unchecked")
    public static boolean eternalDay(Level level) {
        try {
            if (eternal == null) {
                AttachmentType<?> type = NeoForgeRegistries.ATTACHMENT_TYPES.get(
                        ResourceLocation.fromNamespaceAndPath("aether", "aether_time"));
                if (type == null) {
                    return false;
                }
                timeType = (AttachmentType<Object>) type;
                eternal = Class.forName("com.aetherteam.aether.attachment.AetherTimeAttachment")
                        .getMethod("isEternalDay");
            }
            return (boolean) eternal.invoke(level.getData(timeType));
        } catch (ReflectiveOperationException | ClassCastException e) {
            return false;
        }
    }

    private static AttachmentType<Object> timeType;
    private static Method eternal;

    /** The sun's height above the horizon in degrees for a sun angle in radians (0 at noon), below it negative. */
    public static float elevation(float sunAngle) {
        return (float) Math.toDegrees(Math.asin(Mth.cos(sunAngle)));
    }

    /** 0 at or below the horizon, 1 at {@code full} degrees and above, even between. */
    public static float ramp(float elevation, float full) {
        if (full <= 0) {
            return elevation > 0 ? 1.0F : 0.0F;
        }
        return Mth.clamp(elevation / full, 0.0F, 1.0F);
    }
}
