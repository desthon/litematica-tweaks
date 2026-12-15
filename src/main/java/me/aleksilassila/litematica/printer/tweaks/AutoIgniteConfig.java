package me.aleksilassila.litematica.printer.tweaks;

import com.google.common.collect.ImmutableList;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fi.dy.masa.malilib.config.IConfigBase;
import me.aleksilassila.litematica.printer.config.ConfigMetadata;
import me.aleksilassila.litematica.printer.config.PrinterConfigOptions;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Auto ignite options, expressed with the printer's own config types so they render
 * inside the printer config screen like any native option.
 */
public final class AutoIgniteConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = Path.of("config", "litematica-auto-ignite.json");

    private AutoIgniteConfig() {
    }

    private static String key(String name, String part) {
        return "litematica-printer.config." + name + "." + part;
    }

    private static PrinterConfigOptions.BooleanOption bool(String name, boolean def, String comment) {
        PrinterConfigOptions.BooleanOption option = new PrinterConfigOptions.BooleanOption(name, def, comment);
        ConfigMetadata.register(option, key(name, "name"), key(name, "comment"), () -> true);
        return option;
    }

    private static PrinterConfigOptions.StringListOption stringList(String name, ImmutableList<String> def, String comment) {
        PrinterConfigOptions.StringListOption option = new PrinterConfigOptions.StringListOption(name, def, comment);
        ConfigMetadata.register(option, key(name, "name"), key(name, "comment"), () -> true);
        return option;
    }

    private static PrinterConfigOptions.IntegerOption integer(String name, int def, int min, int max, String comment) {
        PrinterConfigOptions.IntegerOption option =
                new PrinterConfigOptions.IntegerOption(name, def, min, max, true, comment);
        ConfigMetadata.register(option, key(name, "name"), key(name, "comment"), () -> true);
        return option;
    }

    public static final PrinterConfigOptions.BooleanOption ENABLED =
            bool("autoIgniteEnabled", true, "Light portals that the loaded schematic wants but the world does not have yet.");
    public static final PrinterConfigOptions.BooleanOption RESPECT_LAYER_RANGE =
            bool("autoIgniteRespectLayerRange", true, "Only light portals inside the active render layer range.");
    public static final PrinterConfigOptions.BooleanOption SWING_HAND =
            bool("autoIgniteSwing", true, "Play the hand swing animation when lighting.");
    public static final PrinterConfigOptions.BooleanOption DEBUG_LOG =
            bool("autoIgniteDebug", false, "Write scan details to the game log.");
    public static final PrinterConfigOptions.BooleanOption EXTINGUISH =
            bool("autoExtinguish", false, "Put out stray fire around the player.");
    public static final PrinterConfigOptions.IntegerOption EXTINGUISH_RADIUS =
            integer("autoExtinguishRadius", 6, 2, 16, "Radius used when extinguishing fire.");
    public static final PrinterConfigOptions.BooleanOption AUTO_EAT =
            bool("autoEat", false, "Eat when hunger drops below the threshold.");
    public static final PrinterConfigOptions.IntegerOption EAT_THRESHOLD =
            integer("autoEatThreshold", 16, 0, 19, "Hunger level that triggers eating.");

    public static final PrinterConfigOptions.BooleanOption EQUIVALENT_ENABLED =
            bool("equivalentEnabled", false, "Substitute an equivalent block when the schematic block is not carried.");
    public static final PrinterConfigOptions.StringListOption EQUIVALENT_FAMILIES =
            stringList("equivalentFamilies", ImmutableList.of(
                    "minecraft:slabs", "minecraft:stairs", "minecraft:planks",
                    "minecraft:walls", "minecraft:fences", "minecraft:wool",
                    "minecraft:wool_carpets", "minecraft:terracotta", "minecraft:concrete"),
                    "Block tags treated as interchangeable, one tag id per line.");

    public static final PrinterConfigOptions.StringListOption EQUIVALENT_CUSTOM =
            stringList("equivalentCustom", ImmutableList.of(
                    "minecraft:prismarine=minecraft:smooth_stone,minecraft:stone",
                    "minecraft:oak_slab=minecraft:spruce_slab,minecraft:cobblestone_slab"),
                    "Explicit map, one entry per line: required=candidate,candidate");

    public static final PrinterConfigOptions.BooleanOption CHEST_FINDER_ENABLED =
            bool("chestFinderEnabled", false, "Highlight nearby containers that hold a material the printer is missing.");
    public static final PrinterConfigOptions.IntegerOption CHEST_FINDER_RADIUS =
            integer("chestFinderRadius", 32, 4, 128, "Radius searched for containers holding missing materials.");

    public static final ImmutableList<IConfigBase> OPTIONS = ImmutableList.of(
            ENABLED,
            RESPECT_LAYER_RANGE,
            SWING_HAND,
            DEBUG_LOG,
            EXTINGUISH,
            EXTINGUISH_RADIUS,
            AUTO_EAT,
            EAT_THRESHOLD,
            EQUIVALENT_ENABLED,
            EQUIVALENT_FAMILIES,
            EQUIVALENT_CUSTOM,
            CHEST_FINDER_ENABLED,
            CHEST_FINDER_RADIUS);

    public static boolean enabled() {
        return ENABLED.getBooleanValue();
    }

    public static boolean respectLayerRange() {
        return RESPECT_LAYER_RANGE.getBooleanValue();
    }

    public static boolean swingHand() {
        return SWING_HAND.getBooleanValue();
    }

    public static boolean debugLog() {
        return DEBUG_LOG.getBooleanValue();
    }

    public static boolean extinguish() {
        return EXTINGUISH.getBooleanValue();
    }

    public static int extinguishRadius() {
        return EXTINGUISH_RADIUS.getIntegerValue();
    }

    public static boolean autoEat() {
        return AUTO_EAT.getBooleanValue();
    }

    public static int eatThreshold() {
        return EAT_THRESHOLD.getIntegerValue();
    }

    public static boolean equivalentEnabled() {
        return EQUIVALENT_ENABLED.getBooleanValue();
    }

    public static java.util.List<String> equivalentFamilies() {
        return EQUIVALENT_FAMILIES.getStrings();
    }

    public static java.util.List<String> equivalentCustom() {
        return EQUIVALENT_CUSTOM.getStrings();
    }

    public static boolean chestFinderEnabled() {
        return CHEST_FINDER_ENABLED.getBooleanValue();
    }

    public static int chestFinderRadius() {
        return CHEST_FINDER_RADIUS.getIntegerValue();
    }

    public static void load() {
        if (!Files.isRegularFile(FILE)) {
            return;
        }

        try {
            JsonObject json = JsonParser.parseString(Files.readString(FILE, StandardCharsets.UTF_8)).getAsJsonObject();

            for (IConfigBase option : OPTIONS) {
                JsonElement element = json.get(option.getName());
                if (element != null) {
                    option.setValueFromJsonElement(element);
                }
            }

            // 1.0.x stored a flat object with different key names.
            migrate(json, "enabled", ENABLED);
            migrate(json, "respectLayerRange", RESPECT_LAYER_RANGE);
            migrate(json, "swingHand", SWING_HAND);
            migrate(json, "debugLog", DEBUG_LOG);
        } catch (Exception e) {
            LitematicaAutoIgniteMod.LOGGER.warn("Could not read {}", FILE, e);
        }
    }

    private static void migrate(JsonObject json, String oldKey, IConfigBase target) {
        if (json.has(target.getName())) {
            return;
        }
        JsonElement element = json.get(oldKey);
        if (element != null) {
            target.setValueFromJsonElement(element);
        }
    }

    public static void save() {
        try {
            JsonObject json = new JsonObject();
            for (IConfigBase option : OPTIONS) {
                json.add(option.getName(), option.getAsJsonElement());
            }
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(json), StandardCharsets.UTF_8);
        } catch (IOException e) {
            LitematicaAutoIgniteMod.LOGGER.warn("Could not write {}", FILE, e);
        }
    }
}
