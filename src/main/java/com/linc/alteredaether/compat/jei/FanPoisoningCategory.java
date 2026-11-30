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
import com.linc.alteredaether.compat.CreateCompat;
import com.simibubi.create.compat.jei.category.CreateRecipeCategory;
import com.simibubi.create.compat.jei.category.ProcessingViaFanCategory;
import com.simibubi.create.compat.jei.category.animations.AnimatedKinetics;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.createmod.catnip.gui.element.GuiGameElement;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.material.Fluid;

/**
 * JEI's page for Create's bulk poisoning (see CreateCompat): Create's own fan page, with Deep Aether's poison in the air
 * stream, listing Deep Aether's poison recipes, which the fan runs. Loaded only when Create and Deep Aether are; Deep
 * Aether's types are found by id, so its recipes are listed as plain recipes.
 */
final class FanPoisoningCategory extends ProcessingViaFanCategory<Recipe<?>> {
    /** The page's name, which also names its title ({@code altered_aether.recipe.fan_poisoning}) and fan tooltip. */
    static final String NAME = "fan_poisoning";
    private static final ResourceLocation POISON = ResourceLocation.fromNamespaceAndPath(CreateCompat.DEEP_AETHER, "poison_fluid");
    private static final ResourceLocation BUCKET = ResourceLocation.fromNamespaceAndPath(CreateCompat.DEEP_AETHER, "poison_bucket");

    private FanPoisoningCategory(Info<Recipe<?>> info) {
        super(info);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static IRecipeCategory<?> create() {
        Item bucket = BuiltInRegistries.ITEM.get(BUCKET);
        return new CreateRecipeCategory.Builder<Recipe<?>>((Class) Recipe.class)
                .addTypedRecipes(() -> (RecipeType) BuiltInRegistries.RECIPE_TYPE.get(CreateCompat.POISON_RECIPE))
                .removeNonAutomation()
                .catalystStack(ProcessingViaFanCategory.getFan(NAME))
                .catalyst(() -> bucket)
                .doubleItemIcon(ProcessingViaFanCategory.getFan(NAME).get().getItem(), bucket)
                .emptyBackground(178, 72)
                .build(AlteredAether.id(NAME), FanPoisoningCategory::new);
    }

    static void registerRecipes(IRecipeCategory<?> category, IRecipeRegistration registration) {
        ((CreateRecipeCategory<?>) category).registerRecipes(registration);
    }

    static void registerCatalysts(IRecipeCategory<?> category, IRecipeCatalystRegistration registration) {
        ((CreateRecipeCategory<?>) category).registerCatalysts(registration);
    }

    /** Deep Aether's poison, drawn as Create draws water on its washing page. */
    @Override
    protected void renderAttachedBlock(GuiGraphics graphics) {
        Fluid poison = BuiltInRegistries.FLUID.get(POISON);
        GuiGameElement.of(poison)
                .scale(SCALE)
                .atLocal(0, 0, 2)
                .lighting(AnimatedKinetics.DEFAULT_LIGHTING)
                .render(graphics);
    }
}
