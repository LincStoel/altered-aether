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
package com.linc.alteredaether.client.golem;

import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.network.chat.FormattedText;
import com.mojang.datafixers.util.Either;
import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.entity.golem.GolemSelections;
import com.linc.alteredaether.entity.golem.GolemTabletMenu;
import com.linc.alteredaether.entity.golem.GolemTabletView;
import com.linc.alteredaether.entity.golem.sort.PriorityList;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/**
 * A golem tablet's screen: its network's priority list, one card for each chest, first to fill first. A card shows the
 * chest's block, what it is kept for, its name and where it is, how full it is, and anything wrong with it; hovering
 * one shows what it holds. Chests that fill one after another (one family's, or sharing a pin) are chained: their
 * cards sit together with links between them, and move together.
 *
 * <p>Drag a card to move it: it follows the cursor freely and the others make room. Within its chain it moves among
 * the chain; dragged past the chain's ends, the whole chain comes along. A click picks the chest (or its chain) out in
 * the world, as the Golem Chest Network screen picks items. The search box filters by name, what a chest is kept for,
 * coordinates and contents; dragging still works on what it shows. The golems sort to the new order as it changes.
 *
 * <p>Drawn as the Golem Chest Network screen is: a vanilla-style window tinted towards the network's colour.
 */
public final class GolemTabletScreen extends AbstractContainerScreen<GolemTabletMenu> {
    private static final String KEY = "gui." + AlteredAether.MOD_ID + ".golem_tablet.";
    private static final String NETWORK_KEY = "gui." + AlteredAether.MOD_ID + ".golem_network.";
    private static final ResourceLocation CHAIN = sprite("chain_link");
    private static final ResourceLocation STUCK = sprite("stuck");
    private static final ResourceLocation IN_USE = sprite("in_use");
    private static final ResourceLocation CUT_OFF = sprite("cut_off");
    private static final ResourceLocation REVERT = sprite("revert");

    private static final int WIDTH = 220;
    private static final int MARGIN = 8;
    private static final int SEARCH_Y = 18;
    private static final int BUTTON = 12;
    private static final int LIST_Y = 34;
    private static final int CARD_H = 24;
    /** The list's height with nothing linked: room for the message and how to link storage. */
    private static final int EMPTY_H = 34;
    private static final int GAP = 4;
    private static final int PITCH = CARD_H + GAP;
    private static final int SCROLLBAR_WIDTH = 4;
    private static final int CARD_W = WIDTH - MARGIN * 2 - SCROLLBAR_WIDTH - 2;
    private static final int SCROLLBAR_X = MARGIN + CARD_W + 2;
    private static final int FOOTER = BUTTON + 4;
    private static final int BOTTOM = 7;
    private static final int CHAIN_W = 5, CHAIN_H = 10;
    /** How far a card that follows another in its chain sits in from the left. */
    private static final int INDENT = 6;
    /** How a card is raised: not, as the selection, or held by the cursor (the strongest). */
    private static final int FLAT = 0, SELECTED = 1, HELD = 2;
    /** How far the mouse must move with the button down before a press becomes a drag. */
    private static final double DRAG_START = 3;
    /** The most of the game window's height the screen takes. */
    private static final float MAX_SHARE = 0.75F;
    private static final int FLASH_TICKS = 6;
    /** Strict chests' edge: the yellow their glow takes in the world. */
    private static final int STRICT_EDGE = 0xFFE0B040;
    /** The grey laid over a card whose storage isn't loaded. */
    private static final int UNLOADED_GREY = 0x58505050;

    /**
     * One card shown: the chest, its chain (an index into the view's chains, or -1), whether the search matched it, and
     * whether it follows another in its chain (drawn dimmer, under the chain's first).
     */
    private record Row(GolemTabletView.Card card, int chain, boolean match, boolean follower) {
        long key() {
            return card.key();
        }
    }

    private EditBox search;
    private Button revertButton;
    private GolemNetworkScreen.Style style;
    private int listHeight = CARD_H;
    private int tallest;

    /** The cards in the order shown (the server's, or this screen's own while a move is on its way). */
    private List<GolemTabletView.Card> cards = List.of();
    private List<List<Long>> chains = List.of();
    private final Map<Long, Integer> chainOf = new HashMap<>();
    private List<Row> rows = List.of();
    private int listedReceived = -1;
    private String listedFilter = "";
    /** The order moved to here and sent, kept until the server's list (by its version) has moved on. */
    @Nullable
    private List<Long> pending;
    private int pendingVersion = Integer.MIN_VALUE;

    /** Where each card is drawn (content pixels from the list's top), easing towards where it belongs. */
    private final Map<Long, Float> shownY = new HashMap<>();
    private long lastFrame = Util.getMillis();
    private double scroll;
    private boolean draggingScrollbar;

    // a press on a card, and the drag it may become
    @Nullable
    private Row pressed;
    private double pressX, pressY;
    private boolean dragging;
    /** What is dragged, in order: one card, or a whole chain. */
    private List<Long> block = List.of();
    /** Whether a chained card is dragged on its own, within its chain. */
    private boolean withinChain;
    /** Where the cursor holds the dragged block, from its top left. */
    private double grabX, grabY;
    /** Where the block would drop: an index among the shown cards not dragged. */
    private int dropIndex;
    private double mouseXNow, mouseYNow;

    /** The card the shortcuts move, chosen by a click (its chest glows); null for none. */
    @Nullable
    private Long selectedKey;
    /** A selection sent and not yet answered: until the picks come back, a missing selected pick is not a drop. */
    private boolean selectSent;
    @Nullable
    private List<GolemSelections.Pick> seenPicks;
    /** Whether Ctrl was down when the pressed card was pressed: a Ctrl-click picks it as well, not selects it. */
    private boolean pressCtrl;
    /** When (in ms) the footer's "every colour taken" message goes back to the hint. */
    private long messageUntil;
    /** A scroll to put back once the list first arrives (from the last time this tablet was open), or -1. */
    private double restoreScroll = -1;

    /** What a tablet's screen showed when it closed: its search and scroll. */
    private record Remembered(String search, double scroll) {
    }

    /** Each tablet's {@link Remembered}, this session, by dimension and place. */
    private static final Map<String, Remembered> REMEMBERED = new HashMap<>();
    private static final int MESSAGE_MS = 3000;
    @Nullable
    private Long flashed;
    private int flashTicks;

    public GolemTabletScreen(GolemTabletMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        style = GolemNetworkScreen.Style.of(menu.color().getTextureDiffuseColor());
    }

