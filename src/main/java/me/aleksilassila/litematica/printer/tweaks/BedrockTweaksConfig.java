package me.aleksilassila.litematica.printer.tweaks;

import com.github.bunnyi116.bedrockminer.config.Config;
import com.github.bunnyi116.bedrockminer.config.ConfigManager;
import com.google.common.collect.ImmutableList;

import java.util.ArrayList;
import java.util.List;
import fi.dy.masa.malilib.config.IConfigBase;
import me.aleksilassila.litematica.printer.config.ConfigMetadata;
import me.aleksilassila.litematica.printer.config.PrinterConfigOptions;

/**
 * Mirrors bedrock-miner's plain POJO config into printer config options, so the
 * printer's BEDROCK tab drives the merged bedrock-miner implementation.
 */
public final class BedrockTweaksConfig {
    private BedrockTweaksConfig() {
    }

    private static String key(String name, String part) {
        return "litematica-printer.config." + name + "." + part;
    }

    private static PrinterConfigOptions.BooleanOption bool(String name, boolean def, String comment) {
        PrinterConfigOptions.BooleanOption o = new PrinterConfigOptions.BooleanOption(name, def, comment);
        ConfigMetadata.register(o, key(name, "name"), key(name, "comment"), () -> true);
        return o;
    }

    private static PrinterConfigOptions.StringListOption stringList(String name, ImmutableList<String> def, String comment) {
        PrinterConfigOptions.StringListOption option = new PrinterConfigOptions.StringListOption(name, def, comment);
        ConfigMetadata.register(option, key(name, "name"), key(name, "comment"), () -> true);
        return option;
    }

    private static PrinterConfigOptions.IntegerOption integer(String name, int def, int min, int max, String comment) {
        PrinterConfigOptions.IntegerOption o = new PrinterConfigOptions.IntegerOption(name, def, min, max, true, comment);
        ConfigMetadata.register(o, key(name, "name"), key(name, "comment"), () -> true);
        return o;
    }

    public static final PrinterConfigOptions.BooleanOption ENABLED =
            bool("bedrockMinerEnabled", false, "Master switch: turn the bedrock miner on.");
    public static final PrinterConfigOptions.BooleanOption DISABLE =
            bool("bedrockMinerDisable", false, "Turn the merged bedrock miner off.");
    public static final PrinterConfigOptions.BooleanOption FAST =
            bool("bedrockMinerFast", false, "Use the faster task pacing.");
    public static final PrinterConfigOptions.BooleanOption DEBUG =
            bool("bedrockMinerDebug", false, "Write bedrock miner details to the log.");
    public static final PrinterConfigOptions.IntegerOption LIMIT_MAX =
            integer("bedrockMinerLimitMax", 10, 1, 100, "Upper bound for concurrent tasks.");

    public static final PrinterConfigOptions.StringListOption BLOCK_WHITELIST =
            stringList("bedrockMinerWhitelist", ImmutableList.of("minecraft:bedrock"),
                    "Blocks the miner is allowed to break. One block id per line.");
    public static final PrinterConfigOptions.StringListOption REGIONS =
            stringList("bedrockMinerRegions", ImmutableList.of(),
                    "Named regions the miner works on. One region name per line.");

    public static final ImmutableList<IConfigBase> OPTIONS = ImmutableList.of(
            ENABLED, DISABLE, FAST, DEBUG, LIMIT_MAX, BLOCK_WHITELIST, REGIONS);

    private static Config pojo() {
        try {
            return ConfigManager.getInstance().getConfig();
        } catch (Throwable t) {
            return null;
        }
    }

    /** POJO -> options, called right before the tab is rendered. */
    public static void pull() {
        Config c = pojo();
        if (c == null) {
            return;
        }
        ENABLED.setBooleanValue(com.github.bunnyi116.bedrockminer.task.TaskManager.getInstance().isRunning());
        DISABLE.setBooleanValue(c.disable);
        FAST.setBooleanValue(c.fast);
        DEBUG.setBooleanValue(c.debug);
        LIMIT_MAX.setIntegerValue(c.limitMax);
        BLOCK_WHITELIST.setStrings(c.blockWhitelist);
        List<String> names = new ArrayList<>();
        for (com.github.bunnyi116.bedrockminer.task.TaskRegion region : c.ranges) {
            names.add(region.name);
        }
        REGIONS.setStrings(names);
    }

    /** Mirrors the master switch onto the miner's own running flag. */
    private static void syncRunning() {
        var manager = com.github.bunnyi116.bedrockminer.task.TaskManager.getInstance();
        boolean wanted = ENABLED.getBooleanValue();
        if (manager.isRunning() != wanted) {
            manager.setRunning(wanted);
        }
    }

    /** options -> POJO, called from the client tick. */
    public static void push() {
        Config c = pojo();
        if (c == null) {
            return;
        }
        syncRunning();
        List<String> whitelist = BLOCK_WHITELIST.getStrings();
        boolean dirty = c.disable != DISABLE.getBooleanValue()
                || c.fast != FAST.getBooleanValue()
                || c.debug != DEBUG.getBooleanValue()
                || c.limitMax != LIMIT_MAX.getIntegerValue()
                || !c.blockWhitelist.equals(whitelist);
        if (!dirty) {
            return;
        }
        c.disable = DISABLE.getBooleanValue();
        c.fast = FAST.getBooleanValue();
        c.debug = DEBUG.getBooleanValue();
        c.limitMax = LIMIT_MAX.getIntegerValue();
        c.blockWhitelist = new ArrayList<>(whitelist);
        try {
            ConfigManager.getInstance().saveConfig();
        } catch (Throwable t) {
            LitematicaAutoIgniteMod.LOGGER.warn("Could not save bedrock miner config", t);
        }
    }
}
