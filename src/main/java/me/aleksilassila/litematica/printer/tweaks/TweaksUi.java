package me.aleksilassila.litematica.printer.tweaks;

import fi.dy.masa.malilib.config.IConfigBase;
import fi.dy.masa.malilib.gui.GuiConfigsBase;
import fi.dy.masa.malilib.gui.button.ButtonGeneric;
import fi.dy.masa.litematica.gui.GuiMainMenu;
import me.aleksilassila.litematica.printer.I18n;
import me.aleksilassila.litematica.printer.Reference;
import net.minecraft.client.gui.screens.Screen;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Standalone tweak settings, opened from its own button next to the printer settings
 * button in Litematica's main menu.
 */
public class TweaksUi extends GuiConfigsBase {
    private static Tab tab = Tab.BEDROCK;

    public TweaksUi() {
        this(null);
    }

    public TweaksUi(@Nullable Screen parent) {
        super(10, 50, Reference.MOD_ID, parent, I18n.of("tweaks.title").getName().getString());
    }

    @Override
    public void initGui() {
        super.initGui();

        int x = 10;
        int y = 26;
        for (Tab entry : Tab.values()) {
            int width = Math.max(64, this.getStringWidth(entry.title()) + 18);
            ButtonGeneric button = new ButtonGeneric(x, y, width, 18, entry.title());
            button.setRenderDefaultBackground(entry == tab);
            this.addButton(button, (b, mouseButton) -> {
                if (entry != tab) {
                    tab = entry;
                    this.reset();
                }
            });
            x += width + 4;
        }

        this.addPickerButton();

        this.addButton(new ButtonGeneric(this.width - 62, this.height - 26, 52, 18,
                I18n.of("tweaks.done").getName().getString()), (b, mouseButton) -> this.closeGui(true));
    }

    /** Rebuilds the list after a setting or tab change. */
    public void reset() {
        reCreateListWidget();
        this.initGui();
    }

    /** Adds the search-based picker entry point for the lists that are painful to type. */
    private void addPickerButton() {
        if (tab == Tab.AUTOMATION) {
            return;
        }
        int width = 120;
        ButtonGeneric button = new ButtonGeneric(10, this.height - 26, width, 18,
                I18n.of(tab == Tab.BEDROCK ? "tweaks.picker.whitelist" : "tweaks.picker.mapping")
                        .getName().getString());
        this.addButton(button, (b, mouseButton) -> this.openPicker());
    }

    private void openPicker() {
        if (tab == Tab.BEDROCK) {
            List<String> current = new ArrayList<>(BedrockTweaksConfig.BLOCK_WHITELIST.getStrings());
            this.openGui(new BlockPickerScreen(current, picks -> {
                BedrockTweaksConfig.BLOCK_WHITELIST.setStrings(picks);
                this.reset();
            }));
        } else {
            List<String> current = new ArrayList<>();
            for (String line : AutoIgniteConfig.EQUIVALENT_CUSTOM.getStrings()) {
                int split = line.indexOf('=');
                if (split > 0) {
                    current.add(line.substring(0, split).trim());
                    for (String part : line.substring(split + 1).split(",")) {
                        if (!part.isBlank()) {
                            current.add(part.trim());
                        }
                    }
                }
            }
            this.openGui(new BlockPickerScreen(current, this::applyMapping));
        }
    }

    /** First pick becomes the required block, the rest its candidate substitutes. */
    private void applyMapping(List<String> picks) {
        if (picks.size() >= 2) {
            List<String> lines = new ArrayList<>(AutoIgniteConfig.EQUIVALENT_CUSTOM.getStrings());
            lines.removeIf(line -> line.trim().startsWith(picks.get(0) + "="));
            lines.add(picks.get(0) + "=" + String.join(",", picks.subList(1, picks.size())));
            AutoIgniteConfig.EQUIVALENT_CUSTOM.setStrings(lines);
        }
        this.reset();
    }

    @Override
    public List<ConfigOptionWrapper> getConfigs() {
        List<ConfigOptionWrapper> entries = new ArrayList<>();
        for (Group group : tab.groups()) {
            entries.add(new ConfigOptionWrapper(group.title()));
            for (IConfigBase option : group.options()) {
                entries.add(new ConfigOptionWrapper(option));
            }
        }
        return entries;
    }

    /** One titled block of options inside a tab. */
    public record Group(String title, List<IConfigBase> options) {
    }

    public enum Tab {
        BEDROCK("bedrock"),
        EQUIVALENT("equivalent"),
        AUTOMATION("automation");

        private final String key;

        Tab(String key) {
            this.key = key;
        }

        public String title() {
            return I18n.of("tweaks.tab." + this.key).getName().getString();
        }

        public List<Group> groups() {
            return switch (this) {
                case BEDROCK -> List.of(
                        new Group(I18n.of("tweaks.group.bedrockTrigger").getName().getString(),
                                List.of(BedrockTweaksConfig.DISABLE, BedrockTweaksConfig.FAST,
                                        BedrockTweaksConfig.DEBUG, BedrockTweaksConfig.LIMIT_MAX)),
                        new Group(I18n.of("tweaks.group.bedrockTargets").getName().getString(),
                                List.of(BedrockTweaksConfig.BLOCK_WHITELIST, BedrockTweaksConfig.REGIONS)));
                case EQUIVALENT -> List.of(
                        new Group(I18n.of("tweaks.group.equivalentSwitch").getName().getString(),
                                List.of(AutoIgniteConfig.EQUIVALENT_ENABLED)),
                        new Group(I18n.of("tweaks.group.equivalentFamilies").getName().getString(),
                                List.of(AutoIgniteConfig.EQUIVALENT_FAMILIES)),
                        new Group(I18n.of("tweaks.group.equivalentCustom").getName().getString(),
                                List.of(AutoIgniteConfig.EQUIVALENT_CUSTOM)));
                case AUTOMATION -> List.of(
                        new Group(I18n.of("tweaks.group.autoIgnite").getName().getString(),
                                List.of(AutoIgniteConfig.ENABLED,
                                        AutoIgniteConfig.RESPECT_LAYER_RANGE,
                                        AutoIgniteConfig.SWING_HAND,
                                        AutoIgniteConfig.DEBUG_LOG)),
                        new Group(I18n.of("tweaks.group.autoExtinguish").getName().getString(),
                                List.of(AutoIgniteConfig.EXTINGUISH,
                                        AutoIgniteConfig.EXTINGUISH_RADIUS)),
                        new Group(I18n.of("tweaks.group.autoEat").getName().getString(),
                                List.of(AutoIgniteConfig.AUTO_EAT, AutoIgniteConfig.EAT_THRESHOLD)));
            };
        }
    }
}
