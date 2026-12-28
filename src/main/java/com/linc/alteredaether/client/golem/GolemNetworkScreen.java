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
import com.mojang.datafixers.util.Either;
import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.config.AAClientConfig;
import com.linc.alteredaether.config.AAClientConfig.NetworkSort;
import com.linc.alteredaether.entity.golem.GolemNetworkMenu;
import com.linc.alteredaether.entity.golem.GolemNetworkView;
import com.linc.alteredaether.entity.golem.GolemSelections;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.StringUtil;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import javax.annotation.Nullable;
import java.text.NumberFormat;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * The Golem Chest Network screen: everything a golem network's storage holds, as tiles with counts, nine to a row,
 * filtered by a search box and sorted by count, name or container (with a divider before each container). Nothing can
 * be taken out or put in. Picked items sit in a bar above the grid, framed in their colour. Drawn like Integrated UI's
 * shulker box band: a vanilla-style window tinted towards the network's colour. It is as tall as what it lists, up to
 * three quarters of the window.
 */
public final class GolemNetworkScreen extends AbstractContainerScreen<GolemNetworkMenu> {
    private static final String KEY = "gui." + AlteredAether.MOD_ID + ".golem_network.";
    static final ResourceLocation WINDOW = sprite("window");
    static final ResourceLocation SLOT = sprite("slot");
    static final ResourceLocation BUTTON_BASE = sprite("button");
    static final ResourceLocation PICK_FRAME = sprite("pick_frame");
    private static final int COLUMNS = 9;
    private static final int TILE = 18;
    private static final int WIDTH = 182;
    private static final int GRID_X = 8;
    private static final int TOP_ROW_Y = 18;
    private static final int BUTTON = 12;
    private static final int GRID_GAP = 4;
    /** Picks shown in a row of the selection bar; the clear button takes the last column. */
    private static final int BAR_COLUMNS = 8;
    /** The engraved line between the selection bar and the grid. */
    private static final int SEPARATOR = 4;
    private static final int FLASH_TICKS = 6;
    private static final int BOTTOM = 7;
    private static final int SCROLLBAR_X = GRID_X + COLUMNS * TILE + 3;
    private static final int SCROLLBAR_WIDTH = 4;
    /** The most of the game window's height the screen takes. */
    private static final float MAX_SHARE = 0.75F;

    /** One line of the grid: a row of tiles, or (sorted by container) the divider naming the container below it. */
    private record Line(@Nullable GolemNetworkView.Chest divider, List<Tile> tiles) {
    }

    /**
     * A tile: an item kind, and how many to show (all of it, or what one container holds). One {@code gone} has run out
     * while the grid was held still under the mouse: it keeps its place, dimmed, until the grid is laid out again.
     */
    record Tile(GolemNetworkView.Entry entry, long count, int chest, boolean gone) {
        Tile(GolemNetworkView.Entry entry, long count, int chest) {
            this(entry, count, chest, false);
        }

        Tile goneNow() {
            return new Tile(entry, 0, chest, true);
        }
    }

    /** How far each network's list was scrolled when its screen closed, this session, by dimension and network. */
    private static final Map<String, Integer> SCROLLS = new HashMap<>();
    /**
     * Whether the key last pressed reached this screen and nothing took it (JEI's keys over an item, the inventory key),
     * so the character it types may start a search. Set by {@link #keyArrived} and {@link #keyLeft}.
     */
    private static boolean keyFree;

    /** A widget kept at a place in the window as the window moves. */
    private record Placed(AbstractWidget widget, IntSupplier x, IntSupplier y) {
    }

    private final List<Placed> placed = new ArrayList<>();
    private EditBox search;
    private Button sortButton;
    private Button clearButton;
    /** Whether Clear's tooltip says Ctrl+Z undoes it. */
    private boolean clearShowsUndo;
    /** Rows the grid shows, and where it starts; the selection bar takes the rows above it, one or more. */
    private int rows = 1;
    private int gridY;
    private int barRows = 1;
    /** The bar's rows at the last layout (-1: none yet), so a row added or taken away moves the window's top instead. */
    private int lastBarRows = -1;
    /** The tallest the window has been since it opened, which keeps its top where it was as it shrinks. */
    private int tallest;
    /** A tile flashed red: an item that couldn't be picked, every colour being taken. */
    @Nullable
    private ItemStack flashed;
    private int flashTicks;
    private int scroll;
    private boolean draggingScrollbar;
    private List<Line> lines = List.of();
    /** Whether {@link #lines} were only refreshed in place, held still under the mouse, and want laying out again. */
    private boolean stale;
    /** A scroll to put back once the contents first arrive (from the last time this network's screen was open), or -1. */
    private int restoreScroll = -1;
    private int listedVersion = -1;
    private String listedFilter = "";
    @Nullable
    private NetworkSort listedSort;
    private boolean listedSynced;
    private Style style;

    public GolemNetworkScreen(GolemNetworkMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        style = Style.of(menu.color().getTextureDiffuseColor());
    }

