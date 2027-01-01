package com.theomastix.arrowhitmarker.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.NonNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;

public class HitmarkerConfigScreen extends Screen {

    private static final String[] TABS = {"item.minecraft.bow", "item.minecraft.crossbow",
            "item.minecraft.trident", "arrowhitmarker.tab.kill", "arrowhitmarker.tab.extras",
            "arrowhitmarker.tab.general"};
    private static final int[] TAB_WIDTHS = {40, 62, 52, 40, 48, 52};
    private static final String[] EXTRAS = {"entity.minecraft.end_crystal", "arrowhitmarker.extra.target_block",
            "arrowhitmarker.extra.bullseye", "block.minecraft.tnt", "block.minecraft.bell"};
    private static final String[] EXTRA_HELP = {
            "arrowhitmarker.help.end_crystal",
            "arrowhitmarker.help.target_block",
            "arrowhitmarker.help.bullseye",
            "arrowhitmarker.help.tnt",
            "arrowhitmarker.help.bell"
    };

    private static final String[] THROWABLES = {"item.minecraft.snowball", "item.minecraft.ice_ball"};
    private static final int KILL = 3;
    private static final int EXTRA_TAB = 4;
    private static final int GENERAL = 5;
    private static final String[] COLORS = {"#FFFFFF", "#FF0000", "#FFD700", "#00FFFF", "#00FF00", "#FF55FF", "#AA00FF"};
    private static final String[] COLOR_NAMES = {"white", "red", "gold", "aqua", "green", "pink", "purple"};
    private static final String[] SIZES = {"small", "medium", "large"};
    private static final int[][] SIZE_VALUES = {{3, 3}, {4, 5}, {6, 8}}; // gap, length

    private final Screen parent;
    private final String before = HitmarkerConfig.snapshot(); // for Cancel
    private int tab = 0;
    private int rowY;
    private boolean locked = false;
    private int editing = -1;
    private final List<Button> resetButtons = new ArrayList<>();

    private static final String[] RESET_ICON = {
            "...#.....",
            "..##.....",
            ".######..",
            "..##...#.",
            "...#....#",
            "#.......#",
            "#.......#",
            ".#.....#.",
            "..#####.."
    };

    public HitmarkerConfigScreen(Screen parent) {
        super(Component.translatable("arrowhitmarker.title"));
        this.parent = parent;
    }

    private static String tr(String key, Object... args) {
        return Component.translatable(key, args).getString();
    }

    private static HitmarkerConfig.Style styleOf(HitmarkerConfig config, int tab) {
        return switch (tab) {
            case 1 -> config.crossbow;
            case 2 -> config.trident;
            case KILL -> config.kill;
            default -> config.bow;
        };
    }

    private static HitmarkerConfig.Extra extraOf(HitmarkerConfig config, int index) {
        return switch (index) {
            case 1 -> config.targetBlock;
            case 2 -> config.bullseye;
            case 3 -> config.tnt;
            case 4 -> config.bell;
            default -> config.crystal;
        };
    }

    private static String editName(int index) {
        return tr(index < EXTRAS.length ? EXTRAS[index] : THROWABLES[index - EXTRAS.length]);
    }

    private static HitmarkerConfig.Style editStyle(HitmarkerConfig config, int index) {
        if (index < EXTRAS.length) return extraOf(config, index).style;
        return index == EXTRAS.length ? config.snowball : config.iceball;
    }