    private static ResourceLocation sprite(String name) {
        return AlteredAether.id("golem_tablet/" + name);
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Layout

    @Override
    protected void init() {
        imageWidth = WIDTH;
        tallest = 0;
        resize();
        super.init();
        String text = search != null ? search.getValue() : "";
        boolean focused = search != null && search.isFocused();
        if (search == null) {
            Remembered remembered = REMEMBERED.get(memoryKey());
            if (remembered != null) {
                text = remembered.search();
                restoreScroll = remembered.scroll();
            }
        }
        search = addRenderableWidget(new EditBox(font, 0, 0, CARD_W + SCROLLBAR_WIDTH + 2 - 5, BUTTON - 2,
                Component.translatable(KEY + "search")));
        search.setBordered(false);
        search.setMaxLength(100);
        search.setTextColor(0xFFFFFF);
        search.setHint(style.hint(Component.translatable(KEY + "search")));
        search.setValue(text);
        search.setFocused(focused);
        revertButton = addRenderableWidget(new GolemNetworkScreen.SpriteButton(BUTTON, BUTTON, () -> REVERT,
                () -> style, button -> {
                    menu.revert();
                    pending = null;
                }));
        Component label = Component.translatable(KEY + "revert");
        revertButton.setTooltip(Tooltip.create(Component.translatable(KEY + "revert.tooltip")));
        revertButton.setMessage(label);
        resize();
    }

    /**
     * Sizes the window to the list, up to three quarters of the game window; its top stays put as it shrinks, and it is
     * centred again when it grows past its tallest.
     */
    private void resize() {
        int room = (int) (height * MAX_SHARE) - LIST_Y - FOOTER - BOTTOM;
        int wanted = rows.isEmpty() && menu.view().cards().isEmpty() ? EMPTY_H : Math.max(CARD_H, rows.size() * PITCH - GAP);
        listHeight = Math.max(CARD_H, Math.min(wanted, Math.max(CARD_H, room)));
        imageHeight = LIST_Y + listHeight + FOOTER + BOTTOM;
        leftPos = (width - imageWidth) / 2;
        if (imageHeight > tallest) {
            tallest = imageHeight;
            topPos = (height - imageHeight) / 2;
        }
        if (search != null) {
            search.setPosition(leftPos + MARGIN + 3, topPos + SEARCH_Y + 2);
        }
        if (revertButton != null) {
            revertButton.setPosition(leftPos + WIDTH - MARGIN - BUTTON, topPos + LIST_Y + listHeight + 4);
            revertButton.active = menu.moved();
        }
        scroll = Mth.clamp(scroll, 0, maxScroll());
    }

    private int listTop() {
        return topPos + LIST_Y;
    }

    private int listLeft() {
        return leftPos + MARGIN;
    }

    private double maxScroll() {
        return Math.max(0, rows.size() * PITCH - GAP - listHeight);
    }

    // ---------------------------------------------------------------------------------------------------------------
    // The list

    /** Lists the cards again if the server's list, this screen's own order or the search changed. */
    private void relist() {
        String filter = search == null ? "" : search.getValue();
        boolean fresh = menu.received() != listedReceived;
        if (!fresh && filter.equals(listedFilter)) {
            return;
        }
        if (dragging && fresh) {
            // nothing moves under the cursor: the new list waits for the drop
            return;
        }
        if (fresh && pending != null && menu.view().version() != pendingVersion) {
            pending = null;
        }
        listedReceived = menu.received();
        listedFilter = filter;
        GolemNetworkScreen.Style restyled = GolemNetworkScreen.Style.of(menu.color().getTextureDiffuseColor());
        if (!restyled.equals(style)) {
            style = restyled;
            if (search != null) {
                search.setHint(style.hint(Component.translatable(KEY + "search")));
            }
        }
        GolemTabletView.View view = menu.view();
        chains = view.chains();
        chainOf.clear();
        for (int c = 0; c < chains.size(); c++) {
            for (long key : chains.get(c)) {
                chainOf.put(key, c);
            }
        }
        cards = pending == null ? view.cards() : ordered(view.cards(), pending);
        rows = rowsFor(cards, filter);
        if (restoreScroll >= 0 && fresh && !cards.isEmpty()) {
            scroll = restoreScroll;
            restoreScroll = -1;
        }
    }

    /**
     * Drops the selection here if the server no longer has it (dropped from the Golem Chest Network screen, or by a
     * Ctrl-click), once the picks have come back since it was sent.
     */
    private void checkSelection() {
        List<GolemSelections.Pick> picks = menu.picks();
        if (picks == seenPicks) {
            return;
        }
        seenPicks = picks;
        if (selectSent) {
            selectSent = false;
            return;
        }
        if (selectedKey != null && picks.stream().noneMatch(GolemSelections.Pick::selected)) {
            selectedKey = null;
        }
    }

    /** {@code cards} in the order {@code keys} gives (any it doesn't name after, as they were). */
    private static List<GolemTabletView.Card> ordered(List<GolemTabletView.Card> cards, List<Long> keys) {
        Map<Long, GolemTabletView.Card> byKey = new HashMap<>();
        cards.forEach(card -> byKey.put(card.key(), card));
        List<GolemTabletView.Card> out = new ArrayList<>(cards.size());
        for (long key : keys) {
            GolemTabletView.Card card = byKey.remove(key);
            if (card != null) {
                out.add(card);
            }
        }
        for (GolemTabletView.Card card : cards) {
            if (byKey.containsKey(card.key())) {
                out.add(card);
            }
        }
        return out;
    }

    /** The cards the search shows: those it matches, and whole chains where it matches one of them (the rest dimmed). */
    private List<Row> rowsFor(List<GolemTabletView.Card> cards, String filter) {
        Matcher matcher = Matcher.of(filter);
        Set<Integer> matchedChains = new HashSet<>();
        List<Boolean> matched = new ArrayList<>(cards.size());
        for (GolemTabletView.Card card : cards) {
            boolean match = matcher.test(card);
            matched.add(match);
            Integer chain = chainOf.get(card.key());
            if (match && chain != null) {
                matchedChains.add(chain);
            }
        }
        List<Row> out = new ArrayList<>();
        Set<Integer> headed = new HashSet<>();
        for (int i = 0; i < cards.size(); i++) {
            GolemTabletView.Card card = cards.get(i);
            int chain = chainOf.getOrDefault(card.key(), -1);
            if (matched.get(i) || chain >= 0 && matchedChains.contains(chain)) {
                out.add(new Row(card, chain, matched.get(i), chain >= 0 && !headed.add(chain)));
            }
        }
        return out;
    }

    /**
     * What the search box matches: a card's name, what it is kept for (as saved, or in words), its coordinates (numbers
     * typed in order: "120 64" matches x 120 and y 64, or y 120 and z 64, each number found within the coordinate), and
     * what it holds (read as the Golem Chest Network screen reads it: {@code @mod}, {@code #tag} and the rest).
     */
    private record Matcher(String text, List<String> numbers, Predicate<ItemStack> items) {
        static Matcher of(String filter) {
            String text = filter.trim().toLowerCase(Locale.ROOT);
            List<String> numbers = new ArrayList<>();
            if (text.matches("[-0-9 ,]+")) {
                for (String part : text.split("[ ,]+")) {
                    if (!part.isEmpty()) {
                        numbers.add(part);
                    }
                }
            }
            return new Matcher(text, numbers, ItemSearch.parse(filter));
        }

        boolean test(GolemTabletView.Card card) {
            if (text.isEmpty()) {
                return true;
            }
            if (card.name().getString().toLowerCase(Locale.ROOT).contains(text)
                    || card.family().toLowerCase(Locale.ROOT).replace('_', ' ').contains(text)
                    || card.pinned().toLowerCase(Locale.ROOT).contains(text)) {
                return true;
            }
            if (!numbers.isEmpty()) {
                String[] at = {Integer.toString(card.pos().getX()), Integer.toString(card.pos().getY()),
                        Integer.toString(card.pos().getZ())};
                for (int start = 0; start + numbers.size() <= at.length; start++) {
                    boolean all = true;
                    for (int j = 0; j < numbers.size() && all; j++) {
                        all = at[start + j].contains(numbers.get(j));
                    }
                    if (all) {
                        return true;
                    }
                }
            }
            for (ItemStack stack : card.contents()) {
                if (items.test(stack)) {
                    return true;
                }
            }
            return false;
        }
    }

    /** The keys of {@code row}'s chain in the order shown, or just its own. */
    private List<Long> unitOf(Row row) {
        if (row.chain() < 0) {
            return List.of(row.key());
        }
        List<Long> unit = new ArrayList<>();
        for (GolemTabletView.Card card : cards) {
            if (chainOf.getOrDefault(card.key(), -1) == row.chain()) {
                unit.add(card.key());
            }
        }
        return unit;
    }

    private List<Long> order() {
        List<Long> keys = new ArrayList<>(cards.size());
        cards.forEach(card -> keys.add(card.key()));
        return keys;
    }

    /**
     * Moves {@code moved} before {@code before} (null: the bottom), here at once and on the server. Returns whether
     * anything moved.
     */
    private boolean move(List<Long> moved, @Nullable Long before) {
        List<Long> keys = order();
        if (!PriorityList.move(keys, moved, before)) {
            return false;
        }
        PriorityList.gather(keys, chains);
        pending = keys;
        pendingVersion = menu.view().version();
        menu.reorder(moved, before);
        cards = ordered(cards, keys);
        rows = rowsFor(cards, listedFilter);
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.STONE_BUTTON_CLICK_ON, 1.6F, 0.25F));
        return true;
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Drawing

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        mouseXNow = mouseX;
        mouseYNow = mouseY;
        relist();
        checkSelection();
        resize();
        long now = Util.getMillis();
        float dt = Math.min(0.1F, (now - lastFrame) / 1000F);
        lastFrame = now;
        if (dragging) {
            autoscroll(mouseY, dt);
            updateDrop();
        }
        ease(dt);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderCards(graphics, mouseX, mouseY);
        if (!dragging) {
            renderHoverTooltip(graphics, mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        style.blit(graphics, GolemNetworkScreen.WINDOW, style.tint(), leftPos, topPos, imageWidth, imageHeight);
        int x = leftPos + MARGIN, y = topPos + SEARCH_Y;
        int x1 = x + CARD_W + SCROLLBAR_WIDTH + 2, y1 = y + BUTTON;
        graphics.fill(x, y, x1, y1, style.field());
        graphics.fill(x, y, x1 - 1, y + 1, style.engraveDark());
        graphics.fill(x, y, x + 1, y1 - 1, style.engraveDark());
        graphics.fill(x + 1, y1 - 1, x1, y1, style.engraveLight());
        graphics.fill(x1 - 1, y + 1, x1, y1, style.engraveLight());
        renderScrollbar(graphics);
    }

    private void renderScrollbar(GuiGraphics graphics) {
        if (maxScroll() == 0) {
            return;
        }
        int x = leftPos + SCROLLBAR_X;
        int y = listTop();
        graphics.fill(x, y, x + SCROLLBAR_WIDTH, y + listHeight, style.track());
        double content = Math.max(1, rows.size() * PITCH - GAP);
        int thumb = maxScroll() == 0 ? listHeight : Math.max(8, (int) (listHeight * listHeight / content));
        int offset = maxScroll() == 0 ? 0 : (int) ((listHeight - thumb) * scroll / maxScroll());
        graphics.fill(x, y + offset, x + SCROLLBAR_WIDTH, y + offset + thumb, style.shadow());
        graphics.fill(x, y + offset, x + SCROLLBAR_WIDTH - 1, y + offset + thumb - 1, style.thumb());
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, GolemNetworkScreen.trimmed(font, heading(), imageWidth - MARGIN * 2), MARGIN, 6,
                style.text(), false);
        renderFooter(graphics);
        if (rows.isEmpty()) {
            boolean none = menu.view().cards().isEmpty();
            Component empty = Component.translatable(KEY + (none ? "empty" : "no_match"));
            int y = LIST_Y + (none ? 2 : CARD_H / 2 - 4);
            graphics.drawString(font, empty, (imageWidth - font.width(empty)) / 2, y, style.text(), false);
            if (none) {
                for (FormattedCharSequence line : font.split(Component.translatable(KEY + "empty.hint"), CARD_W)) {
                    y += 10;
                    graphics.drawString(font, line, (imageWidth - font.width(line)) / 2, y, style.text(), false);
                }
            }
        }
    }