    static ResourceLocation sprite(String name) {
        return AlteredAether.id("golem_network/" + name);
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Layout

    @Override
    protected void init() {
        NAMES.clear();
        imageWidth = WIDTH;
        tallest = 0;
        lastBarRows = -1;
        resize();
        super.init();
        placed.clear();
        String text = search != null ? search.getValue() : "";
        boolean focused = search != null && search.isFocused();
        if (search == null) {
            restoreScroll = SCROLLS.getOrDefault(memoryKey(), -1);
        }
        int right = GRID_X + COLUMNS * TILE;
        clearButton = place(new SpriteButton(BUTTON, BUTTON, () -> sprite("clear"), () -> style, button -> {
            menu.replacePicks(List.of());
            resize();
        }), () -> right - BUTTON, () -> barY() + (TILE - BUTTON) / 2);
        label(clearButton, Component.translatable(KEY + "clear"));
        clearShowsUndo = false;
        sortButton = place(new SpriteButton(BUTTON, BUTTON, () -> sprite(sortSprite(sort())), () -> style,
                button -> cycleSort()), () -> right - BUTTON, () -> TOP_ROW_Y);
        label(sortButton, sortLabel(sort()));
        int searchRight = right - BUTTON - 2;
        if (jei != null) {
            searchRight -= BUTTON + 2;
            int x = searchRight + 2;
            syncButton = place(new SpriteButton(BUTTON, BUTTON, () -> sprite(synced() ? "jei_sync" : "jei_sync_off"),
                    () -> style, button -> toggleSync()), () -> x, () -> TOP_ROW_Y);
            label(syncButton, syncLabel());
        }
        searchWidth = searchRight - GRID_X;
        search = place(new EditBox(font, 0, 0, searchWidth - 5, BUTTON - 2, Component.translatable(KEY + "search")),
                () -> GRID_X + 3, () -> TOP_ROW_Y + 2);
        search.setBordered(false);
        search.setMaxLength(100);
        search.setTextColor(0xFFFFFF);
        search.setHint(style.hint(Component.translatable(KEY + "search")));
        search.setTooltip(Tooltip.create(Component.translatable(KEY + "search.help")));
        search.setTooltipDelay(Duration.ofMillis(500));
        search.setValue(text);
        search.setFocused(focused);
        // a new search starts at the top (and a remembered scroll, for the whole list, is dropped)
        search.setResponder(value -> {
            scroll = 0;
            restoreScroll = -1;
        });
        resize();
    }

    /** The search field's width, inset frame included. */
    private int searchWidth;

    private <T extends AbstractWidget> T place(T widget, IntSupplier x, IntSupplier y) {
        placed.add(new Placed(widget, x, y));
        widget.setPosition(leftPos + x.getAsInt(), topPos + y.getAsInt());
        return addRenderableWidget(widget);
    }

    private static int barY() {
        return TOP_ROW_Y + BUTTON + GRID_GAP;
    }

    /**
     * Sizes the window to what it shows: the selection bar's rows (always one, empty or not, so picking never moves the
     * grid), then the grid's lines, up to three quarters of the game window. Its top stays put as it shrinks (so the
     * search box doesn't move under the typing), and it is centred again when it grows past its tallest. A bar row
     * added or taken away (the 9th pick, or back to 8) moves the top instead, so the grid stays where it is on screen.
     */
    private void resize() {
        int picks = menu.picks().size();
        barRows = Math.max(1, (picks + BAR_COLUMNS - 1) / BAR_COLUMNS);
        gridY = barY() + barRows * TILE + SEPARATOR;
        int room = (int) (height * MAX_SHARE) - gridY - BOTTOM;
        rows = Mth.clamp(lines.size(), 1, Math.max(1, room / TILE));
        imageHeight = gridY + rows * TILE + BOTTOM;
        leftPos = (width - imageWidth) / 2;
        if (lastBarRows >= 0 && barRows != lastBarRows) {
            int moved = (barRows - lastBarRows) * TILE;
            topPos = Math.max(0, topPos - moved);
            tallest = Math.max(tallest + moved, imageHeight);
        }
        lastBarRows = barRows;
        if (imageHeight > tallest) {
            tallest = imageHeight;
            topPos = (height - imageHeight) / 2;
        }
        for (Placed widget : placed) {
            widget.widget().setPosition(leftPos + widget.x().getAsInt(), topPos + widget.y().getAsInt());
        }
        if (clearButton != null) {
            clearButton.active = picks > 0;
            boolean undo = menu.undoable() > 0;
            if (undo != clearShowsUndo) {
                // while Clear can be undone, its tooltip says how
                clearShowsUndo = undo;
                Component clear = Component.translatable(KEY + "clear");
                clearButton.setTooltip(Tooltip.create(undo ? clear.copy().append("\n").append(undoHint()) : clear));
            }
        }
        scroll = Mth.clamp(scroll, 0, maxScroll());
    }

    private static void label(AbstractWidget widget, Component label) {
        widget.setTooltip(Tooltip.create(label));
        widget.setMessage(label);
    }

    private static NetworkSort sort() {
        return AAClientConfig.GOLEM_NETWORK_SORT.get();
    }

    private void cycleSort() {
        NetworkSort next = sort().next();
        AAClientConfig.GOLEM_NETWORK_SORT.set(next);
        AAClientConfig.GOLEM_NETWORK_SORT.save();
        label(sortButton, sortLabel(next));
        scroll = 0;
    }

    private static String sortSprite(NetworkSort sort) {
        return switch (sort) {
            case COUNT_DOWN -> "sort_count_down";
            case COUNT_UP -> "sort_count_up";
            case NAME -> "sort_name";
            case NAME_REVERSED -> "sort_name_reversed";
            case CHEST -> "sort_chest";
        };
    }

    private static Component sortLabel(NetworkSort sort) {
        return Component.translatable(KEY + "sort." + sort.name().toLowerCase(Locale.ROOT));
    }

    // ---------------------------------------------------------------------------------------------------------------
    // JEI

    /**
     * JEI's search box, as the JEI plugin hands it over while JEI runs (null without JEI): its text, and the items it
     * lets through.
     */
    public interface JeiSearch {
        String text();

        void setText(String text);

        /** The items JEI's list shows for its current text. */
        Set<Item> shown();
    }

    @Nullable
    public static JeiSearch jei;
    @Nullable
    private Button syncButton;
    /** The texts last seen in each box while they follow each other, to tell which one changed. */
    private String syncedOurs = "", syncedJei = "";

    /** Whether the search box follows JEI's, and JEI's follows it. */
    private static boolean synced() {
        return jei != null && AAClientConfig.GOLEM_NETWORK_JEI_SYNC.get();
    }

    private static Component syncLabel() {
        return Component.translatable(KEY + (synced() ? "jei_sync" : "jei_sync_off"));
    }

    private void toggleSync() {
        AAClientConfig.GOLEM_NETWORK_JEI_SYNC.set(!AAClientConfig.GOLEM_NETWORK_JEI_SYNC.get());
        AAClientConfig.GOLEM_NETWORK_JEI_SYNC.save();
        if (syncButton != null) {
            label(syncButton, syncLabel());
        }
        if (synced() && jei != null) {
            // our text goes to JEI; with none, JEI's comes here
            if (search.getValue().isBlank()) {
                search.setValue(jei.text());
            } else {
                jei.setText(search.getValue());
            }
            syncedOurs = syncedJei = search.getValue();
        }
    }

    /** Keeps the two search boxes the same: whichever changed since last tick is copied to the other. */
    private void followJei() {
        if (!synced() || jei == null) {
            return;
        }
        String ours = search.getValue();
        String theirs = jei.text();
        if (!ours.equals(syncedOurs)) {
            jei.setText(ours);
            syncedOurs = syncedJei = ours;
        } else if (!theirs.equals(syncedJei)) {
            search.setValue(theirs);
            scroll = 0;
            syncedOurs = syncedJei = theirs;
        }
    }

    // ---------------------------------------------------------------------------------------------------------------
    // The list

    /**
     * Lists the contents again if they, the search or the sort changed. While the mouse is over the grid and only the
     * contents changed, nothing moves under it: each tile keeps its place with its count brought up to date, one run
     * out stays dimmed, and new items wait. The grid is laid out again once the mouse leaves it.
     */
    private void relist(int mouseX, int mouseY) {
        String filter = search.getValue();
        NetworkSort sort = sort();
        boolean synced = synced();
        boolean sameView = filter.equals(listedFilter) && sort == listedSort && synced == listedSynced;
        boolean fresh = listedVersion != menu.received();
        boolean held = !lines.isEmpty() && (draggingScrollbar || overGrid(mouseX, mouseY));
        if (sameView && !fresh && (!stale || held)) {
            return;
        }
        listedVersion = menu.received();
        listedFilter = filter;
        listedSort = sort;
        listedSynced = synced;
        Style restyled = Style.of(menu.color().getTextureDiffuseColor());
        if (!restyled.equals(style)) {
            style = restyled;
            search.setHint(style.hint(Component.translatable(KEY + "search")));
        }
        if (sameView && held) {
            lines = refreshed(lines, menu.contents());
            stale = true;
        } else {
            lines = arrange(menu.contents(), filter(), sort);
            stale = false;
        }
        if (restoreScroll >= 0 && menu.received() > 0) {
            scroll = restoreScroll;
            restoreScroll = -1;
        }
        scroll = Mth.clamp(scroll, 0, maxScroll());
    }

    /**
     * {@code old} with each tile's count from {@code contents}, in the same places: matched by item (and, sorted by
     * container, by the container's place); a tile whose item has run out is kept, {@linkplain Tile#gone gone}.
     */
    private static List<Line> refreshed(List<Line> old, GolemNetworkView.Contents contents) {
        Map<GolemNetworkView.StackKey, GolemNetworkView.Entry> byItem = new HashMap<>();
        for (GolemNetworkView.Entry entry : contents.entries()) {
            byItem.put(new GolemNetworkView.StackKey(entry.item()), entry);
        }
        Map<BlockPos, Integer> chestAt = new HashMap<>();
        for (int i = 0; i < contents.chests().size(); i++) {
            chestAt.put(contents.chests().get(i).pos(), i);
        }
        List<Line> lines = new ArrayList<>(old.size());
        int chest = -1;
        for (Line line : old) {
            if (line.divider() != null) {
                Integer index = chestAt.get(line.divider().pos());
                chest = index == null ? -1 : index;
                lines.add(index == null ? line : new Line(contents.chests().get(index), List.of()));
                continue;
            }
            List<Tile> tiles = new ArrayList<>(line.tiles().size());
            for (Tile tile : line.tiles()) {
                GolemNetworkView.Entry entry = byItem.get(new GolemNetworkView.StackKey(tile.entry().item()));
                long count = entry == null ? 0 : tile.chest() < 0 ? entry.total() : countIn(entry, chest);
                tiles.add(count <= 0 ? tile.goneNow() : new Tile(entry, count, tile.chest() < 0 ? -1 : chest));
            }
            lines.add(new Line(null, tiles));
        }
        return lines;
    }

    /** How many of {@code entry} the container at index {@code chest} holds. */
    private static long countIn(GolemNetworkView.Entry entry, int chest) {
        for (int i = 0; i < entry.chests().length; i++) {
            if (entry.chests()[i] == chest) {
                return entry.counts()[i];
            }
        }
        return 0;
    }

    /**
     * What the search lets through: following JEI, what JEI's list shows for the same text (all its syntax, as JEI
     * reads it); otherwise our own reading of that syntax.
     */
    private Predicate<ItemStack> filter() {
        String text = search.getValue();
        if (synced() && jei != null && !text.isBlank() && text.equals(jei.text())) {
            Set<Item> shown = jei.shown();
            return stack -> shown.contains(stack.getItem());
        }
        return ItemSearch.parse(text);
    }

    private static List<Line> arrange(GolemNetworkView.Contents contents, Predicate<ItemStack> filter, NetworkSort sort) {
        List<GolemNetworkView.Entry> shown = new ArrayList<>();
        for (GolemNetworkView.Entry entry : contents.entries()) {
            if (filter.test(entry.item())) {
                shown.add(entry);
            }
        }
        Comparator<GolemNetworkView.Entry> byName = Comparator.comparing(entry -> name(entry.item()));
        Comparator<GolemNetworkView.Entry> byCount = Comparator.comparingLong(GolemNetworkView.Entry::total);
        List<Line> lines = new ArrayList<>();
        if (sort != NetworkSort.CHEST) {
            shown.sort(switch (sort) {
                case COUNT_DOWN -> byCount.reversed().thenComparing(byName);
                case COUNT_UP -> byCount.thenComparing(byName);
                case NAME -> byName.thenComparing(byCount.reversed());
                default -> byName.reversed().thenComparing(byCount.reversed());
            });
            List<Tile> tiles = new ArrayList<>(shown.size());
            for (GolemNetworkView.Entry entry : shown) {
                tiles.add(new Tile(entry, entry.total(), -1));
            }
            addRows(lines, tiles);
            return lines;
        }
        List<List<Tile>> perChest = new ArrayList<>();
        for (int i = 0; i < contents.chests().size(); i++) {
            perChest.add(new ArrayList<>());
        }
        for (GolemNetworkView.Entry entry : shown) {
            for (int i = 0; i < entry.chests().length; i++) {
                int chest = entry.chests()[i];
                if (chest >= 0 && chest < perChest.size()) {
                    perChest.get(chest).add(new Tile(entry, entry.counts()[i], chest));
                }
            }
        }
        Comparator<Tile> tileOrder = Comparator.comparingLong(Tile::count).reversed()
                .thenComparing(tile -> name(tile.entry().item()));
        for (int i = 0; i < perChest.size(); i++) {
            List<Tile> tiles = perChest.get(i);
            if (tiles.isEmpty()) {
                continue;
            }
            tiles.sort(tileOrder);
            lines.add(new Line(contents.chests().get(i), List.of()));
            addRows(lines, tiles);
        }
        return lines;
    }

    private static void addRows(List<Line> lines, List<Tile> tiles) {
        for (int i = 0; i < tiles.size(); i += COLUMNS) {
            lines.add(new Line(null, tiles.subList(i, Math.min(tiles.size(), i + COLUMNS))));
        }
    }

    /** An item's name for sorting by, lower-cased; kept per item kind, as a sort asks for each many times. */
    private static String name(ItemStack stack) {
        return NAMES.computeIfAbsent(stack, key -> key.getHoverName().getString().toLowerCase(Locale.ROOT));
    }

    /** Sort names, cleared when the screen opens (the language may have changed). Render thread only. */
    private static final Map<ItemStack, String> NAMES =
            new it.unimi.dsi.fastutil.objects.Object2ObjectOpenCustomHashMap<>(
                    net.minecraft.world.item.ItemStackLinkedSet.TYPE_AND_TAG);

    /** What a container is kept for, as its divider says it: its family's last word, the item pinned to it, or its name. */
    private static Component keptFor(GolemNetworkView.Chest chest) {
        if (!chest.family().isEmpty()) {
            List<String> words = familyWords(chest.family());
            return words.isEmpty() ? Component.translatable(KEY + "odds_and_ends") : Component.literal(words.getLast());
        }
        return chest.pinned().isEmpty() ? chest.name() : Component.literal(chest.pinned());
    }

    /** A family's saved path as words, as Jade shows it: {@code overworld/blocks/wood/spruce} reads Overworld, Blocks... */
    static List<String> familyWords(String path) {
        List<String> words = new ArrayList<>();
        if (path.equals("misc")) {
            return words;
        }
        for (String part : path.split("/")) {
            String spaced = part.replace('_', ' ').replace('.', ' ');
            words.add(spaced.isEmpty() ? spaced : Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1));
        }
        return words;
    }

