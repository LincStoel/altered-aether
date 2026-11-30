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
package com.linc.alteredaether.worldgen;

import com.linc.alteredaether.AlteredAether;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * World generation's view of the common config: each value as it was first read this server session, kept until the
 * server stops. NeoForge reloads the config whenever its file is saved, even with a world running; read straight,
 * an edit would apply to new site searches while the ones already cached stayed as they were, so a river carved under
 * the old chance could be filled under the new one, or the dowsing rod point at a Channel that was never placed. So
 * worldgen settings take effect after a restart, in chunks generated from then on.
 */
@EventBusSubscriber(modid = AlteredAether.MOD_ID)
public final class WorldgenConfig {
    private static final Map<ModConfigSpec.ConfigValue<?>, Object> FROZEN = new ConcurrentHashMap<>();

    /** {@code value} as worldgen sees it this session. */
    @SuppressWarnings("unchecked")
    public static <T> T get(ModConfigSpec.ConfigValue<T> value) {
        return (T) FROZEN.computeIfAbsent(value, ModConfigSpec.ConfigValue::get);
    }

    @SubscribeEvent
    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        FROZEN.clear();
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        FROZEN.clear();
    }

    private WorldgenConfig() {
    }
}
