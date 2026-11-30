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

import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.compat.CreateCompat;
import com.linc.alteredaether.registry.AARegistries;
import com.simibubi.create.api.registry.CreateBuiltInRegistries;
import com.simibubi.create.content.kinetics.fan.processing.AllFanProcessingTypes;
import com.simibubi.create.content.kinetics.fan.processing.FanProcessingType;
import com.aetherteam.aether.effect.AetherEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import javax.annotation.Nullable;
import java.util.List;

/** The Create side of {@link CreateFanTests}; loaded only when Create is. */
final class CreateFanCheck {
    /** Null when everything holds, or what went wrong. */
    @Nullable
    static String run(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        level.setBlockAndUpdate(pos, AARegistries.AMBROSIUM_CAMPFIRE.get().defaultBlockState()
                .setValue(CampfireBlock.LIT, true));
        FanProcessingType type = FanProcessingType.getAt(level, pos);
        if (type == null || type == AllFanProcessingTypes.SMOKING) {
            return "A lit ambrosium campfire should enchant, not " + type;
        }
        level.setBlockAndUpdate(pos, AARegistries.AMBROSIUM_CAMPFIRE.get().defaultBlockState()
                .setValue(CampfireBlock.LIT, false));
        if (FanProcessingType.getAt(level, pos) == type) {
            return "An unlit ambrosium campfire shouldn't enchant";
        }

        ItemStack berries = new ItemStack(item("aether:blue_berry"), 5);
        if (!type.canProcess(berries, level)) {
            return "Blue berries should be enchantable";
        }
        List<ItemStack> out = type.process(berries, level);
        if (out == null || out.size() != 1 || !out.getFirst().is(item("aether:enchanted_berry"))
                || out.getFirst().getCount() != 5) {
            return "Five blue berries should come out as five enchanted berries, got " + out;
        }

        ItemStack pickaxe = new ItemStack(item("aether:zanite_pickaxe"));
        pickaxe.setDamageValue(100);
        if (type.canProcess(pickaxe, level)) {
            return "Repairs are the altar's alone; a damaged pickaxe shouldn't be processed";
        }
        if (type.canProcess(new ItemStack(Items.DIRT), level)) {
            return "Dirt has no altar recipe";
        }
        return null;
    }

