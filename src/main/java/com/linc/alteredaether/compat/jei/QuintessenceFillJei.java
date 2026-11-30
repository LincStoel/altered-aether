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
package com.linc.alteredaether.compat.jei;

import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.essence.EssenceRegistries;
import com.linc.alteredaether.essence.QuintessenceFillRecipe;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapelessRecipe;

import java.util.ArrayList;
import java.util.List;

/**
 * JEI can't show {@link QuintessenceFillRecipe}, a special recipe for any container, so this lists it as one plain
 * crafting recipe per container that takes it: every item whose fluid handler, empty, fills with a bucket of
 * quintessence.
 */
final class QuintessenceFillJei {
    static void registerRecipes(IRecipeRegistration registration) {
        List<RecipeHolder<CraftingRecipe>> recipes = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack empty;
            ItemStack filled;
            try {
                empty = new ItemStack(item);
                filled = QuintessenceFillRecipe.fill(empty);
            } catch (RuntimeException e) {
                // another mod's container that won't be asked out of context: leave it off the page
                continue;
            }
            if (filled.isEmpty()) {
                continue;
            }
            NonNullList<Ingredient> ingredients = NonNullList.create();
            ingredients.add(Ingredient.of(empty));
            for (int i = 0; i < QuintessenceFillRecipe.PHIALS; i++) {
                ingredients.add(Ingredient.of(EssenceRegistries.QUINTESSENCE_PHIAL.get()));
            }
            ResourceLocation key = BuiltInRegistries.ITEM.getKey(item);
            recipes.add(new RecipeHolder<>(AlteredAether.id("jei/quintessence_fill/" + key.getNamespace() + "/"
                    + key.getPath()), new ShapelessRecipe("", CraftingBookCategory.MISC, filled, ingredients)));
        }
        registration.addRecipes(RecipeTypes.CRAFTING, recipes);
    }

    private QuintessenceFillJei() {
    }
}