    @Override
    protected void init() {
        resetButtons.clear();
        locked = false;
        if (editing >= 0) {
            editPage();
            return;
        }
        int tabX = width / 2 - 152;
        for (int i = 0; i < TABS.length; i++) {
            int index = i;

            if (i == KILL) tabX += 10;
            Button button = button(tr(TABS[i]), tabX, 4, TAB_WIDTHS[i], () -> tab = index);
            button.active = i != tab;
            tabX += TAB_WIDTHS[i];
        }

        rowY = tab == GENERAL || tab == EXTRA_TAB ? 30 : 60;
        var config = HitmarkerConfig.get();
        var defaults = new HitmarkerConfig();
        if (tab == GENERAL) {
            generalRows();
        } else if (tab == EXTRA_TAB) {
            throwableRow(EXTRAS.length, config.snowball, () -> config.snowball = defaults.snowball);
            throwableRow(EXTRAS.length + 1, config.iceball, () -> config.iceball = defaults.iceball);
            for (int i = 0; i < EXTRAS.length; i++) {
                extraRow(i, extraOf(config, i), extraOf(defaults, i));
            }
        } else {
            if (tab == KILL) {
                toggle(tr("arrowhitmarker.kill_marker"), tr("arrowhitmarker.help.kill_marker"),
                        config.killEnabled,
                        () -> config.killEnabled = !config.killEnabled,
                        () -> config.killEnabled = false);
            } else {
                var weapon = styleOf(config, tab);
                toggle(tr("arrowhitmarker.hitmarker_title", tr(TABS[tab])),
                        tr("arrowhitmarker.help.weapon", tr(TABS[tab]).toLowerCase()),
                        weapon.enabled,
                        () -> weapon.enabled = !weapon.enabled,
                        () -> weapon.enabled = true);
            }

            locked = tab == KILL ? !config.killEnabled : !styleOf(config, tab).enabled;
            styleRows(styleOf(config, tab), styleOf(defaults, tab));
            locked = false;
        }

        int bottom = height - 24;
        button(tr("gui.cancel"), width / 2 - 155, bottom, 153, () -> {
            HitmarkerConfig.restore(before);
            onClose();
        });
        button(tr("arrowhitmarker.apply"), width / 2 + 2, bottom, 153, this::onClose);
    }

    private void throwableRow(int index, HitmarkerConfig.Style current, Runnable reset) {
        String name = editName(index);
        Button edit = button(tr("arrowhitmarker.edit"), width / 2 + 82, rowY, 48, () -> editing = index);
        edit.active = current.enabled;

        row(name, tr("arrowhitmarker.help.throwable", name.toLowerCase()),
                button(tr(current.enabled ? "arrowhitmarker.on" : "arrowhitmarker.off"), width / 2 - 20, rowY, 100,
                        () -> current.enabled = !current.enabled),
                reset);
    }

    private void extraRow(int index, HitmarkerConfig.Extra current, HitmarkerConfig.Extra fallback) {
        String mode = tr(!current.enabled ? "arrowhitmarker.off"
                : current.custom ? "arrowhitmarker.custom" : "arrowhitmarker.weapon");
        Button edit = button(tr("arrowhitmarker.edit"), width / 2 + 82, rowY, 48, () -> editing = index);
        edit.active = current.enabled && current.custom;

        row(tr(EXTRAS[index]), tr(EXTRA_HELP[index]),
                button(mode, width / 2 - 20, rowY, 100, () -> {
                    if (!current.enabled) {
                        current.enabled = true;
                        current.custom = false;
                    } else if (!current.custom) {
                        current.custom = true;
                    } else {
                        current.enabled = false;
                    }
                }),
                () -> {
                    current.enabled = fallback.enabled;
                    current.custom = fallback.custom;
                    current.style = fallback.style;
                });
    }

    private void editPage() {
        button("< " + tr("gui.back"), width / 2 - 155, 4, 60, () -> editing = -1);

        String title = tr("arrowhitmarker.hitmarker_title", editName(editing));
        int w = font.width(title);
        addRenderableWidget(new StringWidget(width / 2 - w / 2, 4, w, 20,
                Component.literal(title), font));

        rowY = 60;
        styleRows(editStyle(HitmarkerConfig.get(), editing),
                editStyle(new HitmarkerConfig(), editing));

        button(tr("gui.done"), width / 2 - 100, height - 24, 200, () -> editing = -1);
    }

