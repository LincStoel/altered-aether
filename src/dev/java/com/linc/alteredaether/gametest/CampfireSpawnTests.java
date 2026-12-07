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
import com.linc.alteredaether.block.CampfireSpawn;
import com.linc.alteredaether.config.AAServerConfig;
import com.linc.alteredaether.registry.AARegistries;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Optional;
import java.util.UUID;

/**
 * The ambrosium campfire as a respawn point. The GameTest server has no Aether level, so the Aether-only rule is
 * checked as a refusal here; the respawn search itself does not care about the dimension.
 */
@GameTestHolder(AlteredAether.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CampfireSpawnTests {
    @GameTest(template = "arena")
    public static void litCampfireRespawnsBesideIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 1, 4));
        BlockState lit = AARegistries.AMBROSIUM_CAMPFIRE.get().defaultBlockState().setValue(CampfireBlock.LIT, true);
        level.setBlockAndUpdate(pos, lit);
        Optional<ServerPlayer.RespawnPosAngle> spot =
                lit.getRespawnPosition(EntityType.PLAYER, level, pos, 0);
        if (spot.isEmpty()) {
            helper.fail("a lit campfire gave no respawn spot");
            return;
        }
        Vec3 at = spot.get().position();
        if (BlockPos.containing(at).equals(pos)) {
            helper.fail("the respawn spot is inside the campfire");
            return;
        }
        if (at.distanceToSqr(Vec3.atBottomCenterOf(pos)) > 4) {
            helper.fail("the respawn spot " + at + " is not beside the campfire");
            return;
        }
        BlockState unlit = lit.setValue(CampfireBlock.LIT, false);
        level.setBlockAndUpdate(pos, unlit);
        if (unlit.getRespawnPosition(EntityType.PLAYER, level, pos, 0).isPresent()) {
            helper.fail("a put-out campfire still gave a respawn spot");
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void campfireOutsideAetherSetsNoSpawn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        if (CampfireSpawn.canSetSpawnIn(level)) {
            helper.fail("the GameTest level counts as the Aether");
            return;
        }
        BlockPos pos = helper.absolutePos(new BlockPos(4, 1, 4));
        BlockState lit = AARegistries.AMBROSIUM_CAMPFIRE.get().defaultBlockState().setValue(CampfireBlock.LIT, true);
        level.setBlockAndUpdate(pos, lit);
        ServerPlayer player = new ServerPlayer(level.getServer(), level,
                new GameProfile(UUID.randomUUID(), "campfire-sleeper"), ClientInformation.createDefault());
        lit.useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        if (pos.equals(player.getRespawnPosition())) {
            helper.fail("a campfire outside the Aether set the respawn point");
            return;
        }
        helper.succeed();
    }

    /** A vanilla campfire is a respawn point only with any_campfire_sets_respawn on, and only while lit. */
    @GameTest(template = "arena")
    public static void anyCampfireRespawnsWithTheSetting(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 1, 4));
        BlockState lit = Blocks.SOUL_CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true);
        level.setBlockAndUpdate(pos, lit);
        ServerPlayer player = new ServerPlayer(level.getServer(), level,
                new GameProfile(UUID.randomUUID(), "soul-sleeper"), ClientInformation.createDefault());
        player.setRespawnPosition(level.dimension(), pos, 0, false, false);
        if (AAServerConfig.ANY_CAMPFIRE_SETS_RESPAWN.get()) {
            helper.fail("any_campfire_sets_respawn is on by default");
            return;
        }
        if (wakesAt(player, pos)) {
            helper.fail("a soul campfire was a respawn point with the setting off");
            return;
        }
        AAServerConfig.ANY_CAMPFIRE_SETS_RESPAWN.set(true);
        try {
            if (!wakesAt(player, pos)) {
                helper.fail("a lit soul campfire was no respawn point with the setting on");
                return;
            }
            level.setBlockAndUpdate(pos, lit.setValue(CampfireBlock.LIT, false));
            if (wakesAt(player, pos)) {
                helper.fail("a put-out soul campfire was still a respawn point");
                return;
            }
        } finally {
            AAServerConfig.ANY_CAMPFIRE_SETS_RESPAWN.set(false);
        }
        helper.succeed();
    }

    /** Whether the player, respawning now, would wake beside the block here. */
    private static boolean wakesAt(ServerPlayer player, BlockPos pos) {
        DimensionTransition to = player.findRespawnPositionAndUseSpawnBlock(true, DimensionTransition.DO_NOTHING);
        return !to.missingRespawnBlock() && to.pos().distanceToSqr(Vec3.atBottomCenterOf(pos)) <= 4;
    }
}
