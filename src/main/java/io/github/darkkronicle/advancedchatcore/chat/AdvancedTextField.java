/*
 * Copyright (C) 2021 DarkKronicle
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package io.github.darkkronicle.advancedchatcore.chat;

import fi.dy.masa.malilib.util.KeyCodes;
import io.github.darkkronicle.advancedchatcore.config.ConfigStorage;
import io.github.darkkronicle.advancedchatcore.util.StyleFormatter;
import io.github.darkkronicle.advancedchatcore.util.TextBuilder;
import io.github.darkkronicle.advancedchatcore.util.TextUtil;
import lombok.Getter;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;

public class AdvancedTextField extends TextFieldWidget {

    private final static int MAX_HISTORY = 50;

    /**
     * Stores the last saved snapshot of the box. This ensures that not every character update is
     * put in, but instead groups.
     */
    private String lastSaved = "";

    /** Snapshots of chat box */
    private final List<String> history = new ArrayList<>();

    private int focusedTicks = 0;

    @Getter
    private List<Text> renderLines = new ArrayList<>();

    private TextRenderer textRenderer;
    private String suggestion = null;
    private int maxLength = 32;
    private int selectionEnd;
    private int selectionStart;

    // TODO Split?
    private BiFunction<String, Integer, OrderedText> renderTextProvider =
        (string, firstCharacterIndex) -> OrderedText.styledForwardsVisitedString(string, Style.EMPTY);

    private int historyIndex = -1;

    public AdvancedTextField(TextRenderer textRenderer, int x, int y, int width, int height, Text text) {
        this(textRenderer, x, y, width, height, null, text);
    }

    public AdvancedTextField(
        TextRenderer textRenderer,
        int x,
        int y,
        int width,
        int height,
        @Nullable TextFieldWidget copyFrom,
        Text text
    ) {
        super(textRenderer, x, y, width, height, copyFrom, text);

        history.add("");

        this.textRenderer = textRenderer;

        updateRender();
    }

    //@Override
    public void tick() {
        focusedTicks++;
    }

    @Override
    public void setRenderTextProvider(BiFunction<String, Integer, OrderedText> renderTextProvider) {
        this.renderTextProvider = renderTextProvider;
    }

    @Override
    public void setMaxLength(int maxLength) {
        this.maxLength = maxLength;
        super.setMaxLength(maxLength);
    }

    public static boolean isUndo(int code) {
        // Undo (Ctrl + Z)
        return code == KeyCodes.KEY_Z && Screen.hasControlDown() && !Screen.hasAltDown();
    }

    /** Triggers undo for the text box */
    public void undo() {
        // Save the current snapshot if it's been edited
        if (!this.lastSaved.equals(this.getText()) && historyIndex < 0) {
            addToHistory(getText());
        }
        // History index < 0 means not in the middle of undoing
        if (historyIndex < 0) {
            historyIndex = history.size() - 1;
        }
        // Check that we're not at index 0
        if (historyIndex != 0) {
            historyIndex--;
        }
        // Set the text but don't update
        setText(history.get(historyIndex), false);
    }

    public void redo() {
        if (historyIndex < 0 || historyIndex >= history.size() - 1) {
            // No stuff to redo...
            return;
        }
        historyIndex++;
        setText(history.get(historyIndex), false);
    }

    @Override
    public void write(String text) {
        super.write(text);
        updateHistory();
        updateRender();
    }

    @Override
    public void eraseCharacters(int characterOffset) {
        super.eraseCharacters(characterOffset);
        updateHistory();
        updateRender();
    }

    @Override
    public void setSuggestion(@Nullable String suggestion) {
        this.suggestion = suggestion;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {

        int renderY = getY() - (renderLines.size() - 1) * (textRenderer.fontHeight + 2);
        if (mouseY < renderY - 2 || mouseY > getY() + height + 2 || mouseX < getX() - 2 || mouseX > getX() + width + 4) {
            return false;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }


    @Override
    public void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
        int color = 0xFFE0E0E0;
        int cursor = getCursor();
        int cursorRow = renderLines.size() - 1;
        boolean renderCursor = this.isFocused() && focusedTicks / 6 % 2 == 0;
        int renderY = getY() - (renderLines.size() - 1) * (textRenderer.fontHeight + 2);
        int endX = 0;
        int charCount = 0;
        int cursorX = 0;
        boolean selection = selectionStart != selectionEnd;
        boolean started = false;
        boolean ended = false;

        int selStart = Math.min(selectionStart, selectionEnd);
        int selEnd = Math.max(selectionStart, selectionEnd);

        int x = getX();
        int y = getY();

        // Background
        context.fill(x - 2, renderY - 2, x + width + 4, y + height + 4, ConfigStorage.ChatScreen.COLOR.config.get().color());

        for (int line = 0; line < renderLines.size(); line++) {
            Text text = renderLines.get(line);

            // Strip leading spaces from wrapped lines
            String raw = text.getString().stripLeading();
            int lineLength = raw.length();

            // Compute cursor position for this line
            if (cursor >= charCount && cursor <= charCount + lineLength) {
                cursorX = textRenderer.getWidth(raw.substring(0, cursor - charCount));
                cursorRow = line;
            }

            // Draw text
            context.drawTextWithShadow(textRenderer, Text.literal(raw).setStyle(text.getStyle()), x, renderY, color);

            // Selection highlight
            if (selection) {
                if (!started && selStart >= charCount && selStart <= charCount + lineLength) {
                    started = true;

                    int startX = textRenderer.getWidth(raw.substring(0, selStart - charCount));

                    int sEndX =
                        selEnd <= charCount + lineLength
                        ? textRenderer.getWidth(raw.substring(0, selEnd - charCount))
                        : textRenderer.getWidth(raw);

                    drawSelectionHighlight(context, x + startX, renderY - 1, x + sEndX, renderY + textRenderer.fontHeight);

                    if (selEnd <= charCount + lineLength) ended = true;
                } else if (started && !ended) {
                    int sEndX =
                        selEnd <= charCount + lineLength
                        ? textRenderer.getWidth(raw.substring(0, selEnd - charCount))
                        : textRenderer.getWidth(raw);

                    drawSelectionHighlight(context, x, renderY - 1, x + sEndX, renderY + textRenderer.fontHeight);

                    if (selEnd <= charCount + lineLength) ended = true;
                }
            }

            endX += textRenderer.getWidth(raw);
            renderY += textRenderer.fontHeight + 2;
            charCount += lineLength;
        }

        boolean cursorAtEnd = cursor == getText().length();

        // Suggestion
        if (!cursorAtEnd && this.suggestion != null) {
            context.drawTextWithShadow(textRenderer, this.suggestion, endX - 1, y, 0xFF7F7F7F);
        }

        // Draw vertical caret
        if (renderCursor) {
            int cursorY = y - (renderLines.size() - 1 - cursorRow) * (textRenderer.fontHeight + 2);
            int caretX = x + cursorX;

            context.fill(caretX, cursorY - 1, caretX + 1, cursorY + textRenderer.fontHeight + 1, 0xFFE0E0E0);
        }
    }

    private void drawSelectionHighlight(DrawContext context, int x1, int y1, int x2, int y2) {
        int x = getX();
        int y = getY();
        int i;
        if (x1 < x2) {
            i = x1;
            x1 = x2;
            x2 = i;
        }
        if (y1 < y2) {
            i = y1;
            y1 = y2;
            y2 = i;
        }
        if (x2 > x + this.width) {
            x2 = x + this.width;
        }
        if (x1 > x + this.width) {
            x1 = x + this.width;
        }
        context.fill(x1, y1, x2, y2, 0x96FF5500);
    }

    @Override
    public void setSelectionStart(int cursor) {
        this.selectionStart = MathHelper.clamp(cursor, 0, getText().length());
        super.setSelectionStart(cursor);
    }

    @Override
    public void setSelectionEnd(int index) {
        int i = getText().length();
        this.selectionEnd = MathHelper.clamp(index, 0, i);
        super.setSelectionEnd(index);
    }

    @Override
    public SelectionType getType() {
        return super.getType();
    }

    /**
     * Sets the text for the text field
     *
     * @param text Text to set
     * @param update Updates the history
     */
    public void setText(String text, boolean update) {
        // Wrapper class for setText
        super.setText(text);
        if (update) {
            updateHistory();
        }
        updateRender();
    }

    @Override
    public void setText(String text) {
        setText(text, true);
    }

    private void updateRender() {
        OrderedText formatted = renderTextProvider.apply(getText(), 0);

        List<Text> wrappedLines = StyleFormatter.wrapText(
            textRenderer,
            getWidth(),
            new TextBuilder().append(formatted).build()
        );

        // Remove leading spaces from each line to prevent indentation after wrapping
        List<Text> lines = new ArrayList<>();
        for (Text t : wrappedLines) {
            String stripped = t.getString().stripLeading();

            Text line = Text.literal(stripped).setStyle(t.getStyle());

            lines.add(line);
        }

        renderLines = lines;
    }

    private void updateHistory() {
        if (historyIndex >= 0) {
            // Remove all history after what has gone back
            pruneHistory(historyIndex + 1);
            historyIndex = -1;
        }
        // Check to see if it should log
        int dif = getText().length() - lastSaved.length();
        double sim = TextUtil.similarity(getText(), lastSaved);
        if (sim >= .3 && (dif < 5 && dif * -1 < 5) || (sim >= .9)) {
            return;
        }
        addToHistory(getText());
    }

    private void addToHistory(String text) {
        this.lastSaved = text;
        this.history.add(text);
        while (this.history.size() > MAX_HISTORY) {
            this.history.removeFirst();
        }
    }

    /**
     * Remove's all history past a certain index
     *
     * @param index Index to prune from. Non-inclusive.
     */
    private void pruneHistory(int index) {
        if (index == 0) {
            history.clear();
            return;
        }
        while (history.size() > index) {
            history.removeLast();
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!this.isActive()) {
            return false;
        }
        if (!isUndo(keyCode)) {
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        if (Screen.hasShiftDown()) {
            redo();
        } else {
            undo();
        }
        return true;
    }

    @Override
    public void appendClickableNarrations(NarrationMessageBuilder builder) {
        // Crashes here because Text is null
    }

    @Override
    public void eraseWords(int wordOffset) {
        if (!this.getText().isEmpty()) {
            if (this.selectionEnd != this.selectionStart) {
                this.setText("");
            } else {
                this.eraseCharacters(this.getWordSkipPosition(wordOffset) - this.selectionStart);
            }
        }
    }
}
