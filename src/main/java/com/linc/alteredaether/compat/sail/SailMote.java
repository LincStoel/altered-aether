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
package com.linc.alteredaether.compat.sail;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/**
 * A mote of light off a working Aether sail's mirrored back: small, white or pale violet, full bright, drifting slowly
 * away and wavering as it goes, glowing up and fading out over two to four seconds. Slower and softer than the solar
 * receiver's glints; the essence notes' sprites, tinted.
 */
public final class SailMote extends TextureSheetParticle {
    private static final int FULL_BRIGHT = 0xF000F0;
    private final SpriteSet sprites;
    private final float phase;

    SailMote(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.xd = dx;
        this.yd = dy;
        this.zd = dz;
        this.lifetime = 40 + random.nextInt(41);
        this.quadSize = 0.03F + random.nextFloat() * 0.03F;
        this.gravity = 0;
        this.hasPhysics = false;
        this.friction = 0.98F;
        this.phase = random.nextFloat() * Mth.TWO_PI;
        if (random.nextInt(3) == 0) {
            // pale violet, the zanite in the film
            setColor(0.80F, 0.68F, 1);
        } else {
            setColor(1, 1, 1);
        }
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
        alpha = Math.min(1, Math.min(life * 5, (1 - life) * 2.5F)) * 0.85F;
        float waver = Mth.sin(age * 0.15F + phase);
        xd += waver * 0.0004;
        zd -= waver * 0.0004;
        setSprite(sprites.get(Mth.floor((0.5F + 0.5F * waver) * 3.99F), 3));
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
            return new SailMote(level, x, y, z, dx, dy, dz, sprites);
        }
    }
}
