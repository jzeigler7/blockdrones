package com.blockdrones.client;

import com.blockdrones.DroneMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

final class DroneScreen extends AbstractContainerScreen<DroneMenu> {
    private static final Identifier CHEST = Identifier.withDefaultNamespace("textures/gui/container/generic_54.png");
    private static final Identifier HEART = Identifier.withDefaultNamespace("hud/heart/full");
    private static final Identifier HALF = Identifier.withDefaultNamespace("hud/heart/half");
    private static final Identifier EMPTY = Identifier.withDefaultNamespace("hud/heart/container");
    private static final int TEXT = 0xffe8f0f4;
    private static final int ACCENT = 0xff75e6d2;
    private Button power, directive, none, turret, page, mode, apply, policy;
    private boolean controls, expanded, turretPage;
    private final Button[] filters = new Button[5];
    private final EditBox[] values = new EditBox[3];

    DroneScreen(DroneMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 286, 178);
        inventoryLabelY = 55;
    }

    private void send(int action) {
        if (action >= 0 && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, action);
    }

    private Button button(Component label, int x, int y, int w, Button.OnPress action) {
        return addRenderableWidget(Button.builder(label, action).bounds(leftPos + x, topPos + y, w, 20).build());
    }

    @Override
    protected void init() {
        super.init();
        // Leave room for the chest rows above the original cargo without
        // shifting inventory targets under the cursor during a click.
        topPos = Math.max(36, topPos);
        power = addRenderableWidget(new Button(Button.builder(Component.translatable("blockdrones.power"),
                b -> send(menu.powered() ? 0 : 1)).bounds(leftPos + 257, topPos + 10, 16, 16)) {
            @Override
            protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float partial) {
                int color = menu.powered() ? 0xff99eaff : 0xffff6666;
                int left = getX(), top = getY(), right = left + getWidth(), bottom = top + getHeight();
                g.fill(left - 2, top - 2, right + 2, bottom + 2, color & 0x22ffffff);
                g.fill(left, top, right, bottom, isHoveredOrFocused() ? TEXT : color);
                g.fill(left + 1, top + 1, right - 1, bottom - 1, 0xff0c1720);
                g.fill(left + 2, top + 2, right - 2, bottom - 2, color & 0x30ffffff);
                int x = left + getWidth() / 2, y = top + getHeight() / 2;
                g.fill(x - 1, y - 5, x + 1, y + 1, color);
                for (int side = -1; side <= 1; side += 2) {
                    int edge = x + side * 4;
                    g.fill(edge - 1, y - 2, edge + 1, y + 3, color);
                    edge -= side;
                    g.fill(edge - 1, y - 3, edge + 1, y - 2, color);
                    g.fill(edge - 1, y + 3, edge + 1, y + 4, color);
                }
                g.fill(x - 2, y + 3, x + 2, y + 5, color);
            }
        });
        power.setTooltip(Tooltip.create(Component.translatable("blockdrones.power_hint")));
        directive = button(Component.empty(), 7, 151, 162, b -> expand(!expanded));
        none = button(Component.translatable("blockdrones.turret.0"), 7, 171, 162, b -> choose(DroneMenu.CLEAR_DIRECTIVE));
        turret = button(Component.translatable("blockdrones.turret"), 7, 187, 162, b -> choose(DroneMenu.ASSIGN_TURRET));
        none.setHeight(16);
        turret.setHeight(16);
        turret.setTooltip(Tooltip.create(Component.translatable("blockdrones.turret_hint")));
        page = button(Component.empty(), 177, 151, 102, b -> openPage(!controls));
        policy = button(Component.empty(), 143, 43, 132, b -> send(DroneMenu.RETREAT));
        policy.setTooltip(Tooltip.create(Component.translatable("blockdrones.retreat_hint")));
        mode = button(menu.mode(), 11, 43, 120, b -> send(2));
        mode.setTooltip(Tooltip.create(Component.translatable("blockdrones.mode_hint")));
        for (int i = 0; i < filters.length; i++) {
            int action = DroneMenu.MODE_FILTER + i;
            filters[i] = button(Component.empty(), 11, 43 + i * 22, 120, b -> send(action));
        }
        for (int i = 0; i < values.length; i++) {
            values[i] = addRenderableWidget(new EditBox(font, leftPos + 143 + i * 46, topPos + 100,
                    40, 17, Component.translatable("blockdrones.setting." + i)));
            values[i].setMaxLength(i == 0 ? 5 : 3);
            values[i].setTooltip(Tooltip.create(Component.translatable("blockdrones.setting_hint." + i)));
        }
        apply = button(Component.empty(), 143, 123, 132, b -> send(settings()));
        openPage(controls);
    }

    private void expand(boolean show) {
        expanded = show;
        none.visible = turret.visible = show;
        hoveredSlot = null;
        if (!show) setFocused(null);
    }

    private void choose(int action) {
        expand(false);
        send(action);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (expanded && !directive.isMouseOver(event.x(), event.y()) && !none.isMouseOver(event.x(), event.y())
                && !turret.isMouseOver(event.x(), event.y())) {
            expand(false);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (expanded && event.isEscape()) {
            expand(false);
            return true;
        }
        return super.keyPressed(event);
    }

    private void openPage(boolean settings) {
        expand(false);
        controls = settings;
        turretPage = menu.turretSelected();
        power.visible = directive.visible = !controls;
        mode.visible = controls && !turretPage;
        policy.visible = controls && turretPage;
        for (Button filter : filters) filter.visible = policy.visible;
        for (int i = 0; i < values.length; i++) {
            values[i].setY(topPos + (turretPage ? 100 : 57));
            values[i].setVisible(controls);
            values[i].setValue(Integer.toString(menu.setting(i)));
        }
        apply.setY(topPos + (turretPage ? 123 : 80));
        apply.visible = controls;
        updateControls();
    }

    private int settings() {
        try {
            return DroneMenu.settings(Integer.parseInt(values[0].getValue()), Integer.parseInt(values[1].getValue()),
                    Integer.parseInt(values[2].getValue()));
        } catch (NumberFormatException invalid) {
            return -1;
        }
    }

    private void updateControls() {
        boolean creative = minecraft.player != null && minecraft.player.isCreative();
        boolean selected = menu.turretSelected();
        var name = Component.translatable(selected ? "blockdrones.turret" : "blockdrones.turret.0");
        boolean failed = selected && !menu.automatic();
        directive.setMessage(failed ? menu.directive().copy().withColor(0xffbf66) : name);
        directive.active = menu.getCarried().isEmpty();
        page.active = directive.active && !expanded;
        page.visible = controls || selected || creative;
        page.setMessage(controls ? Component.translatable("blockdrones.equipment")
                : selected ? Component.translatable("blockdrones.controls", name)
                : Component.translatable("blockdrones.manual"));
        if (!controls) return;
        mode.active = creative && !menu.automatic();
        mode.setMessage(menu.mode());
        policy.setMessage(Component.translatable(menu.retreat() ? "blockdrones.retreat" : "blockdrones.stand"));
        for (int i = 0; i < filters.length; i++) {
            filters[i].setMessage(Component.literal(menu.allowed(i) ? "✓ " : "– ")
                    .append(Component.translatable("blockdrones.mode." + (i + 1)))
                    .withColor(menu.allowed(i) ? 0x85ffca : 0xcecece));
        }
        int edited = settings();
        boolean saved = edited == DroneMenu.settings(menu.setting(0), menu.setting(1), menu.setting(2));
        apply.active = edited >= 0 && !saved;
        apply.setMessage(Component.translatable(edited < 0 ? "blockdrones.invalid"
                : saved ? "blockdrones.saved" : "blockdrones.apply"));
    }

    @Override
    protected void containerTick() {
        updateControls();
        if (minecraft.player != null && minecraft.player.isCreative() && !menu.automatic()) DroneScreens.select(menu);
    }

    @Override
    protected void extractSlots(GuiGraphicsExtractor g, int mx, int my) {
        if (!controls) super.extractSlots(g, mx, my);
    }

    @Override
    protected boolean isHovering(int x, int y, int width, int height, double mx, double my) {
        return !controls && !expanded && super.isHovering(x, y, width, height, mx, my);
    }

    @Override
    protected boolean hasClickedOutside(double mx, double my, int x, int y) {
        if (!controls && menu.expanded() && mx >= x && mx < x + 176 && my >= y - 36 && my < y) return false;
        return super.hasClickedOutside(mx, my, x, y);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mx, int my) {
        if (hoveredSlot != null && hoveredSlot.index == DroneMenu.CHEST_SLOT
                && (!hoveredSlot.hasItem() || !hoveredSlot.mayPickup(minecraft.player))) {
            g.setTooltipForNextFrame(Component.translatable(hoveredSlot.hasItem()
                    ? "blockdrones.chest_locked" : "blockdrones.chest_hint"), mx, my);
        } else {
            super.extractTooltip(g, mx, my);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
        super.extractBackground(g, mx, my, partialTick);
        g.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xff162630);
        g.fill(leftPos, topPos, leftPos + imageWidth, topPos + 2, controls && turretPage ? 0xffffac57 : ACCENT);
        if (controls) return;
        int extra = menu.expanded() ? 36 : 0;
        g.blit(RenderPipelines.GUI_TEXTURED, CHEST, leftPos, topPos - extra, 0, 0, 176, 53 + extra, 256, 256);
        g.blit(RenderPipelines.GUI_TEXTURED, CHEST, leftPos, topPos + 53, 0, 126, 176, 97, 256, 256);
        for (var slot : menu.slots) {
            if (!menu.equipment(slot.index)) continue;
            int x = leftPos + slot.x, y = topPos + slot.y;
            g.fill(x - 2, y - 2, x + 18, y + 18, 0xff587282);
            g.fill(x - 1, y - 1, x + 17, y + 17, 0xff233949);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mx, int my) {
        if (controls) {
            g.text(font, Component.translatable(turretPage ? "blockdrones.turret" : "blockdrones.manual"), 11, 11, TEXT, false);
            g.text(font, Component.translatable(turretPage ? "blockdrones.allowed" : "blockdrones.laser_mode"), 11, 30, ACCENT, false);
            if (turretPage) {
                g.text(font, Component.translatable("blockdrones.policy"), 143, 30, ACCENT, false);
            } else {
                g.text(font, Component.translatable(menu.rapid() ? "blockdrones.hold" : "blockdrones.test",
                        DroneScreens.TRIGGER.getTranslatedKeyMessage()), 11, 72, TEXT, false);
            }
            int ringY = turretPage ? 73 : 30;
            g.text(font, Component.translatable("blockdrones.ring_settings"), 143, ringY, ACCENT, false);
            for (int i = 0; i < 3; i++) g.text(font, Component.translatable("blockdrones.setting." + i),
                    143 + 46 * i, ringY + 14, TEXT, false);
            return;
        }
        titleLabelY = menu.expanded() ? -30 : 6;
        super.extractLabels(g, mx, my);
        for (int i = 0; i < menu.maxHealth(); i += 2) {
            int x = 186 + 4 * i;
            g.blitSprite(RenderPipelines.GUI_TEXTURED, EMPTY, x, 14, 9, 9);
            if (menu.health() > i) g.blitSprite(RenderPipelines.GUI_TEXTURED,
                    menu.health() > i + 1 ? HEART : HALF, x, 14, 9, 9);
        }
        if (menu.needsFuel()) {
            g.text(font, Component.translatable("blockdrones.need_fuel"), 186, 34, 0xffffae66, false);
        } else {
            g.text(font, Component.translatable("blockdrones.fuel"), 186, 34, 0xffafc8d8, false);
            var time = DroneScreens.duration(menu.seconds());
            g.text(font, time, 275 - font.width(time), 34, TEXT, false);
        }
        for (int i = 0; i < 3; i++) {
            int y = 159 + (expanded ? 2 - i : i);
            g.fill(154 + i, y, 159 - i, y + 1, TEXT);
        }
    }
}
