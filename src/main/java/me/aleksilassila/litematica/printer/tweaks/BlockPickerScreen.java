package me.aleksilassila.litematica.printer.tweaks;

import fi.dy.masa.malilib.gui.GuiBase;
import fi.dy.masa.malilib.gui.GuiTextFieldGeneric;
import fi.dy.masa.malilib.gui.button.ButtonGeneric;
import fi.dy.masa.malilib.gui.interfaces.ITextFieldListener;
import fi.dy.masa.malilib.render.GuiContext;
import fi.dy.masa.malilib.render.RenderUtils;
import me.aleksilassila.litematica.printer.I18n;
import me.aleksilassila.litematica.printer.utils.PinYinSearchUtils;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Search-and-pick screen for block ids. The search field is a malilib text field so the
 * base screen renders it and routes typed characters into it.
 */
public class BlockPickerScreen extends GuiBase {
    private static final int ROW_HEIGHT = 12;
    private static final int BUTTON_HEIGHT = 18;
    private static final int SEARCH_Y = 26;
    private static final int SEARCH_HEIGHT = 16;

    private final Set<String> selected = new LinkedHashSet<>();
    private final Consumer<List<String>> onDone;
    private boolean done;

    private String query = "";
    private List<Block> filtered = List.of();
    private int leftScroll;
    private int rightScroll;

    private int searchX;
    private int searchWidth;
    private int leftX;
    private int leftWidth;
    private int rightX;
    private int rightWidth;
    private int listY;
    private int listHeight;

    public BlockPickerScreen(List<String> initial, @Nullable Consumer<List<String>> onDone) {
        this.selected.addAll(initial);
        this.onDone = onDone;
    }

    @Override
    public void initGui() {
        super.initGui();

        this.searchX = 12;
        this.searchWidth = this.width - 24;
        this.listY = SEARCH_Y + SEARCH_HEIGHT + 20;
        this.listHeight = this.height - this.listY - 42;

        this.leftX = 12;
        this.leftWidth = (this.width - 36) / 2;
        this.rightX = this.leftX + this.leftWidth + 12;
        this.rightWidth = this.width - this.rightX - 12;

        GuiTextFieldGeneric search = new GuiTextFieldGeneric(this.searchX, SEARCH_Y,
                this.searchWidth, SEARCH_HEIGHT, this.font);
        search.setMaxLength(64);
        search.setValue(this.query);
        search.setHint(net.minecraft.network.chat.Component.literal(
                I18n.of("tweaks.picker.search").getName().getString()));
        this.addTextField(search, new ITextFieldListener<GuiTextFieldGeneric>() {
            @Override
            public boolean onTextChange(GuiTextFieldGeneric field) {
                BlockPickerScreen.this.query = field.getValue();
                BlockPickerScreen.this.rebuild();
                return true;
            }
        }).setFocused(true);

        int buttonY = this.height - 28;
        int confirmX = this.width - 12 - 60;
        int cancelX = confirmX - 4 - 60;
        int clearX = cancelX - 4 - 80;

        this.addButton(new ButtonGeneric(clearX, buttonY, 80, BUTTON_HEIGHT,
                I18n.of("tweaks.picker.clear").getName().getString()), (b, mouseButton) -> {
            this.selected.clear();
        });
        this.addButton(new ButtonGeneric(cancelX, buttonY, 60, BUTTON_HEIGHT,
                I18n.of("tweaks.picker.cancel").getName().getString()), (b, mouseButton) -> {
            this.done = true;
            this.closeGui(true);
        });
        this.addButton(new ButtonGeneric(confirmX, buttonY, 60, BUTTON_HEIGHT,
                I18n.of("tweaks.picker.confirm").getName().getString()), (b, mouseButton) -> this.confirm());

        this.rebuild();
    }

