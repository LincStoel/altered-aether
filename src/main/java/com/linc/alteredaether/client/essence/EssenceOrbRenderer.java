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
package com.linc.alteredaether.client.essence;

import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.compat.CreateCompat;
import com.linc.alteredaether.compat.create.PonderBuffers;
import com.linc.alteredaether.essence.EssenceKind;
import com.linc.alteredaether.essence.EssenceOrbBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * Draws an essence source: a small white orb of light hanging still in its block, and about it, for each pair of
 * opposite gemmed capstones, one ring of an armillary sphere, a soft band of the same white light. The rings are held
 * together like a real armillary's and the whole sphere turns slowly about its upright pole, so the colures sweep round
 * the orb and the ecliptic rocks against the still equator. Everything is full bright and translucent, drawn with the entity shader (as the squall in a
 * generator is), which shaderpacks keep glowing. A Wellspring's rings are golden and a little more opaque.
 */
public class EssenceOrbRenderer implements BlockEntityRenderer<EssenceOrbBlockEntity> {
    private static final ResourceLocation ORB = AlteredAether.id("textures/entity/essence_orb.png");
    private static final ResourceLocation RING = AlteredAether.id("textures/entity/essence_ring.png");
    /** The rings, by the pair of capstones that lights them (N-S, NE-SW, E-W, SE-NW): radius and tilt. */
    private static final float[] RADIUS = {0.62F, 0.54F, 0.70F, 0.78F};
    private static final Quaternionf[] TILT = {
            Axis.XP.rotationDegrees(90),                                   // a colure, upright north to south
            new Quaternionf(),                                             // the equator
            Axis.YP.rotationDegrees(90).mul(Axis.XP.rotationDegrees(90)),  // the other colure, upright east to west
            Axis.XP.rotationDegrees(23.4F),                                // the ecliptic
    };
    private static final float BAND = 0.07F;
    private static final int SEGMENTS = 48;
    private static final int RING_ALPHA = 80;
    /** A Wellspring's rings: golden, and a little more opaque than a Channel's white ones. */
    private static final int WELLSPRING_RING_RGB = 0xFFC94A;
    private static final int WELLSPRING_RING_ALPHA = 110;
    /** Ticks for the sphere to turn once about its pole. */
    private static final int TURN_TICKS = 1200;

    public EssenceOrbRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(EssenceOrbBlockEntity orb, float partialTick, PoseStack pose, MultiBufferSource buffers, int light,
                       int overlay) {
        Level level = orb.getLevel();
        if (level == null) {
            return;
        }
        long gameTime = level.getGameTime();
        float time = gameTime + partialTick;
        float seed = (orb.getBlockPos().asLong() & 0xFF) * 0.37F;
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);

