package com.blockdrones.client;

import com.blockdrones.DroneMenu;
import com.blockdrones.DroneModule;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

final class DroneScreen extends AbstractContainerScreen<DroneMenu> {
    private static final Identifier CHEST = Identifier.withDefaultNamespace("textures/gui/container/generic_54.png");
    private Button power;
    private Button mode;
    private Button page, directive, apply, policy;
    private boolean controls;
    private boolean showingRing;
    private final Button[] filters = new Button[5];
    private final EditBox[] values = new EditBox[3];

    private void send(int action) {
        if (action >= 0 && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, action);
    }

    private int settings() {
        try {
            return DroneMenu.settings(Integer.parseInt(values[0].getValue()), Integer.parseInt(values[1].getValue()),
                    Integer.parseInt(values[2].getValue()));
        } catch (NumberFormatException invalid) {
            return -1;
        }
    }

    private void openPage(boolean settings) {
        controls = settings;
        setFocused(null);
        hoveredSlot = null;
        page.setMessage(Component.translatable(settings ? "blockdrones.equipment" : "blockdrones.controls"));
        power.visible = mode.visible = !controls;
        policy.visible = controls;
        for (Button filter : filters) filter.visible = controls;
        positionRing();
        updateControls();
    }

    private void positionRing() {
        showingRing = controls || menu.ring() && !menu.automatic();
        for (int i = 0; i < values.length; i++) {
            var field = values[i];
            field.setX(leftPos + (controls ? 162 + 46 * i : 7 + 42 * i));
            field.setY(topPos + (controls ? 124 : 185));
            field.setVisible(showingRing);
            field.setValue(Integer.toString(menu.setting(i)));
        }
        apply.visible = showingRing;
        apply.setX(leftPos + (controls ? 162 : 135));
        apply.setY(topPos + (controls ? 146 : 184));
        apply.setWidth(controls ? 133 : 38);
    }

    private void updateControls() {
        mode.active = minecraft.player != null && minecraft.player.isCreative() && !menu.automatic();
        if (showingRing != (controls || menu.ring() && !menu.automatic())) positionRing();
        directive.setMessage(Component.translatable(menu.automatic() ? "blockdrones.disengage" : "blockdrones.engage"));
        policy.setMessage(Component.translatable(menu.retreat() ? "blockdrones.retreat" : "blockdrones.stand"));
        page.active = menu.getCarried().isEmpty();
        for (int i = 0; i < filters.length; i++) {
            filters[i].setMessage(Component.literal(menu.allowed(i) ? "✓ " : "– ")
                    .append(Component.translatable("blockdrones.mode." + (i + 1)))
                    .withColor(menu.allowed(i) ? 0x85ffca : 0xcecece));
        }
        int edited = settings();
        boolean saved = edited == DroneMenu.settings(menu.setting(0), menu.setting(1), menu.setting(2));
        apply.active = edited >= 0 && !saved;
        apply.setMessage(controls ? Component.translatable(edited < 0 ? "blockdrones.invalid"
                : saved ? "blockdrones.saved" : "blockdrones.apply")
                : Component.literal(edited < 0 ? "!" : saved ? "✓" : "Apply"));
    }

