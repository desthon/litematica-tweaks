package me.aleksilassila.litematica.printer.config;

import fi.dy.masa.malilib.hotkeys.IKeybind;
import fi.dy.masa.malilib.hotkeys.KeyAction;
import me.aleksilassila.litematica.printer.gui.ConfigUi;
import net.minecraft.client.Minecraft;


//监听按键
public class HotkeysCallback {
    private static final Minecraft client = Minecraft.getInstance();

    public static boolean onKeyAction(KeyAction action, IKeybind key) {
        if (client.player == null || client.level == null) {
            return false;
        }
        if (key == Configs.Hotkeys.OPEN_SCREEN.getKeybind()) {
            //#if MC > 260100
            //$$ client.gui.setScreen(new ConfigUi());
            //#else
            client.setScreen(new ConfigUi());
            //#endif
            return true;
        }

        if (key == Configs.Hotkeys.BEDROCK_TOGGLE.getKeybind()) {
            var manager = com.github.bunnyi116.bedrockminer.task.TaskManager.getInstance();
            manager.switchToggle();
            me.aleksilassila.litematica.printer.tweaks.BedrockTweaksConfig.ENABLED
                    .setBooleanValue(manager.isRunning());
            return true;
        }

        if (key == Configs.Hotkeys.BEDROCK_TRIGGER.getKeybind()) {
            com.github.bunnyi116.bedrockminer.config.Config config =
                    com.github.bunnyi116.bedrockminer.config.Config.getInstance();
            var manager = com.github.bunnyi116.bedrockminer.task.TaskManager.getInstance();
            for (com.github.bunnyi116.bedrockminer.task.TaskRegion region : config.ranges) {
                manager.getPendingRegionTasks().add(region);
            }
            manager.setRunning(true);
            me.aleksilassila.litematica.printer.tweaks.BedrockTweaksConfig.ENABLED.setBooleanValue(true);
            return true;
        }

        if (key == Configs.Hotkeys.SYNC_INVENTORY.getKeybind()) {
            me.aleksilassila.litematica.printer.runtime.RuntimeAccess.get().containerSync().toggle();
            return true;
        }

        return false;
    }
}