    private void styleRows(HitmarkerConfig.Style style, HitmarkerConfig.Style fallback) {
        int x = width / 2 - 20;

        row(tr("arrowhitmarker.design"), null,
                cycle(tr("arrowhitmarker.design." + style.design), x, 150,
                        () -> style.design = next(HitmarkerHud.DESIGNS, style.design)),
                () -> style.design = fallback.design);

        int size = sizeIndex(style);
        row(tr("arrowhitmarker.size"), null,
                cycle(tr(size < 0 ? "arrowhitmarker.custom" : "arrowhitmarker.size." + SIZES[size]), x, 150, () -> {
                    int[] values = SIZE_VALUES[(size + 1) % SIZES.length];
                    style.gap = values[0];
                    style.length = values[1];
                }),
                () -> {
                    style.gap = fallback.gap;
                    style.length = fallback.length;
                });

        int color = Arrays.asList(COLORS).indexOf(style.color);
        row(tr("arrowhitmarker.color"), null,
                cycle(tr(color < 0 ? "arrowhitmarker.custom" : "arrowhitmarker.color." + COLOR_NAMES[color]), x, 150,
                        () -> style.color = next(COLORS, style.color)),
                () -> style.color = fallback.color);

        button("♪", x + 130, rowY, 20, () -> HitmarkerHud.playSound(style)).active = !locked;
        row(tr("arrowhitmarker.sound"), null,
                cycle(tr("arrowhitmarker.sound." + (style.sound ? style.soundType : "off")), x, 128, () -> nextSound(style)),
                () -> {
                    style.sound = fallback.sound;
                    style.soundType = fallback.soundType;
                });

        row(tr("arrowhitmarker.volume"), null,
                addRenderableWidget(new Slider(x, rowY, 0, 20,
                        Math.round(style.volume * 20),
                        v -> v * 5 + "%",
                        v -> style.volume = v / 20F,
                        () -> preview(style))),
                () -> {
                    style.volume = fallback.volume;
                    preview(style);
                });

        // pitch is handled in tenths: 5 to 20 means 0.5 to 2.0
        row(tr("arrowhitmarker.pitch"), null,
                addRenderableWidget(new Slider(x, rowY, 5, 20,
                        Math.round(style.pitch * 10),
                        v -> v / 10 + "." + v % 10,
                        v -> style.pitch = v / 10F,
                        () -> preview(style))),
                () -> {
                    style.pitch = fallback.pitch;
                    preview(style);
                });
    }

    private static void preview(HitmarkerConfig.Style style) {
        if (style.sound) HitmarkerHud.playSound(style);
    }

    private void generalRows() {
        var config = HitmarkerConfig.get();
        toggle(tr("arrowhitmarker.mobs"), tr("arrowhitmarker.help.mobs"), config.mob.enabled,
                () -> config.mob.enabled = !config.mob.enabled,
                () -> config.mob.enabled = true);
        toggle(tr("arrowhitmarker.players"), tr("arrowhitmarker.help.players"), config.player.enabled,
                () -> config.player.enabled = !config.player.enabled,
                () -> config.player.enabled = true);
        toggle(tr("arrowhitmarker.captions"), tr("arrowhitmarker.help.captions"), config.captions,
                () -> config.captions = !config.captions,
                () -> config.captions = false);
        locked = !config.captions;
        row(tr("arrowhitmarker.caption_position"), tr("arrowhitmarker.help.caption_position"),
                button(positionName(config.captionPosition), width / 2 - 20, rowY, 150,
                        () -> config.captionPosition =
                                next(HitmarkerHud.CAPTION_POSITIONS, config.captionPosition)),
                () -> config.captionPosition = "middle");
        locked = false;
        // set apart from the other rows; Cancel still undoes it
        button(tr("arrowhitmarker.reset_all"), width / 2 - 75, rowY + 30, 150, HitmarkerConfig::reset)
                .setTooltip(Tooltip.create(Component.translatable(
                        "arrowhitmarker.help.reset_all")));
    }

    private void toggle(String name, String help, boolean on, Runnable flip, Runnable reset) {
        Component text = Component.translatable(on ? "arrowhitmarker.on" : "arrowhitmarker.off");
        row(name, help, addRenderableWidget(Button.builder(text, _ -> {
            flip.run();
            rebuildWidgets();
        }).bounds(width / 2 - 20, rowY, 150, 20).build()), reset);
    }

    private void row(String name, String help, AbstractWidget control, Runnable reset) {
        var label = new StringWidget(width / 2 - 155, rowY, 130, 20, Component.literal(name), font);
        addRenderableWidget(label);
        if (help != null) {
            var tooltip = Tooltip.create(Component.literal(help));
            label.setTooltip(tooltip);
            control.setTooltip(tooltip);
        }
        Button resetButton = button("", width / 2 + 134, rowY, 20, reset);
        resetButtons.add(resetButton);
        if (locked) {
            control.active = false;
            resetButton.active = false;
        }
        rowY += 22;
    }

