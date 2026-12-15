package me.aleksilassila.litematica.printer.tweaks;

import fi.dy.masa.malilib.config.IConfigBase;
import fi.dy.masa.malilib.gui.GuiConfigsBase;
import fi.dy.masa.malilib.gui.button.ButtonGeneric;
import fi.dy.masa.malilib.gui.widgets.WidgetListConfigOptions;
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
        if (tab == Tab.BEDROCK) {
            BedrockTweaksConfig.pull();
        }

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

        this.addButton(new ButtonGeneric(this.width - 62, this.height - 26, 52, 18,
                I18n.of("tweaks.done").getName().getString()), (b, mouseButton) -> this.closeGui(true));
    }

    /** Rebuilds the list after a setting or tab change. */
    public void reset() {
        this.flushPendingSettings();
        reCreateListWidget();
        this.initGui();
    }

    /** Persists the tweak options: they live outside the printer config file. */
    @Override
    protected void onSettingsChanged() {
        super.onSettingsChanged();
        AutoIgniteConfig.save();
        BedrockTweaksConfig.push();
    }

    @Override
    public void removed() {
        this.flushPendingSettings();
        super.removed();
        AutoIgniteConfig.save();
        BedrockTweaksConfig.push();
    }

    private void flushPendingSettings() {
        if (this.getListWidget() instanceof WidgetListConfigOptions list) {
            list.applyPendingModifications();
            if (list.wereConfigsModified()) {
                this.onSettingsChanged();
                list.clearConfigsModifiedFlag();
            }
        }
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
        AUTOMATION("automation"),
        MATERIALS("materials");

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
                        new Group(I18n.of("tweaks.group.bedrockSwitch").getName().getString(),
                                List.of(BedrockTweaksConfig.ENABLED)),
                        new Group(I18n.of("tweaks.group.bedrockTrigger").getName().getString(),
                                List.of(BedrockTweaksConfig.FAST,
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
                case MATERIALS -> List.of(
                        new Group(I18n.of("tweaks.group.chestFinder").getName().getString(),
                                List.of(AutoIgniteConfig.CHEST_FINDER_ENABLED,
                                        AutoIgniteConfig.CHEST_FINDER_RADIUS)));
            };
        }
    }
}
