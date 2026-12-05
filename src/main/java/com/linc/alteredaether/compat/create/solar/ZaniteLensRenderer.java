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

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

/**
 * Draws a zanite lens's frame and lens turned to its aim ({@link LensAim}), when Flywheel isn't drawing them (see
 * {@link ZaniteLensVisual}), as in Ponder. It swings slowly to a new aim ({@link LensMotion}).
 */
public class ZaniteLensRenderer implements BlockEntityRenderer<ZaniteLensBlockEntity> {
    public ZaniteLensRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(ZaniteLensBlockEntity lens, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        if (VisualizationManager.supportsVisualization(lens.getLevel())) {
            return;
        }
        LensAim aim = lens.shownAim(partialTick, AnimationTickHolder.getRenderTime(lens.getLevel()));
        CachedBuffers.partial(SolarPartials.LENS_FRAME, lens.getBlockState())
                .center().rotate(aim.yaw(), net.minecraft.core.Direction.Axis.Y).uncenter()
                .light(light).renderInto(pose, buffers.getBuffer(RenderType.cutout()));
        pose.pushPose();
        pose.translate(0.5, LensAim.PIVOT, 0.5);
        pose.mulPose(Axis.YP.rotation(aim.yaw()));
        pose.mulPose(Axis.XP.rotation(aim.pitch()));
        pose.translate(-0.5, -LensAim.PIVOT, -0.5);
        // each buffer fetched just before use: Ponder's buffer source ends the last one when another is asked for
        CachedBuffers.partial(SolarPartials.LENS_GLASS, lens.getBlockState()).light(light)
                .renderInto(pose, buffers.getBuffer(RenderType.translucent()));
        pose.popPose();
    }
}
