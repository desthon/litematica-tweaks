package me.aleksilassila.litematica.printer.tweaks;

import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Substitutes an equivalent block when the schematic asks for a block the player
 * does not carry. Equivalence comes from two places: block tags (all slabs are
 * interchangeable) and an explicit user map (prismarine = smooth stone).
 *
 * <p>The substitution happens before printer compares anything, so the whole
 * pipeline - comparison, guide selection, item search - sees the substitute.</p>
 */
public final class BlockEquivalence {
    /** Tag families treated as interchangeable, rebuilt when the config strings change. */
    private static List<TagKey<Block>> families = List.of();
    private static String familySignature = null;

    /** Lazily resolved user map: required block -> candidate substitutes in priority order. */
    private static final Map<Block, List<Block>> CUSTOM = new HashMap<>();
    private static String customSignature = null;

    private static final Set<Item> CARRIED = new HashSet<>();
    private static int carriedTick = Integer.MIN_VALUE;

    private BlockEquivalence() {
    }

    public static BlockState resolve(BlockState required, BlockState current) {
        if (!AutoIgniteConfig.equivalentEnabled() || required.isAir()) {
            return required;
        }

        Block target = required.getBlock();
        // The world already holds the real block: never substitute, or printer would
        // decide the correct block is wrong and try to replace it.
        if (current != null && current.getBlock() == target) {
            return required;
        }

        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null) {
            return required;
        }

        refreshCarried(client);
        if (CARRIED.contains(target.asItem())) {
            return required;
        }

        Block substitute = pickSubstitute(target);
        return substitute == null ? required : transfer(required, substitute);
    }

    /**
     * True when the world block is one of the acceptable equivalents for the schematic block.
     * Used by the display paths (schematic overlay and verifier) so a substituted block is
     * not painted as a wrong block.
     */
    public static boolean isEquivalent(BlockState schematic, BlockState client) {
        if (!AutoIgniteConfig.equivalentEnabled() || schematic == null || client == null
                || schematic.isAir() || client.isAir()) {
            return false;
        }
        Block target = schematic.getBlock();
        Block actual = client.getBlock();
        if (target == actual) {
            return false;
        }
        if (!isCandidate(target, actual)) {
            return false;
        }
        return transfer(schematic, actual).equals(client);
    }

    private static boolean isCandidate(Block target, Block actual) {
        if (customCandidates(target).contains(actual)) {
            return true;
        }
        for (TagKey<Block> family : families()) {
            if (target.defaultBlockState().is(family) && actual.defaultBlockState().is(family)) {
                return true;
            }
        }
        return false;
    }

    private static void refreshCarried(Minecraft client) {
        int now = client.player.tickCount;
        if (now == carriedTick) {
            return;
        }
        carriedTick = now;
        CARRIED.clear();
        var inventory = client.player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty()) {
                CARRIED.add(stack.getItem());
            }
        }
    }

    private static Block pickSubstitute(Block target) {
        for (Block candidate : customCandidates(target)) {
            if (CARRIED.contains(candidate.asItem())) {
                return candidate;
            }
        }
        for (TagKey<Block> family : families()) {
            if (!target.defaultBlockState().is(family)) {
                continue;
            }
            for (Block candidate : BuiltInRegistries.BLOCK) {
                if (candidate == target || !candidate.defaultBlockState().is(family)) {
                    continue;
                }
                if (CARRIED.contains(candidate.asItem())) {
                    return candidate;
                }
            }
        }
        return null;
    }

    /** Parses the configured tag ids into tag keys, cached by signature. */
    private static List<TagKey<Block>> families() {
        String signature = String.join("\n", AutoIgniteConfig.equivalentFamilies());
        if (signature.equals(familySignature)) {
            return families;
        }
        familySignature = signature;
        List<TagKey<Block>> parsed = new ArrayList<>();
        for (String line : AutoIgniteConfig.equivalentFamilies()) {
            String id = line.trim();
            if (id.startsWith("#")) {
                id = id.substring(1);
            }
            if (id.isEmpty()) {
                continue;
            }
            Identifier key = Identifier.tryParse(id.contains(":") ? id : "minecraft:" + id);
            if (key != null) {
                parsed.add(TagKey.create(Registries.BLOCK, key));
            }
        }
        families = List.copyOf(parsed);
        return families;
    }

    private static List<Block> customCandidates(Block target) {
        reloadCustom();
        return CUSTOM.getOrDefault(target, List.of());
    }

    /** Re-parses the user map only when the configured strings actually changed. */
    private static void reloadCustom() {
        List<String> lines = AutoIgniteConfig.equivalentCustom();
        String signature = String.join("\n", lines);
        if (signature.equals(customSignature)) {
            return;
        }
        customSignature = signature;
        CUSTOM.clear();

        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || !trimmed.contains("=")) {
                continue;
            }
            String[] halves = trimmed.split("=", 2);
            Block from = block(halves[0]);
            if (from == null) {
                continue;
            }
            List<Block> targets = new ArrayList<>();
            for (String part : halves[1].split(",")) {
                Block to = block(part);
                if (to != null && to != from) {
                    targets.add(to);
                }
            }
            if (!targets.isEmpty()) {
                CUSTOM.put(from, targets);
            }
        }
    }

    private static Block block(String raw) {
        String id = raw.trim();
        if (id.isEmpty()) {
            return null;
        }
        Identifier key = Identifier.tryParse(id.contains(":") ? id : "minecraft:" + id);
        if (key == null || !BuiltInRegistries.BLOCK.containsKey(key)) {
            return null;
        }
        return BuiltInRegistries.BLOCK.getValue(key);
    }

    /** Copies every property the substitute also declares, leaving the rest at default. */
    private static BlockState transfer(BlockState from, Block to) {
        BlockState result = to.defaultBlockState();
        for (Property<?> property : from.getProperties()) {
            Property<?> target = to.getStateDefinition().getProperty(property.getName());
            if (target == null || !target.getValueClass().equals(property.getValueClass())) {
                continue;
            }
            result = copy(from, result, property, target);
        }
        return result;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static BlockState copy(BlockState from, BlockState to, Property source, Property target) {
        return to.setValue(target, (Comparable) from.getValue(source));
    }
}