    /** A divider's tooltip: the container's name, what it is kept for in full, and where it is. */
    private static List<Either<FormattedText, TooltipComponent>> dividerTooltip(GolemNetworkView.Chest chest) {
        List<Component> tooltip = new ArrayList<>();
        int pinAt = -1;
        tooltip.add(chest.name());
        if (!chest.family().isEmpty()) {
            List<String> words = familyWords(chest.family());
            tooltip.add((words.isEmpty() ? Component.translatable(KEY + "odds_and_ends")
                    : Component.literal(String.join(" › ", words))).withStyle(ChatFormatting.GRAY));
        } else if (!chest.pinned().isEmpty()) {
            tooltip.add(Component.translatable(KEY + "pinned", chest.pinned()).withStyle(ChatFormatting.GRAY));
            pinAt = tooltip.size();
        }
        tooltip.add(Component.translatable(KEY + "at", chest.pos().getX(), chest.pos().getY(), chest.pos().getZ())
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(KEY + "divider_click").withStyle(ChatFormatting.DARK_GRAY));
        List<Either<FormattedText, TooltipComponent>> elements = PinTooltip.lines(tooltip);
        if (pinAt >= 0) {
            elements.addAll(pinAt, PinTooltip.of(chest.pin()));
        }
        return elements;
    }

