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

/**
 * Models baked apart from their blocks: the zanite lens's turning frame and tilting lens, and the solar receiver's
 * plates and middle, which {@link SolarReceiverRenderer} stretches over a whole receiver.
 */
public final class SolarPartials {
    public static final PartialModel LENS_FRAME = PartialModel.of(AlteredAether.id("block/zanite_lens/frame"));
    public static final PartialModel LENS_GLASS = PartialModel.of(AlteredAether.id("block/zanite_lens/glass"));
    public static final PartialModel RECEIVER_BOTTOM = PartialModel.of(AlteredAether.id("block/solar_receiver/bottom"));
    public static final PartialModel RECEIVER_TOP = PartialModel.of(AlteredAether.id("block/solar_receiver/top"));
    public static final PartialModel RECEIVER_MIDDLE = PartialModel.of(AlteredAether.id("block/solar_receiver/middle"));

    /** Loads the class, so the partials are known before models bake. */
    public static void init() {
    }

    private SolarPartials() {
    }
}
