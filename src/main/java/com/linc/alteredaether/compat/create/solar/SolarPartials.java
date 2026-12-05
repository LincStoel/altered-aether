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

import com.linc.alteredaether.AlteredAether;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;

/** The zanite lens's moving parts, baked apart from its block model: the turning frame and the tilting lens. */
public final class SolarPartials {
    public static final PartialModel LENS_FRAME = PartialModel.of(AlteredAether.id("block/zanite_lens/frame"));
    public static final PartialModel LENS_GLASS = PartialModel.of(AlteredAether.id("block/zanite_lens/glass"));

    /** Loads the class, so the partials are known before models bake. */
    public static void init() {
    }

    private SolarPartials() {
    }
}
