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
import com.linc.alteredaether.entity.golem.GolemNetworks;
import com.linc.alteredaether.entity.golem.GolemStorage;
import com.linc.alteredaether.entity.golem.GravititeGolem;
import com.linc.alteredaether.registry.AARegistries;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The gravitite golem with every chest the loaded mods add: whatever wood it is made of, a chest is linked and sorted
 * like the vanilla one. Run with {@code -PoptionalMods} to bring other mods' chests in; vanilla's are always tested.
 */
@GameTestHolder(AlteredAether.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ModdedChestGolemTests {
    private static final BlockPos HOME = new BlockPos(16, 2, 16);
    private static final BlockPos SPOT = new BlockPos(20, 2, 12);

    private ModdedChestGolemTests() {
    }

    /** Every chest block there is but Lootr's, whose loot is each player's own and no inventory of the world's. */
    private static List<ChestBlock> chests() {
        List<ChestBlock> chests = new ArrayList<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            if (block instanceof ChestBlock chest && !BuiltInRegistries.BLOCK.getKey(block).toString().contains("lootr")) {
                chests.add(chest);
            }
        }
        return chests;
    }

    private static void placeDouble(GameTestHelper helper, ChestBlock chest) {
        BlockState state = chest.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH);
        // facing north, a left half joins to the east
        helper.setBlock(SPOT, state.setValue(ChestBlock.TYPE, ChestType.LEFT));
        helper.setBlock(SPOT.east(), state.setValue(ChestBlock.TYPE, ChestType.RIGHT));
    }

    private static void clear(GameTestHelper helper) {
        helper.setBlock(SPOT, Blocks.AIR);
        helper.setBlock(SPOT.east(), Blocks.AIR);
    }

    private static void check(List<String> wrong, boolean ok, Block chest, String what) {
        if (!ok) {
            wrong.add(BuiltInRegistries.BLOCK.getKey(chest) + " " + what);
        }
    }

    private static void assertNone(GameTestHelper helper, List<String> wrong) {
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " wrong: " + String.join("; ", wrong));
    }

    private static int count(BaseContainerBlockEntity chest, Item item) {
        return chest.countItem(item);
    }

    /** Alone, a chest is storage of 27 slots; two halves are one inventory of 54, whichever half is asked. */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void everyChestIsStorage(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos left = helper.absolutePos(SPOT), right = left.east();
        List<String> wrong = new ArrayList<>();
        for (ChestBlock chest : chests()) {
            helper.setBlock(SPOT, chest);
            IItemHandler single = GolemStorage.handler(level, left);
            check(wrong, single != null && single.getSlots() == 27, chest, "alone has no 27-slot inventory");
            check(wrong, GolemStorage.role(level, left) == GolemStorage.Role.STORAGE, chest, "isn't storage");
            check(wrong, GolemStorage.plainContainer(level, left) != null, chest, "isn't a plain container");
            clear(helper);
            placeDouble(helper, chest);
            for (BlockPos half : List.of(left, right)) {
                IItemHandler both = GolemStorage.handler(level, half);
                check(wrong, both != null && both.getSlots() == 54, chest, "doubled has no 54-slot inventory");
            }
            check(wrong, GolemStorage.inventoryKey(level, left) == GolemStorage.inventoryKey(level, right), chest,
                    "doubled counts as two inventories");
            clear(helper);
        }
        AlteredAether.LOGGER.info("Checked {} kinds of chest as golem storage", chests().size());
        assertNone(helper, wrong);
        helper.succeed();
    }

    /** The pebble links every kind of chest, single and double, and links it off again. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void thePebbleLinksEveryChest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GravititeGolem golem = golem(helper);
        FakePlayer player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "chest-linker"));
        player.moveTo(helper.absoluteVec(new Vec3(14, 2, 14)));
        level.addNewPlayer(player);
        helper.startSequence().thenWaitUntil(() -> assertNetworked(helper, golem)).thenExecute(() -> {
            takePebble(golem, player);
            GolemNetworks.Net net = GolemNetworks.get(level).netOf(golem.getUUID());
            List<String> wrong = new ArrayList<>();
            for (ChestBlock chest : chests()) {
                helper.setBlock(SPOT, chest);
                use(helper, player);
                check(wrong, net.links().contains(helper.absolutePos(SPOT)), chest, "alone wasn't linked");
                use(helper, player);
                check(wrong, net.links().isEmpty(), chest, "alone wasn't unlinked");
                clear(helper);
                placeDouble(helper, chest);
                use(helper, player);
                check(wrong, GolemNetworks.inventories(net, p -> GolemStorage.inventoryKey(level, p)) == 1, chest,
                        "doubled wasn't linked as one inventory");
                use(helper, player);
                check(wrong, net.links().isEmpty(), chest, "doubled wasn't unlinked");
                clear(helper);
            }
            level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
            assertNone(helper, wrong);
        }).thenSucceed();
    }

    /** The golem sorts into and out of the Aether add-ons' chests: their cobble gathers in one, their logs in the other. */
    @GameTest(template = "arena", timeoutTicks = 1000)
    public static void theGolemSortsModdedChests(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChestBlock> kinds = chests();
        ChestBlock kind = kinds.stream().filter(chest -> {
            String id = BuiltInRegistries.BLOCK.getKey(chest).toString();
            return id.equals("ascended_quark:roseroot_chest");
        }).findFirst().orElseGet(() -> kinds.stream()
                .filter(chest -> BuiltInRegistries.BLOCK.getKey(chest).toString().equals("aether_beyond_parity:skyroot_chest"))
                .findFirst().orElse((ChestBlock) Blocks.CHEST));
        GravititeGolem golem = golem(helper);
        BlockPos otherSpot = new BlockPos(12, 2, 12);
        helper.setBlock(SPOT, kind);
        helper.setBlock(otherSpot, kind);
        BaseContainerBlockEntity a = (BaseContainerBlockEntity) helper.getBlockEntity(SPOT);
        BaseContainerBlockEntity b = (BaseContainerBlockEntity) helper.getBlockEntity(otherSpot);
        for (int i = 0; i < 9; i++) {
            a.setItem(i, new ItemStack(i < 8 ? Items.COBBLESTONE : Items.OAK_LOG, 64));
            b.setItem(i, new ItemStack(i < 8 ? Items.OAK_LOG : Items.COBBLESTONE, 64));
        }
        helper.startSequence().thenWaitUntil(() -> assertNetworked(helper, golem)).thenExecute(() -> {
            GolemNetworks networks = GolemNetworks.get(level);
            GolemNetworks.Net net = networks.netOf(golem.getUUID());
            List<BlockPos> linked = List.of(helper.absolutePos(SPOT), helper.absolutePos(otherSpot));
            for (BlockPos pos : linked) {
                networks.link(net, pos, null, p -> GolemStorage.inventoryKey(level, p));
            }
            com.linc.alteredaether.entity.golem.GolemSorter.linked(level, net, linked);
        }).thenWaitUntil(() -> {
            helper.assertTrue(count(a, Items.COBBLESTONE) == 9 * 64 && count(b, Items.COBBLESTONE) == 0,
                    "the cobble didn't gather: " + count(a, Items.COBBLESTONE) + ", " + count(b, Items.COBBLESTONE));
            helper.assertTrue(count(b, Items.OAK_LOG) == 9 * 64 && count(a, Items.OAK_LOG) == 0,
                    "the logs didn't gather: " + count(b, Items.OAK_LOG) + ", " + count(a, Items.OAK_LOG));
        }).thenSucceed();
    }

    private static GravititeGolem golem(GameTestHelper helper) {
        for (int x = 1; x < 40; x++) {
            for (int z = 1; z < 40; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
        return helper.spawn(AARegistries.GRAVITITE_GOLEM.get(), Vec3.atBottomCenterOf(HOME));
    }

    private static void assertNetworked(GameTestHelper helper, GravititeGolem golem) {
        helper.assertTrue(GolemNetworks.get(helper.getLevel()).netOf(golem.getUUID()) != null, "the golem has no network yet");
    }

    /** Buys the golem's pebble with glowstone dust and holds it. */
    private static void takePebble(GravititeGolem golem, FakePlayer player) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLOWSTONE_DUST));
        golem.interact(player, InteractionHand.MAIN_HAND);
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(AARegistries.STORAGE_PEBBLE.get())) {
                ItemStack pebble = stack.copy();
                player.getInventory().setItem(slot, ItemStack.EMPTY);
                player.setItemInHand(InteractionHand.MAIN_HAND, pebble);
                return;
            }
        }
        throw new IllegalStateException("the golem gave no pebble");
    }

    /** Uses what the player holds on the chest the way a right click does. */
    private static void use(GameTestHelper helper, FakePlayer player) {
        BlockPos abs = helper.absolutePos(SPOT);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(abs).relative(Direction.UP, 0.5), Direction.UP, abs, false));
    }
}
