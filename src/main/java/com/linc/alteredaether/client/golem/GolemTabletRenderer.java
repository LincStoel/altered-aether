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

import com.linc.alteredaether.block.GolemTabletBlock;
import com.linc.alteredaether.block.GolemTabletBlockEntity;
import com.linc.alteredaether.config.AAClientConfig;
import com.linc.alteredaether.entity.golem.GolemSorter;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * A golem tablet's glyphs: the Standard Galactic letters of the enchanting table on its face. Each of the face's cells
 * runs its own loop, offset from the others: a glyph appears carved into the stone (dark, with a darker rim, lit as
 * the block is), holds, then glows white from within, pops (a quick swell, turning the network's colour, as the
 * enchanting table's letters leave a bookshelf), and lifts off the face in a slow arc, out and upwards, turning to the
 * viewer and fading; a moment later a new one is carved. The loop runs slower while the network rests and faster
 * while its golems sort; with items stuck, a carved glyph flickers with light now and then.
 *
 * <p>Nothing of this is kept on the server: every glyph follows from the tablet's position, its cell and how far its
 * loop has run, which the client keeps for each tablet so a change of pace eases in without jumps.
 */
public class GolemTabletRenderer implements BlockEntityRenderer<GolemTabletBlockEntity> {
    private static final Style ALT = Style.EMPTY.withFont(ResourceLocation.withDefaultNamespace("alt"));
    /** Cells across and down the face (inside its bevel: 8 by 10 model units). */
    static final int COLUMNS = 4, ROWS = 5;
    /** The face: 10 by 12 model units, 2.5 units out from the wall, the block's centre 8 units from it. */
    private static final float FACE_W = 10 / 16F, FACE_H = 12 / 16F, FACE_OUT = -5.5F / 16F + 0.004F;
    /** A glyph's height on the face, in blocks; the alt font's letters stand 7 units of its 9-unit line. */
    private static final float GLYPH = 1.7F / 16F, FONT_SCALE = GLYPH / 7F;
    /** Seconds of each part of a cell's loop (at normal pace). */
    private static final float FADE_IN = 0.6F, GLOW = 0.8F, POP = 0.15F, ARC = 1.6F, GAP_MIN = 0.4F, HOLD_MIN = 1.2F;
    /** The pace every loop runs at, against the times above: glyphs come and go at half speed. */
    private static final float GLYPH_PACE = 0.5F;
    /** A carved glyph: the stone's shadow in the cut, and the darker rim round it. */
    private static final int CARVED = 0x4A5552, RIM = 0x141918;
    /** How far from the camera glyphs are drawn at all. */
    private static final double MAX_DISTANCE = 32;

    private static final Map<GolemTabletBlockEntity, Clock> CLOCKS = new WeakHashMap<>();

    private final Font font;

    public GolemTabletRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
    }

    /** How far a tablet's loops have run, and at what pace, eased towards the network's. */
    private static final class Clock {
        double time;
        float pace = 1;
        long last = Util.getNanos();
    }

    @Override
    public void render(GolemTabletBlockEntity tablet, float partial, PoseStack poseStack, MultiBufferSource buffers,
                       int light, int overlay) {
        DyeColor dye = tablet.color();
        AAClientConfig.TabletGlyphs mode = AAClientConfig.GOLEM_TABLET_GLYPHS.get();
        if (dye == null || mode == AAClientConfig.TabletGlyphs.OFF) {
            return;
        }
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        BlockPos pos = tablet.getBlockPos();
        if (camera.getPosition().distanceToSqr(Vec3.atCenterOf(pos)) > MAX_DISTANCE * MAX_DISTANCE) {
            return;
        }
        int rgb = lift(GolemGlow.color(dye.getTextureDiffuseColor()));
        BlockState state = tablet.getBlockState();
        Direction frontDir = GolemTabletBlock.front(state), upDir = GolemTabletBlock.up(state);
        Vector3f n = frontDir.step(), u = upDir.step();
        Vector3f r = new Vector3f(u).cross(n);
        Quaternionf faceTurn = new Matrix3f(r.x, r.y, r.z, u.x, u.y, u.z, n.x, n.y, n.z).getNormalizedRotation(new Quaternionf());
        Vector3f centre = new Vector3f(0.5F, 0.5F, 0.5F).add(new Vector3f(n).mul(FACE_OUT));

        Clock clock = CLOCKS.computeIfAbsent(tablet, t -> new Clock());
        long now = Util.getNanos();
        double dt = Math.min(0.25, (now - clock.last) / 1.0e9);
        clock.last = now;
        GolemSorter.Activity activity = tablet.activity();
        float target = switch (activity) {
            case IDLE -> 0.6F;
            case SORTING -> 1.6F;
            case STUCK -> 1.0F;
        };
        clock.pace += (target - clock.pace) * (float) Math.min(1, dt * 1.5);
        clock.time += dt * clock.pace * GLYPH_PACE;
        boolean still = mode == AAClientConfig.TabletGlyphs.STATIC;
        long seed = pos.asLong() * 0x9E3779B97F4A7C15L;
        // with items stuck, one glyph flickers for a moment each loop second (two real ones)
        int flickering = activity == GolemSorter.Activity.STUCK && !still
                ? Math.floorMod(hash(seed, (long) Math.floor(clock.time), 7), COLUMNS * ROWS) : -1;
        double flickerAt = clock.time - Math.floor(clock.time);

        float cellW = (FACE_W - 2 / 16F) / COLUMNS, cellH = (FACE_H - 2 / 16F) / ROWS;
        for (int cell = 0; cell < COLUMNS * ROWS; cell++) {
            int col = cell % COLUMNS, row = cell / COLUMNS;
            float x = -(FACE_W - 2 / 16F) / 2 + cellW * (col + 0.5F);
            float y = (FACE_H - 2 / 16F) / 2 - cellH * (row + 0.5F);
            // one scratch vector for every cell: each is drawn before the next is placed
            Vector3f at = AT.set(centre).add(r.x * x + u.x * y, r.y * x + u.y * y, r.z * x + u.z * y);
            if (still) {
                // lit in the stone, and still
                char glyph = letter(hash(seed, cell, 0));
                carved(poseStack, buffers, glyph, at, faceTurn, 1, 1, light);
                continue;
            }
            float period = 5.0F + 2.0F * unit(hash(seed, cell, 1));
            double local = clock.time + period * unit(hash(seed, cell, 2));
            long cycle = (long) Math.floor(local / period);
            float t = (float) (local - cycle * period);
            float hold = HOLD_MIN + (period - FADE_IN - GLOW - POP - ARC - GAP_MIN - HOLD_MIN) * unit(hash(seed, cell, cycle));
            char glyph = letter(hash(seed, cell, cycle * 31 + 5));
            // stuck: the glyph flickers with light for a moment
            float flicker = cell == flickering && flickerAt < 0.3 ? 0.6F * Math.abs(Mth.sin((float) flickerAt * 60)) : 0;
            if (t < FADE_IN) {
                float a = t / FADE_IN;
                carved(poseStack, buffers, glyph, at, faceTurn, a * a, flicker, light);
            } else if ((t -= FADE_IN) < hold) {
                carved(poseStack, buffers, glyph, at, faceTurn, 1, flicker, light);
            } else if ((t -= hold) < GLOW) {
                // it glows white from within the cut
                float s = t / GLOW;
                carved(poseStack, buffers, glyph, at, faceTurn, 1, s * s * (3 - 2 * s), light);
            } else if ((t -= GLOW) < POP) {
                // the pop: a quick swell, the white turning the network's colour as the rim falls away
                float s = t / POP;
                float swell = 1 + 0.35F * Mth.sin(s * Mth.PI);
                outlined(poseStack, buffers, glyph, at, faceTurn, 1, swell, mix(0xFFFFFF, rgb, s), RIM, 1 - s,
                        LightTexture.FULL_BRIGHT);
            } else if ((t -= POP) < ARC) {
                float s = t / ARC;
                float out = 0.55F * (1 - (1 - s) * (1 - s));
                float rise = 0.6F * (float) Math.pow(s, 1.3);
                float drift = 0.12F * Mth.sin(s * Mth.TWO_PI + unit(hash(seed, cell, cycle + 9)) * Mth.TWO_PI) * s;
                Vector3f flying = new Vector3f(at).add(new Vector3f(n).mul(out)).add(0, rise, 0)
                        .add(new Vector3f(r).mul(drift));
                // it turns from lying on the face to facing the viewer as it leaves
                Quaternionf turn = new Quaternionf(faceTurn).slerp(camera.rotation(), Mth.clamp(s / 0.25F, 0, 1));
                float alpha = (float) Math.pow(1 - s, 1.5);
                draw(poseStack, buffers, glyph, flying, turn, alpha, 1.2F - 0.4F * s, rgb, false);
            }
        }
    }

    /**
     * A glyph in the face: carved (dark, with its darker rim, lit as the block is) and glowing white from within by
     * {@code glow}, 0 to 1.
     */
    private void carved(PoseStack poseStack, MultiBufferSource buffers, char glyph, Vector3f at, Quaternionf turn,
                        float alpha, float glow, int light) {
        outlined(poseStack, buffers, glyph, at, turn, alpha, 1, mix(CARVED, 0xFFFFFF, glow), RIM, alpha,
                glow > 0.1F ? LightTexture.FULL_BRIGHT : light);
    }

    /** A glyph with a rim a font pixel wide round it, the rim faded to {@code rimAlpha}. */
    private void outlined(PoseStack poseStack, MultiBufferSource buffers, char glyph, Vector3f at, Quaternionf turn,
                          float alpha, float size, int fill, int rim, float rimAlpha, int light) {
        int a = (int) (alpha * 255);
        int ra = (int) (rimAlpha * 255);
        if (a < 8) {
            // the font takes a nearly clear colour as opaque
            return;
        }
        if (ra < 8) {
            draw(poseStack, buffers, glyph, at, turn, alpha, size, fill, true);
            return;
        }
        FormattedCharSequence text = text(glyph);
        poseStack.pushPose();
        poseStack.translate(at.x, at.y, at.z);
        poseStack.mulPose(turn);
        float scale = FONT_SCALE * size;
        poseStack.scale(scale, -scale, scale);
        float w = font.width(text);
        font.drawInBatch8xOutline(text, -w / 2, -4.5F, a << 24 | fill, ra << 24 | rim, poseStack.last().pose(), buffers,
                light);
        poseStack.popPose();
    }

    /** One glyph centred on {@code at} (in block space), turned by {@code turn}, faded to {@code alpha}. */
    /** Each glyph's text, made once (render thread only); and the cell position's scratch vector. */
    private static final java.util.Map<Character, FormattedCharSequence> GLYPHS = new java.util.HashMap<>();
    private static final Vector3f AT = new Vector3f();

    private static FormattedCharSequence text(char glyph) {
        return GLYPHS.computeIfAbsent(glyph,
                c -> Component.literal(String.valueOf(c)).withStyle(ALT).getVisualOrderText());
    }

    private void draw(PoseStack poseStack, MultiBufferSource buffers, char glyph, Vector3f at, Quaternionf turn,
                      float alpha, float size, int rgb, boolean onFace) {
        int a = (int) (alpha * 255);
        if (a < 8) {
            // the font takes a nearly clear colour as opaque
            return;
        }
        FormattedCharSequence text = text(glyph);
        poseStack.pushPose();
        poseStack.translate(at.x, at.y, at.z);
        poseStack.mulPose(turn);
        float scale = FONT_SCALE * size;
        poseStack.scale(scale, -scale, scale);
        float w = font.width(text);
        font.drawInBatch(text, -w / 2, -4.5F, a << 24 | rgb, false, poseStack.last().pose(), buffers,
                onFace ? Font.DisplayMode.POLYGON_OFFSET : Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        poseStack.popPose();
    }

    /** A glow colour lifted a third of the way to white, so the glyphs read as light on the dark stone. */
    private static int lift(int rgb) {
        return mix(rgb, 0xFFFFFF, 0.33F);
    }

    private static int mix(int a, int b, float t) {
        int r = (int) Mth.lerp(t, a >> 16 & 0xFF, b >> 16 & 0xFF);
        int g = (int) Mth.lerp(t, a >> 8 & 0xFF, b >> 8 & 0xFF);
        int bl = (int) Mth.lerp(t, a & 0xFF, b & 0xFF);
        return r << 16 | g << 8 | bl;
    }

    private static long hash(long seed, long a, long b) {
        long h = seed ^ a * 0xC2B2AE3D27D4EB4FL ^ b * 0x165667B19E3779F9L;
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        return h ^ h >>> 33;
    }

    private static float unit(long hash) {
        return (hash >>> 40) / (float) (1L << 24);
    }

    private static char letter(long hash) {
        return (char) ('a' + Math.floorMod(hash, 26));
    }

    /** Glyphs drift a block or so off the face: drawn while any of that is in view. */
    @Override
    public AABB getRenderBoundingBox(GolemTabletBlockEntity tablet) {
        return new AABB(tablet.getBlockPos()).inflate(1.5);
    }

    @Override
    public int getViewDistance() {
        return (int) MAX_DISTANCE;
    }
}