        int gems = orb.pairedGems();
        if (gems != 0) {
            // Ponder's last buffer holds one texture at a time, so there the rings take a slice down the orb's middle,
            // which fades to its edges as theirs does
            boolean apart = apart(orb);
            VertexConsumer ring = buffer(orb, buffers, apart ? ORB : RING);
            float u0 = apart ? 0.5F : 0, u1 = apart ? 0.5F : 1;
            boolean wellspring = orb.kind() == EssenceKind.WELLSPRING;
            int rgb = wellspring ? WELLSPRING_RING_RGB : 0xFFFFFF;
            int alpha = wellspring ? WELLSPRING_RING_ALPHA : RING_ALPHA;
            // the whole sphere turns as one about its pole; the game time is wrapped to a turn first so the float
            // keeps its sub-tick precision on old worlds
            float turn = ((gameTime + (long) seed) % TURN_TICKS + partialTick) / TURN_TICKS * 360;
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(turn));
            for (int pair = 0; pair < 4; pair++) {
                if ((gems >> pair & 1) == 1 && (gems >> (pair + 4) & 1) == 1) {
                    pose.pushPose();
                    pose.mulPose(TILT[pair]);
                    band(pose, ring, RADIUS[pair], u0, u1, rgb, alpha);
                    pose.popPose();
                }
            }
            pose.popPose();
        }

        // the orb itself: a glow facing the camera, and a smaller, brighter core in it
        if (level == Minecraft.getInstance().level) {
            pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
        } else {
            // a scene drawn apart from the world (Ponder) turns its view in the pose itself: undo that turn instead,
            // keeping its size. It also flips the view, so the turn can't be read out of it as a rotation
            Matrix3f view = new Matrix3f(pose.last().pose());
            float size = (float) Math.cbrt(Math.abs(view.determinant()));
            pose.mulPose(new Matrix4f(view.invert().scale(size)));
        }
        VertexConsumer glow = buffer(orb, buffers, ORB);
        float pulse = 1 + 0.06F * Mth.sin(time * 0.1F + seed);
        quad(pose, glow, 0.42F * pulse, 170);
        quad(pose, glow, 0.2F * pulse, 255);
        pose.popPose();
    }

    /** Whether {@code orb} is in a scene of Create's, apart from the world. */
    private static boolean apart(EssenceOrbBlockEntity orb) {
        return orb.getLevel() != Minecraft.getInstance().level && ModList.get().isLoaded(CreateCompat.MOD);
    }

    /**
     * The buffer to draw {@code texture} into. Ponder draws block entities before blocks, and this light leaves no depth
     * behind it, so there the blocks behind would paint over it: it goes in the buffer Ponder draws last.
     */
    private static VertexConsumer buffer(EssenceOrbBlockEntity orb, MultiBufferSource buffers, ResourceLocation texture) {
        RenderType type = RenderType.entityTranslucentEmissive(texture);
        if (apart(orb)) {
            return PonderBuffers.late(buffers, type);
        }
        return buffers.getBuffer(type);
    }

    /**
     * A flat ring band of radius {@code radius} about the y axis, its width standing along y. The band is the same all
     * along, so each segment takes its texture from {@code u0} to {@code u1}.
     */
    private static void band(PoseStack pose, VertexConsumer buffer, float radius, float u0, float u1, int rgb,
                             int alpha) {
        PoseStack.Pose last = pose.last();
        float half = BAND / 2;
        for (int i = 0; i < SEGMENTS; i++) {
            float a0 = Mth.TWO_PI * i / SEGMENTS, a1 = Mth.TWO_PI * (i + 1) / SEGMENTS;
            float x0 = Mth.cos(a0) * radius, z0 = Mth.sin(a0) * radius;
            float x1 = Mth.cos(a1) * radius, z1 = Mth.sin(a1) * radius;
            float nx = Mth.cos((a0 + a1) / 2), nz = Mth.sin((a0 + a1) / 2);
            vertex(buffer, last, x0, -half, z0, u0, 0, rgb, alpha, nx, 0, nz);
            vertex(buffer, last, x0, half, z0, u0, 1, rgb, alpha, nx, 0, nz);
            vertex(buffer, last, x1, half, z1, u1, 1, rgb, alpha, nx, 0, nz);
            vertex(buffer, last, x1, -half, z1, u1, 0, rgb, alpha, nx, 0, nz);
        }
    }

    /** A square of half-size {@code half} in the pose's xy plane. */
    private static void quad(PoseStack pose, VertexConsumer buffer, float half, int alpha) {
        PoseStack.Pose last = pose.last();
        vertex(buffer, last, -half, -half, 0, 0, 1, 0xFFFFFF, alpha, 0, 0, 1);
        vertex(buffer, last, half, -half, 0, 1, 1, 0xFFFFFF, alpha, 0, 0, 1);
        vertex(buffer, last, half, half, 0, 1, 0, 0xFFFFFF, alpha, 0, 0, 1);
        vertex(buffer, last, -half, half, 0, 0, 0, 0xFFFFFF, alpha, 0, 0, 1);
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, float u, float v,
                               int rgb, int alpha, float nx, float ny, float nz) {
        buffer.addVertex(pose, x, y, z).setColor(rgb >> 16 & 0xFF, rgb >> 8 & 0xFF, rgb & 0xFF, alpha).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, nx, ny, nz);
    }

    @Override
    public AABB getRenderBoundingBox(EssenceOrbBlockEntity orb) {
        return new AABB(orb.getBlockPos()).inflate(0.5);
    }

    @Override
    public int getViewDistance() {
        return 96;
    }
}
