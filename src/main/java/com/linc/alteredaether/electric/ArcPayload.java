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
package com.linc.alteredaether.electric;

import com.linc.alteredaether.AlteredAether;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * An electric arc from one point to another, drawn by each client as a line of sparks. One small packet in place of a
 * particle packet for every few inches of the arc (an eight-block arc was 32 of them).
 */
public record ArcPayload(Vec3 from, Vec3 to) implements CustomPacketPayload {
    public static final Type<ArcPayload> TYPE = new Type<>(AlteredAether.id("arc"));
    private static final StreamCodec<ByteBuf, Vec3> VEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, Vec3::x, ByteBufCodecs.DOUBLE, Vec3::y, ByteBufCodecs.DOUBLE, Vec3::z, Vec3::new);
    public static final StreamCodec<ByteBuf, ArcPayload> STREAM_CODEC =
            StreamCodec.composite(VEC, ArcPayload::from, VEC, ArcPayload::to, ArcPayload::new);
    /** How far away players see an arc, as for particles sent from the server. */
    private static final double RANGE = 32;
    /** Sparks per block of arc, and in each spot. */
    private static final int STEPS_PER_BLOCK = 4, SPARKS = 2;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Sends the arc to the players near it. */
    public static void send(ServerLevel level, Vec3 from, Vec3 to) {
        Vec3 middle = from.add(to).scale(0.5);
        PacketDistributor.sendToPlayersNear(level, null, middle.x, middle.y, middle.z,
                RANGE + from.distanceTo(to) / 2, new ArcPayload(from, to));
    }

    /** The sparks along the arc, as the server's per-spot particles drew them (Ponder draws its arcs with it too). */
    public static void draw(Level level, Vec3 from, Vec3 to) {
        RandomSource random = level.random;
        int steps = Math.max(6, (int) Math.ceil(from.distanceTo(to) * STEPS_PER_BLOCK));
        Vec3 step = to.subtract(from).scale(1.0 / steps);
        for (int i = 1; i <= steps; i++) {
            Vec3 at = from.add(step.scale(i));
            for (int n = 0; n < SPARKS; n++) {
                level.addParticle(ElectricRegistries.SQUALL_SPARK.get(),
                        at.x + random.nextGaussian() * 0.08, at.y + random.nextGaussian() * 0.08,
                        at.z + random.nextGaussian() * 0.08,
                        random.nextGaussian() * 0.02, random.nextGaussian() * 0.02, random.nextGaussian() * 0.02);
            }
        }
    }

    @EventBusSubscriber(modid = AlteredAether.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent
        public static void register(RegisterPayloadHandlersEvent event) {
            event.registrar("1").playToClient(TYPE, STREAM_CODEC,
                    (payload, context) -> context.enqueueWork(() -> draw(context.player().level(), payload.from(),
                            payload.to())));
        }

        private Registration() {
        }
    }
}
