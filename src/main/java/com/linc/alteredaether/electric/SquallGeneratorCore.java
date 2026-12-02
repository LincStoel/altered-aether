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
package com.linc.alteredaether.electric;

import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.config.AACommonConfig;
import com.linc.alteredaether.entity.Squall;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.ExtraCodecs;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * What a Squall Generator does, shared by its plain block entity and the one it has with Create (which adds holding
 * items on a belt or depot under it; see compat/CreateElectric).
 *
 * <p>It runs on aerclouds, each burning for the ticks the {@link #FUEL} data map gives it (a cold aercloud hardly at
 * all, a blue one half as long as a lump of coal in a furnace, a golden one six times that), or else on FE,
 * {@code generator_fe_cost} a tick, taken in on any side but its front and back. Like a
 * blaze burner, once lit it burns whether or not anything uses it, and it holds no stack of fuel: it takes aerclouds
 * (and superheating ones, by the {@link #SUPERHEAT} data map) one at a time, straight into its fire, while what is
 * burning is under {@link #MAX_BURN} ticks,
 * so a hopper or funnel can't load more into it than that. While running it
 * <ul>
 * <li>counts as heated for a Create basin above it, or superheated while a sterling aercloud fed to it lasts;</li>
 * <li>every {@code generator_zap_interval} ticks shocks what it faces, {@link #REACH} blocks out through open space, or
 * as far as {@link #ROD_REACH} to a lightning rod in line with it, which the arc then makes for: the block it ends on,
 * if oxidised copper, loses a stage (as a lightning rod does), mobs along the way are hurt and thrown back
 * ({@link Zaps}), dropped items there flash blast ({@link FlashBlasting}), a rod it reaches is powered as if struck,
 * and the block in front gets a short redstone pulse. If that rod is on top of an Aether Jar, the shock charges the jar
 * with {@code generator_charge_efficiency} of the FE the generator burnt since its last shock (burning aerclouds
 * counted at {@code generator_fe_cost} a tick, as if it ran on FE).</li>
 * </ul>
 */
public final class SquallGeneratorCore {
    /** Ticks an item burns in the generator. */
    public static final DataMapType<Item, Integer> FUEL = DataMapType.builder(AlteredAether.id("squall_generator_fuel"),
            Registries.ITEM, ExtraCodecs.POSITIVE_INT).synced(ExtraCodecs.POSITIVE_INT, false).build();
    /** Ticks an item keeps the generator superheated. */
    public static final DataMapType<Item, Integer> SUPERHEAT = DataMapType.builder(
            AlteredAether.id("superheats_squall_generator"), Registries.ITEM, ExtraCodecs.POSITIVE_INT)
            .synced(ExtraCodecs.POSITIVE_INT, false).build();
    /** What a superheater from an older save, no longer in {@link #SUPERHEAT}, is worth: a Create blaze cake. */
    private static final int LEGACY_SUPERHEAT = 3_200;
    public static final int FUEL_SLOT = 0, SUPERHEAT_SLOT = 1;
    /** How long the redstone pulse of a shock lasts. */
    private static final int PULSE_TICKS = 2;
    /** Ticks of running the FE buffer holds. */
    private static final int BUFFER_TICKS = 100;
    /** How far a shock reaches through open space. */
    public static final int REACH = 2;
    /** How far it reaches to a lightning rod in line with the generator's face. */
    public static final int ROD_REACH = 8;
    /** The most burn time (and superheat) it takes on, as a blaze burner's heat capacity. */
    public static final int MAX_BURN = 10_000;

    private final BlockEntity owner;
    private int burnTime, burnTotal, superheat, zapTimer, pulse, energy;
    /**
     * Fuel and clouds a generator held before it fed them one at a time, from older saves: they burn first, and can be
     * taken out, but nothing more is put here.
     */
    private final ItemStackHandler items = new ItemStackHandler(2) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == FUEL_SLOT ? isFuel(stack) : isSuperheater(stack);
        }

        @Override
        protected void onContentsChanged(int slot) {
            owner.setChanged();
        }
    };
    /** What hoppers, funnels and the like see: anything put in goes straight into the fire, one at a time. */
    private final IItemHandler intake = new IItemHandler() {
        @Override
        public int getSlots() {
            return items.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return items.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return take(stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return items.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return isFuel(stack) || isSuperheater(stack);
        }
    };
    private final IEnergyStorage energyPort = new IEnergyStorage() {
        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            int accepted = Math.max(0, Math.min(toReceive, bufferSize() - energy));
            if (!simulate && accepted > 0) {
                energy += accepted;
                owner.setChanged();
            }
            return accepted;
        }

        @Override
        public int extractEnergy(int toExtract, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return energy;
        }

        @Override
        public int getMaxEnergyStored() {
            return bufferSize();
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    };

    public SquallGeneratorCore(BlockEntity owner) {
        this.owner = owner;
    }

    public static boolean isFuel(ItemStack stack) {
        return fuelTicks(stack) > 0;
    }

    public static boolean isSuperheater(ItemStack stack) {
        return superheatTicks(stack) > 0;
    }

    /** Ticks one of {@code stack} burns for; 0 if it isn't fuel. */
    public static int fuelTicks(ItemStack stack) {
        Integer ticks = stack.isEmpty() ? null : stack.getItemHolder().getData(FUEL);
        return ticks == null ? 0 : ticks;
    }

    /** Ticks one of {@code stack} keeps the generator superheated; 0 if it doesn't. */
    public static int superheatTicks(ItemStack stack) {
        Integer ticks = stack.isEmpty() ? null : stack.getItemHolder().getData(SUPERHEAT);
        return ticks == null ? 0 : ticks;
    }

    private static int bufferSize() {
        return Math.max(1, AACommonConfig.GENERATOR_FE_COST.get() * BUFFER_TICKS);
    }

    /** Its item face: takes fuel and clouds one at a time into the fire, and gives back any an older save held. */
    public IItemHandler items() {
        return intake;
    }

    /** Its energy face on {@code side}: every side but the front, where it shocks. */
    @Nullable
    public IEnergyStorage energy(@Nullable Direction side, Direction facing) {
        return side == facing ? null : energyPort;
    }

    public int burnTime() {
        return burnTime;
    }

    public int superheat() {
        return superheat;
    }

    public int storedEnergy() {
        return energy;
    }

    /** Feeds one of {@code stack} into the fire, as if from a hopper or by hand; returns what is left. */
    public ItemStack insert(ItemStack stack) {
        return take(stack, false);
    }

    /**
     * Burns one item of {@code stack} at once if there is room for it under {@link #MAX_BURN}: fuel adds its burn
     * time, a superheater a spell of superheat. Returns the rest of the stack, or all of it if there is no room.
     */
    private ItemStack take(ItemStack stack, boolean simulate) {
        if (stack.isEmpty()) {
            return stack;
        }
        if (isFuel(stack)) {
            int time = fuelTicks(stack);
            if (burnTime + time > MAX_BURN) {
                return stack;
            }
            if (!simulate) {
                burnTime += time;
                burnTotal = Math.max(burnTotal, burnTime);
                owner.setChanged();
            }
        } else if (isSuperheater(stack)) {
            int time = superheatTicks(stack);
            if (superheat + time > Math.max(MAX_BURN, time)) {
                return stack;
            }
            if (!simulate) {
                superheat += time;
                owner.setChanged();
            }
        } else {
            return stack;
        }
        return stack.copyWithCount(stack.getCount() - 1);
    }

    public void tick(ServerLevel level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(SquallGeneratorBlock.FACING);
        boolean running = burn();
        if (running) {
            if (superheat > 0) {
                superheat--;
            }
            if (superheat <= 0) {
                ItemStack cloud = items.extractItem(SUPERHEAT_SLOT, 1, false);
                if (!cloud.isEmpty()) {
                    int time = superheatTicks(cloud);
                    superheat = time > 0 ? time : LEGACY_SUPERHEAT;
                }
            }
            if (++zapTimer >= AACommonConfig.GENERATOR_ZAP_INTERVAL.get()) {
                zapTimer = 0;
                zap(level, pos, facing);
                state = level.getBlockState(pos);
            }
            // saved, but nothing reads a comparator off it: skip setChanged's neighbour updates every tick
            if (owner.getLevel() != null) {
                owner.getLevel().blockEntityChanged(owner.getBlockPos());
            }
        } else {
            zapTimer = 0;
        }
        if (pulse > 0 && --pulse == 0) {
            state = SquallGeneratorBlock.setPowered(level, pos, level.getBlockState(pos), false);
        }
        SquallGeneratorBlock.Heat heat = !running ? SquallGeneratorBlock.Heat.NONE
                : superheat > 0 ? SquallGeneratorBlock.Heat.SUPERHEATED : SquallGeneratorBlock.Heat.HEATED;
        if (state.hasProperty(SquallGeneratorBlock.LIT)
                && (state.getValue(SquallGeneratorBlock.LIT) != running || state.getValue(SquallGeneratorBlock.HEAT) != heat)) {
            level.setBlock(pos, state.setValue(SquallGeneratorBlock.LIT, running).setValue(SquallGeneratorBlock.HEAT, heat),
                    Block.UPDATE_ALL);
        }
    }

    /**
     * Spends a tick of fuel, lighting what an older save held or drawing FE if need be; false if there is none. Fuel
     * from before aerclouds (ambrosium) still burns for its furnace time.
     */
    private boolean burn() {
        if (burnTime > 0) {
            burnTime--;
            return true;
        }
        ItemStack fuel = items.getStackInSlot(FUEL_SLOT);
        int time = fuel.isEmpty() ? 0 : fuelTicks(fuel) > 0 ? fuelTicks(fuel) : fuel.getBurnTime(RecipeType.SMELTING);
        if (time > 0) {
            items.extractItem(FUEL_SLOT, 1, false);
            burnTotal = time;
            burnTime = time - 1;
            return true;
        }
        int cost = AACommonConfig.GENERATOR_FE_COST.get();
        if (energy >= cost) {
            energy -= cost;
            return true;
        }
        return false;
    }

    /** One shock out along the way the generator faces. */
    private void zap(ServerLevel level, BlockPos pos, Direction facing) {
        Vec3 from = Vec3.atCenterOf(pos);
        BlockPos rod = rodInReach(level, pos, facing);
        int reach = rod != null ? pos.distManhattan(rod) : REACH;
        // the arc runs through open space and ends on the first block in its way (or the rod)
        BlockPos end = pos;
        for (int i = 1; i <= reach; i++) {
            end = pos.relative(facing, i);
            if (rod == null && !open(level, end)) {
                break;
            }
        }
        Optional<BlockState> scraped = WeatheringCopper.getPrevious(level.getBlockState(end));
        if (scraped.isPresent()) {
            level.setBlockAndUpdate(end, scraped.get());
            // the spark a struck rod gives the copper round it
            level.levelEvent(LevelEvent.PARTICLES_ELECTRIC_SPARK, end, -1);
        }
        if (rod != null && level.getBlockState(rod).getBlock() instanceof LightningRodBlock struck) {
            struck.onLightningStrike(level.getBlockState(rod), level, rod);
            BlockPos jarPos = AetherJarBlock.jarUnder(level, rod);
            if (jarPos != null && level.getBlockEntity(jarPos) instanceof AetherJarBlockEntity jar) {
                jar.charge(chargePerShock());
            }
        }
        AABB space = new AABB(pos.relative(facing)).minmax(new AABB(end));
        float damage = AACommonConfig.ZAP_DAMAGE.get().floatValue();
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, space, e -> !(e instanceof Squall))) {
            Zaps.zap(level, entity, from, damage);
        }
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, space)) {
            flash(level, item);
        }
        pulse = PULSE_TICKS;
        SquallGeneratorBlock.setPowered(level, pos, level.getBlockState(pos), true);
        arc(level, from, rod != null ? Vec3.atCenterOf(rod) : Vec3.atCenterOf(end));
    }

    /** FE one shock puts into a jar: what the generator burnt over a shock's interval, less the loss. */
    public static int chargePerShock() {
        return (int) Math.round(AACommonConfig.GENERATOR_ZAP_INTERVAL.get() * AACommonConfig.GENERATOR_FE_COST.get()
                * AACommonConfig.GENERATOR_CHARGE_EFFICIENCY.get());
    }

    /** A lightning rod within {@link #ROD_REACH} straight out from the face, with open space up to it; else null. */
    @Nullable
    private static BlockPos rodInReach(ServerLevel level, BlockPos pos, Direction facing) {
        for (int i = 1; i <= ROD_REACH; i++) {
            BlockPos at = pos.relative(facing, i);
            if (level.getBlockState(at).is(Blocks.LIGHTNING_ROD)) {
                return at;
            }
            if (!open(level, at)) {
                return null;
            }
        }
        return null;
    }

    /** Whether a shock passes through {@code at}: nothing solid there to stop it. */
    private static boolean open(ServerLevel level, BlockPos at) {
        return level.isLoaded(at) && level.getBlockState(at).getCollisionShape(level, at).isEmpty();
    }

    /** Flash blasts a dropped item where it lies. */
    private static void flash(ServerLevel level, ItemEntity item) {
        List<ItemStack> out = FlashBlasting.process(level, item.getItem());
        if (out == null) {
            return;
        }
        Vec3 at = item.position();
        item.discard();
        for (ItemStack stack : out) {
            ItemEntity made = new ItemEntity(level, at.x, at.y, at.z, stack, 0, 0, 0);
            made.setDefaultPickUpDelay();
            level.addFreshEntity(made);
        }
        level.sendParticles(ParticleTypes.FLASH, at.x, at.y + 0.2, at.z, 1, 0, 0, 0, 0);
    }

    /** Flash blasts {@code stack} held on a belt or depot, for Create; null if nothing comes of it. */
    @Nullable
    public List<ItemStack> flash(ServerLevel level, ItemStack stack, Vec3 at) {
        List<ItemStack> out = FlashBlasting.process(level, stack);
        if (out != null) {
            level.sendParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0, 0, 0, 0);
            arc(level, Vec3.atCenterOf(owner.getBlockPos()), at);
        }
        return out;
    }

    /** Sparks along the line from {@code from} to {@code to} (one packet, drawn by each client), and a crackle. */
    public static void arc(ServerLevel level, Vec3 from, Vec3 to) {
        ArcPayload.send(level, from, to);
        level.playSound(null, to.x, to.y, to.z, SoundEvents.COPPER_BULB_TURN_ON, SoundSource.BLOCKS, 0.5F,
                1.7F + level.random.nextFloat() * 0.3F);
    }

    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("items", items.serializeNBT(registries));
        tag.putInt("burn", burnTime);
        tag.putInt("burn_total", burnTotal);
        tag.putInt("superheat", superheat);
        tag.putInt("energy", energy);
        tag.putInt("zap", zapTimer);
    }

    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        items.deserializeNBT(registries, tag.getCompound("items"));
        burnTime = tag.getInt("burn");
        burnTotal = tag.getInt("burn_total");
        superheat = tag.getInt("superheat");
        energy = Math.min(tag.getInt("energy"), bufferSize());
        zapTimer = tag.getInt("zap");
    }
}
