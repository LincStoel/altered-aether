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
package com.linc.alteredaether.compat;

import com.aetherteam.aether.data.resources.registries.AetherDimensions;
import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.compat.sail.AetherSailBlock;
import com.linc.alteredaether.compat.sail.AetherSailBlockEntity;
import com.linc.alteredaether.compat.sail.AetherSailClient;
import com.linc.alteredaether.essence.EssenceRegistries;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Aether sail, for Create Aeronautics' ships: a cold aercloud film on a skyroot frame that rides the currents of
 * Aether essence. Sheets of 8 or more push a Sable ship the way their cloudy fronts face (see compat/sail).
 *
 * <p>Registered only when Create and Sable are both loaded (checked by the callers: this class can't load without
 * Create): nothing outside this class and compat/sail names a Sable type.
 */
public final class AetherSail {
    public static final ResourceKey<Level> AETHER = AetherDimensions.AETHER_LEVEL;
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(AlteredAether.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(AlteredAether.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, AlteredAether.MOD_ID);
    private static final DeferredRegister<ParticleType<?>> PARTICLE_TYPES =
            DeferredRegister.create(Registries.PARTICLE_TYPE, AlteredAether.MOD_ID);
    private static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(Registries.SOUND_EVENT, AlteredAether.MOD_ID);

    public static final DeferredBlock<AetherSailBlock> SAIL = BLOCKS.registerBlock("aether_sail", AetherSailBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(0.5F).sound(SoundType.WOOL).noOcclusion()
                    .isRedstoneConductor((state, level, pos) -> false)
                    .isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false)
                    .pushReaction(PushReaction.NORMAL));
    public static final DeferredItem<BlockItem> SAIL_ITEM = ITEMS.register("aether_sail",
            () -> new EssenceRegistries.TooltipBlockItem(SAIL.get(), new Item.Properties()));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AetherSailBlockEntity>> SAIL_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register("aether_sail",
                    () -> BlockEntityType.Builder.of(AetherSailBlockEntity::new, SAIL.get()).build(null));

    /** A mote of white or violet light drifting off a working sail's mirrored back. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SAIL_MOTE =
            PARTICLE_TYPES.register("sail_mote", () -> new SimpleParticleType(false));
    /** A working sheet's faint shimmer, now and then. */
    public static final DeferredHolder<SoundEvent, SoundEvent> SHIMMER = SOUND_EVENTS.register("block.aether_sail.shimmer",
            () -> SoundEvent.createVariableRangeEvent(AlteredAether.id("block.aether_sail.shimmer")));

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITY_TYPES.register(modBus);
        PARTICLE_TYPES.register(modBus);
        SOUND_EVENTS.register(modBus);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            AetherSailClient.register(modBus);
        }
    }

    /** Lists the sail in the mod's creative tab. */
    public static void creativeTab(CreativeModeTab.Output output) {
        output.accept(SAIL_ITEM.get());
    }

    private AetherSail() {
    }
}
