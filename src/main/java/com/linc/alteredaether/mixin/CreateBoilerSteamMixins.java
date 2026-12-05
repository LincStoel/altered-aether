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
package com.linc.alteredaether.mixin;

import com.linc.alteredaether.compat.create.solar.SteamBoiler;
import com.linc.alteredaether.compat.create.solar.SteamFluidType;
import com.simibubi.create.content.fluids.tank.BoilerData;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Create boilers take steam straight from a pipe (see {@link SteamBoiler}): the boiler's pipe handler lets steam in
 * as water, and the boiler counts it, turns its rate into heat, and gives that heat in place of the heaters under it.
 * Applied only with Create (see AAMixinPlugin); CreateSolarCheck is what notices if Create changes these methods.
 */
public final class CreateBoilerSteamMixins {
    @Mixin(value = BoilerData.class, remap = false)
    public abstract static class Data implements SteamBoiler {
        @Shadow
        public boolean needsHeatLevelUpdate;
        @Shadow
        public boolean passiveHeat;
        @Shadow
        public int activeHeat;

        @Unique
        private int altered_aether$gatheredSteam;
        @Unique
        private final float[] altered_aether$steamOverTime = new float[SteamBoiler.SAMPLES];
        @Unique
        private int altered_aether$steamIndex;
        @Unique
        private int altered_aether$steamHeat;

        @Override
        public void altered_aether$takeSteam(int amount) {
            altered_aether$gatheredSteam += amount;
        }

        @Override
        public int altered_aether$steamHeat() {
            return altered_aether$steamHeat;
        }

        /** Takes a steam sample as Create takes its water sample, and asks for a new heat level if it changed. */
        @Inject(method = "tick", at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD,
                target = "Lcom/simibubi/create/content/fluids/tank/BoilerData;gatheredSupply:I"))
        private void altered_aether$sampleSteam(FluidTankBlockEntity tank, CallbackInfo ci) {
            float[] samples = altered_aether$steamOverTime;
            samples[altered_aether$steamIndex] = altered_aether$gatheredSteam / (float) SteamBoiler.SAMPLE_TICKS;
            altered_aether$steamIndex = (altered_aether$steamIndex + 1) % samples.length;
            altered_aether$gatheredSteam = 0;
            float sum = 0;
            for (float sample : samples) {
                sum += sample;
            }
            int heat = SteamBoiler.heatFor(sum / samples.length);
            if (heat != altered_aether$steamHeat) {
                altered_aether$steamHeat = heat;
                needsHeatLevelUpdate = true;
            }
        }

        /** Steam's heat replaces the heaters' once Create has summed them, before it compares with the old heat. */
        @Inject(method = "updateTemperature", at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD, ordinal = 2,
                target = "Lcom/simibubi/create/content/fluids/tank/BoilerData;passiveHeat:Z", shift = At.Shift.AFTER))
        private void altered_aether$steamHeats(FluidTankBlockEntity tank, CallbackInfoReturnable<Boolean> cir) {
            if (altered_aether$steamHeat > 0) {
                activeHeat = altered_aether$steamHeat;
                passiveHeat = false;
            }
        }

        /** The steam rate is saved with the boiler, so a reloaded boiler doesn't start from nine empty samples. */
        @Inject(method = "write", at = @At("RETURN"))
        private void altered_aether$writeSteam(CallbackInfoReturnable<CompoundTag> cir) {
            float sum = 0;
            for (float sample : altered_aether$steamOverTime) {
                sum += sample;
            }
            if (sum > 0) {
                cir.getReturnValue().putFloat(STEAM_KEY, sum / altered_aether$steamOverTime.length);
            }
        }

        /** As Create refills its water samples on load, every steam sample takes the saved rate. */
        @Inject(method = "read", at = @At("TAIL"))
        private void altered_aether$readSteam(CompoundTag tag, int boilerSize, CallbackInfo ci) {
            float rate = tag.getFloat(STEAM_KEY);
            java.util.Arrays.fill(altered_aether$steamOverTime, rate);
            altered_aether$steamHeat = SteamBoiler.heatFor(rate);
        }

        @Unique
        private static final String STEAM_KEY = "AlteredAetherSteam";

        /** A boiler taken apart forgets its steam with its water. */
        @Inject(method = "clear", at = @At("TAIL"))
        private void altered_aether$clearSteam(CallbackInfo ci) {
            altered_aether$gatheredSteam = 0;
            java.util.Arrays.fill(altered_aether$steamOverTime, 0);
            altered_aether$steamIndex = 0;
            altered_aether$steamHeat = 0;
        }
    }

    @Mixin(targets = "com.simibubi.create.content.fluids.tank.BoilerData$BoilerFluidHandler", remap = false)
    public abstract static class Handler {
        @Shadow
        @Final
        BoilerData this$0;

        /** Steam is let in as water is (so it counts as water too). */
        @Inject(method = "isFluidValid", at = @At("HEAD"), cancellable = true)
        private void altered_aether$steamValid(int tank, FluidStack stack, CallbackInfoReturnable<Boolean> cir) {
            if (stack.is(SteamFluidType.STEAM)) {
                cir.setReturnValue(true);
            }
        }

        @Inject(method = "fill", at = @At("HEAD"))
        private void altered_aether$countSteam(FluidStack resource, IFluidHandler.FluidAction action,
                                                CallbackInfoReturnable<Integer> cir) {
            if (action.execute() && resource.is(SteamFluidType.STEAM)) {
                ((SteamBoiler) this$0).altered_aether$takeSteam(resource.getAmount());
            }
        }
    }

    private CreateBoilerSteamMixins() {
    }
}
