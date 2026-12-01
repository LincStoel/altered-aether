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
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.ingredient.ICraftingGridHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.extensions.vanilla.crafting.ICraftingCategoryExtension;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IVanillaCategoryExtensionRegistration;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.ArrayList;
import java.util.List;

/**
 * JEI can't show {@link QuintessenceFillRecipe}, a special recipe for any container, so this lists it as one crafting
 * page: four phials and an empty container, cycling through every item whose fluid handler, empty, fills with a bucket
 * of quintessence, its output turning with it. (It was a page per container, dozens in a big pack.)
 */
final class QuintessenceFillJei {
    /** The page's own recipe class, so only it is drawn by {@link #EXTENSION}, never the datapack's special recipe. */
    static final class Display extends QuintessenceFillRecipe {
        Display() {
            super(CraftingBookCategory.MISC);
        }
    }

    /** Each container that takes a bucket of quintessence, and itself filled; worked out once per recipe load. */
    private static List<ItemStack> empties = List.of(), filled = List.of();

    private static final ICraftingCategoryExtension<Display> EXTENSION = new ICraftingCategoryExtension<>() {
        @Override
        public void setRecipe(RecipeHolder<Display> recipe, IRecipeLayoutBuilder builder, ICraftingGridHelper grid,
                              IFocusGroup focuses) {
            List<List<ItemStack>> inputs = new ArrayList<>();
            inputs.add(empties);
            for (int i = 0; i < QuintessenceFillRecipe.PHIALS; i++) {
                inputs.add(List.of(new ItemStack(EssenceRegistries.QUINTESSENCE_PHIAL.get())));
            }
            List<IRecipeSlotBuilder> slots = grid.createAndSetInputs(builder, inputs, 0, 0);
            IRecipeSlotBuilder output = grid.createAndSetOutputs(builder, filled);
            // the container and what it becomes turn together
            builder.createFocusLink(slots.getFirst(), output);
        }
    };

    static void registerExtension(IVanillaCategoryExtensionRegistration registration) {
        registration.getCraftingCategory().addExtension(Display.class, EXTENSION);
    }

    static void registerRecipes(IRecipeRegistration registration) {
        List<ItemStack> from = new ArrayList<>(), to = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack empty;
            ItemStack full;
            try {
                empty = new ItemStack(item);
                full = QuintessenceFillRecipe.fill(empty);
            } catch (RuntimeException e) {
                // another mod's container that won't be asked out of context: leave it off the page
                continue;
            }
            if (!full.isEmpty()) {
                from.add(empty);
                to.add(full);
            }
        }
        empties = List.copyOf(from);
        filled = List.copyOf(to);
        if (!from.isEmpty()) {
            registration.addRecipes(RecipeTypes.CRAFTING,
                    List.of(new RecipeHolder<>(AlteredAether.id("jei/quintessence_fill"), new Display())));
        }
    }

    private QuintessenceFillJei() {
    }
}
