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
import com.linc.alteredaether.essence.CapstoneGem;
import com.linc.alteredaether.essence.EssenceCapstoneBlock;
import com.linc.alteredaether.essence.EssenceCapstoneBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A gemmed capstone that has no match flickers: a glint of its gem's colour that comes and goes unevenly over every
 * face, so a circle that isn't working shows which stones are at fault. A matched capstone's gem glows steadily from its
 * model instead (essence_capstone_gem_lit), and an empty one draws nothing here.
 */
public class EssenceCapstoneRenderer implements BlockEntityRenderer<EssenceCapstoneBlockEntity> {
    private static final ResourceLocation OVERLAY = AlteredAether.id("block/essence_capstone_overlay");
    private static final float OUT = 0.003F;
    /** The brightest the glint gets. */
    private static final float PEAK = 0.6F;

    @SuppressWarnings("unused")
    public EssenceCapstoneRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(EssenceCapstoneBlockEntity capstone, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int light, int overlay) {
        BlockState state = capstone.getBlockState();
        if (capstone.getLevel() == null || !(state.getBlock() instanceof EssenceCapstoneBlock)
                || state.getValue(EssenceCapstoneBlock.GEM) == CapstoneGem.NONE
                || state.getValue(EssenceCapstoneBlock.MATCHED)) {
            return;
        }
        float alpha = flicker(capstone.getLevel().getGameTime() + partialTick, capstone.getBlockPos().asLong());
        if (alpha <= 0.01F) {
            return;
        }
        int tint = state.getValue(EssenceCapstoneBlock.GEM).tint();
        float r = (tint >> 16 & 0xFF) / 255F, g = (tint >> 8 & 0xFF) / 255F, b = (tint & 0xFF) / 255F;
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(OVERLAY);
        VertexConsumer consumer = buffers.getBuffer(RenderType.entityTranslucentEmissive(InventoryMenu.BLOCK_ATLAS));
        PoseStack.Pose pose = poseStack.last();
        float lo = -OUT, hi = 1 + OUT;
        float u0 = sprite.getU0(), u1 = sprite.getU1(), v0 = sprite.getV0(), v1 = sprite.getV1();
        // each face seen from outside, counter-clockwise
        quad(pose, consumer, r, g, b, alpha, u0, u1, v0, v1, 0, 0, -1,
                hi, hi, lo, lo, hi, lo, lo, lo, lo, hi, lo, lo);
        quad(pose, consumer, r, g, b, alpha, u0, u1, v0, v1, 0, 0, 1,
                lo, hi, hi, hi, hi, hi, hi, lo, hi, lo, lo, hi);
        quad(pose, consumer, r, g, b, alpha, u0, u1, v0, v1, -1, 0, 0,
                lo, hi, lo, lo, hi, hi, lo, lo, hi, lo, lo, lo);
        quad(pose, consumer, r, g, b, alpha, u0, u1, v0, v1, 1, 0, 0,
                hi, hi, hi, hi, hi, lo, hi, lo, lo, hi, lo, hi);
        quad(pose, consumer, r, g, b, alpha, u0, u1, v0, v1, 0, 1, 0,
                lo, hi, lo, hi, hi, lo, hi, hi, hi, lo, hi, hi);
        quad(pose, consumer, r, g, b, alpha, u0, u1, v0, v1, 0, -1, 0,
                lo, lo, hi, hi, lo, hi, hi, lo, lo, lo, lo, lo);
    }

    /**
     * How bright the glint is now: three slow waves at unrelated rates multiplied together, so the gem lights in uneven
     * bursts and lies dark between them, each capstone out of step with the others.
     */
    static float flicker(float time, long seed) {
        double phase = (seed * 0x9E3779B97F4A7C15L >>> 40) / (double) (1 << 24) * Math.PI * 2;
        double t = time * 0.3 + phase;
        double wave = Math.sin(t) * Math.sin(t * 2.3 + 1.3) * Math.sin(t * 0.7 + 2.1);
        return (float) (PEAK * Mth.clamp((wave - 0.05) / 0.45, 0, 1));
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer consumer, float r, float g, float b, float a,
                             float u0, float u1, float v0, float v1, float nx, float ny, float nz,
                             float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3) {
        vertex(pose, consumer, x0, y0, z0, u0, v0, r, g, b, a, nx, ny, nz);
        vertex(pose, consumer, x1, y1, z1, u1, v0, r, g, b, a, nx, ny, nz);
        vertex(pose, consumer, x2, y2, z2, u1, v1, r, g, b, a, nx, ny, nz);
        vertex(pose, consumer, x3, y3, z3, u0, v1, r, g, b, a, nx, ny, nz);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer consumer, float x, float y, float z, float u, float v,
                               float r, float g, float b, float a, float nx, float ny, float nz) {
        consumer.addVertex(pose, x, y, z).setColor(r, g, b, a).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(pose, nx, ny, nz);
    }
}
