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
import com.linc.alteredaether.config.AAServerConfig;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.registration.IVanillaCategoryExtensionRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import com.linc.alteredaether.registry.AARegistries;
import net.minecraft.ChatFormatting;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * JEI pages for what this mod adds to other mods' machines: so far Create's bulk enchanting through an ambrosium
 * campfire ({@link FanEnchantingCategory}) and, with Deep Aether, bulk poisoning through its poison
 * ({@link FanPoisoningCategory}). Nothing here names a Create type, so the plugin loads without Create. Also
 * the gravitite golem's guide, on its pebble and spawn egg, how a pebble is bought ({@link GolemPebbleCategory}), and
 * the Golem Chest Network screen's search, lookups and "+" ({@link GolemNetworkJei}), and the Squall Generator's flash
 * blasting ({@link FlashBlastingCategory}).
 */
@JeiPlugin
public final class AAJeiPlugin implements IModPlugin {
    private static final String GOLEM = "jei." + AlteredAether.MOD_ID + ".golem.guide.";
    private static final String TABLET = "jei." + AlteredAether.MOD_ID + ".golem_tablet.guide.";
    @Nullable
    private IRecipeCategory<?> fanEnchanting;
    @Nullable
    private IRecipeCategory<?> fanPoisoning;

    @Override
    public ResourceLocation getPluginUid() {
        return AlteredAether.id("jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        GolemPebbleCategory.register(registration);
        FlashBlastingCategory.register(registration);
        EssenceInfusionCategory.register(registration);
        fanEnchanting = null;
        if (ModList.get().isLoaded(CreateCompat.MOD)) {
            fanEnchanting = FanEnchantingCategory.create();
            registration.addRecipeCategories(fanEnchanting);
        }
        fanPoisoning = null;
        if (ModList.get().isLoaded(CreateCompat.MOD) && ModList.get().isLoaded(CreateCompat.DEEP_AETHER)) {
            fanPoisoning = FanPoisoningCategory.create();
            registration.addRecipeCategories(fanPoisoning);
        }
    }

    @Override
    public void registerVanillaCategoryExtensions(IVanillaCategoryExtensionRegistration registration) {
        QuintessenceFillJei.registerExtension(registration);
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        if (fanEnchanting != null) {
            FanEnchantingCategory.registerRecipes(fanEnchanting, registration);
        }
        if (fanPoisoning != null) {
            FanPoisoningCategory.registerRecipes(fanPoisoning, registration);
        }
        GolemPebbleCategory.registerRecipes(registration);
        FlashBlastingCategory.registerRecipes(registration);
        EssenceInfusionCategory.registerRecipes(registration);
        QuintessenceFillJei.registerRecipes(registration);
        // the gravitite golem guide, on its pebble and spawn egg, and the golem tablet's: a page of JEI's to each topic
        List<ItemStack> golem = List.of(new ItemStack(AARegistries.STORAGE_PEBBLE.get()),
                new ItemStack(AARegistries.GRAVITITE_GOLEM_SPAWN_EGG.get()));
        page(registration, golem, GOLEM, "start", "build", "deep_aether?build.squash", "link", "link_all", "sort");
        page(registration, golem, GOLEM, "controls", "hand", "sneak_hand", "send", "dye", "heal", "trade");
        page(registration, golem, GOLEM, "modes", "compact", "tidy", "chests", "spare", "equipment", "leftovers");
        page(registration, golem, GOLEM, "reserve", "frame", "supplementaries?shelf", "create?placard", "create?filter");
        page(registration, golem, GOLEM, "find", "open", "glow", "recipe", "jade?jade", "tablet");
        page(registration, golem, GOLEM, "network", "team", "redstone", "comparator", "hit");
        page(registration, golem, GOLEM, "storage", "hoppers", "create?depots", "drawers", "quark?crates", "create?funnels",
                "blocked");
        List<ItemStack> tablet = List.of(new ItemStack(AARegistries.GOLEM_TABLET_ITEM.get()));
        page(registration, tablet, TABLET, "start", "what", "link", "open", "comparator");
        page(registration, tablet, TABLET, "cards", "drag", "click", "ctrl_click", "hover", "undo");
        page(registration, tablet, TABLET, "order", "tidy", "compact", "chained");
    }

    /**
     * One page of a guide: its title, then for each entry a heading (if the language file has one) and what it does
     * under it. An entry written {@code mod?entry} is there only with that mod.
     */
    private static void page(IRecipeRegistration registration, List<ItemStack> items, String guide, String page,
                             String... entries) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(guide + page + ".title").withStyle(ChatFormatting.BOLD));
        for (String entry : entries) {
            int mod = entry.indexOf('?');
            if (mod >= 0 && !ModList.get().isLoaded(entry.substring(0, mod))) {
                continue;
            }
            String key = guide + page + "." + entry.substring(mod + 1);
            if (Language.getInstance().has(key + ".title")) {
                lines.add(Component.translatable(key + ".title").withStyle(ChatFormatting.DARK_PURPLE));
            }
            lines.add(Component.translatable(key, AAServerConfig.get(AAServerConfig.GOLEM_MAX_NETWORK)));
        }
        registration.addItemStackInfo(items, lines.toArray(Component[]::new));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        if (fanEnchanting != null) {
            FanEnchantingCategory.registerCatalysts(fanEnchanting, registration);
        }
        if (fanPoisoning != null) {
            FanPoisoningCategory.registerCatalysts(fanPoisoning, registration);
        }
        GolemPebbleCategory.registerCatalysts(registration);
        FlashBlastingCategory.registerCatalysts(registration);
        EssenceInfusionCategory.registerCatalysts(registration);
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        GolemNetworkJei.registerGuiHandlers(registration);
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        GolemNetworkJei.registerTransfer(registration);
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        GolemNetworkJei.runtimeAvailable(runtime);
    }

    @Override
    public void onRuntimeUnavailable() {
        GolemNetworkJei.runtimeUnavailable();
    }
}
