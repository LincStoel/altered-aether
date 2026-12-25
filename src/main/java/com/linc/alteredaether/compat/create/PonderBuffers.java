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
package com.linc.alteredaether.compat.create;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.createmod.catnip.render.SuperRenderTypeBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

/** Ponder's own buffers, for renderers that must draw after its blocks. Load only with Create. */
public final class PonderBuffers {
    /** {@code type}'s buffer among those drawn last, if {@code buffers} are Ponder's; else its ordinary one. */
    public static VertexConsumer late(MultiBufferSource buffers, RenderType type) {
        return buffers instanceof SuperRenderTypeBuffer phased ? phased.getLateBuffer(type) : buffers.getBuffer(type);
    }

    private PonderBuffers() {
    }
}
