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

import com.aetherteam.aether.effect.AetherEffects;
import com.aetherteam.aether.recipe.AetherRecipeTypes;
import com.aetherteam.aether.recipe.recipes.item.AbstractAetherCookingRecipe;
import com.aetherteam.aether.recipe.recipes.item.AltarRepairRecipe;
import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.config.AACommonConfig;
import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.api.registry.CreateRegistries;
import com.simibubi.create.content.kinetics.fan.processing.FanProcessingType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.registries.DeferredRegister;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

/**
 * Create's bulk processing through an ambrosium campfire: an encased fan blowing through a lit one enchants what it
 * carries as the Aether's altar does, by its {@code aether:enchanting} recipes. The altar's repairs, which share that
 * recipe type, stay at the altar. The campfires are {@code #altered_aether:fan_processing_catalysts/enchanting}, and
 * this outranks Create's smoking, which would otherwise claim them as campfires.
 *
 * <p>With Deep Aether, a fan blowing through its poison (the fluid, still or flowing) poisons
 * what it carries by Deep Aether's {@code deep_aether:poison_recipe}s, as dropping it in a poison pool does, with
 * whatever datapacks add or take away (our gravitite rework's ingot among them). Deep Aether's types are found by id,
 * so nothing here names its classes. Whoever walks through the poisoned air is inebriated as if swimming in it.
 *
 * <p>Loaded only when Create is: nothing outside this class names a Create type. The {@code compat.create} switch
 * turns the processing off without a restart.
 */
public final class CreateCompat {
    public static final String MOD = "create";
    public static final TagKey<Block> ENCHANTING_CATALYSTS =
            TagKey.create(Registries.BLOCK, AlteredAether.id("fan_processing_catalysts/enchanting"));
    /** Between smoking (200) and haunting (300), so it wins over smoking at a campfire. */
    private static final int PRIORITY = 250;
    /** The ambrosium's glow, for the air the fan pushes through it. */
    private static final int COLOUR = 0xF2D86B;

    public static final String DEEP_AETHER = "deep_aether";
    public static final TagKey<Block> POISONING_CATALYSTS =
            TagKey.create(Registries.BLOCK, AlteredAether.id("fan_processing_catalysts/poisoning"));
    public static final TagKey<Fluid> POISONING_FLUID_CATALYSTS =
            TagKey.create(Registries.FLUID, AlteredAether.id("fan_processing_catalysts/poisoning"));
    public static final ResourceLocation POISON_RECIPE =
            ResourceLocation.fromNamespaceAndPath(DEEP_AETHER, "poison_recipe");
    /** Above splashing (400), so poison still poisons should a pack tag it for splashing too. */
    private static final int POISONING_PRIORITY = 450;
    /** Deep Aether's poison, a dull violet. */
    private static final int POISON_COLOUR = 0x8057B4;
    /** How long Deep Aether's poison block inebriates whatever is inside it, each tick it is. */
    public static final int POISON_SWIM_TICKS = 100;
    private static final ResourceLocation POISON_BUBBLES =
            ResourceLocation.fromNamespaceAndPath(DEEP_AETHER, "poison_bubbles");

    private static final DeferredRegister<FanProcessingType> FAN_TYPES =
            DeferredRegister.create(CreateRegistries.FAN_PROCESSING_TYPE, AlteredAether.MOD_ID);

    /** A mechanical arm works an essence plinth as it does a depot. */
    private static final DeferredRegister<com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPointType>
            ARM_POINTS = DeferredRegister.create(CreateRegistries.ARM_INTERACTION_POINT_TYPE, AlteredAether.MOD_ID);

    static {
        FAN_TYPES.register("enchanting", Enchanting::new);
        FAN_TYPES.register("poisoning", Poisoning::new);
        ARM_POINTS.register("essence_plinth", com.linc.alteredaether.compat.create.PlinthArmPoint::new);
    }

    public static void register(IEventBus modBus) {
        FAN_TYPES.register(modBus);
        ARM_POINTS.register(modBus);
    }

    /** The altar's enchanting, done in the fan's air stream. */
    static final class Enchanting implements FanProcessingType {
        @Override
        public boolean isValidAt(Level level, BlockPos pos) {
            if (!AACommonConfig.compat(MOD)) {
                return false;
            }
            BlockState state = level.getBlockState(pos);
            return state.is(ENCHANTING_CATALYSTS)
                    && (!state.hasProperty(CampfireBlock.LIT) || state.getValue(CampfireBlock.LIT));
        }

