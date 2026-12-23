package com.blockdrones.client;

import com.blockdrones.ActionBar;
import com.blockdrones.SquadAction;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

final class ActionConsole extends Screen {
    private EditBox code;
    private boolean unknown;

    ActionConsole() {
        super(Component.literal("Squad actions"));
    }

    @Override protected void init() {
        code = addRenderableWidget(new EditBox(font, 12, height - 32, 56, 20, getTitle()));
        code.setMaxLength(12);
        code.setResponder(value -> unknown = false);
        setInitialFocus(code);
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public boolean keyPressed(KeyEvent event) {
        if (event.key() != InputConstants.KEY_RETURN && event.key() != InputConstants.KEY_NUMPADENTER) {
            return super.keyPressed(event);
        }
        var action = SquadAction.parse(code.getValue());
        if (action == null) {
            code.setValue("");
            unknown = true;
        } else {
            ActionHud.send(action, ActionBar.BIND);
            onClose();
        }
        return true;
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
        super.extractRenderState(g, mx, my, partial);
        var selected = SquadAction.parse(code.getValue());
        int y = height - 45;
        for (var action : SquadAction.values()) {
            g.fill(9, y - 2, 184, y + 10, action == selected ? 0xff254353 : 0xd0101b25);
            g.text(font, action.name(), 14, y, action.color, false);
            g.text(font, action.title, 52, y, 0xffeffaff, false);
            y -= 12;
        }
        g.text(font, "SQUAD ACTIONS", 12, y - 1, 0xff7edddd, true);
        g.text(font, unknown ? "Unknown code" : selected == null ? "Enter to equip   Esc to cancel" : selected.hint,
                76, height - 26, unknown ? 0xffff8d83 : 0xffeffaff, true);
    }
}
