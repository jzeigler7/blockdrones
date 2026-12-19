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
        int x = leftPos + DroneMenu.ARMOR_X;
        int y = topPos + DroneMenu.ARMOR_Y;
        g.fill(x - 1, y - 1, x + 17, y + 17, 0xff7292a8);
        g.fill(x, y, x + 16, y + 16, 0xff354b60);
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
        g.text(font, Component.translatable("blockdrones.health"), x, 26, 0xffa8bfce, false);
        g.text(font, menu.health() + " / " + menu.maxHealth() + " HP", x, 37, 0xffffffff, false);
        g.fill(x, 48, x + 92, 51, 0xff374a58);
        g.fill(x, 48, x + Math.round(92 * menu.health() / Math.max(1, menu.maxHealth())), 51, 0xff70ebcd);
        g.text(font, Component.translatable("blockdrones.fuel"), x, 59, 0xffa8bfce, false);
        var duration = DroneScreens.duration(menu.seconds());
        g.text(font, duration, x + 92 - font.width(duration), 59, 0xffffffff, false);
        var armor = menu.equippedArmor();
        var label = armor.isEmpty() ? Component.translatable("blockdrones.armor")
                : Component.translatable("blockdrones.protection", menu.protection());
        var wear = armor.isEmpty() ? Component.translatable("blockdrones.unequipped")
                : Component.literal((armor.getMaxDamage() - armor.getDamageValue()) + " / " + armor.getMaxDamage());
        g.text(font, label, x + 24, 74, 0xffa8bfce, false);
        g.text(font, wear, x + 24, 85, armor.isEmpty() ? 0xffa8bfce : 0xffffffff, false);
        if (menu.needsFuel()) {
            g.text(font, Component.translatable("blockdrones.need_fuel"), x, 101, 0xffffc370, false);
        } else if (menu.powered()) {
            g.text(font, Component.translatable("blockdrones.fall"), x, 101, 0xffffc370, false);
        } else if (menu.seconds() == 0) {
            g.text(font, Component.translatable("blockdrones.fuel_hint"), x, 101, 0xffa8bfce, false);
        }
    }
}
