package com.blockdrones.client;

import java.util.ArrayDeque;
import java.util.Deque;

import com.blockdrones.DroneRoster;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

final class CivilizationScreen extends Screen {
    private static final int WIDTH = 308;
    private static final int HEIGHT = 224;
    private static final int MUTED = 0xffa8bfce;
    private static final int CYAN = 0xff63dce9;
    private final Deque<Long> previous = new ArrayDeque<>();
    private final Button[] power = new Button[DroneRoster.PAGE_SIZE];
    private long after;
    private DroneRoster.Page page;
    private Button back;
    private Button next;
    private int refresh;
    private int noticeTicks;
    private Component notice = Component.empty();

    CivilizationScreen() {
        super(Component.translatable("blockdrones.panel"));
    }

    private int left() {
        return (width - WIDTH) / 2;
    }

    private int top() {
        return (height - HEIGHT) / 2;
    }

    @Override
    protected void init() {
        int x = left();
        int y = top();
        for (int i = 0; i < power.length; i++) {
            int index = i;
            power[i] = addRenderableWidget(Button.builder(Component.empty(), button -> {
                if (page != null && index < page.rows().size()) {
                    var row = page.rows().get(index);
                    request(new DroneRoster.Request(after, row.number(), row.id(), !row.powered()));
                }
            }).bounds(x + 229, y + 47 + 30 * i, 70, 20).build());
        }
        back = addRenderableWidget(Button.builder(Component.literal("<"), button -> changePage(previous.pop()))
                .bounds(x + 8, y + 196, 20, 20).build());
        next = addRenderableWidget(Button.builder(Component.literal(">"), button -> {
            previous.push(after);
            changePage(page.rows().getLast().number());
        }).bounds(x + 55, y + 196, 20, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> onClose())
                .bounds(x + 243, y + 196, 56, 20).build());
        updateButtons();
        request(new DroneRoster.Request(after));
    }

    private void changePage(long cursor) {
        after = cursor;
        page = null;
        noticeTicks = 0;
        updateButtons();
        request(new DroneRoster.Request(after));
    }

    private void request(DroneRoster.Request request) {
        ClientPacketDistributor.sendToServer(request);
        refresh = 20;
    }

    @Override
    public void tick() {
        if (minecraft.player == null || !minecraft.player.isAlive() || minecraft.player.isSpectator()) {
            onClose();
        } else if (--refresh <= 0) {
            request(new DroneRoster.Request(after));
        }
        if (noticeTicks > 0) {
            noticeTicks--;
        }
    }

    void receive(DroneRoster.Page response) {
        if (response.after() != after) {
            return;
        }
        page = response;
        if (page.result() != DroneRoster.Result.OK) {
            notice = Component.translatable(page.result() == DroneRoster.Result.NO_FUEL
                    ? "blockdrones.need_fuel" : "blockdrones.unavailable");
            noticeTicks = 50;
        }
        updateButtons();
    }

    private void updateButtons() {
        back.active = !previous.isEmpty();
        next.active = page != null && page.more() && !page.rows().isEmpty();
        for (int i = 0; i < power.length; i++) {
            power[i].visible = page != null && i < page.rows().size();
            if (power[i].visible) {
                var row = page.rows().get(i);
                power[i].setMessage(DroneScreens.action(row.powered()));
                power[i].setTooltip(Tooltip.create(Component.translatable(
                        row.powered() ? "blockdrones.stop_hint" : "blockdrones.start_hint", row.number())));
            }
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
        int x = left();
        int y = top();
        g.fill(x, y, x + WIDTH, y + HEIGHT, 0xff111b25);
        g.fill(x, y, x + WIDTH, y + 2, CYAN);
        g.text(font, title, x + 10, y + 10, 0xffffffff, false);
        if (page != null) {
            Component count = Component.translatable("blockdrones.loaded", page.total());
            g.text(font, count, x + WIDTH - 10 - font.width(count), y + 10, CYAN, false);
        }
        g.text(font, Component.translatable("blockdrones.drones"), x + 10, y + 29, CYAN, false);
        g.text(font, Component.translatable("blockdrones.health"), x + 109, y + 29, MUTED, false);
        g.text(font, Component.translatable("blockdrones.fuel"), x + 159, y + 29, MUTED, false);
        g.text(font, Component.translatable("blockdrones.power"), x + 231, y + 29, MUTED, false);
        if (page == null || page.rows().isEmpty()) {
            g.centeredText(font, Component.translatable(page == null ? "blockdrones.loading" :
                    after == 0 ? "blockdrones.empty" : "blockdrones.no_more"), x + WIDTH / 2, y + 101, MUTED);
        } else {
            int rowY = y + 43;
            for (var row : page.rows()) {
                g.fill(x + 6, rowY, x + WIDTH - 6, rowY + 28, 0xff223241);
                g.fill(x + 6, rowY, x + 8, rowY + 28, row.powered() ? 0xff70ebcd : 0xff637685);
                g.text(font, font.plainSubstrByWidth("BD-" + row.number(), 92), x + 12, rowY + 4, 0xffffffff, false);
                if (font.width("BD-" + row.number()) < 60) {
                    g.text(font, Component.translatable(row.powered() ? "blockdrones.running" : "blockdrones.stopped"),
                            x + 79, rowY + 4, row.powered() ? 0xff70ebcd : MUTED, false);
                }
                String hp = (int) Math.ceil(row.health()) + "/" + (int) Math.ceil(row.maxHealth());
                g.text(font, hp, x + 109, rowY + 4, 0xffffffff, false);
                g.text(font, DroneScreens.duration((int) Math.ceil(row.ticks() / 20.0)), x + 159, rowY + 4,
                        row.ticks() == 0 ? 0xffffc370 : 0xffffffff, false);
                String dimension = switch (row.dimension().toString()) {
                    case "minecraft:overworld" -> "Overworld";
                    case "minecraft:the_nether" -> "Nether";
                    case "minecraft:the_end" -> "End";
                    default -> row.dimension().toString();
                };
                String pos = dimension + "   " + row.pos().toShortString();
                g.text(font, font.plainSubstrByWidth(pos, 208), x + 12, rowY + 16, MUTED, false);
                rowY += 30;
            }
        }
        g.centeredText(font, Integer.toString(previous.size() + 1), x + 41, y + 202, MUTED);
        g.centeredText(font, noticeTicks > 0 ? notice : Component.translatable("blockdrones.local_hint"),
                x + 159, y + 202, noticeTicks > 0 ? 0xffffc370 : MUTED);
        super.extractRenderState(g, mx, my, partialTick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (DroneScreens.PANEL.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean isInGameUi() {
        return true;
    }
}
