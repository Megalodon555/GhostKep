package com.ghostkep;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

import java.io.IOException;

public class GhostkepGui extends GuiScreen {
    private static final int PANEL_WIDTH = 370;
    private static final int PANEL_HEIGHT = 398;
    private static final int[] COLORS = {
        0xFF5C5C, 0x55AAFF, 0x66DD88, 0xFFD34E, 0xD46BFF, 0xFFFFFF
    };

    private int left;
    private int top;
    private boolean listeningForBind;
    private int listeningTarget;
    private boolean draggingSlider;
    private String hoveredDescription;
    private float scale;
    private int scaledWidth;

    @Override
    public void initGui() {
        scale = Math.min(1.0F, Math.min((width - 8.0F) / PANEL_WIDTH, (height - 8.0F) / PANEL_HEIGHT));
        scaledWidth = (int) (width / scale);
        left = (scaledWidth - PANEL_WIDTH) / 2;
        top = (int) ((height / scale - PANEL_HEIGHT) / 2);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        mouseX = (int) (mouseX / scale);
        mouseY = (int) (mouseY / scale);
        GL11.glPushMatrix();
        GL11.glScalef(scale, scale, 1.0F);
        drawRect(left, top, left + PANEL_WIDTH, top + PANEL_HEIGHT, 0xEE151922);
        drawRect(left, top, left + PANEL_WIDTH, top + 2, 0xFF55AAFF);
        drawCenteredString(fontRendererObj, "GHOSTKEP  /  SETTINGS", scaledWidth / 2, top + 13, 0xFFFFFFFF);
        drawCenteredString(fontRendererObj, "Tracked ghostblocks: " + GhostkepMod.getGhostBlockCount(),
            scaledWidth / 2, top + 31, 0xFF9BA8BA);

        hoveredDescription = null;
        drawToggleRow(mouseX, mouseY, 48, "ESP Ghostblocks", GhostkepMod.espEnabled,
            "Show every block position removed with the ghost block key.");
        drawChoiceRow(mouseX, mouseY, 75, "ESP style", GhostkepMod.fullMode ? "Full" : "Outline",
            "Choose a wire outline or a translucent filled block.");
        drawToggleRow(mouseX, mouseY, 102, "See through walls", GhostkepMod.seeThrough,
            "Render ESP markers even when another block is in front.");
        drawColorRow(mouseX, mouseY, 129, "Outline color", GhostkepMod.outlineColor,
            "Change the outline ESP color.");
        drawColorRow(mouseX, mouseY, 156, "Full color", GhostkepMod.fillColor,
            "Change the translucent fill color.");
        drawToggleRow(mouseX, mouseY, 188, "AutoClear", GhostkepMod.autoClearEnabled,
            "Restore ghostblocks beyond the selected distance.");
        drawSlider(mouseX, mouseY, 215);
        drawButtonRow(mouseX, mouseY, 246, "Clear ghostblocks",
            "Restore all ghostblocks.", 0);
        drawButtonRow(mouseX, mouseY, 273, bindLabel("Clear bind", GhostkepMod.clearKey),
            "Set a key that restores all ghostblocks.", 1);
        drawButtonRow(mouseX, mouseY, 300, bindLabel("ESP bind", GhostkepMod.espKey),
            "Set a key to toggle ghostblock ESP.", 2);
        drawButtonRow(mouseX, mouseY, 327, bindLabel("AutoClear bind", GhostkepMod.autoClearKey),
            "Set a key to toggle AutoClear.", 3);
        drawButtonRow(mouseX, mouseY, 353, "Excluded blocks...",
            "Choose blocks that cannot become ghostblocks.", 4);

        if (listeningForBind) {
            hoveredDescription = "Press a key to bind, or Escape to remove the bind.";
        }
        String footer = hoveredDescription == null ? "ESC  Close menu" : hoveredDescription;
        drawCenteredString(fontRendererObj, footer, scaledWidth / 2, top + 382, 0xFFB7C7DA);
        super.drawScreen(mouseX, mouseY, partialTicks);
        GL11.glPopMatrix();
    }

