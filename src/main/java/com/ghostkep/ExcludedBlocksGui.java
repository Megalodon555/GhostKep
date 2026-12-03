package com.ghostkep;

import net.minecraft.block.Block;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class ExcludedBlocksGui extends GuiScreen {
    private static final int COLUMNS = 9;
    private static final int CELL_SIZE = 22;
    private final GuiScreen parent;
    private final List<Block> allBlocks = new ArrayList<Block>();
    private final List<Block> filteredBlocks = new ArrayList<Block>();
    private GuiTextField search;
    private int page;
    private int rows;
    private int left;
    private int top;

    public ExcludedBlocksGui(GuiScreen parent) {
        this.parent = parent;
        for (Object value : Block.blockRegistry) {
            Block block = (Block) value;
            if (block != Blocks.air) {
                allBlocks.add(block);
            }
        }
        Collections.sort(allBlocks, new Comparator<Block>() {
            @Override
            public int compare(Block a, Block b) {
                return Block.blockRegistry.getNameForObject(a).toString().compareTo(
                    Block.blockRegistry.getNameForObject(b).toString());
            }
        });
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        rows = Math.max(1, Math.min(7, (height - 110) / CELL_SIZE));
        left = (width - COLUMNS * CELL_SIZE) / 2;
        top = 52;
        search = new GuiTextField(0, fontRendererObj, left, 28, COLUMNS * CELL_SIZE, 18);
        search.setMaxStringLength(100);
        buttonList.clear();
        int bottom = top + rows * CELL_SIZE + 8;
        buttonList.add(new GuiButton(0, left, bottom, 60, 20, "< Prev"));
        buttonList.add(new GuiButton(1, left + 69, bottom, 60, 20, "Next >"));
        buttonList.add(new GuiButton(2, left + 138, bottom, 60, 20, "Done"));
        updateFilter();
    }

    private void updateFilter() {
        String query = search.getText().toLowerCase(Locale.ROOT);
        filteredBlocks.clear();
        for (Block block : allBlocks) {
            String name = Block.blockRegistry.getNameForObject(block).toString();
            if (name.toLowerCase(Locale.ROOT).contains(query)
                || block.getLocalizedName().toLowerCase(Locale.ROOT).contains(query)) {
                filteredBlocks.add(block);
            }
        }
        page = 0;
        updateButtons();
    }

    private int pageCount() {
        return Math.max(1, (filteredBlocks.size() + rows * COLUMNS - 1) / (rows * COLUMNS));
    }

    private void updateButtons() {
        buttonList.get(0).enabled = page > 0;
        buttonList.get(1).enabled = page + 1 < pageCount();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawCenteredString(fontRendererObj, "Excluded blocks (click to toggle)", width / 2, 8, 0xFFFFFF);
        search.drawTextBox();
        Block hovered = null;
        for (int i = 0; i < rows * COLUMNS; i++) {
            int index = page * rows * COLUMNS + i;
            if (index >= filteredBlocks.size()) {
                break;
            }
            Block block = filteredBlocks.get(index);
            int x = left + i % COLUMNS * CELL_SIZE;
            int y = top + i / COLUMNS * CELL_SIZE;
            boolean selected = GhostkepMod.isBlockExcluded(block);
            drawRect(x, y, x + 20, y + 20, selected ? 0xFFB64C4C : 0xFF555555);
            drawRect(x + 1, y + 1, x + 19, y + 19, selected ? 0xFF693333 : 0xFF252525);
            Item item = Item.getItemFromBlock(block);
            if (item != null) {
                RenderHelper.enableGUIStandardItemLighting();
                itemRender.renderItemAndEffectIntoGUI(new ItemStack(item), x + 2, y + 2);
                RenderHelper.disableStandardItemLighting();
            } else {
                drawCenteredString(fontRendererObj, "?", x + 10, y + 6, 0xFFFFFF);
            }
            if (mouseX >= x && mouseX < x + 20 && mouseY >= y && mouseY < y + 20) {
                hovered = block;
            }
        }
        int bottom = top + rows * CELL_SIZE + 8;
        drawCenteredString(fontRendererObj, "Page " + (page + 1) + "/" + pageCount(), width / 2, bottom + 24, 0xBBBBBB);
        super.drawScreen(mouseX, mouseY, partialTicks);
        if (hovered != null) {
            List<String> tooltip = new ArrayList<String>();
            tooltip.add(hovered.getLocalizedName());
            tooltip.add(Block.blockRegistry.getNameForObject(hovered).toString());
            tooltip.add(GhostkepMod.isBlockExcluded(hovered) ? "Excluded - click to allow" : "Allowed - click to exclude");
            drawHoveringText(tooltip, mouseX, mouseY);
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == 0 && page > 0) {
            page--;
        } else if (button.id == 1 && page + 1 < pageCount()) {
            page++;
        } else if (button.id == 2) {
            mc.displayGuiScreen(parent);
            return;
        }
        updateButtons();
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        search.mouseClicked(mouseX, mouseY, mouseButton);
        if (mouseButton != 0 || mouseX < left || mouseX >= left + COLUMNS * CELL_SIZE
            || mouseY < top || mouseY >= top + rows * CELL_SIZE) {
            return;
        }
        int col = (mouseX - left) / CELL_SIZE;
        int row = (mouseY - top) / CELL_SIZE;
        if ((mouseX - left) % CELL_SIZE >= 20 || (mouseY - top) % CELL_SIZE >= 20) {
            return;
        }
        int index = page * rows * COLUMNS + row * COLUMNS + col;
        if (index < filteredBlocks.size()) {
            GhostkepMod.toggleExcludedBlock(filteredBlocks.get(index));
            mc.getSoundHandler().playSound(net.minecraft.client.audio.PositionedSoundRecord.create(
                new net.minecraft.util.ResourceLocation("gui.button.press"), 1.0F));
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(parent);
        } else if (search.textboxKeyTyped(typedChar, keyCode)) {
            updateFilter();
        } else {
            super.keyTyped(typedChar, keyCode);
        }
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel > 0 && page > 0) {
            page--;
        } else if (wheel < 0 && page + 1 < pageCount()) {
            page++;
        }
        updateButtons();
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