    DroneScreen(DroneMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 310, 232);
        inventoryLabelY = 55;
    }

    @Override
    protected void init() {
        super.init();
        power = addRenderableWidget(Button.builder(DroneScreens.action(menu.powered()), button -> {
            if (minecraft.gameMode != null) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, menu.powered() ? 0 : 1);
            }
        }).bounds(leftPos + 186, topPos + 169, 114, 20).build());
        power.setTooltip(Tooltip.create(Component.translatable("blockdrones.power_hint")));
        mode = addRenderableWidget(Button.builder(menu.mode(), button -> {
            if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 2);
        }).bounds(leftPos + 6, topPos + 154, 83, 20).build());
        mode.active = minecraft.player != null && minecraft.player.isCreative();
        mode.setTooltip(Tooltip.create(Component.translatable("blockdrones.mode_hint")));
        int x = leftPos + 162;
        page = addRenderableWidget(Button.builder(Component.empty(), b -> openPage(!controls))
                .bounds(leftPos + 160, topPos + 208, 142, 19).build());
        directive = addRenderableWidget(Button.builder(Component.empty(), b -> send(DroneMenu.DIRECTIVE))
                .bounds(leftPos + 8, topPos + 208, 142, 19).build());
        directive.setTooltip(Tooltip.create(Component.translatable("blockdrones.turret_hint")));
        policy = addRenderableWidget(Button.builder(Component.empty(), b -> send(DroneMenu.RETREAT))
                .bounds(x, topPos + 65, 133, 20).build());
        policy.setTooltip(Tooltip.create(Component.translatable("blockdrones.retreat_hint")));
        for (int i = 0; i < filters.length; i++) {
            int action = DroneMenu.MODE_FILTER + i;
            filters[i] = addRenderableWidget(Button.builder(Component.empty(), b -> send(action))
                    .bounds(leftPos + 13, topPos + 65 + i * 22, 125, 20).build());
        }
        for (int i = 0; i < values.length; i++) {
            values[i] = addRenderableWidget(new EditBox(font, x + (i == 0 ? 0 : 8 + 38 * i), topPos + 141,
                    i == 0 ? 40 : 36, 17, Component.translatable("blockdrones.setting." + i)));
            values[i].setMaxLength(i == 0 ? 5 : 3);
            values[i].setTooltip(Tooltip.create(Component.translatable("blockdrones.setting_hint." + i)));
        }
        apply = addRenderableWidget(Button.builder(Component.empty(), b -> send(settings()))
                .bounds(x, topPos + 161, 120, 19).build());
        openPage(controls);
    }

    @Override
    protected void containerTick() {
        power.setMessage(DroneScreens.action(menu.powered()));
        mode.setMessage(menu.mode());
        updateControls();
        if (mode.active && !controls) DroneScreens.select(menu);
    }

    @Override
    protected void extractSlots(GuiGraphicsExtractor g, int mx, int my) {
        if (!controls) super.extractSlots(g, mx, my);
    }

    @Override
    protected boolean isHovering(int x, int y, int width, int height, double mx, double my) {
        return !controls && super.isHovering(x, y, width, height, mx, my);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
        super.extractBackground(g, mx, my, partialTick);
        if (controls) {
            g.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xff12202d);
            g.fill(leftPos, topPos, leftPos + imageWidth, topPos + 3, 0xffffa04e);
            g.fill(leftPos + 7, topPos + 42, leftPos + 144, topPos + 177, 0xff203749);
            g.fill(leftPos + 155, topPos + 42, leftPos + 302, topPos + 177, 0xff203749);
            return;
        }
        g.blit(RenderPipelines.GUI_TEXTURED, CHEST, leftPos, topPos, 0, 0, 176, 53, 256, 256);
        g.blit(RenderPipelines.GUI_TEXTURED, CHEST, leftPos, topPos + 53, 0, 126, 176, 97, 256, 256);
        g.fill(leftPos + 176, topPos, leftPos + imageWidth, topPos + imageHeight, 0xff16222e);
        g.fill(leftPos, topPos + 150, leftPos + 176, topPos + imageHeight, 0xff16222e);
        g.fill(leftPos + 176, topPos, leftPos + imageWidth, topPos + 2, 0xff52dbe9);
        int x = leftPos + DroneMenu.ARMOR_X;
        int y = topPos + DroneMenu.ARMOR_Y;
        for (int i = 0; i < 4; i++, y += 24) {
            g.fill(x - 1, y - 1, x + 17, y + 17, 0xff7292a8);
            g.fill(x, y, x + 16, y + 16, 0xff354b60);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mx, int my) {
        if (controls) {
            g.text(font, "TURRET", 12, 11, 0xffffad58, false);
            g.text(font, menu.directive(), 162, 11, 0xffffffff, false);
            g.text(font, Component.translatable("blockdrones.range"), 12, 26, 0xffabc6d6, false);
            g.text(font, Component.translatable("blockdrones.allowed"), 14, 50, 0xff70ebcd, false);
            g.text(font, Component.translatable("blockdrones.policy"), 162, 50, 0xff70ebcd, false);
            g.text(font, Component.translatable("blockdrones.ring_settings"), 162, 95, 0xffffad58, false);
            g.text(font, Component.translatable("blockdrones.supply"), 12, 188, 0xffabc6d6, false);
            for (int i = 0; i < 3; i++) g.text(font, Component.translatable("blockdrones.setting." + i),
                    162 + 46 * i, 112, 0xffffffff, false);
            return;
        }
        super.extractLabels(g, mx, my);
        var owner = Component.translatable("blockdrones.owner");
        if (font.width(title) + font.width(owner) < 154) {
            g.text(font, owner, 168 - font.width(owner), titleLabelY, 0xff395469, false);
        }
        if (menu.automatic()) g.text(font, "TURRET", 99, 160, 0xffffad58, false);
        if (mode.active) {
            g.text(font, Component.translatable(menu.rapid() ? "blockdrones.hold" : "blockdrones.test",
                            DroneScreens.TRIGGER.getTranslatedKeyMessage()),
                    95, 160, 0xff70ebcd, false);
        }
        if (showingRing) {
            for (int i = 0; i < 3; i++) g.text(font, Component.translatable("blockdrones.setting." + i),
                    8 + 42 * i, 175, 0xff70ebcd, false);
            g.text(font, menu.readiness(), 185, 194, 0xffffc370, false);
        } else {
            g.text(font, menu.automatic() ? menu.directive() : menu.readiness(), 8, 176, 0xffffffff, false);
            g.text(font, menu.timing(), 8, 186, 0xffb2cfdf, false);
            g.text(font, Component.translatable("blockdrones.last", menu.last()), 8, 196, 0xffffc370, false);
            if (!menu.automatic()) g.text(font, menu.directive(), 185, 194, 0xff70ebcd, false);
        }
        int x = 186;
        g.text(font, Component.translatable(menu.powered() ? "blockdrones.on" : "blockdrones.off"),
                x, 11, menu.powered() ? 0xff70ebcd : 0xffd2dce3, false);
        g.text(font, menu.health() + " / " + menu.maxHealth() + " HP", x, 24, 0xffffffff, false);
        g.fill(x, 35, x + 113, 38, 0xff374a58);
        g.fill(x, 35, x + Math.round(113 * menu.health() / Math.max(1, menu.maxHealth())), 38, 0xff70ebcd);
        g.text(font, Component.translatable("blockdrones.fuel"), x, 45, 0xffa8bfce, false);
        var duration = DroneScreens.duration(menu.seconds());
        g.text(font, duration, x + 113 - font.width(duration), 45, 0xffffffff, false);
        var armor = menu.equippedArmor();
        var label = armor.isEmpty() ? Component.translatable("blockdrones.armor")
                : Component.translatable("blockdrones.protection", menu.protection());
        var wear = armor.isEmpty() ? Component.translatable("blockdrones.unequipped")
                : Component.literal((armor.getMaxDamage() - armor.getDamageValue()) + " / " + armor.getMaxDamage());
        g.text(font, label, x + 24, 59, 0xffa8bfce, false);
        g.text(font, wear, x + 24, 70, armor.isEmpty() ? 0xffa8bfce : 0xffffffff, false);
        for (var family : DroneModule.Family.values()) {
            var stack = menu.module(family);
            int y = DroneMenu.moduleY(family);
            g.text(font, Component.translatable("blockdrones.family." + family.ordinal()), x + 24, y - 2,
                    family == DroneModule.Family.COMBAT ? 0xffffad58 : 0xff81ed97, false);
            g.text(font, stack.isEmpty() ? Component.translatable("blockdrones.unequipped")
                    : Component.literal(DroneModule.durability(stack)), x + 24, y + 9, 0xffffffff, false);
        }
        if (menu.needsFuel()) {
            g.text(font, Component.translatable("blockdrones.need_fuel"), x, 155, 0xffffc370, false);
        } else if (menu.powered()) {
            g.text(font, Component.translatable("blockdrones.fall"), x, 155, 0xffffc370, false);
        } else if (menu.seconds() == 0) {
            g.text(font, Component.translatable("blockdrones.fuel_hint"), x, 155, 0xffa8bfce, false);
        }
    }
}
