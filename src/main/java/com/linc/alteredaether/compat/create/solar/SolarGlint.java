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

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/**
 * A glint of focused sunlight on a solar receiver: it sits on the tubes and twinkles, quicker than an essence note,
 * drifting a little out and up as heat shimmers off, for one to two seconds. Pale zanite violet to white, full bright.
 * The receiver gives off more of them the more heat each of its blocks carries (see
 * {@link SolarReceiverBlockEntity#clientTick}).
 */
public final class SolarGlint extends TextureSheetParticle {
    private static final int FULL_BRIGHT = 0xF000F0;
    private final SpriteSet sprites;
    private final float twinkle;
    private final float pace;

    SolarGlint(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.xd = dx;
        this.yd = dy;
        this.zd = dz;
        this.lifetime = 20 + random.nextInt(21);
        this.quadSize = 0.04F + random.nextFloat() * 0.035F;
        this.gravity = 0;
        this.hasPhysics = false;
        this.friction = 0.9F;
        this.twinkle = random.nextFloat() * Mth.TWO_PI;
        this.pace = 0.5F + random.nextFloat() * 0.35F;
        // between the lit tubes' palest violet and white
        float white = random.nextFloat();
        setColor(Mth.lerp(white, 0.85F, 1), Mth.lerp(white, 0.75F, 1), 1);
        setSprite(sprites.get(0, 3));
        alpha = 0;
    }

    @Override
    public void tick() {
        super.tick();
        if (removed) {
            return;
        }
        float life = (float) age / lifetime;
        float fade = Math.min(1, Math.min(life * 6, (1 - life) * 3));
        float shine = 0.5F + 0.5F * Mth.sin(age * pace + twinkle);
        alpha = fade * (0.35F + 0.65F * shine);
        setSprite(sprites.get(Mth.floor(shine * 3.99F), 3));
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    protected int getLightColor(float partialTick) {
        return FULL_BRIGHT;
    }

    public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                       double dx, double dy, double dz) {
            return new SolarGlint(level, x, y, z, dx, dy, dz, sprites);
        }
    }
}
