package me.aleksilassila.litematica.printer.mixin.printer.malilib;

import fi.dy.masa.malilib.config.IConfigStringList;
import fi.dy.masa.malilib.gui.GuiBase;
import fi.dy.masa.malilib.gui.button.ConfigButtonStringList;
import me.aleksilassila.litematica.printer.tweaks.AutoIgniteConfig;
import me.aleksilassila.litematica.printer.tweaks.BedrockTweaksConfig;
import me.aleksilassila.litematica.printer.tweaks.BlockPickerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

/**
 * Replaces the plain text editor of the block-list settings with the searchable picker,
 * so these lists never have to be typed by hand.
 */
@Mixin(value = ConfigButtonStringList.class, remap = false)
public abstract class MixinConfigButtonStringList {
    @Shadow
    @Final
    private IConfigStringList config;

    @Inject(method = "onMouseClickedImpl", at = @At("HEAD"), cancellable = true, remap = false)
    private void litematicaTweaks$openPicker(MouseButtonEvent event, boolean doubleClick,
                                             CallbackInfoReturnable<Boolean> cir) {
        if (this.config == BedrockTweaksConfig.BLOCK_WHITELIST) {
            List<String> current = new ArrayList<>(this.config.getStrings());
            GuiBase.openGui(new BlockPickerScreen(current, picks -> {
                BedrockTweaksConfig.BLOCK_WHITELIST.setStrings(picks);
                BedrockTweaksConfig.push();
            }));
            cir.setReturnValue(true);
            return;
        }

        if (this.config == AutoIgniteConfig.EQUIVALENT_CUSTOM) {
            List<String> current = flattenMappings(this.config.getStrings());
            GuiBase.openGui(new BlockPickerScreen(current, picks -> {
                AutoIgniteConfig.EQUIVALENT_CUSTOM.setStrings(toMappings(picks));
                AutoIgniteConfig.save();
            }));
            cir.setReturnValue(true);
        }
    }

    /** Turns every stored line into a flat pick list: the required block first, then candidates. */
    private static List<String> flattenMappings(List<String> lines) {
        List<String> flat = new ArrayList<>();
        for (String line : lines) {
            int split = line.indexOf('=');
            if (split <= 0) {
                continue;
            }
            String required = line.substring(0, split).trim();
            if (required.isEmpty() || flat.contains(required)) {
                continue;
            }
            flat.add(required);
            for (String candidate : line.substring(split + 1).split(",")) {
                String trimmed = candidate.trim();
                if (!trimmed.isEmpty() && !flat.contains(trimmed)) {
                    flat.add(trimmed);
                }
            }
        }
        return flat;
    }

    /** First pick is the required block, the rest become its candidates. */
    private static List<String> toMappings(List<String> picks) {
        List<String> lines = new ArrayList<>();
        if (picks.size() >= 2) {
            lines.add(picks.get(0) + "=" + String.join(",", picks.subList(1, picks.size())));
        } else if (picks.size() == 1) {
            lines.add(picks.get(0) + "=");
        }
        return lines;
    }
}