    private void drawToggleRow(int mouseX, int mouseY, int rowY, String label, boolean enabled, String description) {
        drawString(fontRendererObj, label, left + 18, top + rowY + 6, 0xFFE2E8F0);
        int x = left + PANEL_WIDTH - 112;
        drawButton(x, top + rowY, 94, 21, enabled ? "ON" : "OFF",
            enabled ? 0xFF28694D : 0xFF4B5260, mouseX, mouseY);
        if (inside(mouseX, mouseY, x, top + rowY, 94, 21)) {
            hoveredDescription = description;
        }
    }

    private void drawChoiceRow(int mouseX, int mouseY, int rowY, String label, String value, String description) {
        drawString(fontRendererObj, label, left + 18, top + rowY + 6, 0xFFE2E8F0);
        int x = left + PANEL_WIDTH - 112;
        drawButton(x, top + rowY, 94, 21, value,
            0xFF344A63, mouseX, mouseY);
        if (inside(mouseX, mouseY, x, top + rowY, 94, 21)) {
            hoveredDescription = description;
        }
    }

    private void drawColorRow(int mouseX, int mouseY, int rowY, String label, int color, String description) {
        drawString(fontRendererObj, label, left + 18, top + rowY + 6, 0xFFE2E8F0);
        int x = left + PANEL_WIDTH - 112;
        drawButton(x, top + rowY, 94, 21, "Change", 0xFF344A63, mouseX, mouseY);
        drawRect(x + 73, top + rowY + 5, x + 89, top + rowY + 16, 0xFF000000);
        drawRect(x + 74, top + rowY + 6, x + 88, top + rowY + 15, 0xFF000000 | color);
        if (inside(mouseX, mouseY, x, top + rowY, 94, 21)) {
            hoveredDescription = description;
        }
    }

    private void drawSlider(int mouseX, int mouseY, int rowY) {
        drawString(fontRendererObj, "AutoClear distance", left + 18, top + rowY + 3, 0xFFE2E8F0);
        drawString(fontRendererObj, GhostkepMod.autoClearDistance + " blocks",
            left + PANEL_WIDTH - 78, top + rowY + 3, 0xFFB7C7DA);
        int x = left + 18;
        int y = top + rowY + 16;
        int sliderWidth = PANEL_WIDTH - 36;
        drawRect(x, y, x + sliderWidth, y + 4, 0xFF3B4656);
        int knobX = x + (GhostkepMod.autoClearDistance - 5) * sliderWidth / 123;
        drawRect(knobX - 3, y - 3, knobX + 4, y + 7, 0xFF55AAFF);
        if (inside(mouseX, mouseY, x, y - 5, sliderWidth, 14)) {
            hoveredDescription = "Restore blocks farther away than this distance (5-128 blocks).";
        }
    }

    private void drawButtonRow(int mouseX, int mouseY, int rowY, String label, String description, int action) {
        int x = left + 18;
        int buttonWidth = PANEL_WIDTH - 36;
        int y = top + rowY;
        int color = action == 0 ? 0xFF75444A : 0xFF344A63;
        drawButton(x, y, buttonWidth, 21, label, color, mouseX, mouseY);
        if (inside(mouseX, mouseY, x, y, buttonWidth, 21)) {
            hoveredDescription = description;
        }
    }

    private void drawButton(int x, int y, int buttonWidth, int buttonHeight, String label, int color, int mouseX, int mouseY) {
        boolean hovered = inside(mouseX, mouseY, x, y, buttonWidth, buttonHeight);
        int fill = hovered ? lighten(color) : color;
        drawRect(x, y, x + buttonWidth, y + buttonHeight, 0xFF0B0E13);
        drawRect(x + 1, y + 1, x + buttonWidth - 1, y + buttonHeight - 1, fill);
        drawCenteredString(fontRendererObj, label, x + buttonWidth / 2, y + 6, 0xFFFFFFFF);
    }

    private String bindLabel(String name, int keyCode) {
        String key = keyCode <= 0 ? "None" : Keyboard.getKeyName(keyCode);
        if (listeningForBind && listeningTarget == bindTargetFor(name)) {
            key = "...";
        }
        return name + ": " + key;
    }

    private int bindTargetFor(String label) {
        if (label.startsWith("Clear")) return 1;
        if (label.startsWith("ESP")) return 2;
        return 3;
    }

    private int lighten(int color) {
        int red = Math.min(255, ((color >> 16) & 255) + 22);
        int green = Math.min(255, ((color >> 8) & 255) + 22);
        int blue = Math.min(255, (color & 255) + 22);
        return 0xFF000000 | (red << 16) | (green << 8) | blue;
    }

