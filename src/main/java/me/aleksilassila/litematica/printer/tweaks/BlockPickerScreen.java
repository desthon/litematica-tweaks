package me.aleksilassila.litematica.printer.tweaks;

import fi.dy.masa.malilib.gui.GuiBase;
import fi.dy.masa.malilib.gui.button.ButtonGeneric;
import fi.dy.masa.malilib.render.GuiContext;
import fi.dy.masa.malilib.render.RenderUtils;
import me.aleksilassila.litematica.printer.I18n;
import me.aleksilassila.litematica.printer.utils.PinYinSearchUtils;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Search-and-pick screen for block ids. Left side is a live filtered candidate list
 * matching by English id, localized name and pinyin; right side holds the current picks.
 */
public class BlockPickerScreen extends GuiBase {
    private static final int ROW_HEIGHT = 12;
    private static final int LIST_TOP = 52;

    private final Set<String> selected = new LinkedHashSet<>();
    private final java.util.function.Consumer<List<String>> onDone;
    private boolean done;

    private EditBox search;
    private String query = "";
    private List<Block> filtered = List.of();
    private int leftScroll;
    private int rightScroll;

    private int leftX;
    private int leftWidth;
    private int rightX;
    private int rightWidth;
    private int listHeight;

    public BlockPickerScreen(List<String> initial, @Nullable java.util.function.Consumer<List<String>> onDone) {
        this.selected.addAll(initial);
        this.onDone = onDone;
    }

    @Override
    public void initGui() {
        super.initGui();

        this.leftX = 12;
        this.leftWidth = (this.width - 36) / 2;
        this.rightX = this.leftX + this.leftWidth + 12;
        this.rightWidth = this.width - this.rightX - 12;
        this.listHeight = this.height - LIST_TOP - 34;

        this.search = new EditBox(this.font, this.leftX, 30, this.leftWidth, 16,
                Component.literal(I18n.of("tweaks.picker.search").getName().getString()));
        this.search.setMaxLength(64);
        this.search.setValue(this.query);
        this.search.setResponder(text -> {
            this.query = text;
            this.leftScroll = 0;
            this.rebuild();
        });
        this.addWidget(this.search);
        this.setInitialFocus(this.search);

        this.rebuild();

        this.addButton(new ButtonGeneric(this.rightX, this.height - 28, this.rightWidth, 18,
                I18n.of("tweaks.picker.clear").getName().getString()), (b, mouseButton) -> {
            this.selected.clear();
            this.refresh();
        });
        this.addButton(new ButtonGeneric(this.width - 70, this.height - 28, 58, 18,
                I18n.of("tweaks.done").getName().getString()), (b, mouseButton) -> this.closeGui(true));
    }

