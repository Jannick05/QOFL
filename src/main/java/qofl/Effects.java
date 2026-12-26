package qofl;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.effect.MobEffectInstance;

/** Moves the vanilla potion effect icons, which are always drawn in the top right corner. */
final class Effects {
	private Effects() {
	}

	static void draw(GuiGraphics graphics, DeltaTracker delta, HudElement vanilla) {
		int good = 0, bad = 0;
		for (MobEffectInstance effect : Minecraft.getInstance().player.getActiveEffects()) {
			if (!effect.showIcon()) continue;
			if (effect.getEffect().value().isBeneficial()) good++;
			else bad++;
		}
		Widget.EFFECTS.empty = good + bad == 0;
		// Vanilla puts an icon every 25 pixels, with good and bad effects on separate rows.
		Widget.EFFECTS.width = 25 * (Widget.EFFECTS.empty ? 3 : Math.max(good, bad));
		int screenWidth = graphics.guiWidth();
		graphics.pose().pushMatrix();
		graphics.pose().translate(Widget.EFFECTS.left(screenWidth) - (screenWidth - Widget.EFFECTS.width), Widget.EFFECTS.top(graphics.guiHeight()));
		vanilla.render(graphics, delta);
		graphics.pose().popMatrix();
	}
}
