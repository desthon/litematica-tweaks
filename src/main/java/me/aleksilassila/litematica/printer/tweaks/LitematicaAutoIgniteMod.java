package me.aleksilassila.litematica.printer.tweaks;

import fi.dy.masa.litematica.data.DataManager;
import fi.dy.masa.litematica.schematic.container.LitematicaBlockStateContainer;
import fi.dy.masa.litematica.schematic.placement.SchematicPlacement;
import fi.dy.masa.litematica.schematic.placement.SubRegionPlacement;
import fi.dy.masa.litematica.selection.Box;
import fi.dy.masa.litematica.util.PositionUtils;
import fi.dy.masa.malilib.util.position.LayerRange;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.PortalShape;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.common.collect.ImmutableMap;

import java.util.Collection;
import java.util.Map;

/**
 * Lights nether portals that exist in the loaded Litematica schematic.
 *
 * <p>Scan strategy: for an unrotated, unmirrored placement the world lookup is a plain
 * translation, so only a small box around the player is walked instead of the whole schematic.
 * Rotated or mirrored placements fall back to a full walk, throttled to one scan in four.</p>
 */
public class LitematicaAutoIgniteMod implements ClientModInitializer {
    public static final String MOD_ID = "litematica-auto-ignite";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static final int SCAN_INTERVAL_TICKS = 10;
    private static final double MAX_REACH = 5.5D;
    private static final int LOCAL_RADIUS = (int) Math.ceil(MAX_REACH) + 1;
    private static final int SLOW_SCAN_DIVISOR = 4;
    private static final int FAIL_COOLDOWN_TICKS = 40;

    private int tickCounter = 0;
    private int slowTickCounter = 0;
    private String lastDebug = "";
    private int tickCount = 0;
    private BlockPos pendingIgnite;
    private int pendingTick;
    private BlockPos failedPos;
    private int failedTick;

    @Override
    public void onInitializeClient() {
        LOGGER.info("Litematica Auto Ignite loaded as part of Litematica Printer");
        AutoIgniteConfig.load();

        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof AbstractContainerScreen<?> containerScreen) {
                ChestFinder.onScreenOpened(containerScreen);
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null || client.level == null || client.gameMode == null) {
                return;
            }

            if (++tickCounter < SCAN_INTERVAL_TICKS) {
                return;
            }
            tickCounter = 0;

