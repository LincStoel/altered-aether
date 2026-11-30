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
package com.linc.alteredaether.client.essence;

import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.essence.CapstoneGem;
import com.linc.alteredaether.essence.DowsingRodItem;
import com.linc.alteredaether.essence.EssenceCapstoneBlock;
import com.linc.alteredaether.essence.EssenceRegistries;
import com.linc.alteredaether.mixin.GuiOverlayAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemProperties;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

/** The essence sources' renderers, their motes of light, and the Dowsing Rod's glow. */
@EventBusSubscriber(modid = AlteredAether.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class EssenceClient {
    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(EssenceRegistries.ORB_BLOCK_ENTITY.get(), EssenceOrbRenderer::new);
        event.registerBlockEntityRenderer(EssenceRegistries.PLINTH_BLOCK_ENTITY.get(), EssencePlinthRenderer::new);
        event.registerBlockEntityRenderer(EssenceRegistries.CAPSTONE_BLOCK_ENTITY.get(), EssenceCapstoneRenderer::new);
    }

    /** A gemmed capstone's overlay takes its gem's colour. */
    @SubscribeEvent
    public static void registerBlockColors(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tintIndex) -> tintIndex == 0
                ? state.getValue(EssenceCapstoneBlock.GEM).tint() : -1, EssenceRegistries.ESSENCE_CAPSTONE.get());
    }

    @SubscribeEvent
    public static void registerParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(EssenceRegistries.ESSENCE_NOTE.get(), EssenceParticles.NoteProvider::new);
        event.registerSpriteSet(EssenceRegistries.ESSENCE_MOTE.get(), EssenceParticles.MoteProvider::new);
        event.registerSpriteSet(EssenceRegistries.ESSENCE_CASCADE.get(), EssenceParticles.CascadeProvider::new);
    }

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        DowsingRodItem.readout = line -> {
            Minecraft mc = Minecraft.getInstance();
            mc.gui.setOverlayMessage(line, false);
            ((GuiOverlayAccessor) mc.gui).altered_aether$setOverlayMessageTime(20);
        };
        event.enqueueWork(() -> ItemProperties.register(EssenceRegistries.DOWSING_ROD.get(), AlteredAether.id("glow"),
                (stack, level, entity, seed) -> DowsingRodItem.glow(stack, entity,
                        level != null ? level.getGameTime() : entity != null ? entity.level().getGameTime() : 0)));
    }

    private EssenceClient() {
    }
}
