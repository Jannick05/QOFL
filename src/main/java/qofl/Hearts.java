package qofl;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** Ten hearts drawn with the glyphs in assets/qofl/font/hearts.json. */
public final class Hearts {
	private static final Style FONT = Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("qofl", "hearts")));
	// \uE003 moves back 2 pixels, so hearts share an outline like on the HUD.
	static final String FULL = "\uE000\uE003";
	static final String HALF = "\uE001\uE003";
	static final String EMPTY = "\uE002\uE003";

	private Hearts() {
	}

	public static Component of(float health, float maxHealth) {
		int halves = Mth.clamp(Mth.ceil(health * 20 / maxHealth), 0, 20);
		return Component.literal(FULL.repeat(halves / 2) + HALF.repeat(halves % 2) + EMPTY.repeat((20 - halves) / 2)).withStyle(FONT);
	}
}
