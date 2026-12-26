package qofl;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Drag the HUD widgets around; the positions are saved when it closes. */
class HudScreen extends Screen {
	private Widget dragged;
	private double grabX;
	private double grabY;

	HudScreen() {
		super(Component.translatable("screen.qofl.hud"));
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		super.render(graphics, mouseX, mouseY, delta);
		graphics.drawCenteredString(font, title, width / 2, height / 2, 0xFFFFFFFF);
		for (Widget widget : Widget.values()) {
			int left = widget.left(width), top = widget.top(height);
			boolean active = widget == dragged || dragged == null && widget == at(mouseX, mouseY);
			graphics.renderOutline(left - 2, top - 2, widget.width + 4, widget.height + 4, active ? 0xFF1DB954 : 0xFFFFFFFF);
			if (widget.empty) graphics.drawString(font, widget.name(), left + 4, top + 4, 0xFFFFFFFF);
		}
	}

	private Widget at(double mouseX, double mouseY) {
		for (Widget widget : Widget.values()) {
			double x = mouseX - widget.left(width), y = mouseY - widget.top(height);
			if (x >= -2 && y >= -2 && x < widget.width + 2 && y < widget.height + 2) return widget;
		}
		return null;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		dragged = event.button() == 0 ? at(event.x(), event.y()) : null;
		if (dragged == null) return super.mouseClicked(event, doubleClick);
		grabX = event.x() - dragged.left(width);
		grabY = event.y() - dragged.top(height);
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (dragged == null) return super.mouseDragged(event, dx, dy);
		dragged.moveTo(event.x() - grabX, event.y() - grabY, width, height);
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		dragged = null;
		return super.mouseReleased(event);
	}

	@Override
	public void removed() {
		Widget.save();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	// Dims the world without the menu blur, so the widgets stay readable.
	@Override
	public boolean isInGameUi() {
		return true;
	}
}
