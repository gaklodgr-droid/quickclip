package quickclip;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

// A dark rounded-look button with a red accent
public class FlatButton extends AbstractWidget {
    private final Supplier<String> name, value;
    private final BooleanSupplier selected;
    private final Runnable action;

    public FlatButton(int x, int y, int w, Supplier<String> name, Supplier<String> value, BooleanSupplier selected, Runnable action) {
        super(x, y, w, 18, Component.literal(name.get()));
        this.name = name;
        this.value = value;
        this.selected = selected;
        this.action = action;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float delta) {
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        boolean on = selected.getAsBoolean();
        g.fill(x + 1, y, x + w - 1, y + h, on ? 0xFF8A1F2D : isHoveredOrFocused() ? 0xFF3A3F55 : 0xFF232738);
        g.fill(x, y + 1, x + 1, y + h - 1, 0xFFFF4D5E);
        var font = Minecraft.getInstance().font;
        String right = value.get();
        if (right.isEmpty()) {
            g.drawCenteredString(font, name.get(), x + w / 2, y + 5, 0xFFFFFFFF);
        } else {
            g.drawString(font, name.get(), x + 7, y + 5, 0xFFB8BED6);
            g.drawString(font, right, x + w - 7 - font.width(right), y + 5, 0xFFFFD166);
        }
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubled) {
        action.run();
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
