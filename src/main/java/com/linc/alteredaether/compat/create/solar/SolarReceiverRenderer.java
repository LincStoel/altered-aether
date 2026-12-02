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
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Draws a whole solar receiver from its master (its lowest north-west block; the other blocks draw nothing): the
 * bottom plate across its foot and the top plate across its head, each stretched across its width and depth, and the
 * middle (the tubes round the core) stretched on all three axes to fill the rest. A few receivers in a world at most,
 * so a renderer rather than a Flywheel visual.
 */
public class SolarReceiverRenderer implements BlockEntityRenderer<SolarReceiverBlockEntity> {
    /** The plates' thickness, in blocks. */
    private static final float PLATE = 2 / 16.0F;

    public SolarReceiverRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(SolarReceiverBlockEntity receiver, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        if (!receiver.isMaster() || receiver.width() <= 0 || receiver.layers() <= 0) {
            return;
        }
        float width = receiver.width();
        int layers = receiver.layers();
        BlockState state = receiver.getBlockState();
        // it glows by its own light as the heat on it rises
        int glow = SolarReceiverBlock.light(state);
        int lit = LightTexture.pack(Math.max(LightTexture.block(light), glow), LightTexture.sky(light));
        VertexConsumer buffer = buffers.getBuffer(RenderType.cutout());

        pose.pushPose();
        pose.scale(width, 1, width);
        part(SolarPartials.RECEIVER_BOTTOM, state, pose, buffer, lit);
        pose.pushPose();
        pose.translate(0, layers - 1, 0);
        part(SolarPartials.RECEIVER_TOP, state, pose, buffer, lit);
        pose.popPose();
        // the middle runs from the bottom plate's top to the top plate's foot: 12 px in one block, stretched to fit
        pose.translate(0, PLATE, 0);
        pose.scale(1, (layers - 2 * PLATE) / (1 - 2 * PLATE), 1);
        pose.translate(0, -PLATE, 0);
        part(SolarPartials.RECEIVER_MIDDLE, state, pose, buffer, lit);
        pose.popPose();
    }

    private static void part(PartialModel model, BlockState state, PoseStack pose, VertexConsumer buffer, int light) {
        CachedBuffers.partial(model, state).light(light).renderInto(pose, buffer);
    }

    /** The whole receiver, so it's drawn while any of it is in view. */
    @Override
    public AABB getRenderBoundingBox(SolarReceiverBlockEntity receiver) {
        BlockPos pos = receiver.getBlockPos();
        int width = Math.max(1, receiver.width());
        int layers = Math.max(1, receiver.layers());
        return new AABB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + width, pos.getY() + layers, pos.getZ() + width);
    }

    @Override
    public int getViewDistance() {
        return 256;
    }
}
