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
package com.linc.alteredaether.gametest;

import com.aetherteam.aether.AetherTags;
import com.aetherteam.aether.block.AetherBlocks;
import com.aetherteam.aether.item.AetherItems;
import com.aetherteam.aether.item.miscellaneous.bucket.SkyrootBucketItem;
import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.essence.EssenceKind;
import com.linc.alteredaether.essence.EssencePlinthBlockEntity;
import com.linc.alteredaether.essence.EssenceRegistries;
import com.linc.alteredaether.essence.QuintessenceFluid;
import com.linc.alteredaether.registry.AARegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.BucketPickup;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Liquid Quintessence: the stone it sets into against water (by what lies beneath, and nadirite from a source), falling
 * into water, its blessing on whatever is in it, boiling away outside the Aether, the two ways to fill a bucket, and
 * the Aether's Skyroot bucket of it.
 */
@GameTestHolder(AlteredAether.MOD_ID)
@PrefixGameTestTemplate(false)
public final class QuintessenceTests {
    @GameTest(template = "arena", timeoutTicks = 40)
    public static void flowingQuintessenceSetsByWhatLiesBeneath(GameTestHelper helper) {
        coalesce(helper, new BlockPos(4, 4, 4), Blocks.STONE, false, AetherBlocks.HOLYSTONE.get());
        coalesce(helper, new BlockPos(8, 4, 4), AetherBlocks.ENCHANTED_GRAVITITE.get(), false,
                AARegistries.CELEZITE.natural.block().get());
        coalesce(helper, new BlockPos(12, 4, 4), AetherBlocks.AMBROSIUM_BLOCK.get(), false,
                AARegistries.SYLICITE.natural.block().get());
        coalesce(helper, new BlockPos(16, 4, 4), Blocks.ICE, false, AetherBlocks.ICESTONE.get());
        coalesce(helper, new BlockPos(20, 4, 4), Blocks.PACKED_ICE, false, AetherBlocks.ICESTONE.get());
        coalesce(helper, new BlockPos(24, 4, 4), Blocks.BLUE_ICE, false, AetherBlocks.ICESTONE.get());
        // a source is nadirite whatever lies beneath
        coalesce(helper, new BlockPos(28, 4, 4), Blocks.STONE, true, AARegistries.NADIRITE.natural.block().get());
        coalesce(helper, new BlockPos(32, 4, 4), AetherBlocks.AMBROSIUM_BLOCK.get(), true,
                AARegistries.NADIRITE.natural.block().get());
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 60)
    public static void quintessenceFallingIntoWaterSetsIt(GameTestHelper helper) {
        BlockPos plain = new BlockPos(6, 3, 10);
        BlockPos gravitite = new BlockPos(12, 3, 10);
        helper.setBlock(plain.below(), Blocks.STONE);
        helper.setBlock(gravitite.below(), AetherBlocks.ENCHANTED_GRAVITITE.get());
        for (BlockPos pos : List.of(plain, gravitite)) {
            helper.setBlock(pos, Blocks.WATER);
            helper.setBlock(pos.above(), EssenceRegistries.LIQUID_QUINTESSENCE.get());
        }
        helper.succeedWhen(() -> {
            helper.assertBlockPresent(AetherBlocks.HOLYSTONE.get(), plain);
            helper.assertBlockPresent(AARegistries.CELEZITE.natural.block().get(), gravitite);
        });
    }

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void swimmersAreBlessedForFifteenSeconds(GameTestHelper helper) {
        BlockPos pool = new BlockPos(20, 3, 20);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                helper.setBlock(pool.offset(dx, -1, dz), Blocks.STONE);
                helper.setBlock(pool.offset(dx, 0, dz), EssenceRegistries.LIQUID_QUINTESSENCE.get());
            }
        }
        Pig pig = helper.spawn(EntityType.PIG, pool);
        helper.succeedWhen(() -> {
            MobEffectInstance blessing = pig.getEffect(EssenceRegistries.QUINTESSENCE);
            helper.assertTrue(blessing != null, "the pig in the quintessence isn't blessed");
            helper.assertTrue(blessing.getDuration() > QuintessenceFluid.BLESSING_TICKS - 20,
                    "the blessing runs short: " + blessing.getDuration());
        });
    }

    @GameTest(template = "arena", timeoutTicks = 20)
    public static void quintessenceBoilsAwayOutsideTheAether(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(10, 3, 20));
        helper.assertTrue(EssenceRegistries.QUINTESSENCE_TYPE.get().isVaporizedOnPlacement(level, pos,
                new FluidStack(EssenceRegistries.QUINTESSENCE_FLUID.get(), 1000)), "it would pour outside the Aether");
        ItemStack bucket = new ItemStack(EssenceRegistries.QUINTESSENCE_BUCKET.get());
        boolean emptied = ((BucketItem) bucket.getItem()).emptyContents(null, level, pos, null, bucket);
        helper.assertTrue(emptied, "the bucket didn't empty");
        helper.assertBlockNotPresent(EssenceRegistries.LIQUID_QUINTESSENCE.get(), new BlockPos(10, 3, 20));
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 20)
    public static void fourPhialsFillAnyBucketButThePlinthWantsAPureOne(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ItemStack> grid = new ArrayList<>(List.of(new ItemStack(Items.BUCKET),
                phial(), phial(), phial(), phial(), ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY));
        CraftingInput input = CraftingInput.of(3, 3, grid);
        Optional<RecipeHolder<CraftingRecipe>> recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING,
                input, level);
        helper.assertTrue(recipe.isPresent(), "no recipe for a bucket and four phials");
        helper.assertTrue(recipe.get().value().assemble(input, level.registryAccess())
                .is(EssenceRegistries.QUINTESSENCE_BUCKET.get()), "it doesn't make a Quintessence Bucket");
        int bottles = 0;
        for (ItemStack left : recipe.get().value().getRemainingItems(input)) {
            if (left.is(Items.GLASS_BOTTLE)) {
                bottles += left.getCount();
            }
        }
        helper.assertValueEqual(bottles, 4, "the bottles given back");
        // three phials are not enough
        List<ItemStack> short3 = new ArrayList<>(List.of(new ItemStack(Items.BUCKET), phial(), phial(), phial(),
                ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY));
        helper.assertTrue(level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(3, 3, short3),
                level).isEmpty(), "three phials filled a bucket");
        // the first fill wants a pure receptacle: the plinth turns an iron bucket away
        helper.setBlock(new BlockPos(10, 2, 10), EssenceRegistries.ESSENCE_PLINTH.get());
        EssencePlinthBlockEntity plinth = (EssencePlinthBlockEntity) helper.getBlockEntity(new BlockPos(10, 2, 10));
        helper.assertTrue(!plinth.accepts(new ItemStack(Items.BUCKET)), "the plinth took an iron bucket");
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 20)
    public static void theSkyrootBucketHoldsQuintessenceToo(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // picked up from the world, the Aether swaps the iron bucket for ours, as it does for water
        BlockPos pool = new BlockPos(10, 3, 30);
        helper.setBlock(pool.below(), Blocks.STONE);
        helper.setBlock(pool, EssenceRegistries.LIQUID_QUINTESSENCE.get());
        BlockPos at = helper.absolutePos(pool);
        ItemStack picked = ((BucketPickup) EssenceRegistries.LIQUID_QUINTESSENCE.get())
                .pickupBlock(null, level, at, level.getBlockState(at));
        helper.assertTrue(picked.is(EssenceRegistries.QUINTESSENCE_BUCKET.get()), "picked up " + picked);
        ItemStack swapped = SkyrootBucketItem.swapBucketType(picked);
        helper.assertTrue(swapped.is(EssenceRegistries.SKYROOT_QUINTESSENCE_BUCKET.get()), "swapped to " + swapped);
        helper.assertTrue(EssenceRegistries.QUINTESSENCE_FLUID.get().defaultFluidState()
                .is(AetherTags.Fluids.ALLOWED_BUCKET_PICKUP) && EssenceRegistries.FLOWING_QUINTESSENCE.get()
                .defaultFluidState().is(AetherTags.Fluids.ALLOWED_BUCKET_PICKUP),
                "a Skyroot bucket may not pick quintessence up");
        // its fluid handler reads it, and fills an empty Skyroot bucket into it
        FluidStack held = FluidUtil.getFluidContained(new ItemStack(EssenceRegistries.SKYROOT_QUINTESSENCE_BUCKET.get()))
                .orElse(FluidStack.EMPTY);
        helper.assertTrue(held.is(EssenceRegistries.QUINTESSENCE_FLUID.get()) && held.getAmount() == 1000,
                "the Skyroot bucket holds " + held.getAmount() + " mB of " + held.getHoverName().getString());
        IFluidHandlerItem empty = new ItemStack(AetherItems.SKYROOT_BUCKET.get())
                .getCapability(Capabilities.FluidHandler.ITEM);
        helper.assertTrue(empty != null, "the empty Skyroot bucket has no fluid handler");
        helper.assertValueEqual(empty.fill(new FluidStack(EssenceRegistries.QUINTESSENCE_FLUID.get(), 1000),
                IFluidHandler.FluidAction.EXECUTE), 1000, "the Skyroot bucket filled");
        helper.assertTrue(empty.getContainer().is(EssenceRegistries.SKYROOT_QUINTESSENCE_BUCKET.get()),
                "filled into " + empty.getContainer());
        // it boils away outside the Aether as well
        BlockPos dry = helper.absolutePos(new BlockPos(14, 3, 30));
        ItemStack bucket = new ItemStack(EssenceRegistries.SKYROOT_QUINTESSENCE_BUCKET.get());
        helper.assertTrue(((BucketItem) bucket.getItem()).emptyContents(null, level, dry, null, bucket),
                "the Skyroot bucket didn't empty");
        helper.assertBlockNotPresent(EssenceRegistries.LIQUID_QUINTESSENCE.get(), new BlockPos(14, 3, 30));
        // four phials fill a Skyroot bucket too, giving back the bottles; crafting with it gives the bucket back
        List<ItemStack> grid = new ArrayList<>(List.of(new ItemStack(AetherItems.SKYROOT_BUCKET.get()),
                phial(), phial(), phial(), phial(), ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY));
        CraftingInput input = CraftingInput.of(3, 3, grid);
        Optional<RecipeHolder<CraftingRecipe>> recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING,
                input, level);
        helper.assertTrue(recipe.isPresent() && recipe.get().value().assemble(input, level.registryAccess())
                .is(EssenceRegistries.SKYROOT_QUINTESSENCE_BUCKET.get()), "no Skyroot bucket from four phials");
        int bottles = 0;
        for (ItemStack left : recipe.get().value().getRemainingItems(input)) {
            bottles += left.is(Items.GLASS_BOTTLE) ? left.getCount() : 0;
        }
        helper.assertValueEqual(bottles, 4, "the bottles given back");
        helper.assertTrue(EssenceRegistries.SKYROOT_QUINTESSENCE_BUCKET.get()
                .getCraftingRemainingItem(new ItemStack(EssenceRegistries.SKYROOT_QUINTESSENCE_BUCKET.get()))
                .is(AetherItems.SKYROOT_BUCKET.get()), "crafting doesn't give the Skyroot bucket back");
        // and the plinth fills one, at four phials' worth
        helper.setBlock(new BlockPos(20, 2, 30), EssenceRegistries.ESSENCE_PLINTH.get());
        EssencePlinthBlockEntity plinth = (EssencePlinthBlockEntity) helper.getBlockEntity(new BlockPos(20, 2, 30));
        plinth.insert(new ItemStack(AetherItems.SKYROOT_BUCKET.get()), false);
        plinth.feed(399_999, EssenceKind.CHANNEL);
        helper.assertTrue(plinth.output().isEmpty(), "the Skyroot bucket filled short of its cost");
        plinth.feed(1, EssenceKind.CHANNEL);
        helper.assertTrue(plinth.output().is(EssenceRegistries.SKYROOT_QUINTESSENCE_BUCKET.get()),
                "the plinth's output: " + plinth.output());
        helper.succeed();
    }

    /** Quintessence (a source, or flowing) set at {@code pos} over {@code below}, with water beside it, makes {@code made}. */
    private static void coalesce(GameTestHelper helper, BlockPos pos, Block below, boolean source, Block made) {
        helper.setBlock(pos.below(), below);
        helper.setBlock(pos.east(), Blocks.WATER);
        BlockState fluid = EssenceRegistries.LIQUID_QUINTESSENCE.get().defaultBlockState()
                .setValue(LiquidBlock.LEVEL, source ? 0 : 2);
        helper.setBlock(pos, fluid);
        helper.assertBlockPresent(made, pos);
    }

    private static ItemStack phial() {
        return new ItemStack(EssenceRegistries.QUINTESSENCE_PHIAL.get());
    }

    private QuintessenceTests() {
    }
}
