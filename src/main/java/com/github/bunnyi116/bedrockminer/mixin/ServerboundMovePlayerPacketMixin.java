package com.github.bunnyi116.bedrockminer.mixin;

import com.github.bunnyi116.bedrockminer.task.TaskLookManager;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@SuppressWarnings("ALL")
/** Priority rationale: applied after the printer's packet mixin so rotation adjustments the printer made are already in place. */
@Mixin(value = ServerboundMovePlayerPacket.class, priority = 1010)
public class ServerboundMovePlayerPacketMixin {
    //#if MC > 12101
    @ModifyVariable(method = "<init>(DDDFFZZZZ)V", at = @At("HEAD"), ordinal = 0, argsOnly = true)
    //#else
    //$$ @ModifyVariable(method = "<init>(DDDFFZZZ)V", at = @At("HEAD"), ordinal = 0, argsOnly = true)
    //#endif
    private static float modifyLookYaw(float yaw) {
        return TaskLookManager.INSTANCE.getYaw(yaw);
    }


    //#if MC > 12101
    @ModifyVariable(method = "<init>(DDDFFZZZZ)V", at = @At("HEAD"), ordinal = 1, argsOnly = true)
    //#else
    //$$ @ModifyVariable(method = "<init>(DDDFFZZZ)V", at = @At("HEAD"), ordinal = 1, argsOnly = true)
    //#endif
    private static float modifyLookPitch(float pitch) {
        return TaskLookManager.INSTANCE.getPitch(pitch);
    }
}