    private int maxScroll() {
        return Math.max(0, lines.size() - rows);
    }

    /** The grid line under the mouse, or -1. */
    private int lineAt(double mouseX, double mouseY) {
        int x = (int) Math.floor(mouseX) - leftPos - GRID_X;
        int y = (int) Math.floor(mouseY) - topPos - gridY;
        if (x < 0 || y < 0 || x >= COLUMNS * TILE || y >= rows * TILE) {
            return -1;
        }
        int line = scroll + y / TILE;
        return line < lines.size() ? line : -1;
    }

    /** The tile under the mouse, if any. */
    @Nullable
    Tile tileAt(double mouseX, double mouseY) {
        int line = lineAt(mouseX, mouseY);
        if (line < 0) {
            return null;
        }
        List<Tile> tiles = lines.get(line).tiles();
        int column = ((int) Math.floor(mouseX) - leftPos - GRID_X) / TILE;
        return column < tiles.size() ? tiles.get(column) : null;
    }

    /** The item under the mouse, for JEI's lookups. */
    @Nullable
    public ItemStack itemAt(double mouseX, double mouseY) {
        Tile tile = tileAt(mouseX, mouseY);
        if (tile != null) {
            return tile.entry().item();
        }
        int pick = pickAt(mouseX, mouseY);
        return pick >= 0 ? menu.picks().get(pick).item() : null;
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Drawing

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        String asked = menu.takeAskedSearch();
        if (asked != null) {
            setSearchText(asked);
        }
        relist(mouseX, mouseY);
        resize();
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTiles(graphics, mouseX, mouseY);
        renderHoverTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        style.blit(graphics, WINDOW, style.tint, leftPos, topPos, imageWidth, imageHeight);
        renderSearchField(graphics);
        int left = leftPos + GRID_X;
        int top = topPos + gridY;
        for (int row = 0; row < rows && scroll + row < lines.size(); row++) {
            Line line = lines.get(scroll + row);
            if (line.divider() == null) {
                style.blit(graphics, SLOT, style.slotSprite, left, top + row * TILE, line.tiles().size() * TILE, TILE);
            }
        }
        // the bar's slots: those holding picks, and the rest of its rows sunk darker, waiting
        int empty = ScreenPalette.blend(style.slotSprite, 0x000000, 0.25F);
        for (int i = 0; i < barRows * BAR_COLUMNS; i++) {
            style.blit(graphics, SLOT, i < menu.picks().size() ? style.slotSprite : empty, left + i % BAR_COLUMNS * TILE,
                    topPos + barY() + i / BAR_COLUMNS * TILE, TILE, TILE);
        }
        int lineY = topPos + gridY - SEPARATOR / 2 - 1;
        graphics.fill(left, lineY, left + COLUMNS * TILE, lineY + 1, style.engraveDark);
        graphics.fill(left, lineY + 1, left + COLUMNS * TILE, lineY + 2, style.engraveLight);
        renderScrollbar(graphics);
    }

