package me.aleksilassila.litematica.printer.mixin.printer.litematica;

import fi.dy.masa.litematica.schematic.verifier.SchematicVerifier;
import fi.dy.masa.litematica.util.ItemUtils;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import me.aleksilassila.litematica.printer.tweaks.BlockEquivalence;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Counts an equivalent substitute as correct so the verifier does not list it as a wrong block. */
@Mixin(value = SchematicVerifier.class, remap = false)
public abstract class MixinSchematicVerifier {
    @Shadow private ClientLevel worldClient;
    @Shadow @Final private Object2IntOpenHashMap<BlockState> correctStateCounts;
    @Shadow private int correctStatesCount;

    @Inject(method = "checkBlockStates", at = @At("HEAD"), cancellable = true)
    private void litematicaPrinter$acceptEquivalent(int x, int y, int z, BlockState stateSchematic,
                                                    BlockState stateClient, CallbackInfo ci) {
        if (!BlockEquivalence.isEquivalent(stateSchematic, stateClient)) {
            return;
        }
        ItemUtils.setItemForBlock(this.worldClient, new BlockPos(x, y, z), stateClient);
        this.correctStateCounts.addTo(stateClient, 1);
        if (!stateSchematic.isAir()) {
            this.correctStatesCount++;
        }
        ci.cancel();
    }
}
