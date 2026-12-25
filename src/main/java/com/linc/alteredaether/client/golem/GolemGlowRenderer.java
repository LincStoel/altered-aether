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
package com.linc.alteredaether.client.golem;

import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.config.AAClientConfig;
import com.linc.alteredaether.entity.golem.GolemPayloads;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.OptionalDouble;

/**
 * Draws {@link GolemGlow}'s glows: a block lit from within, by shells of added light nested inside it that build to a
 * bright core, in a tinted pane bright at its edges. In its network's colour (gravitite pink undyed), breathing softly
 * (a picked item's glow beats with the network screen), and seen through walls unless the client config says otherwise,
 * when the block hides the inner shells too and only its faces light up. Also the faint outline
 * of a held pebble's links, edges only and never through walls. Drawn as Spectral Enchantments draws its bookshelf glow: after particles, into the
 * item-entity target, without depth writes.
 */
final class GolemGlowRenderer {
    /** How opaque a glowing face is at its edges, and in its middle. */
    private static final float EDGE_ALPHA = 0.85F;
    private static final float MIDDLE_ALPHA = 0.22F;
    /** The light inside: shells at these scales of the block, each this bright mid-face and dark at its edges. */
    private static final float[] CORE_SCALES = {1.0F, 0.75F, 0.5F};
    private static final float CORE_ALPHA = 0.18F;
    /** How far the light inside is whitened, which also lets a dark dye's show. */
    private static final float CORE_WHITEN = 0.35F;
    /** How dim a picked item's glow gets between beats, where it has no other colour to change to. */
    private static final float PICKED_LOW = 0.5F;
    /** The fill is drawn in gravitite's deeper tone, the edges in the configured (lighter) one; a dye's is deepened. */
    private static final int FILL_COLOR = 0xBD42B2;
    /** The fill under a strictly pinned chest's yellow edge. */
    private static final int STRICT_FILL_COLOR = 0xD9A520;
    /** The fill under the red edge of storage no golem can get at. */
    private static final int BLOCKED_FILL_COLOR = 0xA82626;

    private static final RenderType FILL_THROUGH = fill("golem_glow_fill_through", RenderStateShard.NO_DEPTH_TEST, ThroughWalls.SHARD,
            RenderStateShard.TRANSLUCENT_TRANSPARENCY);
    private static final RenderType FILL = fill("golem_glow_fill", RenderStateShard.LEQUAL_DEPTH_TEST, RenderStateShard.NO_LAYERING,
            RenderStateShard.TRANSLUCENT_TRANSPARENCY);
    private static final RenderType CORE_THROUGH = fill("golem_glow_core_through", RenderStateShard.NO_DEPTH_TEST, ThroughWalls.SHARD,
            RenderStateShard.LIGHTNING_TRANSPARENCY);
    private static final RenderType CORE = fill("golem_glow_core", RenderStateShard.LEQUAL_DEPTH_TEST, RenderStateShard.NO_LAYERING,
            RenderStateShard.LIGHTNING_TRANSPARENCY);
    private static final RenderType EDGE = lines("golem_glow_edge", RenderStateShard.LEQUAL_DEPTH_TEST, RenderStateShard.NO_LAYERING);

    private GolemGlowRenderer() {
    }

    private static RenderType fill(String name, RenderStateShard.DepthTestStateShard depth, RenderStateShard.LayeringStateShard layering,
                                   RenderStateShard.TransparencyStateShard transparency) {
        return RenderType.create(AlteredAether.MOD_ID + "_" + name, DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS,
                1536, false, true, RenderType.CompositeState.builder()
                        .setShaderState(RenderStateShard.POSITION_COLOR_SHADER)
                        .setTransparencyState(transparency)
                        .setOutputState(RenderStateShard.ITEM_ENTITY_TARGET)
                        .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                        .setDepthTestState(depth)
                        .setLayeringState(layering)
                        .setCullState(RenderStateShard.NO_CULL)
                        .createCompositeState(false));
    }

    /** Like vanilla's lines type, without depth writes and with the given depth test. */
    private static RenderType lines(String name, RenderStateShard.DepthTestStateShard depth, RenderStateShard.LayeringStateShard layering) {
        return RenderType.create(AlteredAether.MOD_ID + "_" + name, DefaultVertexFormat.POSITION_COLOR_NORMAL, VertexFormat.Mode.LINES,
                1536, false, false, RenderType.CompositeState.builder()
                        .setShaderState(RenderStateShard.RENDERTYPE_LINES_SHADER)
                        .setLineState(new RenderStateShard.LineStateShard(OptionalDouble.empty()))
                        .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                        .setOutputState(RenderStateShard.ITEM_ENTITY_TARGET)
                        .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                        .setDepthTestState(depth)
                        .setLayeringState(layering)
                        .setCullState(RenderStateShard.NO_CULL)
                        .createCompositeState(false));
    }

    static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES
                || GolemGlow.GLOWS.isEmpty() && GolemGlow.HELD.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        boolean through = AAClientConfig.GOLEM_GLOW_THROUGH_WALLS.get();
        PoseStack poseStack = event.getPoseStack();
        Vec3 cam = event.getCamera().getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float now = GolemGlow.ticks + partial;
        // a slow breath, so the glow catches the eye without flashing
        float pulse = 0.7F + 0.3F * Mth.sin(now * 0.2F);
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();