            try {
                tick(client);
            } catch (Exception e) {
                LOGGER.error("Litematica Auto Ignite tick failed", e);
            }
        });
    }

    private void tick(Minecraft client) {
        tickCount++;
        slowTickCounter = (slowTickCounter + 1) % SLOW_SCAN_DIVISOR;

        BedrockTweaksConfig.push();
        ChestFinder.tick(client);

        if (AutoIgniteConfig.extinguish()) {
            tryExtinguish(client);
        }
        if (AutoIgniteConfig.autoEat()) {
            tryEat(client);
        }
        if (!AutoIgniteConfig.enabled()) {
            return;
        }

        // The click result is only a client prediction. Look at the world a few ticks later
        // to find out whether the portal actually caught fire.
        if (pendingIgnite != null) {
            if (client.level.getBlockState(pendingIgnite).getBlock() == Blocks.NETHER_PORTAL) {
                debug("ignite at {} -> LIT", pendingIgnite);
                pendingIgnite = null;
                failedPos = null;
            } else if (tickCount - pendingTick > 10) {
                debug("ignite at {} -> did not light, cooling down {} ticks",
                        pendingIgnite, FAIL_COOLDOWN_TICKS);
                failedPos = pendingIgnite;
                failedTick = tickCount;
                pendingIgnite = null;
            }
        }
        boolean fullWalkAllowed = slowTickCounter == 0;

        boolean mainFlint = client.player.getMainHandItem().getItem() == Items.FLINT_AND_STEEL;
        boolean offFlint = client.player.getOffhandItem().getItem() == Items.FLINT_AND_STEEL;

        if (!mainFlint && !offFlint) {
            debug("skip: no flint and steel in either hand");
            return;
        }

        Collection<SchematicPlacement> placements =
                DataManager.getSchematicPlacementManager().getAllSchematicsPlacements();

        if (placements.isEmpty()) {
            debug("skip: no schematic placement in this dimension");
            return;
        }

        LayerRange layerRange = AutoIgniteConfig.respectLayerRange() ? DataManager.getRenderLayerRange() : null;
        Vec3 eyePos = client.player.getEyePosition();
        BlockPos eyeBlock = BlockPos.containing(eyePos);
        double maxReachSq = MAX_REACH * MAX_REACH;

        Candidate best = new Candidate();

        for (SchematicPlacement placement : placements) {
            if (!placement.isEnabled()) {
                debug("skip placement '{}': disabled", placement.getName());
                continue;
            }

            Rotation rotation = placement.getRotation();
            Mirror mirror = placement.getMirror();
            boolean identity = rotation == Rotation.NONE && mirror == Mirror.NONE;
            BlockPos origin = placement.getOrigin();

            if (!identity && !fullWalkAllowed) {
                continue;
            }

            ImmutableMap<String, Box> boxes =
                    placement.getSubRegionBoxes(SubRegionPlacement.RequiredEnabled.PLACEMENT_ENABLED);

            for (Map.Entry<String, Box> entry : boxes.entrySet()) {
                String regionName = entry.getKey();
                Box box = entry.getValue();
                if (box == null) continue;

                // Litematica's own world-space box: this is the same geometry the overlay renders,
                // so no manual origin/sub-region arithmetic is involved.
                BlockPos p1 = box.getPos1();
                BlockPos p2 = box.getPos2();
                BlockPos boxMin = new BlockPos(
                        Math.min(p1.getX(), p2.getX()),
                        Math.min(p1.getY(), p2.getY()),
                        Math.min(p1.getZ(), p2.getZ()));

                LitematicaBlockStateContainer container =
                        placement.getSchematic().getSubRegionContainer(regionName);

                if (container == null) continue;

                Vec3i size = container.getSize();
                int sx = size.getX();
                int sy = size.getY();
                int sz = size.getZ();
                if (sx <= 0 || sy <= 0 || sz <= 0) continue;

                int portalBlocks = 0;
                int replaceableBlocks = 0;
                int checked = 0;

                if (identity) {
                    BlockPos min = eyeBlock.offset(-LOCAL_RADIUS, -LOCAL_RADIUS, -LOCAL_RADIUS);
                    BlockPos max = eyeBlock.offset(LOCAL_RADIUS, LOCAL_RADIUS, LOCAL_RADIUS);

                    for (BlockPos worldPos : BlockPos.betweenClosed(min, max)) {
                        BlockPos local = worldPos.subtract(boxMin);
                        int lx = local.getX();
                        int ly = local.getY();
                        int lz = local.getZ();

                        if (lx < 0 || lx >= sx || ly < 0 || ly >= sy || lz < 0 || lz >= sz) continue;

                        checked++;
                        if (container.get(lx, ly, lz).getBlock() != Blocks.NETHER_PORTAL) continue;

                        portalBlocks++;
                        if (layerRange != null && !layerRange.isPositionWithinRange(worldPos)) continue;
                        if (!client.level.getBlockState(worldPos).canBeReplaced()) continue;

                        replaceableBlocks++;
                        consider(client, worldPos, eyePos, layerRange, maxReachSq, best);
                    }
                } else if (fullWalkAllowed) {
                    for (int x = 0; x < sx; x++) {
                        for (int y = 0; y < sy; y++) {
                            for (int z = 0; z < sz; z++) {
                                checked++;
                                if (container.get(x, y, z).getBlock() != Blocks.NETHER_PORTAL) continue;

                                portalBlocks++;
                                BlockPos worldPos = boxMin.offset(PositionUtils.getTransformedBlockPos(
                                        new BlockPos(x, y, z), mirror, rotation));

                                if (layerRange != null && !layerRange.isPositionWithinRange(worldPos)) continue;
                                if (!client.level.getBlockState(worldPos).canBeReplaced()) continue;

                                replaceableBlocks++;
                                consider(client, worldPos, eyePos, layerRange, maxReachSq, best);
                            }
                        }
                    }
                } else {
                    continue;
                }

                debug("region '{}' box=[{} .. {}] size={}x{}x{} eye={} checked={} "
                                + "portalInSchematic={} portalReplaceableInWorld={}",
                        regionName, boxMin, boxMin.offset(sx - 1, sy - 1, sz - 1), sx, sy, sz, eyeBlock,
                        checked, portalBlocks, replaceableBlocks);
            }
        }

        if (best.hit == null) {
            debug("no ignitable portal within {} blocks", MAX_REACH);
            return;
        }

        InteractionHand hand = mainFlint ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        BlockPos target = best.hit.getBlockPos().relative(best.hit.getDirection());
        InteractionResult result = client.gameMode.useItemOn(client.player, hand, best.hit);

        if (AutoIgniteConfig.swingHand()) {
            client.player.swing(hand, SwingAnimation.DEFAULT, true);
        }

        pendingIgnite = target;
        pendingTick = tickCount;

        debug("ignite at {} face={} target={} stable={} distSq={} -> {}",
                best.hit.getBlockPos(), best.hit.getDirection(), target, best.stable, best.distSq, result);
    }

    /** Picks the closest obsidian face that can light the given portal block. */
    private void consider(Minecraft client, BlockPos worldPos, Vec3 eyePos, LayerRange layerRange,
                          double maxReachSq, Candidate out) {
        if (failedPos != null && worldPos.equals(failedPos) && tickCount - failedTick < FAIL_COOLDOWN_TICKS) {
            return;
        }

        // Only positions that actually sit inside a complete obsidian frame are worth clicking.
        // Without this the scanner happily burns every air pocket around the frame.
        if (!isPortalSlot(client.level, worldPos)) return;

        // True when fire can sit here regardless of the portal-shape random axis.
        boolean survives = BaseFireBlock.getState(client.level, worldPos).canSurvive(client.level, worldPos);

        for (Direction dir : Direction.values()) {
            BlockPos neighborPos = worldPos.relative(dir);

            if (!client.level.getBlockState(neighborPos).is(Blocks.OBSIDIAN)) continue;
            if (layerRange != null && !layerRange.isPositionWithinRange(neighborPos)) continue;

            Direction face = dir.getOpposite();

            // Vanilla predicts FAIL for a position where fire cannot go, and then nothing is lit.
            if (!BaseFireBlock.canBePlacedAt(client.level, worldPos, face)) continue;

            Vec3 hitPos = Vec3.atCenterOf(neighborPos).relative(face, 0.5);
            double distSq = eyePos.distanceToSqr(hitPos);
            if (distSq > maxReachSq) continue;

            if (out.hit == null
                    || (survives && !out.stable)
                    || (survives == out.stable && distSq < out.distSq)) {
                out.hit = new BlockHitResult(hitPos, face, neighborPos, false);
                out.distSq = distSq;
                out.stable = survives;
            }
        }
    }

    /** True when this position is empty and sits inside a complete obsidian frame on either axis. */
    private static boolean isPortalSlot(net.minecraft.world.level.Level level, BlockPos pos) {
        BlockState here = level.getBlockState(pos);
        if (!here.canBeReplaced()) return false;

        boolean frameX = level.getBlockState(pos.east()).is(Blocks.OBSIDIAN)
                && level.getBlockState(pos.west()).is(Blocks.OBSIDIAN);
        boolean frameZ = level.getBlockState(pos.north()).is(Blocks.OBSIDIAN)
                && level.getBlockState(pos.south()).is(Blocks.OBSIDIAN);

        if (!frameX && !frameZ) return false;

        if (frameX && PortalShape.findEmptyPortalShape(level, pos, Direction.Axis.X).isPresent()) return true;
        if (frameZ && PortalShape.findEmptyPortalShape(level, pos, Direction.Axis.Z).isPresent()) return true;
        return false;
    }

    /** Puts out stray fire around the player. Nether portal blocks are a different block and stay untouched. */
    private void tryExtinguish(Minecraft client) {
        int radius = AutoIgniteConfig.extinguishRadius();
        BlockPos eye = BlockPos.containing(client.player.getEyePosition());
        double maxSq = MAX_REACH * MAX_REACH;

        for (BlockPos pos : BlockPos.betweenClosed(
                eye.offset(-radius, -radius, -radius),
                eye.offset(radius, radius, radius))) {
            BlockState state = client.level.getBlockState(pos);
            if (state.getBlock() != Blocks.FIRE && state.getBlock() != Blocks.SOUL_FIRE) {
                continue;
            }
            if (client.player.getEyePosition().distanceToSqr(Vec3.atCenterOf(pos)) > maxSq) {
                continue;
            }

            BlockPos target = pos.immutable();
            client.gameMode.destroyBlock(target);
            if (AutoIgniteConfig.swingHand()) {
                client.player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
            }
            debug("extinguished fire at {}", target);
            return;
        }
    }

    /** Switches to a food item and starts eating when hunger is low. */
    private void tryEat(Minecraft client) {
        if (client.player.isUsingItem()) {
            return;
        }
        if (client.player.getFoodData().getFoodLevel() >= AutoIgniteConfig.eatThreshold()) {
            return;
        }

        var inventory = client.player.getInventory();
        int previous = inventory.getSelectedSlot();

        for (int slot = 0; slot < 9; slot++) {
            var stack = inventory.getItem(slot);
            if (stack.isEmpty() || !stack.has(net.minecraft.core.component.DataComponents.FOOD)) {
                continue;
            }

            if (slot != previous) {
                inventory.setSelectedSlot(slot);
            }
            client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
            debug("started eating {} from slot {}", stack.getItem(), slot);
            return;
        }
    }

    /** Logs only when the message actually changes, so a stuck scan does not flood the log. */
    private void debug(String format, Object... args) {
        if (!AutoIgniteConfig.debugLog()) return;
        String msg = args.length == 0
                ? format
                : org.slf4j.helpers.MessageFormatter.arrayFormat(format, args).getMessage();
        if (msg.equals(lastDebug)) return;
        lastDebug = msg;
        LOGGER.info("[auto-ignite] {}", msg);
    }

    private static final class Candidate {
        private BlockHitResult hit;
        private double distSq = Double.MAX_VALUE;
        private boolean stable;
    }
}
