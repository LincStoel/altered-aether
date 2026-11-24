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

import com.linc.alteredaether.entity.golem.GolemNetworkMenu;
import com.linc.alteredaether.entity.golem.GolemPayloads;
import com.linc.alteredaether.entity.golem.GolemPickMenu;
import com.linc.alteredaether.entity.golem.GolemTabletMenu;
import com.linc.alteredaether.entity.golem.PebbleInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/** Where the golem payloads land on a client (see GolemPayloads.Registration). */
public final class GolemClientHooks {
    private GolemClientHooks() {
    }

    public static void glow(GolemPayloads.Glow payload) {
        GolemGlow.add(payload);
    }

    public static void links(GolemPayloads.Links payload) {
        PebbleInfo.put(payload);
    }

    public static void flight(GolemPayloads.Flight payload) {
        GolemFlights.add(payload);
    }

    public static void flightEnd(GolemPayloads.FlightEnd payload) {
        GolemFlights.end(payload);
    }

    public static void networkContents(GolemPayloads.NetworkContents payload) {
        Player player = Minecraft.getInstance().player;
        if (player != null && player.containerMenu instanceof GolemNetworkMenu menu
                && menu.containerId == payload.containerId()) {
            menu.receive(payload);
        }
    }

    public static void picks(GolemPayloads.Picks payload) {
        Player player = Minecraft.getInstance().player;
        if (player != null && player.containerMenu instanceof GolemPickMenu menu
                && player.containerMenu.containerId == payload.containerId()) {
            menu.receivePicks(payload.picks());
        }
    }

    public static void tabletState(GolemPayloads.TabletState payload) {
        Player player = Minecraft.getInstance().player;
        if (player != null && player.containerMenu instanceof GolemTabletMenu menu
                && menu.containerId == payload.containerId()) {
            menu.receive(payload);
        }
    }

    public static void tabletPreview(GolemPayloads.TabletPreview payload) {
        Player player = Minecraft.getInstance().player;
        if (player != null && player.containerMenu instanceof GolemTabletMenu menu
                && menu.containerId == payload.containerId()) {
            menu.receive(payload);
        }
    }

    public static void selectionGlow(GolemPayloads.SelectionGlow payload) {
        GolemGlow.selection(payload);
    }
}
