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
import com.linc.alteredaether.entity.golem.GolemAccess;
import com.linc.alteredaether.entity.golem.GolemLinkAll;
import com.linc.alteredaether.entity.golem.GolemMode;
import com.linc.alteredaether.entity.golem.GolemNetworks;
import com.linc.alteredaether.entity.golem.GolemSorter;
import com.linc.alteredaether.entity.golem.GolemStorage;
import com.linc.alteredaether.entity.golem.GravititeGolem;
import com.linc.alteredaether.registry.AARegistries;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The gravitite golem with Create's item vaults: a vault is one inventory however many of its blocks are linked, and
 * the golem sorts into and out of it like a big chest. Every test passes trivially without Create.
 */
@GameTestHolder(AlteredAether.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CreateVaultGolemTests {
    private static final BlockPos HOME = new BlockPos(16, 2, 16);
    /** Create's default {@code vaultCapacity}: slots per vault block. */
    private static final int SLOTS_PER_BLOCK = 20;

    private CreateVaultGolemTests() {
    }

    private static boolean noCreate(GameTestHelper helper) {
        if (ModList.get().isLoaded("create")) {
            return false;
        }
        helper.succeed();
        return true;
    }

    private static void floor(GameTestHelper helper) {
        for (int x = 1; x < 40; x++) {
            for (int z = 1; z < 40; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
    }

    private static GravititeGolem golem(GameTestHelper helper, BlockPos at) {
        return helper.spawn(AARegistries.GRAVITITE_GOLEM.get(), Vec3.atBottomCenterOf(at));
    }

    /** A vault {@code length} blocks long running east from {@code start}. */
    @SuppressWarnings("unchecked")
    private static List<BlockPos> vault(GameTestHelper helper, BlockPos start, int length) {
        Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "item_vault"));
        BlockState state = block.defaultBlockState();
        for (var property : state.getProperties()) {
            if (property.getName().equals("axis")) {
                state = state.setValue((EnumProperty<Direction.Axis>) property, Direction.Axis.X);
            }
        }
        List<BlockPos> blocks = new ArrayList<>();
        for (int i = 0; i < length; i++) {
            BlockPos pos = start.east(i);
            helper.setBlock(pos, state);
            blocks.add(pos);
        }
        return blocks;
    }

    private static IItemHandler handler(GameTestHelper helper, BlockPos pos) {
        IItemHandler handler = GolemStorage.handler(helper.getLevel(), helper.absolutePos(pos));
        helper.assertTrue(handler != null, "no inventory at " + pos);
        return handler;
    }

    /** Waits for the vault's blocks to join: its inventory has every block's slots. */
    private static void assertFormed(GameTestHelper helper, BlockPos pos, int length) {
        int slots = handler(helper, pos).getSlots();
        helper.assertTrue(slots == length * SLOTS_PER_BLOCK, "the vault hasn't formed: " + slots + " slots");
    }

    private static void fill(GameTestHelper helper, BlockPos pos, Item item, int stacks) {
        IItemHandler handler = handler(helper, pos);
        for (int i = 0; i < stacks; i++) {
            ItemStack left = new ItemStack(item, 64);
            for (int slot = 0; slot < handler.getSlots() && !left.isEmpty(); slot++) {
                left = handler.insertItem(slot, left, false);
            }
            helper.assertTrue(left.isEmpty(), "the vault is full");
        }
    }

    private static int count(IItemHandler handler, Item item) {
        int n = 0;
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            if (handler.getStackInSlot(slot).is(item)) {
                n += handler.getStackInSlot(slot).getCount();
            }
        }
        return n;
    }

    private static BaseContainerBlockEntity chest(GameTestHelper helper, BlockPos pos, ItemStack... stacks) {
        helper.setBlock(pos, Blocks.CHEST);
        BaseContainerBlockEntity chest = (BaseContainerBlockEntity) helper.getBlockEntity(pos);
        for (int i = 0; i < stacks.length; i++) {
            chest.setItem(i, stacks[i]);
        }
        return chest;
    }

    private static ItemStack[] stacks(Item item, int count) {
        ItemStack[] stacks = new ItemStack[count];
        for (int i = 0; i < count; i++) {
            stacks[i] = new ItemStack(item, 64);
        }
        return stacks;
    }

    private static ItemStack[] join(ItemStack[] a, ItemStack[] b) {
        List<ItemStack> out = new ArrayList<>(List.of(a));
        out.addAll(List.of(b));
        return out.toArray(ItemStack[]::new);
    }

    private static GolemNetworks.Net net(GameTestHelper helper, GravititeGolem golem) {
        GolemNetworks.Net net = GolemNetworks.get(helper.getLevel()).netOf(golem.getUUID());
        helper.assertTrue(net != null, "the golem has no network");
        return net;
    }

    /** Links storage as the pebble would, one block at a time; a block already linked through its inventory is fine. */
    private static void link(GameTestHelper helper, GravititeGolem golem, BlockPos... positions) {
        ServerLevel level = helper.getLevel();
        GolemNetworks networks = GolemNetworks.get(level);
        GolemNetworks.Net net = net(helper, golem);
        List<BlockPos> linked = new ArrayList<>();
        for (BlockPos pos : positions) {
            BlockPos abs = helper.absolutePos(pos);
            BlockPos partner = GolemStorage.partner(level, abs);
            GolemNetworks.LinkResult result = networks.link(net, abs, partner, p -> GolemStorage.inventoryKey(level, p));
            helper.assertTrue(result == GolemNetworks.LinkResult.LINKED, "couldn't link " + pos + ": " + result);
            linked.add(abs);
        }
        GolemSorter.linked(level, net, linked);
    }

    private static int inventories(GameTestHelper helper, GravititeGolem golem) {
        ServerLevel level = helper.getLevel();
        return GolemNetworks.inventories(net(helper, golem), p -> GolemStorage.inventoryKey(level, p));
    }

    /** Waits for the golem to have a network of its own. */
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

    /** Uses what the player holds on {@code pos} the way a right click does. */
    private static void use(GameTestHelper helper, FakePlayer player, BlockPos pos, Direction face) {
        BlockPos abs = helper.absolutePos(pos);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(abs).relative(face, 0.5), face, abs, false));
    }

    private static FakePlayer player(GameTestHelper helper, String name) {
        FakePlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), name));
        player.moveTo(helper.absoluteVec(new Vec3(14, 2, 14)));
        helper.getLevel().addNewPlayer(player);
        return player;
    }

    private static void leave(GameTestHelper helper, FakePlayer player) {
        helper.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
    }

    private static void assertSettled(GameTestHelper helper, GravititeGolem golem) {
        GolemSorter.Report report = GolemSorter.report(helper.getLevel(), net(helper, golem));
        helper.assertTrue(!report.waiting() && report.status() == GolemSorter.Status.SORTED, "not done yet: " + report);
    }

    // ---------------------------------------------------------------------------------------------------------------

    /** Every block of a vault is the same inventory to the golem. */
    /**
     * A vault two wide, two tall and three long glows as a whole: the glow box from any of its blocks is the whole
     * vault's, whichever block is its controller; and the controller a client is sent knows the vault's size.
     */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void aWholeVaultGlowsFromAnyOfItsBlocks(GameTestHelper helper) {
        if (noCreate(helper)) {
            return;
        }
        floor(helper);
        BlockPos start = new BlockPos(10, 2, 10);
        List<BlockPos> blocks = new ArrayList<>();
        for (int y = 0; y < 2; y++) {
            for (int z = 0; z < 2; z++) {
                blocks.addAll(vault(helper, start.offset(0, y, z), 3));
            }
        }
        helper.succeedWhen(() -> {
            assertFormed(helper, start, 12);
            BlockPos low = helper.absolutePos(start);
            net.minecraft.world.phys.AABB whole = new net.minecraft.world.phys.AABB(low.getX(), low.getY(), low.getZ(),
                    low.getX() + 3, low.getY() + 2, low.getZ() + 2);
            for (BlockPos pos : blocks) {
                net.minecraft.world.phys.AABB box = com.linc.alteredaether.compat.CreateVaults.bounds(helper.getLevel(),
                        helper.absolutePos(pos));
                helper.assertTrue(whole.equals(box), "the glow box from " + pos + " is " + box + ", not " + whole);
                helper.assertValueEqual(com.linc.alteredaether.compat.CreateVaults.blocks(helper.getLevel(),
                        helper.absolutePos(pos)).size(), 12, "the vault's blocks from " + pos);
            }
            // as a client sees it: each block rebuilt from the tag Create sends players
            var registries = helper.getLevel().registryAccess();
            for (BlockPos pos : blocks) {
                BlockPos abs = helper.absolutePos(pos);
                var be = helper.getLevel().getBlockEntity(abs);
                var copy = be.getType().create(abs, be.getBlockState());
                copy.handleUpdateTag(be.getUpdateTag(registries), registries);
                var vault = (com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity) copy;
                if (abs.equals(low)) {
                    helper.assertTrue(vault.isController() && vault.getWidth() == 2 && vault.getHeight() == 3,
                            "the client's controller is " + vault.getController() + ", " + vault.getWidth() + " wide, "
                                    + vault.getHeight() + " long");
                }
            }
        });
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void everyBlockOfAVaultIsOneInventory(GameTestHelper helper) {
        if (noCreate(helper)) {
            return;
        }
        floor(helper);
        List<BlockPos> blocks = vault(helper, new BlockPos(20, 2, 12), 3);
        ServerLevel level = helper.getLevel();
        helper.startSequence().thenWaitUntil(() -> assertFormed(helper, blocks.get(0), 3)).thenExecute(() -> {
            long key = GolemStorage.inventoryKey(level, helper.absolutePos(blocks.get(0)));
            for (BlockPos pos : blocks) {
                helper.assertTrue(GolemStorage.inventoryKey(level, helper.absolutePos(pos)) == key,
                        pos + " is a different inventory from the rest of its vault");
                helper.assertTrue(GolemStorage.role(level, helper.absolutePos(pos)) == GolemStorage.Role.STORAGE,
                        pos + " isn't plain storage: " + GolemStorage.role(level, helper.absolutePos(pos)));
            }
        }).thenSucceed();
    }

    /** Tidy gathers a family into the vault that holds most of it, as it would a chest. */
    @GameTest(template = "arena", timeoutTicks = 800)
    public static void tidyGathersIntoAVault(GameTestHelper helper) {
        if (noCreate(helper)) {
            return;
        }
        floor(helper);
        GravititeGolem golem = golem(helper, HOME);
        BlockPos chestPos = new BlockPos(12, 2, 12);
        List<BlockPos> blocks = vault(helper, new BlockPos(20, 2, 12), 1);
        BaseContainerBlockEntity chest = chest(helper, chestPos, join(stacks(Items.COBBLESTONE, 8), stacks(Items.OAK_LOG, 8)));
        helper.startSequence().thenWaitUntil(() -> assertFormed(helper, blocks.get(0), 1))
                .thenWaitUntil(() -> assertNetworked(helper, golem))
                .thenExecute(() -> fill(helper, blocks.get(0), Items.COBBLESTONE, 9))
                .thenExecute(() -> link(helper, golem, chestPos, blocks.get(0)))
                .thenWaitUntil(() -> {
                    IItemHandler vault = handler(helper, blocks.get(0));
                    helper.assertTrue(count(vault, Items.COBBLESTONE) == 17 * 64,
                            "the cobble didn't gather in the vault: " + count(vault, Items.COBBLESTONE));
                    helper.assertTrue(chest.isEmpty() || !chest.hasAnyMatching(s -> s.is(Items.COBBLESTONE)),
                            "cobble left in the chest");
                    helper.assertTrue(count(vault, Items.OAK_LOG) + countChest(chest, Items.OAK_LOG) == 8 * 64,
                            "logs made or lost");
                    assertSettled(helper, golem);
                }).thenSucceed();
    }

    /**
     * A vault linked at every block counts once against the cap, is sorted as one inventory, and once settled stays
     * settled: no items moved from the vault into itself, none made or lost.
     */
    @GameTest(template = "arena", timeoutTicks = 1000)
    public static void aVaultLinkedAtEveryBlockSortsOnce(GameTestHelper helper) {
        if (noCreate(helper)) {
            return;
        }
        floor(helper);
        GravititeGolem golem = golem(helper, HOME);
        BlockPos chestPos = new BlockPos(12, 2, 12);
        List<BlockPos> blocks = vault(helper, new BlockPos(20, 2, 12), 2);
        BaseContainerBlockEntity chest = chest(helper, chestPos, join(stacks(Items.COBBLESTONE, 8), stacks(Items.OAK_LOG, 8)));
        int[] version = new int[1];
        helper.startSequence().thenWaitUntil(() -> assertFormed(helper, blocks.get(0), 2))
                .thenWaitUntil(() -> assertNetworked(helper, golem))
                .thenExecute(() -> fill(helper, blocks.get(1), Items.COBBLESTONE, 9))
                .thenExecute(() -> link(helper, golem, chestPos, blocks.get(0), blocks.get(1)))
                .thenExecute(() -> helper.assertTrue(inventories(helper, golem) == 2,
                        "the vault counts as more than one inventory: " + inventories(helper, golem)))
                .thenWaitUntil(() -> {
                    IItemHandler vault = handler(helper, blocks.get(0));
                    helper.assertTrue(count(vault, Items.COBBLESTONE) == 17 * 64,
                            "the cobble didn't gather in the vault: " + count(vault, Items.COBBLESTONE));
                    assertSettled(helper, golem);
                })
                .thenExecute(() -> version[0] = GolemSorter.contentsVersion(helper.getLevel(), net(helper, golem).id))
                .thenIdle(200)
                .thenExecute(() -> {
                    IItemHandler vault = handler(helper, blocks.get(0));
                    int cobble = count(vault, Items.COBBLESTONE) + countChest(chest, Items.COBBLESTONE);
                    int logs = count(vault, Items.OAK_LOG) + countChest(chest, Items.OAK_LOG);
                    helper.assertTrue(cobble == 17 * 64 && logs == 8 * 64, "made or lost: " + cobble + " cobble, " + logs + " logs");
                    assertSettled(helper, golem);
                    int now = GolemSorter.contentsVersion(helper.getLevel(), net(helper, golem).id);
                    helper.assertTrue(now == version[0], "the golem kept moving things after it settled ("
                            + version[0] + " -> " + now + ")");
                }).thenSucceed();
    }

    /** Linking everything in reach links a vault once, not once per block. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void linkAllLinksAVaultOnce(GameTestHelper helper) {
        if (noCreate(helper)) {
            return;
        }
        floor(helper);
        GravititeGolem golem = golem(helper, HOME);
        List<BlockPos> blocks = vault(helper, new BlockPos(20, 2, 12), 3);
        chest(helper, new BlockPos(12, 2, 12));
        FakePlayer player = player(helper, "vault-linker");
        helper.startSequence().thenWaitUntil(() -> assertFormed(helper, blocks.get(0), 3))
                .thenWaitUntil(() -> assertNetworked(helper, golem)).thenExecute(() -> {
            GolemLinkAll.Result result = GolemLinkAll.linkAll(golem, player);
            leave(helper, player);
            helper.assertTrue(result.changed() == 2, "linked " + result.changed() + " inventories, not 2 (the chest and the vault)");
            helper.assertTrue(inventories(helper, golem) == 2, "the network counts " + inventories(helper, golem));
            helper.assertTrue(net(helper, golem).links().contains(helper.absolutePos(blocks.get(0))),
                    "the vault wasn't linked at its controller: " + net(helper, golem).links());
        }).thenSucceed();
    }

    /** The pebble used on any block of a vault links the vault at its controller; used on another, it unlinks it. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void thePebbleLinksAVaultFromAnyBlock(GameTestHelper helper) {
        if (noCreate(helper)) {
            return;
        }
        floor(helper);
        GravititeGolem golem = golem(helper, HOME);
        List<BlockPos> blocks = vault(helper, new BlockPos(20, 2, 12), 3);
        FakePlayer player = player(helper, "vault-pebbler");
        BlockPos controller = helper.absolutePos(blocks.get(0));
        helper.startSequence().thenWaitUntil(() -> assertFormed(helper, blocks.get(0), 3))
                .thenWaitUntil(() -> assertNetworked(helper, golem)).thenExecute(() -> {
            takePebble(golem, player);
            use(helper, player, blocks.get(2), Direction.UP);
            helper.assertTrue(net(helper, golem).links().equals(Set.of(controller)),
                    "the far block's use didn't link the vault at its controller: " + net(helper, golem).links());
            use(helper, player, blocks.get(1), Direction.UP);
            helper.assertTrue(net(helper, golem).links().isEmpty(),
                    "the middle block's use didn't unlink the vault: " + net(helper, golem).links());
            leave(helper, player);
        }).thenSucceed();
    }

    /** A vault is walled in only if every block of it is: a buried controller is reached through the others. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void aVaultIsReachedThroughAnyBlock(GameTestHelper helper) {
        if (noCreate(helper)) {
            return;
        }
        floor(helper);
        List<BlockPos> blocks = vault(helper, new BlockPos(20, 2, 12), 2);
        BlockPos controller = blocks.get(0), other = blocks.get(1);
        for (BlockPos wall : List.of(controller.west(), controller.north(), controller.south(), controller.above())) {
            helper.setBlock(wall, Blocks.STONE);
        }
        ServerLevel level = helper.getLevel();
        helper.startSequence().thenWaitUntil(() -> assertFormed(helper, controller, 2)).thenExecute(() -> {
            BlockPos abs = helper.absolutePos(controller);
            helper.assertTrue(!GolemAccess.encased(level, abs), "a vault open at its other block counts as walled in");
            helper.assertTrue(!GolemAccess.openFaces(level, abs).isEmpty(), "no open faces");
            for (BlockPos wall : List.of(other.east(), other.north(), other.south(), other.above())) {
                helper.setBlock(wall, Blocks.STONE);
            }
            helper.assertTrue(GolemAccess.encased(level, abs), "a vault walled in all round isn't");
        }).thenSucceed();
    }

    /** An item frame on any block of a vault pins the vault. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void aFrameOnAnyBlockPinsTheVault(GameTestHelper helper) {
        if (noCreate(helper)) {
            return;
        }
        floor(helper);
        List<BlockPos> blocks = vault(helper, new BlockPos(20, 2, 12), 3);
        ServerLevel level = helper.getLevel();
        helper.startSequence().thenWaitUntil(() -> assertFormed(helper, blocks.get(0), 3)).thenExecute(() -> {
            ItemFrame frame = new ItemFrame(level, helper.absolutePos(blocks.get(2).north()), Direction.NORTH);
            frame.setItem(new ItemStack(Items.COBBLESTONE), false);
            level.addFreshEntity(frame);
            GolemStorage.Pins pins = GolemStorage.pins(level, helper.absolutePos(blocks.get(0)));
            boolean ok = pins.strict() && pins.items().size() == 1 && pins.items().get(0).is(Items.COBBLESTONE);
            frame.discard();
            helper.assertTrue(ok, "the frame on the far block doesn't pin the vault: " + pins.items());
        }).thenSucceed();
    }

    /**
     * A vault whose controller is broken re-forms around another block; the golem moves its link there and keeps
     * sorting into it.
     */
    @GameTest(template = "arena", timeoutTicks = 800)
    public static void aRebuiltVaultKeepsItsLink(GameTestHelper helper) {
        if (noCreate(helper)) {
            return;
        }
        floor(helper);
        GravititeGolem golem = golem(helper, HOME);
        BlockPos chestPos = new BlockPos(12, 2, 12);
        List<BlockPos> blocks = vault(helper, new BlockPos(20, 2, 12), 3);
        ServerLevel level = helper.getLevel();
        BaseContainerBlockEntity chest = chest(helper, chestPos, stacks(Items.COBBLESTONE, 8));
        ItemFrame[] frame = new ItemFrame[1];
        helper.startSequence().thenWaitUntil(() -> assertFormed(helper, blocks.get(0), 3))
                .thenWaitUntil(() -> assertNetworked(helper, golem))
                .thenExecute(() -> link(helper, golem, blocks.get(0)))
                .thenExecute(() -> helper.setBlock(blocks.get(0), Blocks.AIR))
                .thenWaitUntil(() -> {
                    assertFormed(helper, blocks.get(1), 2);
                    BlockPos controller = GolemStorage.canonical(level, helper.absolutePos(blocks.get(1)));
                    helper.assertTrue(net(helper, golem).links().equals(Set.of(controller)),
                            "the link didn't move to the new controller " + controller + ": " + net(helper, golem).links());
                })
                .thenExecute(() -> {
                    // pinned, so the cobble has to go to the vault whatever tidy would make of it
                    frame[0] = new ItemFrame(level, helper.absolutePos(blocks.get(2).north()), Direction.NORTH);
                    frame[0].setItem(new ItemStack(Items.COBBLESTONE), false);
                    level.addFreshEntity(frame[0]);
                    link(helper, golem, chestPos);
                })
                .thenWaitUntil(() -> {
                    helper.assertTrue(countChest(chest, Items.COBBLESTONE) == 0, "the cobble wasn't moved into the vault");
                    helper.assertTrue(count(handler(helper, blocks.get(1)), Items.COBBLESTONE) == 8 * 64, "cobble made or lost");
                    assertSettled(helper, golem);
                })
                .thenExecute(() -> frame[0].discard()).thenSucceed();
    }

    /** Compact empties a chest into a vault with room, the bigger store, and makes or loses nothing. */
    @GameTest(template = "arena", timeoutTicks = 800)
    public static void compactPacksIntoAVault(GameTestHelper helper) {
        if (noCreate(helper)) {
            return;
        }
        floor(helper);
        GravititeGolem golem = golem(helper, HOME);
        BlockPos chestPos = new BlockPos(12, 2, 12);
        List<BlockPos> blocks = vault(helper, new BlockPos(20, 2, 12), 2);
        BaseContainerBlockEntity chest = chest(helper, chestPos, stacks(Items.COBBLESTONE, 4));
        helper.startSequence().thenWaitUntil(() -> assertFormed(helper, blocks.get(0), 2))
                .thenWaitUntil(() -> assertNetworked(helper, golem))
                .thenExecute(() -> fill(helper, blocks.get(0), Items.OAK_LOG, 12))
                .thenExecute(() -> {
                    GolemNetworks.get(helper.getLevel()).setMode(net(helper, golem), GolemMode.COMPACT);
                    link(helper, golem, chestPos, blocks.get(0), blocks.get(1));
                })
                .thenWaitUntil(() -> {
                    IItemHandler vault = handler(helper, blocks.get(0));
                    helper.assertTrue(chest.isEmpty(), "the chest wasn't emptied into the vault");
                    helper.assertTrue(count(vault, Items.COBBLESTONE) == 4 * 64, "cobble made or lost: " + count(vault, Items.COBBLESTONE));
                    helper.assertTrue(count(vault, Items.OAK_LOG) == 12 * 64, "logs made or lost: " + count(vault, Items.OAK_LOG));
                    assertSettled(helper, golem);
                }).thenSucceed();
    }

    private static int countChest(BaseContainerBlockEntity chest, Item item) {
        int n = 0;
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            if (chest.getItem(slot).is(item)) {
                n += chest.getItem(slot).getCount();
            }
        }
        return n;
    }
}