    private void rebuild() {
        String needle = this.query.trim().toLowerCase(Locale.ROOT);
        List<Block> matches = new ArrayList<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            if (block.defaultBlockState().isAir()) {
                continue;
            }
            if (needle.isEmpty() || matches(block, needle)) {
                matches.add(block);
            }
        }
        this.filtered = matches;
    }

    private static boolean matches(Block block, String needle) {
        Identifier id = BuiltInRegistries.BLOCK.getKey(block);
        if (id.toString().toLowerCase(Locale.ROOT).contains(needle)) {
            return true;
        }
        String name = block.getName().getString();
        if (name.toLowerCase(Locale.ROOT).contains(needle)) {
            return true;
        }
        for (String pinyin : PinYinSearchUtils.getPinYin(name)) {
            if (pinyin.toLowerCase(Locale.ROOT).contains(needle)) {
                return true;
            }
        }
        return false;
    }

    private void refresh() {
        this.initGui();
    }

    @Override
    protected void drawContents(GuiContext ctx, int mouseX, int mouseY, float partialTicks) {
        RenderUtils.drawRect(ctx, this.leftX - 4, LIST_TOP - 4, this.leftWidth + 8, this.listHeight + 8, 0xFF14191C);
        RenderUtils.drawRect(ctx, this.rightX - 4, LIST_TOP - 4, this.rightWidth + 8, this.listHeight + 8, 0xFF14191C);

        this.drawString(ctx, I18n.of("tweaks.picker.candidates").getName().getString(),
                this.leftX, LIST_TOP - 14, 0xFFA0A0A0);
        this.drawString(ctx, I18n.of("tweaks.picker.selected").getName().getString(),
                this.rightX, LIST_TOP - 14, 0xFFA0A0A0);

        this.drawCandidates(ctx, mouseX, mouseY);
        this.drawSelected(ctx, mouseX, mouseY);
    }

    private void drawCandidates(GuiContext ctx, int mouseX, int mouseY) {
        int visible = this.listHeight / ROW_HEIGHT;
        int end = Math.min(this.filtered.size(), this.leftScroll + visible);
        for (int i = this.leftScroll; i < end; i++) {
            Block block = this.filtered.get(i);
            int y = LIST_TOP + (i - this.leftScroll) * ROW_HEIGHT;
            boolean hovered = this.inside(mouseX, mouseY, this.leftX, y, this.leftWidth, ROW_HEIGHT);
            if (hovered) {
                RenderUtils.drawRect(ctx, this.leftX, y, this.leftWidth, ROW_HEIGHT, 0x40FFFFFF);
            }
            String id = BuiltInRegistries.BLOCK.getKey(block).toString();
            int color = this.selected.contains(id) ? 0xFF66DD66 : 0xFFE0E0E0;
            this.drawString(ctx, this.label(block), this.leftX + 2, y + 2, color);
        }
        this.drawString(ctx, this.filtered.size() + " / " + BuiltInRegistries.BLOCK.size(),
                this.leftX, LIST_TOP + this.listHeight + 2, 0xFF808080);
    }

    private void drawSelected(GuiContext ctx, int mouseX, int mouseY) {
        List<String> picks = new ArrayList<>(this.selected);
        int visible = this.listHeight / ROW_HEIGHT;
        int end = Math.min(picks.size(), this.rightScroll + visible);
        for (int i = this.rightScroll; i < end; i++) {
            int y = LIST_TOP + (i - this.rightScroll) * ROW_HEIGHT;
            boolean hovered = this.inside(mouseX, mouseY, this.rightX, y, this.rightWidth, ROW_HEIGHT);
            if (hovered) {
                RenderUtils.drawRect(ctx, this.rightX, y, this.rightWidth, ROW_HEIGHT, 0x40FF6666);
            }
            this.drawString(ctx, picks.get(i), this.rightX + 2, y + 2, 0xFFE0E0E0);
        }
    }

    private String label(Block block) {
        String name = block.getName().getString();
        String id = BuiltInRegistries.BLOCK.getKey(block).toString();
        return name.equals(id) ? id : name + "  " + id;
    }

    private boolean inside(int mouseX, int mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    @Override
    public boolean onMouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int mouseX = (int) event.x();
        int mouseY = (int) event.y();

        if (this.inside(mouseX, mouseY, this.leftX, LIST_TOP, this.leftWidth, this.listHeight)) {
            int index = this.leftScroll + (mouseY - LIST_TOP) / ROW_HEIGHT;
            if (index >= 0 && index < this.filtered.size()) {
                String id = BuiltInRegistries.BLOCK.getKey(this.filtered.get(index)).toString();
                if (!this.selected.remove(id)) {
                    this.selected.add(id);
                }
                return true;
            }
        }

        if (this.inside(mouseX, mouseY, this.rightX, LIST_TOP, this.rightWidth, this.listHeight)) {
            int index = this.rightScroll + (mouseY - LIST_TOP) / ROW_HEIGHT;
            List<String> picks = new ArrayList<>(this.selected);
            if (index >= 0 && index < picks.size()) {
                this.selected.remove(picks.get(index));
                return true;
            }
        }

        return super.onMouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        int step = (int) Math.signum(vertical);
        int leftVisible = this.listHeight / ROW_HEIGHT;
        int rightVisible = leftVisible;

        if (mouseX < this.rightX) {
            this.leftScroll = clamp(this.leftScroll - step, 0, Math.max(0, this.filtered.size() - leftVisible));
        } else {
            this.rightScroll = clamp(this.rightScroll - step, 0, Math.max(0, this.selected.size() - rightVisible));
        }
        return true;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    @Override
    public void closeGui(boolean reopenParent) {
        if (!this.done && this.onDone != null) {
            this.done = true;
            this.onDone.accept(this.picked());
        }
        super.closeGui(reopenParent);
    }

    public List<String> picked() {
        return new ArrayList<>(this.selected);
    }
}
