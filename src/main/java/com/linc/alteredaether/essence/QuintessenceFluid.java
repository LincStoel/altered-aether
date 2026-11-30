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
package com.linc.alteredaether.essence;

import com.aetherteam.aether.block.AetherBlocks;
import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.registry.AARegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidInteractionRegistry;

/**
 * Liquid Quintessence: a silvery white fluid, poured from a Quintessence Bucket (four phials, or a bucket infused on an
 * essence plinth). It flows and is swum in as water is but does not make new sources, and anything in it is blessed
 * with {@link QuintessenceEffect} for {@link #BLESSING_TICKS} after it leaves.
 *
 * <p>Meeting water it coalesces into stone, as lava makes cobblestone: a source becomes nadirite (lava's obsidian);
 * flowing quintessence becomes holystone, or what the block below where it sets calls for: celezite on enchanted
 * gravitite, sylicite on ambrosium, icestone on any ice (as soul soil makes basalt). Quintessence falling into water
 * sets the water the same way. Outside the Aether it boils away (see {@link QuintessenceFluidType}).
 */
public abstract class QuintessenceFluid extends BaseFlowingFluid {
    /** How long the blessing lasts after leaving the fluid. */
    public static final int BLESSING_TICKS = 15 * 20;
    private static final TagKey<Block> ENCHANTED_GRAVITITE_BLOCKS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("c", "storage_blocks/enchanted_gravitite"));
    /** The level event for lava's hiss and smoke as it meets water. */
    private static final int FIZZ = 1501;

    protected QuintessenceFluid(Properties properties) {
        super(properties);
    }

    /** What quintessence that is not a source sets into at {@code pos}, by the block below. */
    public static BlockState coalesced(BlockGetter level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        if (below.is(ENCHANTED_GRAVITITE_BLOCKS) || below.is(AetherBlocks.ENCHANTED_GRAVITITE.get())) {
            return AARegistries.CELEZITE.natural.block().get().defaultBlockState();
        }
        if (below.is(AetherBlocks.AMBROSIUM_BLOCK.get())) {
            return AARegistries.SYLICITE.natural.block().get().defaultBlockState();
        }
        if (below.is(BlockTags.ICE)) {
            return AetherBlocks.ICESTONE.get().defaultBlockState();
        }
        return AetherBlocks.HOLYSTONE.get().defaultBlockState();
    }

    /** Quintessence meeting water beside or above it sets: a source into nadirite, the rest by {@link #coalesced}. */
    public static void registerInteractions() {
        FluidInteractionRegistry.addInteraction(EssenceRegistries.QUINTESSENCE_TYPE.get(),
                new FluidInteractionRegistry.InteractionInformation(
                        (level, pos, relative, state) -> level.getFluidState(relative).is(FluidTags.WATER),
                        (level, pos, relative, state) -> {
                            BlockState made = state.isSource()
                                    ? AARegistries.NADIRITE.natural.block().get().defaultBlockState()
                                    : coalesced(level, pos);
                            level.setBlockAndUpdate(pos, EventHooks.fireFluidPlaceBlockEvent(level, pos, pos, made));
                            level.levelEvent(FIZZ, pos, 0);
                        }));
    }

    /** Falling into water, it sets the water below as lava sets it into stone. */
    @Override
    protected void spreadTo(LevelAccessor level, BlockPos pos, BlockState state, Direction direction,
                            FluidState fluidState) {
        if (direction == Direction.DOWN && level.getFluidState(pos).is(FluidTags.WATER)) {
            if (state.getBlock() instanceof LiquidBlock) {
                level.setBlock(pos, EventHooks.fireFluidPlaceBlockEvent(level, pos, pos, coalesced(level, pos)),
                        Block.UPDATE_ALL);
            }
            level.levelEvent(FIZZ, pos, 0);
            return;
        }
        super.spreadTo(level, pos, state, direction, fluidState);
    }

    public static final class Source extends QuintessenceFluid {
        public Source(Properties properties) {
            super(properties);
        }

        @Override
        public boolean isSource(FluidState state) {
            return true;
        }

        @Override
        public int getAmount(FluidState state) {
            return 8;
        }
    }

    public static final class Flowing extends QuintessenceFluid {
        public Flowing(Properties properties) {
            super(properties);
            registerDefaultState(getStateDefinition().any().setValue(LEVEL, 7));
        }

        @Override
        protected void createFluidStateDefinition(StateDefinition.Builder<Fluid, FluidState> builder) {
            super.createFluidStateDefinition(builder);
            builder.add(LEVEL);
        }

        @Override
        public boolean isSource(FluidState state) {
            return false;
        }

        @Override
        public int getAmount(FluidState state) {
            return state.getValue(LEVEL);
        }
    }

    /** Keeps the blessing topped up on anything living in the fluid, twice a second. */
    @EventBusSubscriber(modid = AlteredAether.MOD_ID)
    public static final class Blessing {
        @SubscribeEvent
        public static void tick(EntityTickEvent.Post event) {
            Entity entity = event.getEntity();
            if (entity.level().isClientSide || entity.tickCount % 10 != 0 || !(entity instanceof LivingEntity living)
                    || !living.isInFluidType(EssenceRegistries.QUINTESSENCE_TYPE.get())) {
                return;
            }
            MobEffectInstance held = living.getEffect(EssenceRegistries.QUINTESSENCE);
            if (held == null || held.getAmplifier() == 0 && held.getDuration() < BLESSING_TICKS) {
                living.addEffect(new MobEffectInstance(EssenceRegistries.QUINTESSENCE, BLESSING_TICKS, 0));
            }
        }

        private Blessing() {
        }
    }
}
