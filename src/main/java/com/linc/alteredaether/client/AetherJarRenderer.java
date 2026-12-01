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
package com.linc.alteredaether.client;

import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.electric.AetherJarBlock;
import com.linc.alteredaether.electric.AetherJarBlockEntity;
import com.linc.alteredaether.electric.ElectricRegistries;
import com.linc.alteredaether.electric.JarMultiblock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Vector3f;

/**
 * The neck and stopper of a large Aether Jar more than one block wide, drawn from its controller, centred over the
 * jar's top and as much wider than the single jar's as the jar's body is, or wider still so a rod on any of its top
 * blocks stands on it: a block model can't do it, since no one block knows how wide its jar is. It sits on the lid ({@link AetherJarBlock#LID}) with the stopper's top level with the
 * top of the block, where lightning rods stand. Textures are tiled a block at a time, not stretched.
 */
public class AetherJarRenderer implements BlockEntityRenderer<AetherJarBlockEntity> {
    private static final ResourceLocation GLASS = ResourceLocation.fromNamespaceAndPath("aether", "block/construction/aerogel");
    private static final ResourceLocation PLANKS =
            ResourceLocation.fromNamespaceAndPath("aether", "block/construction/skyroot_planks");
    /** The single jar's body, neck and stopper widths, in pixels: the wide top keeps their proportions. */
    private static final float BODY = 10, NECK = 4, STOPPER = 6;
    private static final float NECK_TOP = 13, STOPPER_TOP = 16;
    /** How wide a lightning rod's foot is, in pixels. */
    private static final float ROD_FOOT = 4;

    public AetherJarRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(AetherJarBlockEntity jar, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        if (!jar.drawsWideTop() || jar.getLevel() == null) {
            return;
        }
        int width = jar.width(), length = jar.length();
        Direction facing = jar.multiFacing();
        Direction[] across = JarMultiblock.across(facing);
        // the middle of the top layer, in blocks from the controller's corner
        float half = (width - 1) / 2F;
        float cx = 0.5F + facing.getStepX() * (length - 1) + (across[0].getStepX() + across[1].getStepX()) * half;
        float cy = 0.5F + facing.getStepY() * (length - 1) + (across[0].getStepY() + across[1].getStepY()) * half;
        float cz = 0.5F + facing.getStepZ() * (length - 1) + (across[0].getStepZ() + across[1].getStepZ()) * half;
        BlockPos middle = jar.getBlockPos().relative(facing, length - 1).relative(across[0], width / 2)
                .relative(across[1], width / 2);
        int topLight = LevelRenderer.getLightColor(jar.getLevel(), middle.relative(facing));

        // as much wider than the single jar's as the body is, but always out past the foot of a rod on the outermost
        // blocks (their middles are 8 px a block out from the jar's middle; a rod's foot is 4 px across)
        float scale = (16 * width - 2 * (float) AetherJarBlock.INSET) / BODY;
        float stopper = Math.max(STOPPER * scale / 2, 8 * (width - 1) + ROD_FOOT / 2 + 1);
        float neck = stopper * NECK / STOPPER;
        var atlas = Minecraft.getInstance().getModelManager().getAtlas(TextureAtlas.LOCATION_BLOCKS);
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityTranslucentCull(TextureAtlas.LOCATION_BLOCKS));

