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

import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.compat.CreateSolar;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** The solar plant on the client, with Create: how steam looks in Create's pipes and tanks. */
public final class CreateSolarClient {
    private static final ResourceLocation STEAM_STILL = AlteredAether.id("block/steam_still");
    private static final ResourceLocation STEAM_FLOW = AlteredAether.id("block/steam_flow");

    public static void register(IEventBus modBus) {
        modBus.addListener(CreateSolarClient::extensions);
    }

    private static void extensions(RegisterClientExtensionsEvent event) {
        event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return STEAM_STILL;
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return STEAM_FLOW;
            }
        }, CreateSolar.STEAM_TYPE.get());
    }

    private CreateSolarClient() {
    }
}
