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
package com.linc.alteredaether.data;

import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.GravititeReworkPack;
import com.linc.alteredaether.TallAetherPack;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.PackOutput;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.data.event.GatherDataEvent;

/** Registers every data provider. Run with {@code gradlew runData}. */
@EventBusSubscriber(modid = AlteredAether.MOD_ID)
public final class AADataGen {
    @SubscribeEvent
    public static void gather(GatherDataEvent event) {
        DataGenerator generator = event.getGenerator();
        PackOutput output = generator.getPackOutput();
        generator.addProvider(event.includeServer(), new AABiomeModifierProvider(output));
        generator.addProvider(event.includeServer(), new AABlockProvider(output));
        generator.addProvider(event.includeServer(), new AAStoneProvider(output));
        generator.addProvider(event.includeServer(), new AALootProvider(output));
        generator.addProvider(event.includeServer(), new AAAdvancementProvider(output));
        generator.addProvider(event.includeServer(), new AABiomeProvider(output));
        generator.addProvider(event.includeServer(), new AADecorationProvider(output));
        generator.addProvider(event.includeServer(), new AAOptionalDecorationProvider(output));
        generator.addProvider(event.includeServer(), new AACompatProvider(output));
        generator.addProvider(event.includeServer(), new AAFeatureProvider(output));
        generator.addProvider(event.includeServer(), new AATagProvider(output));
        generator.addProvider(event.includeServer(), new AAGolemProvider(output));
        generator.addProvider(event.includeServer(), new AAElectricProvider(output));
        generator.addProvider(event.includeServer(), new AAEssenceProvider(output));
        generator.addProvider(event.includeServer(), new AASolarProvider(output));
        generator.addProvider(event.includeServer(), new AASailProvider(output));
        generator.addProvider(event.includeServer(), new AABoulderProvider(output));
        generator.addProvider(event.includeServer(), new AASurfaceRuleProvider(output));
        generator.addProvider(event.includeServer(), new AAGravititeProvider(
                new PackOutput(output.getOutputFolder().resolve(GravititeReworkPack.PATH))));
        generator.addProvider(event.includeServer(),
                new AATerrainProvider(output, AATerrainProvider.HeightMode.STOCK));
        generator.addProvider(event.includeServer(), new AATerrainProvider(
                new PackOutput(output.getOutputFolder().resolve(TallAetherPack.PATH)),
                AATerrainProvider.HeightMode.TALL));
    }

    private AADataGen() {
    }
}