    /** The search box sunk into the window, as the creative tab's and Quark's filter are: shaded, in the window's tint. */
    private void renderSearchField(GuiGraphics graphics) {
        int x = leftPos + GRID_X, y = topPos + TOP_ROW_Y;
        int x1 = x + searchWidth, y1 = y + BUTTON;
        graphics.fill(x, y, x1, y1, style.field);
        graphics.fill(x, y, x1 - 1, y + 1, style.engraveDark);
        graphics.fill(x, y, x + 1, y1 - 1, style.engraveDark);
        graphics.fill(x + 1, y1 - 1, x1, y1, style.engraveLight);
        graphics.fill(x1 - 1, y + 1, x1, y1, style.engraveLight);
    }

    private void renderScrollbar(GuiGraphics graphics) {
        if (maxScroll() == 0) {
            return;
        }
        int x = leftPos + SCROLLBAR_X;
        int y = topPos + gridY;
        int height = rows * TILE;
        graphics.fill(x, y, x + SCROLLBAR_WIDTH, y + height, style.track);
        int total = Math.max(1, lines.size());
        int thumb = Math.max(8, height * rows / total);
        int offset = (height - thumb) * scroll / maxScroll();
        graphics.fill(x, y + offset, x + SCROLLBAR_WIDTH, y + offset + thumb, style.shadow);
        graphics.fill(x, y + offset, x + SCROLLBAR_WIDTH - 1, y + offset + thumb - 1, style.thumb);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, trimmed(font, title, imageWidth - GRID_X * 2), GRID_X, 6, style.text, false);
        if (lines.isEmpty()) {
            Component empty = Component.translatable(KEY + (menu.contents().entries().isEmpty() ? "empty" : "no_match"));
            graphics.drawString(font, empty, (imageWidth - font.width(empty)) / 2, gridY + TILE / 2 - 4, style.text, false);
        }
    }

    private void renderTiles(GuiGraphics graphics, int mouseX, int mouseY) {
        int left = leftPos + GRID_X;
        int top = topPos + gridY;
        Tile hovered = tileAt(mouseX, mouseY);
        for (int row = 0; row < rows && scroll + row < lines.size(); row++) {
            Line line = lines.get(scroll + row);
            int y = top + row * TILE;
            if (line.divider() != null) {
                renderDivider(graphics, line.divider(), left, y);
                continue;
            }
            for (int column = 0; column < line.tiles().size(); column++) {
                Tile tile = line.tiles().get(column);
                int x = left + column * TILE;
                renderTile(graphics, tile.entry().item(), tile.count(), x, y, tile == hovered);
                if (tile.gone()) {
                    // run out while the grid was held still: dimmed until it is laid out again
                    graphics.fill(RenderType.guiOverlay(), x + 1, y + 1, x + 17, y + 17, 0x80303030);
                }
            }
        }
        List<GolemSelections.Pick> picks = menu.picks();
        int hoveredPick = pickAt(mouseX, mouseY);
        for (int i = 0; i < picks.size(); i++) {
            GolemSelections.Pick pick = picks.get(i);
            int x = left + i % BAR_COLUMNS * TILE;
            int y = topPos + barY() + i / BAR_COLUMNS * TILE;
            if (pick.isChests()) {
                // storage picked on a golem tablet, shown by its block
                renderPickFrame(graphics, pick, x, y);
                renderTile(graphics, pick.item(), 0, x, y, hoveredPick == i);
                continue;
            }
            GolemNetworkView.Entry entry = entry(pick.item());
            renderTile(graphics, pick.item(), entry == null ? 0 : entry.total(), x, y, hoveredPick == i);
            if (entry == null) {
                // no longer stored anywhere: dimmed until it is again, or the pick is dropped
                graphics.fill(RenderType.guiOverlay(), x + 1, y + 1, x + 17, y + 17, 0x80303030);
            }
        }
    }

    /**
     * One tile: its pick's colour behind it (a soft frame, bright at the edge and faint in the middle, beating with the
     * picked items' glow), then the item, its count, and the hover or refusal wash over it.
     */
    private void renderTile(GuiGraphics graphics, ItemStack stack, long count, int x, int y, boolean hovered) {
        GolemSelections.Pick pick = pickOf(stack);
        if (pick != null) {
            renderPickFrame(graphics, pick, x, y);
        }
        graphics.renderItem(stack, x + 1, y + 1);
        graphics.renderItemDecorations(font, stack, x + 1, y + 1, "");
        if (count != 1 && count != 0) {
            renderCount(graphics, CountText.of(count), x + 1, y + 1);
        }
        if (flashed != null && flashTicks > 0 && ItemStack.isSameItemSameComponents(flashed, stack)) {
            graphics.fill(RenderType.guiOverlay(), x + 1, y + 1, x + 17, y + 17, 0x90FF3030);
        }
        if (hovered) {
            renderSlotHighlight(graphics, x + 1, y + 1, 0);
        }
    }

    /** A pick's soft frame in its colour, beating with the picks' glow in the world. */
    static void renderPickFrame(GuiGraphics graphics, GolemSelections.Pick pick, int x, int y) {
        renderPickFrame(graphics, pick, x, y, TILE, TILE);
    }

    static void renderPickFrame(GuiGraphics graphics, GolemSelections.Pick pick, int x, int y, int width, int height) {
        int color = GolemGlow.color(pick.color().getTextureDiffuseColor());
        float alpha = 0.65F + 0.35F * GolemGlow.pulse();
        RenderSystem.enableBlend();
        graphics.setColor((color >> 16 & 0xFF) / 255F, (color >> 8 & 0xFF) / 255F, (color & 0xFF) / 255F, alpha);
        graphics.blitSprite(PICK_FRAME, x, y, width, height);
        graphics.setColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
    }

    /** A count in the slot's bottom right corner, at full size and where vanilla draws a stack's. */
    private void renderCount(GuiGraphics graphics, String text, int x, int y) {
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 200);
        graphics.drawString(font, text, x + 17 - font.width(text), y + 9, 0xFFFFFF, true);
        graphics.pose().popPose();
    }

    /** A container's divider: its block, what it is kept for, and an engraved line across the rest of the grid. */
    private void renderDivider(GuiGraphics graphics, GolemNetworkView.Chest chest, int left, int y) {
        int width = COLUMNS * TILE;
        graphics.renderItem(chest.icon(), left + 1, y + 1);
        int textX = left + TILE + 3;
        FormattedCharSequence text = trimmed(font, keptFor(chest), width - TILE - 12);
        int lineY = y + TILE / 2;
        graphics.drawString(font, text, textX, lineY - 4, style.text, false);
        int after = textX + font.width(text) + 4;
        if (after < left + width) {
            graphics.fill(after, lineY, left + width, lineY + 1, style.engraveDark);
            graphics.fill(after, lineY + 1, left + width, lineY + 2, style.engraveLight);
        }
    }

    private void renderHoverTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        int line = lineAt(mouseX, mouseY);
        if (line >= 0 && lines.get(line).divider() != null) {
            graphics.renderComponentTooltipFromElements(font, dividerTooltip(lines.get(line).divider()), mouseX, mouseY,
                    ItemStack.EMPTY);
            return;
        }
        Tile tile = tileAt(mouseX, mouseY);
        int pick = pickAt(mouseX, mouseY);
        if (tile == null && pick < 0 && emptyPickAt(mouseX, mouseY)) {
            List<Component> tooltip = new ArrayList<>();
            tooltip.add(Component.translatable(KEY + "empty_pick"));
            tooltip.add(Component.translatable(KEY + "empty_pick.hint").withStyle(ChatFormatting.GRAY));
            if (menu.undoable() > 0) {
                tooltip.add(undoHint());
            }
            graphics.renderComponentTooltip(font, tooltip, mouseX, mouseY);
            return;
        }
        if (tile == null && pick >= 0 && menu.picks().get(pick).isChests()) {
            GolemSelections.Pick chests = menu.picks().get(pick);
            graphics.renderComponentTooltip(font, List.of(chests.item().getHoverName(),
                    Component.translatable(KEY + "picked_chest").withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
            return;
        }
        ItemStack stack = tile != null ? tile.entry().item() : pick >= 0 ? menu.picks().get(pick).item() : null;
        if (stack == null) {
            return;
        }
        if (tile == null || tile.gone()) {
            // a pick in the bar, or a tile run out while the grid was held: what the network holds of it now
            GolemNetworkView.Entry entry = entry(stack);
            tile = entry == null ? null : new Tile(entry, entry.total(), -1);
        }
        List<Component> tooltip = new ArrayList<>(getTooltipFromContainerItem(stack));
        if (tile == null) {
            tooltip.add(Component.translatable(KEY + "none_stored").withStyle(ChatFormatting.GRAY));
        } else {
            NumberFormat format = NumberFormat.getIntegerInstance();
            if (tile.chest() >= 0) {
                tooltip.add(Component.translatable(KEY + "in_this_chest", format.format(tile.count()))
                        .withStyle(ChatFormatting.GRAY));
            }
            int chests = tile.entry().chests().length;
            tooltip.add(Component.translatable(KEY + (chests == 1 ? "total_one" : "total"),
                    format.format(tile.entry().total()), chests).withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(clickHint(stack));
        graphics.renderComponentTooltip(font, tooltip, mouseX, mouseY, stack);
    }

    /** What clicking {@code stack} does: picks it, drops it, or (every colour taken) why it can't be picked. */
    private Component clickHint(ItemStack stack) {
        if (pickOf(stack) != null) {
            return Component.translatable(KEY + "click_drop").withStyle(ChatFormatting.GRAY);
        }
        if (menu.picks().size() >= GolemSelections.MAX) {
            return Component.translatable(KEY + "colours_taken").withStyle(ChatFormatting.RED);
        }
        return Component.translatable(KEY + "click_pick").withStyle(ChatFormatting.GRAY);
    }

    /** That Ctrl+Z (as bound) brings back the picks Clear took. */
    private static Component undoHint() {
        return Component.translatable(KEY + "undo_hint", TabletKeys.NETWORK_UNDO.getTranslatedKeyMessage())
                .withStyle(ChatFormatting.GRAY);
    }

    /** Whether the mouse is over one of the selection bar's empty slots. */
    private boolean emptyPickAt(double mouseX, double mouseY) {
        int x = (int) Math.floor(mouseX) - leftPos - GRID_X;
        int y = (int) Math.floor(mouseY) - topPos - barY();
        if (x < 0 || y < 0 || x >= BAR_COLUMNS * TILE || y >= barRows * TILE) {
            return false;
        }
        return y / TILE * BAR_COLUMNS + x / TILE >= menu.picks().size();
    }

    @Nullable
    private GolemSelections.Pick pickOf(ItemStack stack) {
        for (GolemSelections.Pick pick : menu.picks()) {
            if (!pick.isChests() && ItemStack.isSameItemSameComponents(pick.item(), stack)) {
                return pick;
            }
        }
        return null;
    }

    /** What the network holds of {@code stack}'s kind, or null if none. */
    @Nullable
    private GolemNetworkView.Entry entry(ItemStack stack) {
        // looked up for every pick each frame: indexed once per contents that arrive
        GolemNetworkView.Contents contents = menu.contents();
        if (entriesOf != contents) {
            entriesOf = contents;
            entryIndex.clear();
            for (GolemNetworkView.Entry entry : contents.entries()) {
                entryIndex.putIfAbsent(entry.item(), entry);
            }
        }
        return entryIndex.get(stack);
    }

    @Nullable
    private GolemNetworkView.Contents entriesOf;
    private final Map<ItemStack, GolemNetworkView.Entry> entryIndex =
            new it.unimi.dsi.fastutil.objects.Object2ObjectOpenCustomHashMap<>(
                    net.minecraft.world.item.ItemStackLinkedSet.TYPE_AND_TAG);

    /** The index of the pick in the selection bar under the mouse, or -1. */
    private int pickAt(double mouseX, double mouseY) {
        int x = (int) Math.floor(mouseX) - leftPos - GRID_X;
        int y = (int) Math.floor(mouseY) - topPos - barY();
        if (x < 0 || y < 0 || x >= BAR_COLUMNS * TILE || y >= barRows * TILE) {
            return -1;
        }
        int index = y / TILE * BAR_COLUMNS + x / TILE;
        return index < menu.picks().size() ? index : -1;
    }

    static FormattedCharSequence trimmed(Font font, Component text, int maxWidth) {
        if (font.width(text) <= maxWidth) {
            return text.getVisualOrderText();
        }
        FormattedText cut = font.substrByWidth(text, maxWidth - font.width("..."));
        return Language.getInstance().getVisualOrder(FormattedText.composite(cut, FormattedText.of("...")));
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Input

    @Override
    protected void containerTick() {
        super.containerTick();
        followJei();
        if (flashTicks > 0) {
            flashTicks--;
        }
    }

    /** Picks {@code item} or drops it; with every colour taken, the tile flashes red and a dull click sounds. */
    private void toggle(ItemStack item) {
        if (menu.togglePick(item)) {
            resize();
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.4F, 0.4F));
        } else {
            flashed = item;
            flashTicks = FLASH_TICKS;
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 0.5F, 0.6F));
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (overScrollbar(mouseX, mouseY) && maxScroll() > 0) {
            draggingScrollbar = true;
            scrollTo(mouseY);
            return true;
        }
        boolean overSearch = mouseX >= leftPos + GRID_X && mouseX < leftPos + GRID_X + searchWidth
                && mouseY >= topPos + TOP_ROW_Y && mouseY < topPos + TOP_ROW_Y + BUTTON;
        if (overSearch) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                search.setValue("");
            }
            setFocused(search);
            search.setFocused(true);
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            Tile tile = tileAt(mouseX, mouseY);
            int pick = pickAt(mouseX, mouseY);
            if (tile == null && pick >= 0 && menu.picks().get(pick).isChests()) {
                // storage picked on a golem tablet: dropped from here
                search.setFocused(false);
                menu.dropChestPick(menu.picks().get(pick).chests());
                resize();
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.4F, 0.4F));
                return true;
            }
            if (tile != null || pick >= 0) {
                search.setFocused(false);
                toggle(tile != null ? tile.entry().item() : menu.picks().get(pick).item());
                return true;
            }
            int line = tile == null && pick < 0 ? lineAt(mouseX, mouseY) : -1;
            if (line >= 0 && lines.get(line).divider() != null) {
                // a container's divider: it glows in a colour of its own (as storage picked on a tablet), or stops
                search.setFocused(false);
                GolemNetworkView.Chest chest = lines.get(line).divider();
                if (menu.toggleChestPick(List.of(chest.key()), chest.icon())) {
                    resize();
                    minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.4F, 0.4F));
                } else {
                    minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 0.5F, 0.6F));
                }
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingScrollbar) {
            scrollTo(mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        draggingScrollbar = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0 && maxScroll() > 0) {
            scroll = Mth.clamp(scroll - (int) Math.signum(scrollY), 0, maxScroll());
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /** Whether the mouse is over the grid, its scrollbar included. */
    private boolean overGrid(double mouseX, double mouseY) {
        double x = mouseX - leftPos - GRID_X;
        double y = mouseY - topPos - gridY;
        return x >= 0 && x < SCROLLBAR_X + SCROLLBAR_WIDTH + 1 - GRID_X && y >= 0 && y < rows * TILE;
    }

    private boolean overScrollbar(double mouseX, double mouseY) {
        double x = mouseX - leftPos - SCROLLBAR_X;
        double y = mouseY - topPos - gridY;
        return x >= -1 && x < SCROLLBAR_WIDTH + 1 && y >= 0 && y < rows * TILE;
    }

    private void scrollTo(double mouseY) {
        double y = (mouseY - topPos - gridY) / (rows * TILE);
        scroll = Mth.clamp((int) Math.round(y * maxScroll()), 0, maxScroll());
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (search.isFocused() && keyCode != GLFW.GLFW_KEY_ESCAPE) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                search.setFocused(false);
                return true;
            }
            search.keyPressed(keyCode, scanCode, modifiers);
            return true;
        }
        if (TabletKeys.pressed(TabletKeys.NETWORK_UNDO, keyCode, scanCode)) {
            undoPicks();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    /** Puts back the picks Clear (or JEI's "+") took, with a click; with nothing to undo, the dull click of a refusal. */
    public void undoPicks() {
        if (menu.undoable() > 0) {
            menu.undoPicks();
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.4F, 0.4F));
        } else {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 0.5F, 0.6F));
        }
    }

    /**
     * Typing starts a search: a character typed while the search box isn't focused goes into it, so long as its key
     * reached this screen and nothing took it (the inventory key closes the screen; JEI's keys act on the item under
     * the mouse).
     */
    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (search.isFocused()) {
            return search.charTyped(codePoint, modifiers);
        }
        boolean free = keyFree;
        keyFree = false;
        if (free && !Character.isWhitespace(codePoint) && StringUtil.isAllowedChatCharacter(codePoint)) {
            setFocused(search);
            search.setFocused(true);
            search.moveCursorToEnd(false);
            return search.charTyped(codePoint, modifiers);
        }
        return super.charTyped(codePoint, modifiers);
    }

    /** A key is being pressed on this screen: nothing it types goes into the search until it is known no one took it. */
    public static void keyArrived() {
        keyFree = false;
    }

    /** A key pressed on this screen went through to the end, {@code taken} by something (JEI) or not. */
    public static void keyLeft(boolean taken) {
        keyFree = !taken;
    }

    @Override
    public void removed() {
        super.removed();
        if (minecraft != null && minecraft.player != null && minecraft.player.containerMenu == menu) {
            // only covered, by a JEI recipe say: this screen comes back as it was
            return;
        }
        // the next opening starts with an empty search; followed, JEI's would bring the text back, so it goes too
        boolean searching = search != null && !search.getValue().isEmpty();
        if (searching && synced() && jei != null) {
            jei.setText("");
        }
        // where a search's results were scrolled to means nothing without it
        SCROLLS.put(memoryKey(), searching ? 0 : scroll);
    }

    /** The key this network's scroll is kept by: the dimension and the network. */
    private String memoryKey() {
        String dimension = minecraft == null || minecraft.level == null ? ""
                : minecraft.level.dimension().location().toString();
        return dimension + "@" + menu.netId();
    }

    /** The search box's text. */
    public String searchText() {
        return search == null ? "" : search.getValue();
    }

    /** Puts {@code text} in the search box. */
    public void setSearchText(String text) {
        if (search != null && !search.getValue().equals(text)) {
            search.setValue(text);
            scroll = 0;
        }
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Look

    /** A dye colour (its texture colour) both golem screens are drawn in instead of the network's, or null. */
    @Nullable
    private static volatile Integer previewDye;

    /**
     * Draws the golem screens opened from now on as if the network were dyed {@code rgb} (a dye's texture colour), or
     * with null, in its own colour again (for the dev tour's look at every dye).
     */
    public static void previewDye(@Nullable Integer rgb) {
        previewDye = rgb;
    }

    /**
     * The screen's colours from the network's (RGB), as Integrated UI tints a shulker box's band but quieter: the window
     * and slots take the colour mixed well into a mid grey, so it reads as a hint rather than a wash; text is dark or
     * light to suit what it sits on, at 4.5:1 or better (see {@link ScreenPalette}), and the scrollbar, lines, search
     * field and buttons match. The golem tablet's cards use the card colours.
     */
    record Style(int tint, int slotTint, int slotSprite, int buttonTint, int text, int track, int thumb, int shadow,
                 int engraveDark, int engraveLight, int field, int fieldHint, int cardText, int cardDim, int barFill,
                 int barTrack) {
        /** Each colour's style, worked out once (render thread only): the palette's contrast search is not cheap. */
        private static final java.util.Map<Integer, Style> STYLES = new java.util.HashMap<>();

        static Style of(int color) {
            return STYLES.computeIfAbsent((previewDye != null ? previewDye : color) & 0xFFFFFF, Style::make);
        }

        private static Style make(int color) {
            ScreenPalette palette = ScreenPalette.of((previewDye != null ? previewDye : color) & 0xFFFFFF);
            int tint = palette.tint();
            return new Style(tint, palette.slotTint(), palette.slotSprite(), palette.buttonTint(), palette.text(),
                    opaque(ScreenPalette.multiply(0x373737, tint)), opaque(ScreenPalette.multiply(0xC6C6C6, tint)),
                    opaque(ScreenPalette.multiply(0x555555, tint)), opaque(ScreenPalette.multiply(0x555555, tint)),
                    opaque(ScreenPalette.multiply(0xFFFFFF, tint)), opaque(palette.field()), palette.fieldHint(),
                    palette.cardText(), palette.cardDim(), opaque(palette.barFill()), opaque(palette.barTrack()));
        }

        /** The search box's hint, in a grey that reads on the field. */
        Component hint(Component text) {
            return text.copy().withColor(fieldHint);
        }

        private static int opaque(int rgb) {
            return 0xFF000000 | rgb;
        }

        void blit(GuiGraphics graphics, ResourceLocation sprite, int tint, int x, int y, int width, int height) {
            graphics.setColor((tint >> 16 & 0xFF) / 255.0F, (tint >> 8 & 0xFF) / 255.0F, (tint & 0xFF) / 255.0F, 1.0F);
            graphics.blitSprite(sprite, x, y, width, height);
            graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    /**
     * A small button: a base in the window's tint with an icon on it that can change, and a white wash while hovered
     * (as Integrated UI's).
     */
    static final class SpriteButton extends Button {
        private final Supplier<ResourceLocation> icon;
        private final Supplier<Style> style;

        SpriteButton(int width, int height, Supplier<ResourceLocation> icon, Supplier<Style> style, OnPress onPress) {
            super(0, 0, width, height, CommonComponents.EMPTY, onPress, DEFAULT_NARRATION);
            this.icon = icon;
            this.style = style;
        }

        @Override
        public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            style.get().blit(graphics, BUTTON_BASE, style.get().buttonTint, getX(), getY(), width, height);
            RenderSystem.enableBlend();
            if (!active) {
                // nothing to do: the icon faded, as vanilla greys a button out
                graphics.setColor(1.0F, 1.0F, 1.0F, 0.4F);
            }
            graphics.blitSprite(icon.get(), getX(), getY(), width, height);
            graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.disableBlend();
            if (isHovered() && active) {
                graphics.fill(getX(), getY(), getX() + width, getY() + height, 0x80FFFFFF);
            }
        }
    }
}