    private void confirm() {
        if (!this.done) {
            this.done = true;
            if (this.onDone != null) {
                this.onDone.accept(new ArrayList<>(this.selected));
            }
        }
        this.closeGui(true);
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
        this.leftScroll = 0;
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

    @Override
    protected void drawContents(GuiContext ctx, int mouseX, int mouseY, float partialTicks) {
        RenderUtils.drawRect(ctx, this.leftX - 4, this.listY - 4, this.leftWidth + 8, this.listHeight + 8, 0xFF14191C);
        RenderUtils.drawRect(ctx, this.rightX - 4, this.listY - 4, this.rightWidth + 8, this.listHeight + 8, 0xFF14191C);

        this.drawString(ctx, I18n.of("tweaks.picker.candidates").getName().getString(),
                this.leftX, this.listY - 13, 0xFFB0B0B0);
        this.drawString(ctx, I18n.of("tweaks.picker.selected").getName().getString(),
                this.rightX, this.listY - 13, 0xFFB0B0B0);

        this.drawCandidates(ctx, mouseX, mouseY);
        this.drawSelected(ctx, mouseX, mouseY);
    }

    private void drawCandidates(GuiContext ctx, int mouseX, int mouseY) {
        int visible = this.listHeight / ROW_HEIGHT;
        int end = Math.min(this.filtered.size(), this.leftScroll + visible);
        for (int i = this.leftScroll; i < end; i++) {
            Block block = this.filtered.get(i);
            int y = this.listY + (i - this.leftScroll) * ROW_HEIGHT;
            if (this.inside(mouseX, mouseY, this.leftX, y, this.leftWidth, ROW_HEIGHT)) {
                RenderUtils.drawRect(ctx, this.leftX, y, this.leftWidth, ROW_HEIGHT, 0x40FFFFFF);
            }
            String id = BuiltInRegistries.BLOCK.getKey(block).toString();
            int color = this.selected.contains(id) ? 0xFF66DD66 : 0xFFE0E0E0;
            this.drawString(ctx, this.label(block), this.leftX + 2, y + 2, color);
        }
        this.drawString(ctx, this.filtered.size() + " / " + BuiltInRegistries.BLOCK.size(),
                this.leftX, this.listY + this.listHeight + 2, 0xFF808080);
    }

    private void drawSelected(GuiContext ctx, int mouseX, int mouseY) {
        List<String> picks = new ArrayList<>(this.selected);
        int visible = this.listHeight / ROW_HEIGHT;
        int end = Math.min(picks.size(), this.rightScroll + visible);
        for (int i = this.rightScroll; i < end; i++) {
            int y = this.listY + (i - this.rightScroll) * ROW_HEIGHT;
            if (this.inside(mouseX, mouseY, this.rightX, y, this.rightWidth, ROW_HEIGHT)) {
                RenderUtils.drawRect(ctx, this.rightX, y, this.rightWidth, ROW_HEIGHT, 0x40FF6666);
            }
            this.drawString(ctx, picks.get(i), this.rightX + 2, y + 2, 0xFFE0E0E0);
        }
        if (picks.isEmpty()) {
            this.drawString(ctx, I18n.of("tweaks.picker.empty").getName().getString(),
                    this.rightX + 2, this.listY + 2, 0xFF606060);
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

        if (this.inside(mouseX, mouseY, this.leftX, this.listY, this.leftWidth, this.listHeight)) {
            int index = this.leftScroll + (mouseY - this.listY) / ROW_HEIGHT;
            if (index >= 0 && index < this.filtered.size()) {
                String id = BuiltInRegistries.BLOCK.getKey(this.filtered.get(index)).toString();
                if (!this.selected.remove(id)) {
                    this.selected.add(id);
                }
                return true;
            }
        }

        if (this.inside(mouseX, mouseY, this.rightX, this.listY, this.rightWidth, this.listHeight)) {
            int index = this.rightScroll + (mouseY - this.listY) / ROW_HEIGHT;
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
        int visible = this.listHeight / ROW_HEIGHT;
        if (mouseX < this.rightX) {
            this.leftScroll = clamp(this.leftScroll - step, 0, Math.max(0, this.filtered.size() - visible));
        } else {
            this.rightScroll = clamp(this.rightScroll - step, 0, Math.max(0, this.selected.size() - visible));
        }
        return true;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    public List<String> picked() {
        return new ArrayList<>(this.selected);
    }
}