    /**
     * The footer, left of Revert: how to move cards (hover it for every shortcut), or for a moment after a pick found
     * every colour taken, that.
     */
    private void renderFooter(GuiGraphics graphics) {
        boolean message = Util.getMillis() < messageUntil;
        Component text = Component.translatable(KEY + (message ? "colours_taken" : "hint"));
        int y = LIST_Y + listHeight + 4 + 2;
        graphics.drawString(font, GolemNetworkScreen.trimmed(font, text, hintWidth()), MARGIN, y,
                message ? 0xB02020 : style.text(), false);
    }

    private int hintWidth() {
        return WIDTH - MARGIN * 2 - BUTTON - 4;
    }

    private boolean overHint(double mouseX, double mouseY) {
        double x = mouseX - leftPos - MARGIN, y = mouseY - (topPos + LIST_Y + listHeight + 4);
        return x >= 0 && x < hintWidth() && y >= 0 && y < BUTTON;
    }

    /** The title: a golem tablet, and whose: the network's colour. */
    private Component heading() {
        return Component.translatable(KEY + "title",
                Component.translatable("color.minecraft." + menu.color().getName()));
    }

    /** Where each card belongs now: in order, with a gap where a dragged block would drop. */
    private Map<Long, Float> targets() {
        Map<Long, Float> targets = new HashMap<>();
        int index = 0;
        for (Row row : rows) {
            if (dragging && block.contains(row.key())) {
                continue;
            }
            if (dragging && index == dropIndex) {
                index += block.size();
            }
            targets.put(row.key(), (float) (index * PITCH));
            index++;
        }
        return targets;
    }