    private Button cycle(String text, int x, int w, Runnable action) {
        return button(text, x, rowY, w, action);
    }

    private Button button(String text, int x, int y, int w, Runnable action) {
        return addRenderableWidget(Button.builder(Component.literal(text), _ -> {
            action.run();

            if (minecraft.gui.screen() == this) rebuildWidgets();
        }).bounds(x, y, w, 20).build());
    }

    private void nextSound(HitmarkerConfig.Style style) {
        String[] sounds = HitmarkerHud.SOUNDS;
        if (!style.sound) {
            style.sound = true;
            style.soundType = sounds[0];
        } else if (style.soundType.equals(sounds[sounds.length - 1])) {
            style.sound = false;
        } else {
            style.soundType = next(sounds, style.soundType);
        }
        if (style.sound) HitmarkerHud.playSound(style);
    }

    @Override
    public void extractRenderState(@NonNull GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);

        // drawn after the buttons so the icons sit on top
        for (Button button : resetButtons) {
            int left = button.getX() + 5;
            int top = button.getY() + 5;
            drawIcon(graphics, left + 1, top + 1, 0xFF3F3F3F); // shadow
            drawIcon(graphics, left, top, button.active ? 0xFFFFFFFF : 0xFF808080);
        }
        if (tab == GENERAL) return;

        // preview with a fake crosshair
        HitmarkerConfig.Style style;
        if (editing >= 0) {
            style = editStyle(HitmarkerConfig.get(), editing);
        } else if (tab == EXTRA_TAB) {
            return;
        } else {
            style = styleOf(HitmarkerConfig.get(), tab);
        }
        int x = width / 2;
        int y = 42;
        graphics.fill(x - 4, y, x + 5, y + 1, 0xFFAAAAAA);
        graphics.fill(x, y - 4, x + 1, y + 5, 0xFFAAAAAA);
        HitmarkerHud.drawShape(graphics, style, x, y, 0xFF000000 | style.rgb());
    }

    private static void drawIcon(GuiGraphicsExtractor graphics, int x, int y, int color) {
        for (int row = 0; row < RESET_ICON.length; row++) {
            for (int col = 0; col < RESET_ICON[row].length(); col++) {
                if (RESET_ICON[row].charAt(col) == '#') {
                    graphics.fill(x + col, y + row, x + col + 1, y + row + 1, color);
                }
            }
        }
    }

    @Override
    public void onClose() {
        if (editing >= 0) {
            editing = -1;
            rebuildWidgets();
            return;
        }
        HitmarkerConfig.save();
        minecraft.gui.setScreen(parent);
    }

    private static int sizeIndex(HitmarkerConfig.Style style) {
        for (int i = 0; i < SIZE_VALUES.length; i++) {
            if (SIZE_VALUES[i][0] == style.gap && SIZE_VALUES[i][1] == style.length) return i;
        }
        return -1;
    }

    private static String positionName(String position) {
        boolean known = Arrays.asList(HitmarkerHud.CAPTION_POSITIONS).contains(position);
        return tr("arrowhitmarker.position." + (known ? position : "middle"));
    }

    private static String next(String[] options, String current) {
        return options[(Arrays.asList(options).indexOf(current) + 1) % options.length];
    }

    // a slider over whole numbers from min to max
    private static class Slider extends AbstractSliderButton {
        private final int min;
        private final int max;
        private final IntFunction<String> text;
        private final IntConsumer apply;
        private final Runnable released;

        Slider(int x, int y, int min, int max, int current,
               IntFunction<String> text, IntConsumer apply, Runnable released) {
            super(x, y, 150, 20, Component.empty(),
                    Math.clamp((current - min) / (double) (max - min), 0.0, 1.0));
            this.min = min;
            this.max = max;
            this.text = text;
            this.apply = apply;
            this.released = released;
            updateMessage();
        }

        private int number() {
            return min + (int) Math.round(value * (max - min));
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.literal(text.apply(number())));
        }

        @Override
        protected void applyValue() {
            apply.accept(number());
        }

        @Override
        public void onRelease(@NonNull MouseButtonEvent event) {
            super.onRelease(event);
            released.run();
        }
    }
}