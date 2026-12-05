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

import com.linc.alteredaether.config.AAServerConfig;

/**
 * A Create boiler fed steam ({@code c:steam}) straight through its pipes, added to Create's BoilerData by
 * CreateBoilerSteamMixins. The steam is the boiler's heat and its water both: it counts toward the water supply as
 * water does, and each {@code steam_per_heat} mB a tick of it is one heat level. While steam gives heat, the heaters
 * under the boiler give none.
 *
 * <p>Steam is measured over the same samples as Create's water (one every {@link #SAMPLE_TICKS} ticks), but averaged
 * rather than peak-held, so a pipe that hands over steam in lumps is read at its true rate.
 */
public interface SteamBoiler {
    /** Create samples a boiler's water every 5 ticks and remembers the last 10 samples. */
    int SAMPLE_TICKS = 5;
    int SAMPLES = 10;
    /** A little slack under a full level, for a pipe's uneven flow. */
    float SLACK = 0.5F;

    /** Counts {@code amount} mB of steam piped in this sample. */
    void altered_aether$takeSteam(int amount);

    /** The heat level the steam now gives, 0 with none. */
    int altered_aether$steamHeat();

    /** The heat level {@code mBPerTick} of steam gives. */
    static int heatFor(float mBPerTick) {
        return Math.max(0, (int) ((mBPerTick + SLACK) / AAServerConfig.get(AAServerConfig.SOLAR_STEAM_PER_HEAT)));
    }
}