    private void ease(float dt) {
        Map<Long, Float> targets = targets();
        float k = Math.min(1, dt * 18);
        for (Map.Entry<Long, Float> target : targets.entrySet()) {
            Float shown = shownY.get(target.getKey());
            shownY.put(target.getKey(), shown == null ? target.getValue() : shown + (target.getValue() - shown) * k);
        }
        shownY.keySet().retainAll(unionKeys(targets.keySet()));
    }

    private Set<Long> unionKeys(Set<Long> keys) {
        Set<Long> out = new HashSet<>(keys);
        out.addAll(block);
        return out;
    }

    private void renderCards(GuiGraphics graphics, int mouseX, int mouseY) {
        int left = listLeft();
        int top = listTop();
        graphics.enableScissor(left - 2, top, left + CARD_W + 2, top + listHeight);
        Row hovered = dragging ? null : rowAt(mouseX, mouseY);
        List<Row> shown = new ArrayList<>();
        for (Row row : rows) {
            if (!(dragging && block.contains(row.key()))) {
                shown.add(row);
            }
        }
        // the selected card last, so it is raised over its neighbours
        Row selected = null;
        for (Row row : shown) {
            if (selectedKey != null && row.key() == selectedKey) {
                selected = row;
                continue;
            }
            renderShown(graphics, row, top, row == hovered, FLAT);
        }
        if (selected != null) {
            renderShown(graphics, selected, top, selected == hovered, SELECTED);
        }
        // links between chained cards side by side
        for (int i = 0; i + 1 < shown.size(); i++) {
            Row a = shown.get(i), b = shown.get(i + 1);
            if (a.chain() >= 0 && a.chain() == b.chain()) {
                float ya = shownY.getOrDefault(a.key(), 0F), yb = shownY.getOrDefault(b.key(), 0F);
                if (yb - ya <= PITCH + 1) {
                    renderLinks(graphics, left, top + Math.round(ya - (float) scroll) + CARD_H);
                }
            }
        }
        graphics.disableScissor();
        if (dragging) {
            renderDragged(graphics);
        }
    }

    private void renderShown(GuiGraphics graphics, Row row, int top, boolean hovered, int lift) {
        int y = top + Math.round(shownY.getOrDefault(row.key(), 0F) - (float) scroll);
        if (y + CARD_H < top || y > top + listHeight) {
            return;
        }
        boolean down = pressed != null && !dragging && pressed.key() == row.key();
        renderCard(graphics, row, listLeft() + indent(row), y + (down ? 1 : 0), CARD_W - indent(row), hovered, lift,
                down);
    }

    /** How far {@code row}'s card sits in: a chain's followers are indented under its first. */
    private static int indent(Row row) {
        return row.follower() ? INDENT : 0;
    }