        @Override
        public int getPriority() {
            return PRIORITY;
        }

        @Override
        public boolean canProcess(ItemStack stack, Level level) {
            return recipe(stack, level).isPresent();
        }

        /** The whole stack at once. */
        @Override
        public List<ItemStack> process(ItemStack stack, Level level) {
            Optional<RecipeHolder<AbstractAetherCookingRecipe>> found = recipe(stack, level);
            if (found.isEmpty()) {
                return null;
            }
            return wholeStack(found.get().value().assemble(new SingleRecipeInput(stack.copyWithCount(1)),
                    level.registryAccess()), stack.getCount());
        }

        /** The altar's enchanting recipe for the stack. Its repairs are left to the altar. */
        @SuppressWarnings("unchecked")
        private static Optional<RecipeHolder<AbstractAetherCookingRecipe>> recipe(ItemStack stack, Level level) {
            return level.getRecipeManager()
                    .getRecipeFor((RecipeType<AbstractAetherCookingRecipe>) AetherRecipeTypes.ENCHANTING.get(),
                            new SingleRecipeInput(stack), level)
                    .filter(holder -> AllRecipeTypes.CAN_BE_AUTOMATED.test(holder))
                    .filter(holder -> !(holder.value() instanceof AltarRepairRecipe));
        }

        @Override
        public void spawnProcessingParticles(Level level, Vec3 pos) {
            if (level.random.nextInt(8) == 0) {
                level.addParticle(ParticleTypes.ENCHANT, pos.x, pos.y + 0.25, pos.z, 0, 1 / 16f, 0);
            }
        }

        @Override
        public void morphAirFlow(AirFlowParticleAccess particle, RandomSource random) {
            particle.setColor(COLOUR);
            particle.setAlpha(0.5f);
            if (random.nextFloat() < 1 / 32f) {
                particle.spawnExtraParticle(ParticleTypes.ENCHANT, 0.125f);
            }
        }

        /** Ambrosium is gentle: the air through it touches no one. */
        @Override
        public void affectEntity(Entity entity, Level level) {
        }
    }

    /** Deep Aether's poisoning, done in the fan's air stream. */
    static final class Poisoning implements FanProcessingType {
        @Override
        public boolean isValidAt(Level level, BlockPos pos) {
            if (!DEEP_AETHER_LOADED || !AACommonConfig.compat(MOD) || !AACommonConfig.compat(DEEP_AETHER)) {
                return false;
            }
            return level.getFluidState(pos).is(POISONING_FLUID_CATALYSTS)
                    || level.getBlockState(pos).is(POISONING_CATALYSTS);
        }

        @Override
        public int getPriority() {
            return POISONING_PRIORITY;
        }

        @Override
        public boolean canProcess(ItemStack stack, Level level) {
            return poisonRecipe(stack, level).isPresent();
        }

        /** The whole stack at once. */
        @Override
        public List<ItemStack> process(ItemStack stack, Level level) {
            Optional<RecipeHolder<?>> found = poisonRecipe(stack, level);
            if (found.isEmpty()) {
                return null;
            }
            return wholeStack(found.get().value().getResultItem(level.registryAccess()), stack.getCount());
        }

        @Override
        public void spawnProcessingParticles(Level level, Vec3 pos) {
            ParticleOptions bubbles = bubbles();
            if (bubbles != null && level.random.nextInt(8) == 0) {
                level.addParticle(bubbles, pos.x + (level.random.nextFloat() - .5f) * .5f, pos.y + .5f,
                        pos.z + (level.random.nextFloat() - .5f) * .5f, 0, 1 / 16f, 0);
            }
        }

        @Override
        public void morphAirFlow(AirFlowParticleAccess particle, RandomSource random) {
            particle.setColor(POISON_COLOUR);
            particle.setAlpha(1f);
            ParticleOptions bubbles = bubbles();
            if (bubbles != null && random.nextFloat() < 1 / 32f) {
                particle.spawnExtraParticle(bubbles, 0.125f);
            }
        }

