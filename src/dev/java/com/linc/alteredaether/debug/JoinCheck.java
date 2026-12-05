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
package com.linc.alteredaether.debug;

import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.config.AAServerConfig;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.Locale;

/**
 * Whether a client on a dedicated server follows the server config, in a running client: with the system property
 * {@code altered_aether.join_check} set to the values to wait for ({@code range}, the dowsing range; the client run's
 * {@code -PaaJoinCheck}, with {@code -PaaJoin=host:port}), it logs "Join check: joined" with the values the server sent
 * on joining, then waits for its copy to change to those values without rejoining (someone edits the server's file:
 * tools/server-config-check.sh does) and logs PASS, or FAIL after {@link #TIMEOUT_TICKS}, and quits.
 */
public final class JoinCheck {
    private static final String WANTED = System.getProperty("altered_aether.join_check", "");
    private static final int TIMEOUT_TICKS = 20 * 90;

    private JoinCheck() {
    }

    private static String values() {
        return String.format(Locale.ROOT, "%d", AAServerConfig.get(AAServerConfig.DOWSING_RANGE));
    }

    /** {@link #WANTED} in the same form as {@link #values}. */
    private static String wanted() {
        return String.format(Locale.ROOT, "%d", Integer.parseInt(WANTED.trim()));
    }

    @EventBusSubscriber(modid = AlteredAether.MOD_ID, value = Dist.CLIENT)
    public static final class Events {
        private static int ticks = -1;
        private static boolean done;

        private Events() {
        }

        @SubscribeEvent
        public static void onTick(ClientTickEvent.Post event) {
            if (WANTED.isEmpty() || done) {
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.getSingleplayerServer() != null) {
                return;
            }
            if (ticks < 0) {
                ticks = 0;
                AlteredAether.LOGGER.info("Join check: joined, the server sent {}; waiting for {}", values(), wanted());
            }
            if (values().equals(wanted())) {
                done = true;
                AlteredAether.LOGGER.info("Join check: PASS, the client took {} without rejoining", values());
                mc.stop();
            } else if (++ticks > TIMEOUT_TICKS) {
                done = true;
                AlteredAether.LOGGER.info("Join check: FAIL, still {} after {} s", values(), TIMEOUT_TICKS / 20);
                mc.stop();
            }
        }
    }
}
