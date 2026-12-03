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
import dev.engine_room.flywheel.lib.visualization.SimpleBlockEntityVisualizer;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/**
 * The solar plant on the client, with Create: how steam looks in Create's pipes and tanks, the zanite lens's moving frame and lens, the
 * receiver's glints, and the Ponder scenes.
 */
public final class CreateSolarClient {
    private static final ResourceLocation STEAM_STILL = AlteredAether.id("block/steam_still");
    private static final ResourceLocation STEAM_FLOW = AlteredAether.id("block/steam_flow");

    public static void register(IEventBus modBus) {
        modBus.addListener(CreateSolarClient::extensions);
        modBus.addListener(CreateSolarClient::renderers);
        modBus.addListener(CreateSolarClient::setup);
        modBus.addListener(CreateSolarClient::particles);
        SolarPartials.init();
    }

    private static void particles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(CreateSolar.SOLAR_GLINT.get(), SolarGlint.Provider::new);
    }

    /** The lens's fallback renderer, for when Flywheel draws nothing (its backend off, or in Ponder). */
    private static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(CreateSolar.ZANITE_LENS_BLOCK_ENTITY.get(), ZaniteLensRenderer::new);
    }

    /**
     * The Ponder scenes; lenses drawn by Flywheel where it can. The renderer stands itself down there, as Create's do,
     * so it still draws in Ponder, whose world Flywheel doesn't visualize.
     */
    private static void setup(FMLClientSetupEvent event) {
        PonderIndex.addPlugin(new SolarPonder());
        event.enqueueWork(() -> SimpleBlockEntityVisualizer.builder(CreateSolar.ZANITE_LENS_BLOCK_ENTITY.get())
                .factory(ZaniteLensVisual::new).neverSkipVanillaRender().apply());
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