    /** The dragged card (or chain), under the cursor wherever it goes, over everything else. */
    private void renderDragged(GuiGraphics graphics) {
        int x = (int) Math.round(mouseXNow - grabX);
        int y = (int) Math.round(mouseYNow - grabY);
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 300);
        for (int i = 0; i < block.size(); i++) {
            Row row = rowOf(block.get(i));
            if (row != null) {
                renderCard(graphics, row, x + indent(row), y + i * PITCH, CARD_W - indent(row), false, HELD, false);
            }
            if (i + 1 < block.size()) {
                renderLinks(graphics, x, y + i * PITCH + CARD_H);
            }
        }
        graphics.pose().popPose();
    }

    @Nullable
    private Row rowOf(long key) {
        for (Row row : rows) {
            if (row.key() == key) {
                return row;
            }
        }
        return null;
    }

    /**
     * The links across the gap below a card at {@code bottom}: the left one in the indent beside the follower, the
     * right one by both cards' shared right edge.
     */
    private void renderLinks(GuiGraphics graphics, int left, int bottom) {
        int y = bottom + GAP / 2 - CHAIN_H / 2;
        graphics.blitSprite(CHAIN, left + 1, y, CHAIN_W, CHAIN_H);
        graphics.blitSprite(CHAIN, left + CARD_W - 7 - CHAIN_W, y, CHAIN_W, CHAIN_H);
    }

    /**
     * One card, {@code width} wide at {@code x} (a follower's indent taken off): raised in the window's tint, or
     * lifted with a shadow when selected or held; its pick's colour around it; a yellow edge if pinned; the item it is
     * kept for, what it is kept for, its name and place, its place in the list, any trouble, and how full it is along
     * the bottom. Greyed while not loaded, dimmed when only its chain matched the search; hovered, it is outlined.
     */
    private void renderCard(GuiGraphics graphics, Row row, int x, int y, int width, boolean hovered, int lift,
                            boolean down) {
        GolemTabletView.Card card = row.card();
        int x1 = x + width;
        if (lift != FLAT) {
            int shadow = lift == HELD ? 4 : 2;
            x -= 1;
            y -= 1;
            x1 -= 1;
            graphics.fill(x + shadow, y + shadow, x1 + shadow, y + CARD_H + shadow, 0x50000000);
        }
        int y1 = y + CARD_H;
        int face = lift == FLAT ? style.slotTint() : ScreenPalette.blend(style.slotTint(), 0xFFFFFF, 0.25F);
        graphics.fill(x, y, x1, y1, 0xFF000000 | face);
        graphics.fill(x, y, x1 - 1, y + 1, style.engraveLight());
        graphics.fill(x, y, x + 1, y1 - 1, style.engraveLight());
        graphics.fill(x + 1, y1 - 1, x1, y1, style.engraveDark());
        graphics.fill(x1 - 1, y + 1, x1, y1, style.engraveDark());
        if (card.has(GolemTabletView.STRICT)) {
            graphics.fill(x + 1, y + 1, x + 3, y1 - 1, STRICT_EDGE);
        }
        GolemSelections.Pick pick = pickOf(card.key());
        if (pick != null) {
            renderPickOutline(graphics, pick, x, y, x1);
        }
        graphics.renderItem(shownIcon(card), x + 4, y + 4);
        int textX = x + 24;
        int right = x1 - 4;
        String place = "#" + (indexOf(card.key()) + 1);
        int placeW = font.width(place);
        graphics.drawString(font, GolemNetworkScreen.trimmed(font, keptFor(card), right - placeW - 4 - textX), textX,
                y + 3, style.cardText(), false);
        graphics.drawString(font, place, right - placeW, y + 3, style.cardDim(), false);
        // the trouble marks, right to left
        int markX = right;
        Component notLoaded = Component.translatable(KEY + "not_loaded");
        if (!card.loaded()) {
            markX -= font.width(notLoaded) + 3;
        }
        for (int flag : new int[]{GolemTabletView.CUT_OFF, GolemTabletView.IN_USE, GolemTabletView.STUCK}) {
            if (card.has(flag)) {
                markX -= 5;
                graphics.blitSprite(flag == GolemTabletView.STUCK ? STUCK : flag == GolemTabletView.IN_USE ? IN_USE : CUT_OFF,
                        markX, y + 12, 5, 7);
                markX -= 2;
            }
        }
        Component where = Component.literal(card.name().getString() + "  " + card.pos().getX() + ", "
                + card.pos().getY() + ", " + card.pos().getZ());
        graphics.drawString(font, GolemNetworkScreen.trimmed(font, where, markX - 3 - textX), textX, y + 12,
                style.cardDim(), false);
        if (card.loaded() && card.fill() >= 0) {
            // two pixels clear of the text, inside the bottom edge
            int barY = y1 - 3;
            graphics.fill(textX, barY, right, barY + 2, style.barTrack());
            int fill = Math.round((right - textX) * Mth.clamp(card.fill(), 0, 1));
            if (fill > 0) {
                graphics.fill(textX, barY, textX + fill, barY + 2, style.barFill());
            }
        }
        if (!card.loaded()) {
            graphics.fill(RenderType.guiOverlay(), x, y, x1, y1, UNLOADED_GREY);
            // over the grey, in a colour picked for the greyed card, so it reads
            int greyed = ScreenPalette.blend(face, UNLOADED_GREY & 0xFFFFFF, (UNLOADED_GREY >>> 24) / 255F);
            graphics.drawString(font, notLoaded, right - font.width(notLoaded), y + 12, ScreenPalette.readable(greyed),
                    false);
        } else if (!row.match()) {
            graphics.fill(RenderType.guiOverlay(), x, y, x1, y1, 0x70000000 | style.tint() & 0xFFFFFF);
        }
        if (down) {
            graphics.fill(RenderType.guiOverlay(), x, y, x1, y1, 0x18000000);
        }
        if (flashTicks > 0 && flashed != null && flashed == card.key()) {
            graphics.fill(RenderType.guiOverlay(), x, y, x1, y1, 0x90FF3030);
        }
        if (hovered) {
            int edge = 0xFF000000 | style.cardText();
            graphics.fill(RenderType.guiOverlay(), x + 1, y + 1, x1 - 1, y + 2, edge);
            graphics.fill(RenderType.guiOverlay(), x + 1, y1 - 2, x1 - 1, y1 - 1, edge);
            graphics.fill(RenderType.guiOverlay(), x + 1, y + 2, x + 2, y1 - 2, edge);
            graphics.fill(RenderType.guiOverlay(), x1 - 2, y + 2, x1 - 1, y1 - 2, edge);
        }
    }

    /** What a card shows: the item it holds most of (what it is kept for, at a glance), else its block. */
    private static ItemStack shownIcon(GolemTabletView.Card card) {
        ItemStack most = ItemStack.EMPTY;
        for (ItemStack stack : card.contents()) {
            if (stack.getCount() > most.getCount()) {
                most = stack;
            }
        }
        return most.isEmpty() ? card.icon() : most;
    }

    /**
     * A picked card's outline in its pick's colour, beating with the picks' glow: a bright line round the card and a
     * fainter one just inside it.
     */
    private static void renderPickOutline(GuiGraphics graphics, GolemSelections.Pick pick, int x, int y, int x1) {
        int rgb = GolemGlow.color(pick.color().getTextureDiffuseColor());
        float pulse = GolemGlow.pulse();
        int outer = (int) (255 * (0.7F + 0.3F * pulse)) << 24 | rgb;
        int inner = (int) (255 * (0.25F + 0.2F * pulse)) << 24 | rgb;
        int y1 = y + CARD_H;
        graphics.fill(x - 1, y - 1, x1 + 1, y, outer);
        graphics.fill(x - 1, y1, x1 + 1, y1 + 1, outer);
        graphics.fill(x - 1, y, x, y1, outer);
        graphics.fill(x1, y, x1 + 1, y1, outer);
        graphics.fill(x, y, x1, y + 1, inner);
        graphics.fill(x, y1 - 1, x1, y1, inner);
        graphics.fill(x, y + 1, x + 1, y1 - 1, inner);
        graphics.fill(x1 - 1, y + 1, x1, y1 - 1, inner);
    }

    private int indexOf(long key) {
        for (int i = 0; i < cards.size(); i++) {
            if (cards.get(i).key() == key) {
                return i;
            }
        }
        return -1;
    }

    /**
     * What a chest is kept for, as its card says it: the item pinned to it, its family's last word, or (kept for
     * nothing yet) whether it is free or holds what hasn't been sorted.
     */
    private static Component keptFor(GolemTabletView.Card card) {
        if (!card.pinned().isEmpty()) {
            return Component.literal(card.pinned());
        }
        if (!card.family().isEmpty()) {
            List<String> words = GolemNetworkScreen.familyWords(card.family());
            return words.isEmpty() ? Component.translatable(NETWORK_KEY + "odds_and_ends") : Component.literal(words.getLast());
        }
        return Component.translatable(KEY + (card.contents().isEmpty() ? "free" : "unsorted"));
    }

    @Nullable
    private GolemSelections.Pick pickOf(long key) {
        for (GolemSelections.Pick pick : menu.picks()) {
            if (pick.chests().contains(key)) {
                return pick;
            }
        }
        return null;
    }

    /** A card's tooltip: what it holds, as a shulker box shows it, under its name, with the rest of what it tells. */
    private void renderHoverTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (overHint(mouseX, mouseY)) {
            List<FormattedCharSequence> help = new ArrayList<>(font.split(Component.translatable(KEY + "help"), 220));
            help.addAll(font.split(Component.translatable(KEY + "help.keys", TabletKeys.TOP.getTranslatedKeyMessage(),
                    TabletKeys.BOTTOM.getTranslatedKeyMessage(), TabletKeys.UP.getTranslatedKeyMessage(),
                    TabletKeys.DOWN.getTranslatedKeyMessage(), TabletKeys.UNDO.getTranslatedKeyMessage())
                    .withStyle(ChatFormatting.GRAY), 220));
            graphics.renderTooltip(font, help, mouseX, mouseY);
            return;
        }
        Row row = rowAt(mouseX, mouseY);
        if (row == null) {
            return;
        }
        GolemTabletView.Card card = row.card();
        List<Component> lines = new ArrayList<>();
        lines.add(card.name());
        if (!card.family().isEmpty()) {
            List<String> words = GolemNetworkScreen.familyWords(card.family());
            lines.add((words.isEmpty() ? Component.translatable(NETWORK_KEY + "odds_and_ends")
                    : Component.literal(String.join(" › ", words))).withStyle(ChatFormatting.GRAY));
        }
        lines.add(Component.translatable(NETWORK_KEY + "at", card.pos().getX(), card.pos().getY(), card.pos().getZ())
                .withStyle(ChatFormatting.GRAY));
        if (!card.loaded()) {
            lines.add(Component.translatable(KEY + "not_loaded").withStyle(ChatFormatting.GRAY));
            graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
            return;
        }
        lines.add(Component.translatable(KEY + "fill", Math.round(card.fill() * 100)).withStyle(ChatFormatting.GRAY));
        int pinAt = -1;
        if (card.has(GolemTabletView.STRICT)) {
            lines.add(Component.translatable(KEY + "strict", card.pinned()).withStyle(ChatFormatting.YELLOW));
            pinAt = lines.size();
        }
        if (card.has(GolemTabletView.STUCK)) {
            lines.add(Component.translatable(KEY + "stuck").withStyle(ChatFormatting.RED));
        }
        if (card.has(GolemTabletView.IN_USE)) {
            lines.add(Component.translatable(KEY + "in_use").withStyle(ChatFormatting.GOLD));
        }
        if (card.has(GolemTabletView.CUT_OFF)) {
            lines.add(Component.translatable(KEY + "cut_off").withStyle(ChatFormatting.RED));
        }
        if (row.chain() >= 0) {
            lines.add(Component.translatable(KEY + "chained").withStyle(ChatFormatting.GRAY));
        }
        List<ItemStack> contents = card.contents();
        List<ItemStack> shown = contents.size() > ContentsTooltip.MAX ? contents.subList(0, ContentsTooltip.MAX) : contents;
        if (contents.isEmpty() || contents.size() > shown.size()) {
            lines.add(1, (contents.isEmpty() ? Component.translatable(KEY + "contents_empty")
                    : Component.translatable(KEY + "contents_more", contents.size() - shown.size()))
                    .withStyle(ChatFormatting.GRAY));
            if (pinAt >= 0) {
                pinAt++;
            }
        }
        // what the pin lets through goes under its line: a list filter's items, an attribute filter's attributes
        List<Either<FormattedText, TooltipComponent>> elements = PinTooltip.lines(lines);
        if (pinAt >= 0) {
            elements.addAll(pinAt, PinTooltip.of(card.pin()));
        }
        if (!shown.isEmpty()) {
            elements.add(Either.right(new ContentsTooltip(List.copyOf(shown))));
        }
        graphics.renderComponentTooltipFromElements(font, elements, mouseX, mouseY, ItemStack.EMPTY);
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Finding things under the mouse

    @Nullable
    private Row rowAt(double mouseX, double mouseY) {
        double x = mouseX - listLeft();
        double y = mouseY - listTop();
        if (x < 0 || x >= CARD_W || y < 0 || y >= listHeight) {
            return null;
        }
        for (Row row : rows) {
            float top = shownY.getOrDefault(row.key(), 0F) - (float) scroll;
            if (y >= top && y < top + CARD_H) {
                return x >= indent(row) ? row : null;
            }
        }
        return null;
    }

    private boolean overScrollbar(double mouseX, double mouseY) {
        double x = mouseX - leftPos - SCROLLBAR_X;
        double y = mouseY - listTop();
        return x >= -1 && x < SCROLLBAR_WIDTH + 1 && y >= 0 && y < listHeight;
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Dragging

    private void startDrag() {
        dragging = true;
        Row row = pressed;
        if (row == null) {
            return;
        }
        withinChain = row.chain() >= 0;
        block = List.of(row.key());
        float top = shownY.getOrDefault(row.key(), 0F) - (float) scroll;
        grabX = pressX - listLeft();
        grabY = pressY - (listTop() + top);
        dropIndex = restIndexOf(row.key());
        search.setFocused(false);
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.8F, 0.25F));
    }

    /** The shown cards not being dragged. */
    private List<Row> rest() {
        List<Row> rest = new ArrayList<>();
        for (Row row : rows) {
            if (!block.contains(row.key())) {
                rest.add(row);
            }
        }
        return rest;
    }

    private int restIndexOf(long key) {
        int index = 0;
        for (Row row : rows) {
            if (row.key() == key) {
                return index;
            }
            if (!block.contains(row.key())) {
                index++;
            }
        }
        return index;
    }

    /**
     * Where the dragged block would drop, from where it is held: never inside another chain (it goes before or after
     * that chain, whichever is nearer), and a chained card dragged alone stays within its chain until it is dragged
     * past the chain's ends, when the whole chain comes along.
     */
    private void updateDrop() {
        double blockTop = mouseYNow - grabY - listTop() + scroll;
        List<Row> rest = rest();
        int index = Mth.clamp((int) Math.round(blockTop / PITCH), 0, rest.size());
        if (withinChain && pressed != null) {
            int first = -1, last = -1;
            for (int i = 0; i < rest.size(); i++) {
                if (rest.get(i).chain() == pressed.chain()) {
                    first = first < 0 ? i : first;
                    last = i;
                }
            }
            if (first >= 0 && (index < first || index > last + 1)) {
                // past the chain's ends: the whole chain is dragged now, held where the card was in it
                List<Long> unit = unitOf(pressed);
                int at = unit.indexOf(pressed.key());
                withinChain = false;
                block = unit;
                grabY += at * PITCH;
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.CHAIN_PLACE, 1.2F, 0.3F));
                updateDrop();
                return;
            }
            dropIndex = first < 0 ? index : Mth.clamp(index, first, last + 1);
            return;
        }
        if (index > 0 && index < rest.size()) {
            Row above = rest.get(index - 1), below = rest.get(index);
            if (above.chain() >= 0 && above.chain() == below.chain()) {
                int first = index - 1, last = index;
                while (first > 0 && rest.get(first - 1).chain() == above.chain()) {
                    first--;
                }
                while (last + 1 < rest.size() && rest.get(last + 1).chain() == above.chain()) {
                    last++;
                }
                double mid = (first + last + 1) / 2.0;
                index = blockTop / PITCH < mid ? first : last + 1;
            }
        }
        dropIndex = index;
    }

    private void drop() {
        if (!insideWindow(mouseXNow, mouseYNow)) {
            // let go outside the window: nothing moves
            cancelDrag();
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 0.8F, 0.2F));
            return;
        }
        List<Row> rest = rest();
        Long before = dropIndex < rest.size() ? rest.get(dropIndex).key() : null;
        List<Long> moved = block;
        // the dropped cards settle from where they were let go
        float top = (float) (mouseYNow - grabY - listTop() + scroll);
        for (int i = 0; i < moved.size(); i++) {
            shownY.put(moved.get(i), top + i * PITCH);
        }
        dragging = false;
        block = List.of();
        pressed = null;
        if (!move(moved, before)) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.2F, 0.15F));
        }
    }

    private boolean insideWindow(double mouseX, double mouseY) {
        return mouseX >= leftPos && mouseX < leftPos + imageWidth && mouseY >= topPos && mouseY < topPos + imageHeight;
    }

    private void cancelDrag() {
        dragging = false;
        block = List.of();
        pressed = null;
    }

    private void autoscroll(double mouseY, float dt) {
        double edge = 14;
        double speed = 220 * dt;
        if (mouseY < listTop() + edge) {
            scroll = Mth.clamp(scroll - speed, 0, maxScroll());
        } else if (mouseY > listTop() + listHeight - edge) {
            scroll = Mth.clamp(scroll + speed, 0, maxScroll());
        }
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Input

    @Override
    protected void containerTick() {
        super.containerTick();
        if (flashTicks > 0) {
            flashTicks--;
        }
    }

    /**
     * A click on a card: selects it (its chest, or chain, glows and the shortcuts move it), or, if it is the selected
     * card, drops the selection. With Ctrl, picks it as well as the selection, or drops that pick.
     */
    private void clicked(Row row, boolean ctrl) {
        if (ctrl) {
            boolean picked = pickOf(row.key()) != null;
            if (!picked && menu.picks().size() >= GolemSelections.MAX) {
                refuse(row);
                return;
            }
            menu.togglePick(unitOf(row));
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.4F, 0.4F));
            return;
        }
        if (selectedKey != null && selectedKey == row.key()) {
            selectedKey = null;
            selectSent = true;
            menu.select(List.of());
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F, 0.3F));
            return;
        }
        if (select(row)) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.4F, 0.4F));
        }
    }

    /** Makes {@code row} the selection. Returns false (and says why) if it couldn't glow: every colour taken. */
    private boolean select(Row row) {
        if (selectedKey != null && selectedKey == row.key()) {
            return true;
        }
        boolean freesOne = pickOf(row.key()) != null || menu.picks().stream().anyMatch(GolemSelections.Pick::selected);
        if (!freesOne && menu.picks().size() >= GolemSelections.MAX) {
            refuse(row);
            return false;
        }
        selectedKey = row.key();
        selectSent = true;
        menu.select(unitOf(row));
        return true;
    }

    /** Every glow colour is taken: the card flashes red, and the footer says so for a moment. */
    private void refuse(Row row) {
        flashed = row.key();
        flashTicks = FLASH_TICKS;
        messageUntil = Util.getMillis() + MESSAGE_MS;
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 0.5F, 0.6F));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (dragging) {
            return true;
        }
        Row row = rowAt(mouseX, mouseY);
        if (row != null && TabletKeys.clicked(TabletKeys.TOP, button)) {
            select(row);
            toTop(row);
            return true;
        }
        if (row != null && TabletKeys.clicked(TabletKeys.BOTTOM, button)) {
            select(row);
            toBottom(row);
            return true;
        }
        if (overScrollbar(mouseX, mouseY) && maxScroll() > 0) {
            draggingScrollbar = true;
            scrollTo(mouseY);
            return true;
        }
        boolean overSearch = mouseX >= leftPos + MARGIN && mouseX < leftPos + MARGIN + CARD_W + SCROLLBAR_WIDTH + 2
                && mouseY >= topPos + SEARCH_Y && mouseY < topPos + SEARCH_Y + BUTTON;
        if (overSearch) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                search.setValue("");
            }
            setFocused(search);
            search.setFocused(true);
            return true;
        }
        if (row != null && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            pressed = row;
            pressCtrl = hasControlDown();
            pressX = mouseX;
            pressY = mouseY;
            search.setFocused(false);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingScrollbar) {
            scrollTo(mouseY);
            return true;
        }
        if (pressed != null && !dragging && Math.hypot(mouseX - pressX, mouseY - pressY) >= DRAG_START) {
            startDrag();
        }
        if (dragging) {
            mouseXNow = mouseX;
            mouseYNow = mouseY;
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        draggingScrollbar = false;
        if (dragging) {
            drop();
            return true;
        }
        if (pressed != null) {
            Row row = pressed;
            pressed = null;
            clicked(row, pressCtrl);
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0 && maxScroll() > 0) {
            scroll = Mth.clamp(scroll - scrollY * PITCH, 0, maxScroll());
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private void scrollTo(double mouseY) {
        double y = (mouseY - listTop()) / listHeight;
        scroll = Mth.clamp(y * maxScroll(), 0, maxScroll());
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (dragging && keyCode == GLFW.GLFW_KEY_ESCAPE) {
            cancelDrag();
            return true;
        }
        if (search.isFocused() && keyCode != GLFW.GLFW_KEY_ESCAPE) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                search.setFocused(false);
                return true;
            }
            search.keyPressed(keyCode, scanCode, modifiers);
            return true;
        }
        if (!dragging && TabletKeys.pressed(TabletKeys.UNDO, keyCode, scanCode)) {
            if (menu.undo()) {
                pending = null;
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.STONE_BUTTON_CLICK_OFF, 1.4F,
                        0.25F));
            }
            return true;
        }
        if (!dragging) {
            Row target = keyTarget();
            if (target != null && TabletKeys.pressed(TabletKeys.UP, keyCode, scanCode)) {
                step(target, -1);
                return true;
            }
            if (target != null && TabletKeys.pressed(TabletKeys.DOWN, keyCode, scanCode)) {
                step(target, 1);
                return true;
            }
            if (target != null && TabletKeys.pressed(TabletKeys.TOP, keyCode, scanCode)) {
                toTop(target);
                return true;
            }
            if (target != null && TabletKeys.pressed(TabletKeys.BOTTOM, keyCode, scanCode)) {
                toBottom(target);
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        return search.isFocused() ? search.charTyped(codePoint, modifiers) : super.charTyped(codePoint, modifiers);
    }

    /**
     * The card a shortcut moves: the selected one, if it is shown. Never the one under the cursor: a moved card slides
     * out from under it, and the next press would move whatever slid in.
     */
    @Nullable
    private Row keyTarget() {
        return selectedKey == null ? null : rowOf(selectedKey);
    }

    private void toTop(Row row) {
        List<Long> unit = unitOf(row);
        List<Long> keys = order();
        keys.removeAll(unit);
        move(unit, keys.isEmpty() ? null : keys.getFirst());
    }

    private void toBottom(Row row) {
        move(unitOf(row), null);
    }

    /**
     * Moves a card one place up ({@code -1}) or down: within its chain while it isn't at the chain's end that way, else
     * its whole chain (or the card alone) past the card or chain next to it among those shown (as a drag moves among
     * what a search shows; the hidden ones keep their places).
     */
    private void step(Row row, int direction) {
        List<Long> keys = order();
        List<Long> seen = rows.stream().map(Row::key).toList();
        if (row.chain() >= 0) {
            List<Long> unit = unitOf(row);
            int at = unit.indexOf(row.key());
            if (direction < 0 && at > 0) {
                move(List.of(row.key()), unit.get(at - 1));
                return;
            }
            if (direction > 0 && at < unit.size() - 1) {
                Long before = at + 2 < unit.size() ? unit.get(at + 2) : after(keys, unit.getLast());
                move(List.of(row.key()), before);
                return;
            }
        }
        List<Long> unit = unitOf(row);
        if (direction < 0) {
            int first = seen.indexOf(unit.getFirst());
            if (first <= 0) {
                return;
            }
            List<Long> previous = unitOfKey(seen.get(first - 1));
            move(unit, previous.getFirst());
        } else {
            int last = seen.indexOf(unit.getLast());
            if (last < 0 || last >= seen.size() - 1) {
                return;
            }
            List<Long> next = unitOfKey(seen.get(last + 1));
            move(unit, after(keys, next.getLast()));
        }
    }

    @Nullable
    private static Long after(List<Long> keys, long key) {
        int at = keys.indexOf(key);
        return at >= 0 && at + 1 < keys.size() ? keys.get(at + 1) : null;
    }

    private List<Long> unitOfKey(long key) {
        Integer chain = chainOf.get(key);
        if (chain == null) {
            return List.of(key);
        }
        List<Long> unit = new ArrayList<>();
        for (GolemTabletView.Card card : cards) {
            if (chain.equals(chainOf.get(card.key()))) {
                unit.add(card.key());
            }
        }
        return unit;
    }

    @Override
    public void onClose() {
        cancelDrag();
        super.onClose();
    }

    @Override
    public void removed() {
        super.removed();
        REMEMBERED.put(memoryKey(), new Remembered(search == null ? "" : search.getValue(), scroll));
    }

    /** The key this tablet's search and scroll are kept by: its dimension and place. */
    private String memoryKey() {
        String dimension = minecraft == null || minecraft.level == null ? ""
                : minecraft.level.dimension().location().toString();
        return dimension + "@" + menu.tablet().asLong();
    }

    /** Where the {@code index}th card shown is, its centre in screen pixels, or null (for the dev tour). */
    @Nullable
    public double[] cardCentre(int index) {
        if (index < 0 || index >= rows.size()) {
            return null;
        }
        float y = shownY.getOrDefault(rows.get(index).key(), (float) (index * PITCH));
        return new double[]{listLeft() + CARD_W / 2.0, listTop() + y - scroll + CARD_H / 2.0};
    }

    /** The keys of the cards shown, in order (for the dev tour). */
    public List<Long> shownKeys() {
        return rows.stream().map(Row::key).toList();
    }

    /** Puts {@code text} in the search box (for the dev tour). */
    public void setSearchText(String text) {
        if (search != null && !search.getValue().equals(text)) {
            search.setValue(text);
        }
    }

    /** Undoes the last move as the undo key does (for the dev tour, which can't hold Ctrl). */
    public void pressUndo() {
        if (menu.undo()) {
            pending = null;
        }
    }

    /** Ctrl-clicks the {@code index}th card shown (for the dev tour, which can't hold Ctrl). */
    public void ctrlClickCard(int index) {
        if (index >= 0 && index < rows.size()) {
            clicked(rows.get(index), true);
        }
    }

    /** Where the selected card is among those shown, or -1 (for the dev tour). */
    public int selectedIndex() {
        return selectedKey == null ? -1 : shownKeys().indexOf(selectedKey);
    }

    /** The footer hint's middle, in screen pixels (for the dev tour). */
    public double[] hintCentre() {
        return new double[]{leftPos + MARGIN + 30, topPos + LIST_Y + listHeight + 4 + BUTTON / 2.0};
    }

    /** Presses the revert button (for the dev tour). */
    public void pressRevert() {
        if (revertButton != null && revertButton.active) {
            revertButton.onPress();
        }
    }
}