    /**
     * Poison, still or flowing, poisons; water still splashes. Then every poison recipe loaded, Deep
     * Aether's, its compat packs' and ours, turns each of its ingredient's items into its result, a whole stack at once.
     */
    @Nullable
    static String poisoning(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        Block poison = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("deep_aether:poison"));
        level.setBlockAndUpdate(pos, poison.defaultBlockState());
        FanProcessingType type = FanProcessingType.getAt(level, pos);
        if (type == null || type != type("poisoning")) {
            return "Still poison should poison, not " + type;
        }
        level.setBlock(pos, poison.defaultBlockState().setValue(LiquidBlock.LEVEL, 3), Block.UPDATE_CLIENTS);
        if (FanProcessingType.getAt(level, pos) != type) {
            return "Flowing poison should poison too, not " + FanProcessingType.getAt(level, pos);
        }
        level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
        if (FanProcessingType.getAt(level, pos) != AllFanProcessingTypes.SPLASHING) {
            return "Water should still splash, not " + FanProcessingType.getAt(level, pos);
        }
        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());

        RecipeType<?> recipeType = BuiltInRegistries.RECIPE_TYPE.get(CreateCompat.POISON_RECIPE);
        @SuppressWarnings({"unchecked", "rawtypes"})
        List<RecipeHolder<?>> recipes = (List) level.getRecipeManager().getAllRecipesFor((RecipeType) recipeType);
        if (recipes.size() < 9) {
            return "Expected Deep Aether's poison recipes, found " + recipes.size();
        }
        for (RecipeHolder<?> recipe : recipes) {
            ItemStack result = recipe.value().getResultItem(level.registryAccess());
            for (ItemStack input : recipe.value().getIngredients().getFirst().getItems()) {
                ItemStack stack = input.copyWithCount(Math.min(3, input.getMaxStackSize()));
                if (!type.canProcess(stack, level)) {
                    return recipe.id() + ": " + stack + " should be poisoned";
                }
                List<ItemStack> out = type.process(stack, level);
                int total = out == null ? 0 : out.stream().mapToInt(ItemStack::getCount).sum();
                if (out == null || out.isEmpty() || !out.stream().allMatch(o -> ItemStack.isSameItem(o, result))
                        || total != result.getCount() * stack.getCount()) {
                    return recipe.id() + ": " + stack + " should come out as " + stack.getCount() + " x " + result
                            + ", got " + out;
                }
            }
        }

        // the gravitite rework poisons the ingot back to ore, not the block
        if (com.linc.alteredaether.compat.GravititeRework.active()) {
            List<ItemStack> ore = type.process(new ItemStack(item("altered_aether:enchanted_gravitite_ingot")), level);
            if (ore == null || ore.size() != 1 || !ore.getFirst().is(item("aether:gravitite_ore"))) {
                return "An enchanted gravitite ingot should poison back to ore, got " + ore;
            }
            if (type.canProcess(new ItemStack(item("aether:enchanted_gravitite")), level)) {
                return "The rework drops the block's poisoning; enchanted gravitite shouldn't be poisoned";
            }
        }
        if (type.canProcess(new ItemStack(Items.DIRT), level)) {
            return "Dirt has no poison recipe";
        }
        return null;
    }

    /**
     * A creative motor turns a fan blowing east through a block of poison at a pig that can't move; the pig must come
     * to carry the same inebriation a pig standing in Deep Aether's poison is given, refreshed to full as it is there.
     * Nothing is under the poison, so it falls away in a thin stream rather than spreading under the pig.
     */
    static void poisonedAir(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int y = 20;
        helper.setBlock(new BlockPos(0, y, 2), block("create:creative_motor").defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.EAST));
        helper.setBlock(new BlockPos(1, y, 2), block("create:encased_fan").defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.EAST));
        helper.setBlock(new BlockPos(2, y, 2), block("deep_aether:poison"));
        helper.setBlock(new BlockPos(3, y - 1, 2), Blocks.STONE);

        // what swimming gives: Deep Aether's own poison block, acting on a pig inside it, far from the fan
        Pig swimmer = helper.spawn(EntityType.PIG, new BlockPos(6, 10, 6));
        swimmer.setNoAi(true);
        BlockPos poisonPos = helper.absolutePos(new BlockPos(6, 10, 6));
        BlockState poison = block("deep_aether:poison").defaultBlockState();
        poison.entityInside(level, poisonPos, swimmer);
        MobEffectInstance swim = swimmer.getEffect(AetherEffects.INEBRIATION);
        swimmer.discard();
        if (swim == null) {
            helper.fail("Deep Aether's poison should inebriate a pig inside it");
            return;
        }

        Pig walker = helper.spawn(EntityType.PIG, new BlockPos(3, y, 2));
        walker.setNoAi(true);
        helper.succeedWhen(() -> {
            MobEffectInstance blown = walker.getEffect(AetherEffects.INEBRIATION);
            helper.assertTrue(level.getFluidState(walker.blockPosition()).isEmpty(), "The pig should stand in air, not poison");
            helper.assertTrue(blown != null, "The pig in the poisoned air should be inebriated");
            helper.assertTrue(blown.getAmplifier() == swim.getAmplifier() && blown.isVisible() == swim.isVisible()
                            && blown.isAmbient() == swim.isAmbient() && blown.getDuration() >= swim.getDuration() - 1,
                    "Blown poison should inebriate as swimming does (" + swim + "), got " + blown);
        });
    }

    @Nullable
    private static FanProcessingType type(String name) {
        return CreateBuiltInRegistries.FAN_PROCESSING_TYPE.get(AlteredAether.id(name));
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
    }

    private static net.minecraft.world.item.Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }

    private CreateFanCheck() {
    }
}