        /**
         * Whoever walks through the poisoned air is touched as if swimming in the poison: Deep Aether's poison block
         * inebriates what is inside it for 100 ticks, hidden particles, armor stands spared, with a hiss now and then.
         * The effect is the server's to give; the hiss plays on both sides, as the block's does, so a player in the
         * stream hears it.
         */
        @Override
        public void affectEntity(Entity entity, Level level) {
            if (!(entity instanceof LivingEntity living) || living instanceof ArmorStand) {
                return;
            }
            if (!level.isClientSide) {
                living.addEffect(new MobEffectInstance(AetherEffects.INEBRIATION, POISON_SWIM_TICKS, 0, false, false));
            }
            if (level.random.nextInt(25) == 0) {
                level.playSound(entity, entity.blockPosition(), SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS,
                        0.2f + level.random.nextFloat() * 0.2f, 0.9f + level.random.nextFloat() * 0.15f);
            }
        }

        /** Deep Aether's poison bubbles, a plain particle; looked up once the registries are frozen. */
        @Nullable
        private static ParticleOptions bubbles() {
            if (bubbles == null) {
                ParticleOptions found = BuiltInRegistries.PARTICLE_TYPE.get(POISON_BUBBLES) instanceof SimpleParticleType type
                        ? type : null;
                bubbles = Optional.ofNullable(found);
            }
            return bubbles.orElse(null);
        }

        @Nullable
        @SuppressWarnings("OptionalUsedAsFieldOrParameterType")
        private static Optional<ParticleOptions> bubbles;
    }

    /** Whether Deep Aether is installed; settled before any fan runs. */
    private static final boolean DEEP_AETHER_LOADED = ModList.get().isLoaded(DEEP_AETHER);

    /**
     * The poison recipes by the items their first ingredient lists, for a recipe manager (the server's, the client's):
     * a fan asks about every item in its stream every tick, and walking every recipe each time added up. Built on first
     * use, and again for a new manager (each /reload makes one).
     */
    private static final Map<RecipeManager, Map<Item, List<RecipeHolder<?>>>> POISON_INDEX =
            Collections.synchronizedMap(new WeakHashMap<>());

    /**
     * Deep Aether's poison recipe for the stack: the first whose ingredient takes it. Deep Aether's own pools match
     * only an ingredient's first item; this takes any of them.
     */
    public static Optional<RecipeHolder<?>> poisonRecipe(ItemStack stack, Level level) {
        if (stack.isEmpty()) {
            return Optional.empty();
        }
        List<RecipeHolder<?>> candidates = poisonIndex(level).get(stack.getItem());
        if (candidates == null) {
            return Optional.empty();
        }
        for (RecipeHolder<?> holder : candidates) {
            // the index goes by item; the ingredient still has the last word (components, say)
            if (holder.value().getIngredients().getFirst().test(stack)
                    && !holder.value().getResultItem(level.registryAccess()).isEmpty()) {
                return Optional.of(holder);
            }
        }
        return Optional.empty();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Map<Item, List<RecipeHolder<?>>> poisonIndex(Level level) {
        RecipeManager manager = level.getRecipeManager();
        Map<Item, List<RecipeHolder<?>>> index = POISON_INDEX.get(manager);
        if (index != null) {
            return index;
        }
        index = new HashMap<>();
        Optional<RecipeType<?>> type = BuiltInRegistries.RECIPE_TYPE.getOptional(POISON_RECIPE);
        if (type.isPresent()) {
            List<RecipeHolder<?>> all = (List) manager.getAllRecipesFor((RecipeType) type.get());
            for (RecipeHolder<?> holder : all) {
                List<Ingredient> ingredients = holder.value().getIngredients();
                if (ingredients.isEmpty() || !AllRecipeTypes.CAN_BE_AUTOMATED.test(holder)) {
                    continue;
                }
                for (ItemStack option : ingredients.getFirst().getItems()) {
                    List<RecipeHolder<?>> list = index.computeIfAbsent(option.getItem(), item -> new ArrayList<>(1));
                    if (!list.contains(holder)) {
                        list.add(holder);
                    }
                }
            }
        }
        POISON_INDEX.put(manager, index);
        return index;
    }

    /** As many of the recipe's result as {@code count} inputs make, in full stacks. */
    private static List<ItemStack> wholeStack(ItemStack result, int count) {
        List<ItemStack> out = new ArrayList<>();
        if (result.isEmpty()) {
            return out;
        }
        int total = result.getCount() * count;
        while (total > 0) {
            int n = Math.min(total, result.getMaxStackSize());
            out.add(result.copyWithCount(n));
            total -= n;
        }
        return out;
    }

    private CreateCompat() {
    }
}
