package com.blockdrones.client;

import com.blockdrones.DroneMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

final class DroneScreen extends AbstractContainerScreen<DroneMenu> {
    private static final Identifier CHEST = Identifier.withDefaultNamespace("textures/gui/container/generic_54.png");
    private Button power;

    DroneScreen(DroneMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 288, 150);
    }

    @Override
    protected void init() {
        super.init();
        power = addRenderableWidget(Button.builder(DroneScreens.action(menu.powered()), button -> {
            if (minecraft.gameMode != null) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, menu.powered() ? 0 : 1);
            }
        }).bounds(leftPos + 186, topPos + 118, 92, 22).build());
        power.setTooltip(Tooltip.create(Component.translatable("blockdrones.power_hint")));
    }

    @Override
    protected void containerTick() {
        power.setMessage(DroneScreens.action(menu.powered()));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
        super.extractBackground(g, mx, my, partialTick);
        g.blit(RenderPipelines.GUI_TEXTURED, CHEST, leftPos, topPos, 0, 0, 176, 53, 256, 256);
        g.blit(RenderPipelines.GUI_TEXTURED, CHEST, leftPos, topPos + 53, 0, 126, 176, 97, 256, 256);
        g.fill(leftPos + 176, topPos, leftPos + imageWidth, topPos + imageHeight, 0xff16222e);
        g.fill(leftPos + 176, topPos, leftPos + imageWidth, topPos + 2, 0xff52dbe9);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mx, int my) {
        super.extractLabels(g, mx, my);
        var owner = Component.translatable("blockdrones.owner");
        if (font.width(title) + font.width(owner) < 154) {
            g.text(font, owner, 168 - font.width(owner), titleLabelY, 0xff395469, false);
        }
        int x = 186;
        g.text(font, Component.translatable(menu.powered() ? "blockdrones.on" : "blockdrones.off"),
                x, 11, menu.powered() ? 0xff70ebcd : 0xffd2dce3, false);
        g.text(font, Component.translatable("blockdrones.health"), x, 31, 0xffa8bfce, false);
        g.text(font, menu.health() + " / " + menu.maxHealth() + " HP", x, 43, 0xffffffff, false);
        g.fill(x, 56, x + 92, 59, 0xff374a58);
        g.fill(x, 56, x + 92 * menu.health() / Math.max(1, menu.maxHealth()), 59, 0xff70ebcd);
        g.text(font, Component.translatable("blockdrones.fuel"), x, 69, 0xffa8bfce, false);
        g.text(font, DroneScreens.duration(menu.seconds()), x, 81, 0xffffffff, false);
        if (menu.needsFuel()) {
            g.text(font, Component.translatable("blockdrones.need_fuel"), x, 101, 0xffffc370, false);
        } else if (menu.powered()) {
            g.text(font, Component.translatable("blockdrones.fall"), x, 101, 0xffffc370, false);
        } else if (menu.seconds() == 0) {
            g.text(font, Component.translatable("blockdrones.fuel_hint"), x, 101, 0xffa8bfce, false);
        }
    }
}
