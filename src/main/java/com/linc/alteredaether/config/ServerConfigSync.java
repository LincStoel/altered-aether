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
package com.linc.alteredaether.config;

import com.linc.alteredaether.AlteredAether;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * Keeps players' copies of the server config's client-side values in step while they play. NeoForge sends a world's
 * server config only to a player joining, so a file edited while the server runs would reach the players only when
 * they rejoined; when the server reloads it, this sends the values a client reads (the dowsing range, the solar numbers
 * the goggles and glints use, and whether using any campfire does something) to everyone on, and their game takes them in place of what they had.
 */
public record ServerConfigSync(int dowsingRange, int solarHeatPerBlock, int solarMaxHeat, int solarSteamPerHeat,
        boolean anyCampfireSetsRespawn) implements CustomPacketPayload {
    public static final Type<ServerConfigSync> TYPE = new Type<>(AlteredAether.id("server_config"));
    public static final StreamCodec<ByteBuf, ServerConfigSync> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ServerConfigSync::dowsingRange,
            ByteBufCodecs.VAR_INT, ServerConfigSync::solarHeatPerBlock,
            ByteBufCodecs.VAR_INT, ServerConfigSync::solarMaxHeat,
            ByteBufCodecs.VAR_INT, ServerConfigSync::solarSteamPerHeat,
            ByteBufCodecs.BOOL, ServerConfigSync::anyCampfireSetsRespawn,
            ServerConfigSync::new);

    /** The values in force on this server now. */
    public static ServerConfigSync current() {
        return new ServerConfigSync(AAServerConfig.DOWSING_RANGE.get(), AAServerConfig.SOLAR_HEAT_PER_BLOCK.get(),
                AAServerConfig.SOLAR_MAX_HEAT.get(), AAServerConfig.SOLAR_STEAM_PER_HEAT.get(),
                AAServerConfig.ANY_CAMPFIRE_SETS_RESPAWN.get());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** On the client: takes the server's values into the copy of its config the client holds. */
    private void apply() {
        // with the server in this same game (singleplayer, LAN host) the config is the server's own already
        if (ServerLifecycleHooks.getCurrentServer() != null || !AAServerConfig.SPEC.isLoaded()) {
            return;
        }
        AAServerConfig.DOWSING_RANGE.set(dowsingRange);
        AAServerConfig.SOLAR_HEAT_PER_BLOCK.set(solarHeatPerBlock);
        AAServerConfig.SOLAR_MAX_HEAT.set(solarMaxHeat);
        AAServerConfig.SOLAR_STEAM_PER_HEAT.set(solarSteamPerHeat);
        AAServerConfig.ANY_CAMPFIRE_SETS_RESPAWN.set(anyCampfireSetsRespawn);
        AlteredAether.LOGGER.debug("Took the server's settings: {}", this);
    }

    @EventBusSubscriber(modid = AlteredAether.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent
        public static void register(RegisterPayloadHandlersEvent event) {
            event.registrar("4").optional().playToClient(TYPE, STREAM_CODEC,
                    (payload, context) -> context.enqueueWork(payload::apply));
        }

        /** The server reloaded its config (the file was edited): everyone on gets the new values. */
        @SubscribeEvent
        public static void reloaded(ModConfigEvent.Reloading event) {
            ModConfig config = event.getConfig();
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (config.getSpec() != AAServerConfig.SPEC || server == null) {
                return;
            }
            // the file watcher's thread: the packets go from the server's own
            server.execute(() -> PacketDistributor.sendToAllPlayers(current()));
        }

        private Registration() {
        }
    }
}
