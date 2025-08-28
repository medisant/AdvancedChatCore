/*
 * Copyright (C) 2021 DarkKronicle
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package io.github.darkkronicle.advancedchatcore.config.gui.widgets;

import com.mojang.blaze3d.systems.RenderSystem;
import fi.dy.masa.malilib.gui.GuiBase;
import fi.dy.masa.malilib.gui.button.ButtonBase;
import fi.dy.masa.malilib.gui.button.ButtonGeneric;
import fi.dy.masa.malilib.gui.button.ButtonOnOff;
import fi.dy.masa.malilib.gui.button.IButtonActionListener;
import fi.dy.masa.malilib.gui.widgets.WidgetListEntryBase;
import fi.dy.masa.malilib.render.RenderUtils;
import fi.dy.masa.malilib.util.StringUtils;
import io.github.darkkronicle.advancedchatcore.interfaces.ConfigRegistryOption;
import io.github.darkkronicle.advancedchatcore.util.Colors;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.math.MatrixStack;

@Environment(EnvType.CLIENT)
public class WidgetRegistryOptionEntry<T extends ConfigRegistryOption<?>>
        extends WidgetListEntryBase<T> {

    private final WidgetListRegistryOption<T> parent;
    private final boolean isOdd;
    private final List<String> hoverLines;
    private final int buttonStartX;
    private final T option;

    public WidgetRegistryOptionEntry(
            int x,
            int y,
            int width,
            int height,
            boolean isOdd,
            T registryOption,
            int listIndex,
            WidgetListRegistryOption<T> parent) {
        super(x, y, width, height, registryOption, listIndex);
        this.parent = parent;
        this.isOdd = isOdd;
        this.hoverLines = registryOption.getHoverLines();
        this.option = registryOption;

        y += 1;

        int pos = x + width - 2;
        pos -= addOnOffButton(pos, y, ButtonListener.Type.ACTIVE, option.isActive());
        if (this.option.getScreen(parent) != null) {
            pos -= addButton(pos, y, ButtonListener.Type.CONFIGURE);
        }

        buttonStartX = pos;
    }

    protected int addButton(int x, int y, ButtonListener.Type type) {
        ButtonGeneric button = new ButtonGeneric(x, y, -1, true, type.getDisplayName());
        this.addButton(button, new ButtonListener<>(type, this));

        return button.getWidth() + 1;
    }

    private int addOnOffButton(int xRight, int y, ButtonListener.Type type, boolean isCurrentlyOn) {
        ButtonOnOff button = new ButtonOnOff(xRight, y, -1, true, type.translate, isCurrentlyOn);
        this.addButton(button, new ButtonListener<>(type, this));

        return button.getWidth() + 1;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, boolean selected) {
        // RenderUtils.color(1f, 1f, 1f, 1f); // TODO: See if this is needed

        // Draw a lighter background for the hovered and the selected entry
        if (selected || this.isMouseOver(mouseX, mouseY)) {
            RenderUtils.drawRect(
                context, // TODO: see if this is correct
                this.x,
                this.y,
                this.width,
                this.height,
                Colors.getInstance().getColorOrWhite("white").withAlpha(150).color()
            );
        } else if (this.isOdd) {
            RenderUtils.drawRect(
                context, // TODO: see if this is correct
                this.x,
                this.y,
                this.width,
                this.height,
                Colors.getInstance().getColorOrWhite("white").withAlpha(70).color()
            );
        } else {
            RenderUtils.drawRect(
                context, // TODO: see if this is correct
                this.x,
                this.y,
                this.width,
                this.height,
                Colors.getInstance().getColorOrWhite("white").withAlpha(50).color()
            );
        }
        String name = this.option.getDisplayName();
        this.drawString(
            context,
            this.x + 4,
            this.y + 7,
            Colors.getInstance().getColorOrWhite("white").color(),
            name
        );

        // RenderUtils.color(1f, 1f, 1f, 1f); // TODO: See if this is needed
        // RenderSystem.disableBlend(); // TODO: See if this is needed

        super.render(context, mouseX, mouseY, selected);

        // RenderUtils.disableDiffuseLighting(); // TODO: See if this is needed
    }

    @Override
    public void postRenderHovered(DrawContext context, int mouseX, int mouseY, boolean selected) {
        super.postRenderHovered(context, mouseX, mouseY, selected);

        if (hoverLines == null) {
            return;
        }
        if (
            mouseX >= this.x &&
            mouseX < this.buttonStartX &&
            mouseY >= this.y &&
            mouseY <= this.y + this.height
        ) {
            RenderUtils.drawHoverText(context, mouseX, mouseY, this.hoverLines);
        }
    }

    private static class ButtonListener<T extends ConfigRegistryOption<?>>
            implements IButtonActionListener {

        private final Type type;
        private final WidgetRegistryOptionEntry<T> parent;

        public ButtonListener(Type type, WidgetRegistryOptionEntry<T> parent) {
            this.parent = parent;
            this.type = type;
        }

        @Override
        public void actionPerformedWithButton(ButtonBase button, int mouseButton) {
            if (type == Type.ACTIVE) {
                this.parent
                        .option
                        .getActive()
                        .config
                        .setBooleanValue(!this.parent.option.isActive());
                parent.parent.refreshEntries();
            } else if (type == Type.CONFIGURE) {
                Screen screen = parent.option.getScreen(parent.parent.getParent()).get();
                if (screen != null) {
                    GuiBase.openGui(screen);
                }
            }
        }

        public enum Type {
            CONFIGURE("configure"),
            ACTIVE("active");

            private final String translate;

            Type(String name) {
                this.translate = translate(name);
            }

            private static String translate(String key) {
                return "advancedchat.config.button." + key;
            }

            public String getDisplayName() {
                return StringUtils.translate(translate);
            }
        }
    }
}