        int own = AAClientConfig.golemGlowColor();
        float picked = GolemGlow.pulse();
        // the panes first, then the light in them: the two blend differently, so each is a batch of its own
        for (boolean core : new boolean[]{false, true}) {
            RenderType type = core ? through ? CORE_THROUGH : CORE : through ? FILL_THROUGH : FILL;
            VertexConsumer consumer = buffers.getBuffer(type);
            for (GolemGlow.Glow glow : GolemGlow.GLOWS) {
                // a picked item's glow beats with the network screen's frames; the rest breathe.
                // Only a block changing colour goes dark between beats
                float beat = glow.kind() != GolemPayloads.SEARCH ? pulse
                        : glow.phases() > 1 ? picked : Mth.lerp(picked, PICKED_LOW, 1);
                float alpha = beat * GolemGlow.fade(glow, now);
                // a golem has no pane: it gives off motes instead (see GolemGlow)
                AABB box = alpha > 0 && glow.entity() < 0 ? GolemGlow.box(mc.level, glow, partial) : null;
                if (box != null) {
                    int edge = glow.color();
                    int middle = glow.color() == GolemGlow.STRICT_COLOR ? STRICT_FILL_COLOR
                            : glow.color() == GolemGlow.BLOCKED_COLOR ? BLOCKED_FILL_COLOR
                            : glow.color() == own ? FILL_COLOR : GolemGlow.deep(glow.color());
                    AABB at = box.move(-cam.x, -cam.y, -cam.z);
                    if (core) {
                        int light = FastColor.ARGB32.lerp(CORE_WHITEN, edge, 0xFFFFFF);
                        for (float scale : CORE_SCALES) {
                            double shrink = (scale - 1) / 2;
                            softBox(poseStack.last(), consumer, at.inflate(at.getXsize() * shrink, at.getYsize() * shrink,
                                    at.getZsize() * shrink), light, 0, light, alpha * CORE_ALPHA);
                        }
                    } else {
                        softBox(poseStack.last(), consumer, at, edge, alpha * EDGE_ALPHA, middle, alpha * MIDDLE_ALPHA);
                    }
                }
            }
            buffers.endBatch(type);
        }

        // a held pebble's links: thin edges only, hidden by walls whatever the setting
        if (!GolemGlow.HELD.isEmpty()) {
            VertexConsumer held = buffers.getBuffer(EDGE);
            for (GolemGlow.Held outline : GolemGlow.HELD) {
                AABB box = GolemGlow.blockBox(mc.level, outline.pos());
                if (box != null) {
                    int color = outline.color();
                    edges(poseStack.last(), held, box.move(-cam.x, -cam.y, -cam.z), FastColor.ARGB32.red(color) / 255F,
                            FastColor.ARGB32.green(color) / 255F, FastColor.ARGB32.blue(color) / 255F, outline.alpha());
                }
            }
            buffers.endBatch(EDGE);
        }
    }

    /**
     * The box's six faces, each fading from one colour at its edges to another in its middle: a soft glow rather than
     * a wireframe. Each face is four triangles (quads with the middle twice) from an edge to the face's middle.
     */
    private static void softBox(PoseStack.Pose pose, VertexConsumer consumer, AABB box, int edge, float edgeAlpha,
                                int middle, float middleAlpha) {
        float x0 = (float) box.minX, y0 = (float) box.minY, z0 = (float) box.minZ;
        float x1 = (float) box.maxX, y1 = (float) box.maxY, z1 = (float) box.maxZ;
        int out = FastColor.ARGB32.color(Mth.floor(edgeAlpha * 255F), edge);
        int in = FastColor.ARGB32.color(Mth.floor(middleAlpha * 255F), middle);
        float[][] faces = {
                {x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0}, {x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1},
                {x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0}, {x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0},
                {x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1}, {x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1}};
        for (float[] f : faces) {
            float mx = (f[0] + f[6]) / 2, my = (f[1] + f[7]) / 2, mz = (f[2] + f[8]) / 2;
            for (int i = 0; i < 4; i++) {
                int a = i * 3, b = (i + 1) % 4 * 3;
                consumer.addVertex(pose, f[a], f[a + 1], f[a + 2]).setColor(out);
                consumer.addVertex(pose, f[b], f[b + 1], f[b + 2]).setColor(out);
                consumer.addVertex(pose, mx, my, mz).setColor(in);
                consumer.addVertex(pose, mx, my, mz).setColor(in);
            }
        }
    }

    /** The box's twelve edges as lines. */
    private static void edges(PoseStack.Pose pose, VertexConsumer consumer, AABB box, float r, float g, float b, float a) {
        float x0 = (float) box.minX, y0 = (float) box.minY, z0 = (float) box.minZ;
        float x1 = (float) box.maxX, y1 = (float) box.maxY, z1 = (float) box.maxZ;
        float[][] lines = {
                {x0, y0, z0, x1, y0, z0}, {x0, y1, z0, x1, y1, z0}, {x0, y0, z1, x1, y0, z1}, {x0, y1, z1, x1, y1, z1},
                {x0, y0, z0, x0, y1, z0}, {x1, y0, z0, x1, y1, z0}, {x0, y0, z1, x0, y1, z1}, {x1, y0, z1, x1, y1, z1},
                {x0, y0, z0, x0, y0, z1}, {x1, y0, z0, x1, y0, z1}, {x0, y1, z0, x0, y1, z1}, {x1, y1, z0, x1, y1, z1}};
        for (float[] line : lines) {
            float dx = line[3] - line[0], dy = line[4] - line[1], dz = line[5] - line[2];
            float length = Mth.sqrt(dx * dx + dy * dy + dz * dz);
            consumer.addVertex(pose, line[0], line[1], line[2]).setColor(r, g, b, a).setNormal(pose, dx / length, dy / length, dz / length);
            consumer.addVertex(pose, line[3], line[4], line[5]).setColor(r, g, b, a).setNormal(pose, dx / length, dy / length, dz / length);
        }
    }
}
