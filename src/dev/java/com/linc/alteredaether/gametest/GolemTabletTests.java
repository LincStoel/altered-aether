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
import com.linc.alteredaether.block.GolemTabletBlock;
import com.linc.alteredaether.entity.golem.GolemMode;
import com.linc.alteredaether.entity.golem.GolemNetworks;
import com.linc.alteredaether.entity.golem.GolemPayloads;
import com.linc.alteredaether.entity.golem.GolemSelections;
import com.linc.alteredaether.entity.golem.GolemSorter;
import com.linc.alteredaether.entity.golem.GolemStorage;
import com.linc.alteredaether.entity.golem.GolemTabletMenu;
import com.linc.alteredaether.entity.golem.GolemTabletView;
import com.linc.alteredaether.entity.golem.GolemTablets;
import com.linc.alteredaether.entity.golem.GravititeGolem;
import com.linc.alteredaether.registry.AARegistries;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Golem tablets: linked with the pebble (not counted among the links), unlinked when broken; with one, the network's
 * priority list decides which chests fill first, in tidy mode (within a family) and in compact mode (the network
 * packs to the top of the list); without one, the network sorts as before. A family spread over chests is chained,
 * and the list outlives the network being worked out again.
 */
@GameTestHolder(AlteredAether.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GolemTabletTests {
    private static final BlockPos HOME = new BlockPos(16, 2, 16);
    private static final BlockPos TABLET = new BlockPos(16, 2, 22);

    private GolemTabletTests() {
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

    private static FakePlayer player(GameTestHelper helper, String name) {
        FakePlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), name));
        player.moveTo(helper.absoluteVec(new Vec3(14, 2, 14)));
        helper.getLevel().addNewPlayer(player);
        return player;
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

    private static int count(BaseContainerBlockEntity container, Item item) {
        int n = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            if (container.getItem(slot).is(item)) {
                n += container.getItem(slot).getCount();
            }
        }
        return n;
    }

    /** A tablet hung on a stone wall, facing north. */
    private static void tablet(GameTestHelper helper) {
        helper.setBlock(TABLET.south(), Blocks.STONE);
        BlockState state = AARegistries.GOLEM_TABLET.get().defaultBlockState()
                .setValue(GolemTabletBlock.FACE, AttachFace.WALL).setValue(GolemTabletBlock.FACING, Direction.NORTH);
        helper.setBlock(TABLET, state);
    }

    private static GolemNetworks.Net net(GameTestHelper helper, GravititeGolem golem) {
        GolemNetworks.Net net = GolemNetworks.get(helper.getLevel()).netOf(golem.getUUID());
        helper.assertTrue(net != null, "the golem has no network");
        return net;
    }

    private static void link(GameTestHelper helper, GravititeGolem golem, BlockPos... positions) {
        ServerLevel level = helper.getLevel();
        GolemNetworks networks = GolemNetworks.get(level);
        GolemNetworks.Net net = net(helper, golem);
        List<BlockPos> linked = new ArrayList<>();
        for (BlockPos pos : positions) {
            BlockPos abs = helper.absolutePos(pos);
            BlockPos partner = GolemStorage.partner(level, abs);
            helper.assertTrue(networks.link(net, abs, partner, p -> GolemStorage.inventoryKey(level, p))
                    == GolemNetworks.LinkResult.LINKED, "couldn't link " + pos);
            linked.add(abs);
        }
        GolemSorter.linked(level, net, linked);
    }

    private static void linkTablet(GameTestHelper helper, GravititeGolem golem) {
        GolemNetworks.Net net = net(helper, golem);
        helper.assertTrue(GolemNetworks.get(helper.getLevel()).toggleTablet(net, helper.absolutePos(TABLET))
                == GolemNetworks.LinkResult.LINKED, "couldn't link the tablet");
    }

    private static long key(GameTestHelper helper, BlockPos pos) {
        return GolemStorage.inventoryKey(helper.getLevel(), helper.absolutePos(pos));
    }

    /** Puts the chests at {@code positions} in that order at the top of the list, and sorts everything. */
    private static void order(GameTestHelper helper, GravititeGolem golem, BlockPos... positions) {
        ServerLevel level = helper.getLevel();
        GolemNetworks networks = GolemNetworks.get(level);
        GolemNetworks.Net net = net(helper, golem);
        GolemTablets.order(level, networks, net);
        for (int i = positions.length - 1; i >= 0; i--) {
            List<Long> now = GolemTablets.order(level, networks, net);
            networks.reorder(net, List.of(key(helper, positions[i])), now.getFirst());
        }
        GolemSorter.requestFullSort(level, net);
    }

    private static void assertSettled(GameTestHelper helper, GravititeGolem golem) {
        GolemSorter.Report report = GolemSorter.report(helper.getLevel(), net(helper, golem));
        helper.assertTrue(!report.waiting() && report.status() == GolemSorter.Status.SORTED, "not done yet: " + report);
    }

    // ---------------------------------------------------------------------------------------------------------------

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void aPebbleLinksATabletWithoutCountingIt(GameTestHelper helper) {
        floor(helper);
        GravititeGolem golem = golem(helper, HOME);
        BlockPos a = new BlockPos(12, 2, 12);
        chest(helper, a);
        tablet(helper);
        FakePlayer player = player(helper, "tablet-linker");
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            link(helper, golem, a);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLOWSTONE_DUST));
            golem.interact(player, InteractionHand.MAIN_HAND);
            ItemStack pebble = ItemStack.EMPTY;
            for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                if (player.getInventory().getItem(slot).is(AARegistries.STORAGE_PEBBLE.get())) {
                    pebble = player.getInventory().getItem(slot).copy();
                    player.getInventory().setItem(slot, ItemStack.EMPTY);
                }
            }
            helper.assertTrue(!pebble.isEmpty(), "the golem gave no pebble");
            player.setItemInHand(InteractionHand.MAIN_HAND, pebble);
            BlockPos abs = helper.absolutePos(TABLET);
            player.gameMode.useItemOn(player, helper.getLevel(), pebble, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(abs), Direction.NORTH, abs, false));
            GolemNetworks.Net net = net(helper, golem);
            helper.assertTrue(net.tablets().contains(abs), "the pebble didn't link the tablet");
            helper.assertTrue(net.links().size() == 1, "the tablet counted as a link");
            player.gameMode.useItemOn(player, helper.getLevel(), pebble, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(abs), Direction.NORTH, abs, false));
            helper.assertTrue(!net.hasTablet(), "the pebble didn't unlink the tablet");
            helper.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
        }).thenSucceed();
    }

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void breakingATabletUnlinksIt(GameTestHelper helper) {
        floor(helper);
        GravititeGolem golem = golem(helper, HOME);
        tablet(helper);
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            linkTablet(helper, golem);
            helper.assertTrue(net(helper, golem).hasTablet(), "not linked");
            helper.destroyBlock(TABLET);
            helper.assertTrue(!net(helper, golem).hasTablet(), "a broken tablet stayed linked");
            helper.assertTrue(GolemNetworks.get(helper.getLevel()).netOfTablet(helper.absolutePos(TABLET)) == null,
                    "the tablet's place still names a network");
        }).thenSucceed();
    }

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void aTabletFallsWithoutItsWall(GameTestHelper helper) {
        floor(helper);
        tablet(helper);
        helper.startSequence().thenIdle(2).thenExecute(() -> helper.setBlock(TABLET.south(), Blocks.AIR))
                .thenIdle(2).thenExecute(() -> helper.assertBlockNotPresent(AARegistries.GOLEM_TABLET.get(), TABLET))
                .thenSucceed();
    }

    /**
     * Tidy: an empty chest moved to the top of the list takes the family from the chest below it, and once moved it
     * stays put.
     */
    @GameTest(template = "arena", timeoutTicks = 1200)
    public static void tidyMovesAFamilyUpToAnEmptyChestAtTheTop(GameTestHelper helper) {
        floor(helper);
        GravititeGolem golem = golem(helper, HOME);
        BlockPos a = new BlockPos(12, 2, 12), b = new BlockPos(20, 2, 12);
        BaseContainerBlockEntity held = chest(helper, a, stacks(Items.COBBLESTONE, 10));
        BaseContainerBlockEntity top = chest(helper, b);
        tablet(helper);
        int[] moved = {0};
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            link(helper, golem, a, b);
            linkTablet(helper, golem);
            order(helper, golem, b, a);
        }).thenWaitUntil(() -> {
            assertSettled(helper, golem);
            helper.assertTrue(count(top, Items.COBBLESTONE) == 10 * 64,
                    "the empty chest at the top holds " + count(top, Items.COBBLESTONE));
            helper.assertTrue(held.isEmpty(), "the chest below still holds " + count(held, Items.COBBLESTONE));
        }).thenExecute(() -> {
            moved[0] = count(top, Items.COBBLESTONE);
            GolemSorter.requestFullSort(helper.getLevel(), net(helper, golem));
        }).thenIdle(100).thenExecute(() -> {
            assertSettled(helper, golem);
            helper.assertTrue(count(top, Items.COBBLESTONE) == moved[0] && held.isEmpty(),
                    "a second sort moved the family again");
        }).thenSucceed();
    }

    /** Tidy: cobblestone fills two chests; the one first in the list is the one filled up. */
    @GameTest(template = "arena", timeoutTicks = 1200)
    public static void tidyFillsTheFirstChestInTheList(GameTestHelper helper) {
        floor(helper);
        GravititeGolem golem = golem(helper, HOME);
        BlockPos a = new BlockPos(12, 2, 12), b = new BlockPos(20, 2, 12);
        BaseContainerBlockEntity first = chest(helper, a, stacks(Items.COBBLESTONE, 20));
        BaseContainerBlockEntity second = chest(helper, b, stacks(Items.COBBLESTONE, 20));
        tablet(helper);
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            link(helper, golem, a, b);
            linkTablet(helper, golem);
            order(helper, golem, b, a);
        }).thenWaitUntil(() -> {
            assertSettled(helper, golem);
            helper.assertTrue(count(second, Items.COBBLESTONE) == 27 * 64,
                    "the first chest in the list holds " + count(second, Items.COBBLESTONE));
            helper.assertTrue(count(first, Items.COBBLESTONE) == 13 * 64, "the second holds " + count(first, Items.COBBLESTONE));
        }).thenExecute(() -> {
            // the two are chained, side by side in the list
            GolemNetworks.Net net = net(helper, golem);
            GolemTabletView.View view = GolemTabletView.build(helper.getLevel(), GolemNetworks.get(helper.getLevel()), net);
            helper.assertTrue(view.chains().size() == 1 && view.chains().getFirst().size() == 2,
                    "chains: " + view.chains());
            helper.assertTrue(view.cards().size() == 2 && view.cards().getFirst().key() == key(helper, b),
                    "the list isn't as ordered");
        }).thenSucceed();
    }

    /** Compact: everything packs into the first chest in the list, even an empty one. */
    @GameTest(template = "arena", timeoutTicks = 1200)
    public static void compactPacksToTheTopOfTheList(GameTestHelper helper) {
        floor(helper);
        GravititeGolem golem = golem(helper, HOME);
        BlockPos a = new BlockPos(12, 2, 12), b = new BlockPos(20, 2, 12), c = new BlockPos(12, 2, 20);
        BaseContainerBlockEntity first = chest(helper, a, stacks(Items.COBBLESTONE, 5));
        BaseContainerBlockEntity top = chest(helper, b);
        BaseContainerBlockEntity third = chest(helper, c, stacks(Items.DIRT, 3));
        tablet(helper);
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            GolemNetworks.get(helper.getLevel()).setMode(net(helper, golem), GolemMode.COMPACT);
            link(helper, golem, a, b, c);
            linkTablet(helper, golem);
            order(helper, golem, b, c, a);
        }).thenWaitUntil(() -> {
            assertSettled(helper, golem);
            helper.assertTrue(count(top, Items.COBBLESTONE) == 5 * 64 && count(top, Items.DIRT) == 3 * 64,
                    "the first chest in the list didn't take it all");
            helper.assertTrue(first.isEmpty() && third.isEmpty(), "the rest aren't empty");
        }).thenSucceed();
    }

    /** Without a tablet, compact empties the least-used chest into the others in use, never into an empty one. */
    @GameTest(template = "arena", timeoutTicks = 1200)
    public static void withoutATabletCompactIsAsBefore(GameTestHelper helper) {
        floor(helper);
        GravititeGolem golem = golem(helper, HOME);
        BlockPos a = new BlockPos(12, 2, 12), b = new BlockPos(20, 2, 12), c = new BlockPos(12, 2, 20);
        BaseContainerBlockEntity first = chest(helper, a, stacks(Items.COBBLESTONE, 5));
        BaseContainerBlockEntity empty = chest(helper, b);
        BaseContainerBlockEntity third = chest(helper, c, stacks(Items.DIRT, 3));
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            GolemNetworks.get(helper.getLevel()).setMode(net(helper, golem), GolemMode.COMPACT);
            link(helper, golem, a, b, c);
            GolemSorter.requestFullSort(helper.getLevel(), net(helper, golem));
        }).thenWaitUntil(() -> {
            assertSettled(helper, golem);
            helper.assertTrue(empty.isEmpty(), "compact filled an empty chest without a tablet");
            helper.assertTrue(count(first, Items.DIRT) == 3 * 64 && third.isEmpty(), "the least-used chest wasn't emptied");
        }).thenSucceed();
    }

    /** The list outlives the network being worked out again: a second golem joining keeps it. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void theListOutlivesAGolemJoining(GameTestHelper helper) {
        floor(helper);
        GravititeGolem golem = golem(helper, HOME);
        BlockPos a = new BlockPos(12, 2, 12), b = new BlockPos(20, 2, 12), c = new BlockPos(12, 2, 20);
        chest(helper, a);
        chest(helper, b);
        chest(helper, c);
        tablet(helper);
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            link(helper, golem, a, b, c);
            linkTablet(helper, golem);
            order(helper, golem, c, a, b);
            golem(helper, HOME.offset(4, 0, 0));
        }).thenIdle(20).thenExecute(() -> {
            GolemNetworks.Net net = net(helper, golem);
            helper.assertTrue(net.members().size() == 2, "the second golem didn't join");
            helper.assertTrue(net.hasTablet(), "the tablet was lost");
            List<Long> order = GolemTablets.order(helper.getLevel(), GolemNetworks.get(helper.getLevel()), net);
            helper.assertTrue(order.equals(List.of(key(helper, c), key(helper, a), key(helper, b))), "the order was lost: "
                    + order);
        }).thenSucceed();
    }

    /** The three chests a selection test uses, linked to {@code golem} with the tablet, in the order a, b, c. */
    private static BlockPos[] selectionStage(GameTestHelper helper, GravititeGolem golem) {
        BlockPos a = new BlockPos(12, 2, 12), b = new BlockPos(20, 2, 12), c = new BlockPos(12, 2, 20);
        link(helper, golem, a, b, c);
        linkTablet(helper, golem);
        order(helper, golem, a, b, c);
        return new BlockPos[]{a, b, c};
    }

    private static void selectionChests(GameTestHelper helper) {
        chest(helper, new BlockPos(12, 2, 12));
        chest(helper, new BlockPos(20, 2, 12));
        chest(helper, new BlockPos(12, 2, 20));
    }

    private static GolemTabletMenu menu(GameTestHelper helper, FakePlayer player, GravititeGolem golem) {
        GolemTabletMenu menu = GolemTabletMenu.server(1, player, helper.absolutePos(TABLET), net(helper, golem).color());
        player.containerMenu = menu;
        return menu;
    }

    private static List<GolemSelections.Pick> picks(GameTestHelper helper, FakePlayer player, GravititeGolem golem) {
        return GolemSelections.picks(player, net(helper, golem).id);
    }

    /**
     * Selecting a card makes it the one selected pick; selecting another moves the selection (the first stops glowing);
     * selecting nothing drops it.
     */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void aSelectionIsOnePickThatMoves(GameTestHelper helper) {
        floor(helper);
        GravititeGolem golem = golem(helper, HOME);
        selectionChests(helper);
        tablet(helper);
        FakePlayer player = player(helper, "tablet-selector");
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            BlockPos[] at = selectionStage(helper, golem);
            GolemTabletMenu menu = menu(helper, player, golem);
            menu.serverSelect(List.of(key(helper, at[0])));
            List<GolemSelections.Pick> picks = picks(helper, player, golem);
            helper.assertTrue(picks.size() == 1 && picks.getFirst().selected()
                    && picks.getFirst().chests().equals(List.of(key(helper, at[0]))), "a wasn't selected: " + picks);
            menu.serverSelect(List.of(key(helper, at[1])));
            picks = picks(helper, player, golem);
            helper.assertTrue(picks.size() == 1 && picks.getFirst().selected()
                    && picks.getFirst().chests().equals(List.of(key(helper, at[1]))), "the selection didn't move: " + picks);
            menu.serverSelect(List.of());
            helper.assertTrue(picks(helper, player, golem).isEmpty(), "the selection wasn't dropped");
        }).thenSucceed();
    }

    /** Selecting storage already picked (Ctrl-click) makes that pick the selection, in its own colour. */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void selectingAPickKeepsItsColour(GameTestHelper helper) {
        floor(helper);
        GravititeGolem golem = golem(helper, HOME);
        selectionChests(helper);
        tablet(helper);
        FakePlayer player = player(helper, "tablet-recolour");
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            BlockPos[] at = selectionStage(helper, golem);
            GolemTabletMenu menu = menu(helper, player, golem);
            menu.pickChests(List.of(key(helper, at[0])));
            menu.pickChests(List.of(key(helper, at[1])));
            List<GolemSelections.Pick> before = picks(helper, player, golem);
            helper.assertTrue(before.size() == 2 && before.stream().noneMatch(GolemSelections.Pick::selected),
                    "the Ctrl-click picks are wrong: " + before);
            menu.serverSelect(List.of(key(helper, at[1])));
            List<GolemSelections.Pick> after = picks(helper, player, golem);
            helper.assertTrue(after.size() == 2, "selecting a pick added one: " + after);
            GolemSelections.Pick selected = after.stream().filter(GolemSelections.Pick::selected).findFirst().orElse(null);
            helper.assertTrue(selected != null && selected.color() == before.get(1).color(),
                    "the selection didn't keep the pick's colour: " + after);
        }).thenSucceed();
    }

    /** While the tablet is open its picks keep glowing; closed, the selection stops being one but glows on a while. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void aSelectionGlowsWhileOpenAndOutlivesClosing(GameTestHelper helper) {
        floor(helper);
        GravititeGolem golem = golem(helper, HOME);
        selectionChests(helper);
        tablet(helper);
        FakePlayer player = player(helper, "tablet-glow");
        GolemTabletMenu[] menu = new GolemTabletMenu[1];
        long[] selectedAt = new long[1];
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            BlockPos[] at = selectionStage(helper, golem);
            menu[0] = menu(helper, player, golem);
            menu[0].serverSelect(List.of(key(helper, at[0])));
            selectedAt[0] = helper.getLevel().getGameTime();
        }).thenIdle(60).thenExecute(() -> {
            GolemSelections.keepAlive(player, net(helper, golem), helper.getLevel());
            long now = helper.getLevel().getGameTime();
            GolemSelections.Pick pick = picks(helper, player, golem).getFirst();
            helper.assertTrue(pick.glowUntil() >= now + GolemSelections.GLOW_TICKS - 1,
                    "the glow wasn't topped up: until " + pick.glowUntil() + ", now " + now);
            helper.assertTrue(pick.glowUntil() > selectedAt[0] + GolemSelections.GLOW_TICKS, "the glow didn't last longer");
            menu[0].removed(player);
            player.containerMenu = player.inventoryMenu;
            List<GolemSelections.Pick> picks = picks(helper, player, golem);
            helper.assertTrue(picks.size() == 1 && !picks.getFirst().selected() && picks.getFirst().glowUntil() > now,
                    "closing should leave the pick glowing, unselected: " + picks);
        }).thenSucceed();
    }

    /** Undo takes back the player's last move, one at a time, and does nothing with none left. */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void undoTakesBackTheLastMove(GameTestHelper helper) {
        floor(helper);
        GravititeGolem golem = golem(helper, HOME);
        selectionChests(helper);
        tablet(helper);
        FakePlayer player = player(helper, "tablet-undo");
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            BlockPos[] at = selectionStage(helper, golem);
            long a = key(helper, at[0]), b = key(helper, at[1]), c = key(helper, at[2]);
            GolemTabletMenu menu = menu(helper, player, golem);
            ServerLevel level = helper.getLevel();
            GolemNetworks networks = GolemNetworks.get(level);
            GolemNetworks.Net net = net(helper, golem);
            helper.assertTrue(GolemTablets.order(level, networks, net).equals(List.of(a, b, c)), "the stage is wrong");
            menu.serverReorder(List.of(c), a);
            menu.serverReorder(List.of(b), c);
            helper.assertTrue(GolemTablets.order(level, networks, net).equals(List.of(b, c, a)), "the moves didn't land");
            menu.serverUndo();
            helper.assertTrue(GolemTablets.order(level, networks, net).equals(List.of(c, a, b)),
                    "the first undo gave " + GolemTablets.order(level, networks, net));
            menu.serverUndo();
            helper.assertTrue(GolemTablets.order(level, networks, net).equals(List.of(a, b, c)),
                    "the second undo gave " + GolemTablets.order(level, networks, net));
            menu.serverUndo();
            helper.assertTrue(GolemTablets.order(level, networks, net).equals(List.of(a, b, c)),
                    "an undo with nothing left moved something");
        }).thenSucceed();
    }

    /**
     * A network over 512 slots (30 chests, 810 slots, with a tablet) plans its sort rounds on the planner thread, and
     * stays light on the server thread: no round, snapshot and apply included, takes it {@link #ON_THREAD_BUDGET_MS}.
     * Every item is still there afterwards, the stray stacks have gone home (fewer chests hold each kind), and a second
     * full sort moves nothing.
     */
    @GameTest(template = "arena", timeoutTicks = 2400)
    public static void aLargeNetworkPlansOffTheServerThread(GameTestHelper helper) {
        floor(helper);
        GravititeGolem golem = golem(helper, HOME);
        golem(helper, HOME.east(2));
        tablet(helper);
        List<BlockPos> chests = new ArrayList<>();
        for (int x : new int[]{7, 10, 13, 19, 22, 25}) {
            for (int z : new int[]{7, 10, 13, 19, 25}) {
                chests.add(new BlockPos(x, 2, z));
            }
        }
        Item[] kinds = {Items.COBBLESTONE, Items.DIRT, Items.SAND, Items.GRAVEL, Items.OAK_LOG, Items.IRON_INGOT,
                Items.REDSTONE, Items.COAL, Items.WHEAT, Items.BONE, Items.STRING, Items.FEATHER, Items.GUNPOWDER,
                Items.LEATHER, Items.CLAY_BALL, Items.BRICK, Items.GLASS, Items.WHITE_WOOL, Items.PAPER, Items.ARROW,
                Items.SNOWBALL, Items.SLIME_BALL, Items.GLOWSTONE_DUST, Items.QUARTZ, Items.FLINT, Items.LAPIS_LAZULI,
                Items.AMETHYST_SHARD, Items.KELP, Items.CACTUS, Items.PUMPKIN};
        List<BaseContainerBlockEntity> containers = new ArrayList<>();
        for (int i = 0; i < chests.size(); i++) {
            ItemStack[] stacks = new ItemStack[7];
            for (int s = 0; s < 6; s++) {
                stacks[s] = new ItemStack(kinds[i], 64);
            }
            // a stray stack of the next chest's kind in every third chest
            stacks[6] = i % 3 == 0 ? new ItemStack(kinds[(i + 1) % kinds.length], 64) : ItemStack.EMPTY;
            containers.add(chest(helper, chests.get(i), stacks));
        }
        java.util.Map<Item, Integer> before = totals(containers);
        int pairsBefore = kindChestPairs(containers);
        List<java.util.Set<Item>> settled = new ArrayList<>();
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            link(helper, golem, chests.toArray(BlockPos[]::new));
            linkTablet(helper, golem);
            GolemSorter.requestFullSort(helper.getLevel(), net(helper, golem));
        }).thenWaitUntil(() -> {
            assertSettled(helper, golem);
            helper.assertTrue(GolemSorter.planningStats(helper.getLevel(), net(helper, golem)).offThreadRounds() > 0,
                    "no round was planned off the server thread");
        }).thenExecute(() -> {
            helper.assertValueEqual(totals(containers), before, "the items on the network");
            int pairs = kindChestPairs(containers);
            helper.assertTrue(pairs < pairsBefore, "the strays didn't go home: " + pairs + " kind-chest pairs, "
                    + pairsBefore + " before");
            settled.addAll(kindsIn(containers));
            GolemSorter.requestFullSort(helper.getLevel(), net(helper, golem));
        }).thenIdle(120).thenExecute(() -> {
            assertSettled(helper, golem);
            helper.assertValueEqual(kindsIn(containers), settled, "what each chest holds after a second sort");
            GolemSorter.PlanningStats stats = GolemSorter.planningStats(helper.getLevel(), net(helper, golem));
            AlteredAether.LOGGER.info("Large network: {} rounds off the server thread, longest on it {} ms",
                    stats.offThreadRounds(), String.format(java.util.Locale.ROOT, "%.2f", stats.longestOnThread() / 1e6));
            helper.assertTrue(stats.longestOnThread() < ON_THREAD_BUDGET_MS * 1_000_000L, "a round took the server "
                    + String.format(java.util.Locale.ROOT, "%.2f", stats.longestOnThread() / 1e6) + " ms");
        }).thenSucceed();
    }

    /** The most a large network's round may hold up the server thread; generous, as other tests run alongside. */
    private static final int ON_THREAD_BUDGET_MS = 20;

    private static java.util.Map<Item, Integer> totals(List<BaseContainerBlockEntity> containers) {
        java.util.Map<Item, Integer> totals = new java.util.HashMap<>();
        for (BaseContainerBlockEntity container : containers) {
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                ItemStack stack = container.getItem(slot);
                if (!stack.isEmpty()) {
                    totals.merge(stack.getItem(), stack.getCount(), Integer::sum);
                }
            }
        }
        return totals;
    }

    /** How many (kind, chest) pairs there are: each kind counted once in every chest holding it. */
    private static int kindChestPairs(List<BaseContainerBlockEntity> containers) {
        int pairs = 0;
        for (java.util.Set<Item> kinds : kindsIn(containers)) {
            pairs += kinds.size();
        }
        return pairs;
    }

    /** The kinds of item each chest holds, in order. */
    private static List<java.util.Set<Item>> kindsIn(List<BaseContainerBlockEntity> containers) {
        List<java.util.Set<Item>> out = new ArrayList<>();
        for (BaseContainerBlockEntity container : containers) {
            java.util.Set<Item> kinds = new java.util.HashSet<>();
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                if (!container.getItem(slot).isEmpty()) {
                    kinds.add(container.getItem(slot).getItem());
                }
            }
            out.add(kinds);
        }
        return out;
    }

    /** Revert puts the list back as this player saw it when the screen opened, even after another player's move. */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void revertGoesBackToTheOpeningOrder(GameTestHelper helper) {
        floor(helper);
        GravititeGolem golem = golem(helper, HOME);
        selectionChests(helper);
        tablet(helper);
        FakePlayer player = player(helper, "tablet-revert");
        FakePlayer other = player(helper, "tablet-other");
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            BlockPos[] at = selectionStage(helper, golem);
            long a = key(helper, at[0]), b = key(helper, at[1]), c = key(helper, at[2]);
            GolemTabletMenu menu = menu(helper, player, golem);
            // the first send is when the screen takes its opening order
            menu.broadcastChanges();
            ServerLevel level = helper.getLevel();
            GolemNetworks networks = GolemNetworks.get(level);
            GolemNetworks.Net net = net(helper, golem);
            GolemTabletMenu.server(2, other, helper.absolutePos(TABLET), net.color()).serverReorder(List.of(c), a);
            menu.serverReorder(List.of(b), null);
            helper.assertTrue(GolemTablets.order(level, networks, net).equals(List.of(c, a, b)),
                    "the moves gave " + GolemTablets.order(level, networks, net));
            menu.serverRevert();
            helper.assertTrue(GolemTablets.order(level, networks, net).equals(List.of(a, b, c)),
                    "revert gave " + GolemTablets.order(level, networks, net));
        }).thenSucceed();
    }

    /** A screen's moves are held to a few a tick, however many a client sends. */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void movesAreHeldToAFewATick(GameTestHelper helper) {
        floor(helper);
        GravititeGolem golem = golem(helper, HOME);
        selectionChests(helper);
        tablet(helper);
        FakePlayer player = player(helper, "tablet-spam");
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            selectionStage(helper, golem);
            GolemTabletMenu menu = menu(helper, player, golem);
            ServerLevel level = helper.getLevel();
            GolemNetworks networks = GolemNetworks.get(level);
            GolemNetworks.Net net = net(helper, golem);
            int moved = 0;
            for (int i = 0; i < 10; i++) {
                List<Long> before = GolemTablets.order(level, networks, net);
                // the bottom chest to the top, over and over: each lands unless it was dropped
                long bottom = before.getLast(), top = before.getFirst();
                menu.serverReorder(List.of(bottom), top);
                moved += GolemTablets.order(level, networks, net).equals(before) ? 0 : 1;
            }
            helper.assertValueEqual(moved, 4, "moves that landed in one tick");
        }).thenSucceed();
    }

    /**
     * The Golem Chest Network screen's Ctrl+Z: Clear (a replace with nothing) can be undone, and the picks come back
     * as they were, colours and storage picked on a tablet included, glowing again; the depth goes out with the picks.
     */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void undoingAClearBringsThePicksBack(GameTestHelper helper) {
        floor(helper);
        GravititeGolem golem = golem(helper, HOME);
        selectionChests(helper);
        tablet(helper);
        FakePlayer player = player(helper, "network-undo");
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            BlockPos[] at = selectionStage(helper, golem);
            ServerLevel level = helper.getLevel();
            GolemNetworks.Net net = net(helper, golem);
            GolemSelections.toggle(player, net, level, new ItemStack(Items.DIAMOND));
            GolemSelections.toggle(player, net, level, new ItemStack(Items.OAK_LOG));
            GolemSelections.toggleChests(player, net, level, List.of(key(helper, at[0])), new ItemStack(Items.CHEST));
            List<GolemSelections.Pick> before = picks(helper, player, golem);
            helper.assertTrue(before.size() == 3 && GolemSelections.undoable(player, net.id) == 0,
                    "the stage is wrong: " + before);
            GolemSelections.replace(player, net, level, List.of());
            helper.assertTrue(picks(helper, player, golem).isEmpty(), "Clear left picks");
            helper.assertTrue(GolemSelections.undoable(player, net.id) == 1, "Clear can't be undone");
            helper.assertTrue(GolemPayloads.Picks.of(0, List.of(), GolemSelections.undoable(player, net.id)).undoable() == 1,
                    "the picks sent don't say Clear can be undone");
            helper.assertTrue(GolemSelections.undoReplace(player, net, level), "the undo did nothing");
            List<GolemSelections.Pick> after = picks(helper, player, golem);
            helper.assertTrue(after.size() == before.size(), "the undo gave " + after);
            for (int i = 0; i < before.size(); i++) {
                GolemSelections.Pick was = before.get(i), now = after.get(i);
                helper.assertTrue(ItemStack.isSameItemSameComponents(was.item(), now.item())
                        && was.color() == now.color() && was.chests().equals(now.chests()),
                        "pick " + i + " came back as " + now + ", was " + was);
                helper.assertTrue(now.glowUntil() > level.getGameTime(), "pick " + i + " isn't glowing again");
            }
            helper.assertTrue(GolemSelections.undoable(player, net.id) == 0, "the undo is still there");
        }).thenSucceed();
    }

    /** Uses the block at {@code at} as {@code player}, and says its menu opened (a fake player's never does). */
    private static void open(GameTestHelper helper, FakePlayer player, BlockPos at) {
        BlockPos abs = helper.absolutePos(at);
        player.gameMode.useItemOn(player, helper.getLevel(), ItemStack.EMPTY, net.minecraft.world.InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(abs.getCenter(), net.minecraft.core.Direction.UP, abs, false));
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(
                new net.neoforged.neoforge.event.entity.player.PlayerContainerEvent.Open(player, player.containerMenu));
    }

    /** Opening a chest takes it out of the storage picked: a chain keeps its others, and a lone chest's pick goes. */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void openingAPickedChestDropsIt(GameTestHelper helper) {
        floor(helper);
        GravititeGolem golem = golem(helper, HOME);
        selectionChests(helper);
        tablet(helper);
        FakePlayer player = player(helper, "tablet-opener");
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            BlockPos[] at = selectionStage(helper, golem);
            ServerLevel level = helper.getLevel();
            GolemNetworks.Net net = net(helper, golem);
            long a = key(helper, at[0]), b = key(helper, at[1]), c = key(helper, at[2]);
            ItemStack icon = new ItemStack(Items.CHEST);
            GolemSelections.toggleChests(player, net, level, List.of(a, b), icon);
            GolemSelections.toggleChests(player, net, level, List.of(c), icon);
            open(helper, player, at[2]);
            List<GolemSelections.Pick> picks = picks(helper, player, golem);
            helper.assertTrue(picks.size() == 1 && picks.getFirst().chests().equals(List.of(a, b)),
                    "opening c should drop its pick alone: " + picks);
            open(helper, player, at[0]);
            picks = picks(helper, player, golem);
            helper.assertTrue(picks.size() == 1 && picks.getFirst().chests().equals(List.of(b)),
                    "opening a should leave b picked: " + picks);
            // the chain picked again takes the place of what was left of it
            GolemSelections.toggleChests(player, net, level, List.of(a, b), icon);
            picks = picks(helper, player, golem);
            helper.assertTrue(picks.size() == 1 && picks.getFirst().chests().equals(List.of(a, b)),
                    "picking the chain again gave " + picks);
        }).thenSucceed();
    }

    /** Opening a chest a picked item lights puts that chest out; the item stays picked until all holding it are opened. */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void openingEveryChestOfAPickedItemDropsIt(GameTestHelper helper) {
        floor(helper);
        GravititeGolem golem = golem(helper, HOME);
        chest(helper, new BlockPos(12, 2, 12), stacks(Items.DIAMOND, 1));
        chest(helper, new BlockPos(20, 2, 12), stacks(Items.DIAMOND, 1));
        chest(helper, new BlockPos(12, 2, 20));
        tablet(helper);
        FakePlayer player = player(helper, "network-opener");
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            BlockPos[] at = selectionStage(helper, golem);
            GolemSelections.toggle(player, net(helper, golem), helper.getLevel(), new ItemStack(Items.DIAMOND));
            open(helper, player, at[2]);
            List<GolemSelections.Pick> picks = picks(helper, player, golem);
            helper.assertTrue(picks.size() == 1 && picks.getFirst().found().isEmpty(),
                    "opening a chest without diamonds changed the picks: " + picks);
            open(helper, player, at[0]);
            picks = picks(helper, player, golem);
            helper.assertTrue(picks.size() == 1 && picks.getFirst().found().equals(java.util.Set.of(key(helper, at[0]))),
                    "the first chest should be found, the pick kept: " + picks);
            open(helper, player, at[1]);
            helper.assertTrue(picks(helper, player, golem).isEmpty(), "every chest was opened, but the pick is still there");
        }).thenSucceed();
    }

    /** With nothing replaced, undo does nothing; nor does a replace of nothing, or with the same picks, keep one. */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void undoWithNothingToUndoDoesNothing(GameTestHelper helper) {
        floor(helper);
        GravititeGolem golem = golem(helper, HOME);
        selectionChests(helper);
        tablet(helper);
        FakePlayer player = player(helper, "network-undo-none");
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            selectionStage(helper, golem);
            ServerLevel level = helper.getLevel();
            GolemNetworks.Net net = net(helper, golem);
            GolemSelections.replace(player, net, level, List.of());
            helper.assertTrue(GolemSelections.undoable(player, net.id) == 0, "clearing no picks kept an undo");
            GolemSelections.toggle(player, net, level, new ItemStack(Items.DIAMOND));
            helper.assertTrue(!GolemSelections.undoReplace(player, net, level), "an undo with nothing kept did something");
            helper.assertTrue(picks(helper, player, golem).size() == 1, "an empty undo changed the picks");
            GolemSelections.replace(player, net, level, List.of(new ItemStack(Items.DIAMOND)));
            helper.assertTrue(GolemSelections.undoable(player, net.id) == 0, "replacing with the same picks kept an undo");
        }).thenSucceed();
    }

    /** At most {@link GolemSelections#MAX_UNDO} replaces are kept, the latest. */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void undoKeepsTheLastEight(GameTestHelper helper) {
        floor(helper);
        GravititeGolem golem = golem(helper, HOME);
        selectionChests(helper);
        tablet(helper);
        FakePlayer player = player(helper, "network-undo-cap");
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            selectionStage(helper, golem);
            ServerLevel level = helper.getLevel();
            GolemNetworks.Net net = net(helper, golem);
            List<Item> items = List.of(Items.DIAMOND, Items.EMERALD, Items.GOLD_INGOT, Items.IRON_INGOT, Items.COAL,
                    Items.OAK_LOG, Items.STONE, Items.DIRT, Items.SAND, Items.GRAVEL, Items.CLAY_BALL, Items.FLINT);
            for (Item item : items) {
                GolemSelections.replace(player, net, level, List.of(new ItemStack(item)));
            }
            int kept = GolemSelections.undoable(player, net.id);
            helper.assertTrue(kept == GolemSelections.MAX_UNDO, "kept " + kept + " undos");
            GolemSelections.undoReplace(player, net, level);
            List<GolemSelections.Pick> picks = picks(helper, player, golem);
            helper.assertTrue(picks.size() == 1 && picks.getFirst().item().is(items.get(items.size() - 2)),
                    "the undo didn't go back one: " + picks);
        }).thenSucceed();
    }

    /** A comparator reads a linked tablet as it reads the block under a golem: how full the network is. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void aTabletReadsHowFullTheNetworkIs(GameTestHelper helper) {
        floor(helper);
        GravititeGolem golem = golem(helper, HOME);
        BlockPos a = new BlockPos(12, 2, 12);
        chest(helper, a, stacks(Items.COBBLESTONE, 27));
        tablet(helper);
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            BlockPos abs = helper.absolutePos(TABLET);
            BlockState state = helper.getLevel().getBlockState(abs);
            helper.assertTrue(state.getAnalogOutputSignal(helper.getLevel(), abs) == 0, "an unlinked tablet gives a signal");
            link(helper, golem, a);
            linkTablet(helper, golem);
        }).thenIdle(20).thenExecute(() -> {
            BlockPos abs = helper.absolutePos(TABLET);
            int signal = helper.getLevel().getBlockState(abs).getAnalogOutputSignal(helper.getLevel(), abs);
            helper.assertTrue(signal == 15, "a full network reads " + signal);
        }).thenSucceed();
    }
}