        pose.pushPose();
        pose.translate(cx, cy, cz);
        pose.mulPose(facing.getRotation());
        pose.translate(-0.5F, -0.5F, -0.5F);
        float lid = (float) AetherJarBlock.LID;
        box(buffer, pose.last(), atlas.getSprite(GLASS), 8 - neck, lid, 8 - neck, 8 + neck, NECK_TOP, 8 + neck, topLight);
        box(buffer, pose.last(), atlas.getSprite(PLANKS), 8 - stopper, NECK_TOP, 8 - stopper, 8 + stopper, STOPPER_TOP,
                8 + stopper, topLight);
        pose.popPose();
    }

    /** For each side, whether its (s, t) axes run counter-clockwise seen from outside: worked out once. */
    private static final boolean[] CCW = new boolean[6];
    /** Scratch for {@link #box}, which only the render thread calls. */
    private static final float[] MIN = new float[3], MAX = new float[3], POINT = new float[3];

    static {
        for (Direction side : Direction.values()) {
            int a = side.getAxis().ordinal();
            int s = a == 0 ? 2 : 0, t = a == 1 ? 2 : 1;
            Vector3f es = new Vector3f(), et = new Vector3f();
            es.setComponent(s, 1);
            et.setComponent(t, 1);
            CCW[side.ordinal()] = es.cross(et).dot(side.getStepX(), side.getStepY(), side.getStepZ()) > 0;
        }
    }

    /** A box in pixels, each face tiled a block's texture at a time. */
    private static void box(VertexConsumer buffer, PoseStack.Pose pose, TextureAtlasSprite sprite, float x0, float y0,
                            float z0, float x1, float y1, float z1, int light) {
        MIN[0] = x0;
        MIN[1] = y0;
        MIN[2] = z0;
        MAX[0] = x1;
        MAX[1] = y1;
        MAX[2] = z1;
        for (Direction side : Direction.values()) {
            int a = side.getAxis().ordinal();
            // the face's two axes: across it (s) and up it (t; for the top and bottom, z)
            int s = a == 0 ? 2 : 0, t = a == 1 ? 2 : 1;
            float fixed = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? MAX[a] : MIN[a];
            boolean ccw = CCW[side.ordinal()];
            for (float s0 = MIN[s]; s0 < MAX[s] - 1e-4F; ) {
                float sBase = (float) Math.floor(s0 / 16) * 16, s1 = Math.min(MAX[s], sBase + 16);
                for (float t0 = MIN[t]; t0 < MAX[t] - 1e-4F; ) {
                    float tBase = (float) Math.floor(t0 / 16) * 16, t1 = Math.min(MAX[t], tBase + 16);
                    for (int i = 0; i < 4; i++) {
                        int corner = ccw ? i : 3 - i;
                        // corners in order (s0, t0), (s1, t0), (s1, t1), (s0, t1)
                        float cs = corner == 1 || corner == 2 ? s1 : s0, ct = corner >= 2 ? t1 : t0;
                        POINT[a] = fixed;
                        POINT[s] = cs;
                        POINT[t] = ct;
                        float u = (cs - sBase) / 16, v = t == 1 ? 1 - (ct - tBase) / 16 : (ct - tBase) / 16;
                        buffer.addVertex(pose, POINT[0] / 16, POINT[1] / 16, POINT[2] / 16).setColor(-1)
                                .setUv(sprite.getU(u), sprite.getV(v)).setOverlay(OverlayTexture.NO_OVERLAY)
                                .setLight(light).setNormal(pose, side.getStepX(), side.getStepY(), side.getStepZ());
                    }
                    t0 = t1;
                }
                s0 = s1;
            }
        }
    }

    @Override
    public boolean shouldRenderOffScreen(AetherJarBlockEntity jar) {
        return jar.drawsWideTop();
    }

    /** The whole jar, so the top still draws when the controller's own block is out of view. */
    @Override
    public AABB getRenderBoundingBox(AetherJarBlockEntity jar) {
        BlockPos from = jar.getBlockPos();
        if (!jar.drawsWideTop()) {
            return new AABB(from);
        }
        Direction facing = jar.multiFacing();
        Direction[] across = JarMultiblock.across(facing);
        BlockPos to = from.relative(facing, jar.length()).relative(across[0], jar.width() - 1)
                .relative(across[1], jar.width() - 1);
        return new AABB(from).minmax(new AABB(to));
    }

    @EventBusSubscriber(modid = AlteredAether.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Registration {
        @SubscribeEvent
        public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerBlockEntityRenderer(ElectricRegistries.AETHER_JAR_BLOCK_ENTITY.get(), AetherJarRenderer::new);
        }

        private Registration() {
        }
    }
}
