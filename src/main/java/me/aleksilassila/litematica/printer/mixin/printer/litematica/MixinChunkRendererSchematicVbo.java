package me.aleksilassila.litematica.printer.mixin.printer.litematica;

import com.llamalad7.mixinextras.sugar.Local;
import fi.dy.masa.litematica.render.schematic.ChunkCacheSchematic;
import fi.dy.masa.litematica.render.schematic.ChunkRendererSchematicVbo;
import fi.dy.masa.litematica.util.OverlayType;
import me.aleksilassila.litematica.printer.tweaks.BlockEquivalence;
import me.aleksilassila.litematica.printer.config.Configs;
import me.aleksilassila.litematica.printer.mixin_extension.InventoryAvailabilityRenderExtension;
import me.aleksilassila.litematica.printer.runtime.RuntimeAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Filters schematic blocks during mesh construction without binding to a version-specific signature. */
@Mixin(value = ChunkRendererSchematicVbo.class, remap = false)
public abstract class MixinChunkRendererSchematicVbo implements InventoryAvailabilityRenderExtension {
    @Shadow
    protected ChunkCacheSchematic schematicWorldView;

    @Shadow
    protected abstract void setNeedsUpdate(boolean immediate);

    @Unique
    private long litematicaPrinter$lastAvailabilityRevision = Long.MIN_VALUE;

    @Inject(method = "renderBlocksAndOverlay", at = @At("HEAD"), cancellable = true)
    private void litematicaPrinter$filterUnavailableBlock(CallbackInfo ci,
            @Local(argsOnly = true) BlockPos pos) {
        if (!Configs.Core.RENDER_ONLY_HOLDING_ITEMS.getBooleanValue()) {
            return;
        }

        BlockState stateSchematic = this.schematicWorldView.getBlockState(pos);
        Item item = stateSchematic.getBlock().asItem();
        if (!RuntimeAccess.get().inventoryAvailability().isAvailable(item)) {
            ci.cancel();
        }
    }

    /** An equivalent substitute is not a wrong block: drop the red overlay tint. */
    @Inject(method = "getOverlayType", at = @At("HEAD"), cancellable = true)
    private void litematicaPrinter$acceptEquivalentOverlay(BlockState stateSchematic, BlockState stateClient,
                                                           CallbackInfoReturnable<OverlayType> cir) {
        if (BlockEquivalence.isEquivalent(stateSchematic, stateClient)) {
            cir.setReturnValue(OverlayType.NONE);
        }
    }

    @Override
    public void litematica_printer$refreshInventoryAvailability() {
        long revision = RuntimeAccess.get().inventoryAvailability().availabilityRevision();
        if (revision != this.litematicaPrinter$lastAvailabilityRevision) {
            this.litematicaPrinter$lastAvailabilityRevision = revision;
            this.setNeedsUpdate(true);
        }
    }
}
