package me.aleksilassila.litematica.printer.tweaks;

import fi.dy.masa.malilib.config.options.ConfigColor;
import me.aleksilassila.litematica.printer.integration.quickshulker.HighlightBlockRenderer;
import me.aleksilassila.litematica.printer.runtime.PrinterRuntime;
import me.aleksilassila.litematica.printer.runtime.RuntimeAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Remembers what the player has seen inside nearby containers and highlights the ones that
 * still hold a material the printer is missing.
 */
public final class ChestFinder {
    private static final String HIGHLIGHT_ID = "tweaks_chest_finder";
    private static final int MAX_RECORDS = 1024;

    private static final Map<BlockPos, Set<Item>> CONTAINERS = new LinkedHashMap<>();
    private static BlockPos lastClicked;
    private static Object lastLevel;
    private static boolean highlightRegistered;

    private ChestFinder() {
    }

    /** Called from the useItemOn mixin, before the server decides whether a screen opens. */
    public static void noteClick(BlockPos pos) {
        lastClicked = pos == null ? null : pos.immutable();
    }

    /** Called when a container screen appears; records the contents against the block that opened it. */
    public static void onScreenOpened(AbstractContainerScreen<?> screen) {
        if (!AutoIgniteConfig.chestFinderEnabled() || lastClicked == null) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) {
            return;
        }
        var inventory = client.player.getInventory();
        Set<Item> items = new LinkedHashSet<>();
        boolean sawContainerSlot = false;
        for (Slot slot : screen.getMenu().slots) {
            if (slot.container == inventory) {
                continue;
            }
            sawContainerSlot = true;
            ItemStack stack = slot.getItem();
            if (!stack.isEmpty()) {
                items.add(stack.getItem());
            }
        }
        // The player inventory screen is an AbstractContainerScreen too; it has no container slots.
        if (!sawContainerSlot) {
            lastClicked = null;
            return;
        }
        if (CONTAINERS.size() >= MAX_RECORDS && !CONTAINERS.containsKey(lastClicked)) {
            var oldest = CONTAINERS.keySet().iterator();
            if (oldest.hasNext()) {
                oldest.next();
                oldest.remove();
            }
        }
        CONTAINERS.put(lastClicked, items);
        lastClicked = null;
    }

    /** Per-tick: refresh the highlight set against the current missing materials. */
    public static void tick(Minecraft client) {
        if (!AutoIgniteConfig.chestFinderEnabled()) {
            CONTAINERS.clear();
            lastClicked = null;
            setHighlight(Set.of());
            return;
        }
        if (client.level != lastLevel) {
            CONTAINERS.clear();
            lastLevel = client.level;
        }
        if (CONTAINERS.isEmpty() || client.player == null) {
            setHighlight(Set.of());
            return;
        }

        Set<Item> missing = missingItems();
        if (missing.isEmpty()) {
            setHighlight(Set.of());
            return;
        }

        int radius = AutoIgniteConfig.chestFinderRadius();
        long radiusSq = (long) radius * radius;
        BlockPos origin = client.player.blockPosition();
        Set<BlockPos> hits = new LinkedHashSet<>();
        for (Map.Entry<BlockPos, Set<Item>> entry : CONTAINERS.entrySet()) {
            if (entry.getKey().distSqr(origin) > radiusSq) {
                continue;
            }
            for (Item item : entry.getValue()) {
                if (missing.contains(item)) {
                    hits.add(entry.getKey());
                    break;
                }
            }
        }
        setHighlight(hits);
    }

    private static Set<Item> missingItems() {
        PrinterRuntime runtime = RuntimeAccess.currentOrNull();
        if (runtime == null) {
            return Set.of();
        }
        Set<Item> items = new LinkedHashSet<>();
        for (var entry : runtime.missingMaterials().snapshot()) {
            if (!entry.iconStack().isEmpty()) {
                items.add(entry.iconStack().getItem());
            }
        }
        return items;
    }

    private static void setHighlight(Set<BlockPos> positions) {
        if (!highlightRegistered) {
            HighlightBlockRenderer.createHighlightBlockList(HIGHLIGHT_ID, new ConfigColor(HIGHLIGHT_ID, "#4CFFD24A", ""));
            highlightRegistered = true;
        }
        Set<BlockPos> list = HighlightBlockRenderer.getHighlightBlockPosList(HIGHLIGHT_ID);
        if (list == null) {
            return;
        }
        if (!list.isEmpty() || !positions.isEmpty()) {
            list.clear();
            list.addAll(positions);
        }
    }
}