    private boolean inside(int mouseX, int mouseY, int x, int y, int boxWidth, int boxHeight) {
        return mouseX >= x && mouseX < x + boxWidth && mouseY >= y && mouseY < y + boxHeight;
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        mouseX = (int) (mouseX / scale);
        mouseY = (int) (mouseY / scale);
        if (mouseButton != 0 || listeningForBind) {
            return;
        }

        int rightX = left + PANEL_WIDTH - 112;
        if (inside(mouseX, mouseY, rightX, top + 48, 94, 21)) {
            playClick();
            GhostkepMod.espEnabled = !GhostkepMod.espEnabled;
        } else if (inside(mouseX, mouseY, rightX, top + 75, 94, 21)) {
            playClick();
            GhostkepMod.fullMode = !GhostkepMod.fullMode;
        } else if (inside(mouseX, mouseY, rightX, top + 102, 94, 21)) {
            playClick();
            GhostkepMod.seeThrough = !GhostkepMod.seeThrough;
        } else if (inside(mouseX, mouseY, rightX, top + 129, 94, 21)) {
            playClick();
            GhostkepMod.outlineColor = nextColor(GhostkepMod.outlineColor);
        } else if (inside(mouseX, mouseY, rightX, top + 156, 94, 21)) {
            playClick();
            GhostkepMod.fillColor = nextColor(GhostkepMod.fillColor);
        } else if (inside(mouseX, mouseY, rightX, top + 188, 94, 21)) {
            playClick();
            GhostkepMod.autoClearEnabled = !GhostkepMod.autoClearEnabled;
        } else if (inside(mouseX, mouseY, left + 18, top + 226, PANEL_WIDTH - 36, 14)) {
            playClick();
            draggingSlider = true;
            updateSlider(mouseX);
        } else if (inside(mouseX, mouseY, left + 18, top + 246, PANEL_WIDTH - 36, 21)) {
            playClick();
            GhostkepMod.clearGhostBlocks();
        } else if (inside(mouseX, mouseY, left + 18, top + 273, PANEL_WIDTH - 36, 21)) {
            playClick();
            beginBind(1);
        } else if (inside(mouseX, mouseY, left + 18, top + 300, PANEL_WIDTH - 36, 21)) {
            playClick();
            beginBind(2);
        } else if (inside(mouseX, mouseY, left + 18, top + 327, PANEL_WIDTH - 36, 21)) {
            playClick();
            beginBind(3);
        } else if (inside(mouseX, mouseY, left + 18, top + 353, PANEL_WIDTH - 36, 21)) {
            playClick();
            mc.displayGuiScreen(new ExcludedBlocksGui(this));
        }
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        if (draggingSlider && clickedMouseButton == 0) {
            updateSlider((int) (mouseX / scale));
        }
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        super.mouseReleased(mouseX, mouseY, state);
        if (state == 0) {
            draggingSlider = false;
        }
    }

    private void updateSlider(int mouseX) {
        int x = left + 18;
        int sliderWidth = PANEL_WIDTH - 36;
        float progress = Math.max(0.0F, Math.min(1.0F, (mouseX - x) / (float) sliderWidth));
        GhostkepMod.autoClearDistance = 5 + Math.round(progress * 123);
    }

    private void beginBind(int target) {
        listeningForBind = true;
        listeningTarget = target;
    }

    private int nextColor(int current) {
        for (int i = 0; i < COLORS.length; i++) {
            if (COLORS[i] == current) {
                return COLORS[(i + 1) % COLORS.length];
            }
        }
        return COLORS[0];
    }

    private void playClick() {
        Minecraft.getMinecraft().getSoundHandler().playSound(
            PositionedSoundRecord.create(new ResourceLocation("gui.button.press"), 1.0F)
        );
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (listeningForBind) {
            if (keyCode == Keyboard.KEY_ESCAPE) {
                keyCode = Keyboard.KEY_NONE;
            }
            if (listeningTarget == 1) GhostkepMod.clearKey = keyCode;
            if (listeningTarget == 2) GhostkepMod.espKey = keyCode;
            if (listeningTarget == 3) GhostkepMod.autoClearKey = keyCode;
            listeningForBind = false;
            playClick();
            return;
        }
        if (keyCode == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(null);
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
