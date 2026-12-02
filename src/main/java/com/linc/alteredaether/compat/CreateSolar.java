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

import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.compat.create.solar.CreateSolarClient;
import com.linc.alteredaether.essence.EssenceRegistries;
import com.linc.alteredaether.compat.create.solar.SolarReceiverBlock;
import com.linc.alteredaether.compat.create.solar.SolarReceiverBlockEntity;
import com.linc.alteredaether.compat.create.solar.SolarIndex;
import com.linc.alteredaether.compat.create.solar.SteamCoilBlock;
import com.linc.alteredaether.compat.create.solar.ZaniteLensBlock;
import com.linc.alteredaether.compat.create.solar.ZaniteLensBlockEntity;
import com.linc.alteredaether.compat.create.solar.SteamCoilBlockEntity;
import com.linc.alteredaether.compat.create.solar.SteamFluidType;
import com.simibubi.create.api.boiler.BoilerHeater;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * The solar thermal plant, with Create: zanite lenses aim sunlight at a solar receiver on a tower, the receiver boils
 * pumped water into steam, and steam coils under a Create boiler burn the steam back into heat and water. A coil is a
 * boiler heater through Create's own registry, with no mixin.
 *
 * <p>Loaded only when Create is: nothing outside this class and compat/create/solar names a Create type.
 */
public final class CreateSolar {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(AlteredAether.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(AlteredAether.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, AlteredAether.MOD_ID);
    private static final DeferredRegister<FluidType> FLUID_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, AlteredAether.MOD_ID);
    private static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, AlteredAether.MOD_ID);

    /** Steam: a light gas with no block and no bucket (see {@link SteamFluidType}), tagged {@code c:steam}. */
    public static final DeferredHolder<FluidType, SteamFluidType> STEAM_TYPE = FLUID_TYPES.register("steam",
            () -> new SteamFluidType(FluidType.Properties.create()
                    .descriptionId("fluid_type." + AlteredAether.MOD_ID + ".steam")
                    .density(-1_000).viscosity(200).temperature(373).lightLevel(0)
                    .canSwim(false).canDrown(false).canPushEntity(false).canExtinguish(false)
                    .canConvertToSource(false).canHydrate(false)));
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Source> STEAM =
            FLUIDS.register("steam", () -> new BaseFlowingFluid.Source(steam()));
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> FLOWING_STEAM =
            FLUIDS.register("flowing_steam", () -> new BaseFlowingFluid.Flowing(steam()));

    public static final DeferredBlock<SteamCoilBlock> STEAM_COIL = BLOCKS.registerBlock("steam_coil",
            SteamCoilBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(1.5F, 6.0F)
                    .sound(SoundType.COPPER).requiresCorrectToolForDrops());
    public static final DeferredItem<BlockItem> STEAM_COIL_ITEM = ITEMS.register("steam_coil",
            () -> new EssenceRegistries.TooltipBlockItem(STEAM_COIL.get(), new Item.Properties()));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SteamCoilBlockEntity>> STEAM_COIL_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register("steam_coil",
                    () -> BlockEntityType.Builder.of(SteamCoilBlockEntity::new, STEAM_COIL.get()).build(null));

    /** The receiver: solar casings (zanite crystal glass with skyroot planks applied) over receiver controllers. */
    public static final DeferredBlock<SolarReceiverBlock> SOLAR_CASING = BLOCKS.registerBlock("solar_casing",
            properties -> new SolarReceiverBlock(false, properties), receiver());
    public static final DeferredItem<BlockItem> SOLAR_CASING_ITEM = ITEMS.register("solar_casing",
            () -> new EssenceRegistries.TooltipBlockItem(SOLAR_CASING.get(), new Item.Properties()));
    public static final DeferredBlock<SolarReceiverBlock> SOLAR_RECEIVER_CONTROLLER = BLOCKS.registerBlock(
            "solar_receiver_controller", properties -> new SolarReceiverBlock(true, properties), receiver());
    public static final DeferredItem<BlockItem> SOLAR_RECEIVER_CONTROLLER_ITEM = ITEMS.register(
            "solar_receiver_controller",
            () -> new EssenceRegistries.TooltipBlockItem(SOLAR_RECEIVER_CONTROLLER.get(), new Item.Properties()));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SolarReceiverBlockEntity>> SOLAR_RECEIVER_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register("solar_receiver", () -> BlockEntityType.Builder.of(SolarReceiverBlockEntity::new,
                    SOLAR_CASING.get(), SOLAR_RECEIVER_CONTROLLER.get()).build(null));

    /** The mirror of the field: a zanite crystal glass lens in a U-shaped frame. */
    public static final DeferredBlock<ZaniteLensBlock> ZANITE_LENS = BLOCKS.registerBlock("zanite_lens",
            ZaniteLensBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(1.0F, 3.0F)
                    .sound(SoundType.LANTERN).noOcclusion().isRedstoneConductor((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false));
    public static final DeferredItem<BlockItem> ZANITE_LENS_ITEM = ITEMS.register("zanite_lens",
            () -> new EssenceRegistries.TooltipBlockItem(ZANITE_LENS.get(), new Item.Properties()));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ZaniteLensBlockEntity>> ZANITE_LENS_BLOCK_ENTITY =
            BLOCK_ENTITY_TYPES.register("zanite_lens",
                    () -> BlockEntityType.Builder.of(ZaniteLensBlockEntity::new, ZANITE_LENS.get()).build(null));

    private static BlockBehaviour.Properties receiver() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(1.5F, 6.0F)
                .sound(SoundType.GLASS).noOcclusion().isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false)
                .lightLevel(SolarReceiverBlock::light)
                .emissiveRendering((state, level, pos) -> state.getValue(SolarReceiverBlock.GLOW) > 0);
    }

    private static BaseFlowingFluid.Properties steam() {
        return new BaseFlowingFluid.Properties(STEAM_TYPE, STEAM, FLOWING_STEAM);
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITY_TYPES.register(modBus);
        FLUID_TYPES.register(modBus);
        FLUIDS.register(modBus);
        modBus.addListener(CreateSolar::setup);
        modBus.addListener(CreateSolar::capabilities);
        NeoForge.EVENT_BUS.addListener(SolarIndex::onServerStopped);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            CreateSolarClient.register(modBus);
        }
    }

    private static void setup(FMLCommonSetupEvent event) {
        // a running coil heats a boiler as a blaze burner does; a cold one is no heater at all, not a passive one
        event.enqueueWork(() -> BoilerHeater.REGISTRY.register(STEAM_COIL.get(), (level, pos, state) -> {
            int heat = state.getValue(SteamCoilBlock.HEAT);
            return heat == 0 ? BoilerHeater.NO_HEAT : heat;
        }));
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, STEAM_COIL_BLOCK_ENTITY.get(),
                (coil, side) -> coil.fluids());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, SOLAR_RECEIVER_BLOCK_ENTITY.get(),
                (receiver, side) -> receiver.fluids());
    }

    /** Lists the plant in the mod's creative tab. */
    public static void creativeTab(CreativeModeTab.Output output) {
        output.accept(ZANITE_LENS_ITEM.get());
        output.accept(SOLAR_CASING_ITEM.get());
        output.accept(SOLAR_RECEIVER_CONTROLLER_ITEM.get());
        output.accept(STEAM_COIL_ITEM.get());
    }

    private CreateSolar() {
    }
}
