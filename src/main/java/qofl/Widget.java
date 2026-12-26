package qofl;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.Mth;

/** A movable HUD element. x and y are 0 to 1 of the free space, so it stays on screen at every window size. */
enum Widget {
	FPS(30, 9, 0.01F, 0.02F),
	SPOTIFY(150, 40, 0.01F, 0.08F),
	EFFECTS(75, 51, 1, 0);

	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("qofl.json");

	int width;
	final int height;
	float x;
	float y;
	/** Nothing to show right now, so the edit screen draws a placeholder. */
	boolean empty;

	Widget(int width, int height, float x, float y) {
		this.width = width;
		this.height = height;
		this.x = x;
		this.y = y;
	}

	int left(int screenWidth) {
		return Math.round(x * (screenWidth - width));
	}

	int top(int screenHeight) {
		return Math.round(y * (screenHeight - height));
	}

	void moveTo(double left, double top, int screenWidth, int screenHeight) {
		x = (float) Mth.clamp(left / Math.max(1, screenWidth - width), 0, 1);
		y = (float) Mth.clamp(top / Math.max(1, screenHeight - height), 0, 1);
	}

	static void load() {
		if (!Files.exists(FILE)) return;
		try {
			Map<?, ?> json = new Gson().fromJson(Files.readString(FILE), Map.class);
			for (Widget widget : values()) {
				if (json != null && json.get(widget.name()) instanceof Map<?, ?> at && at.get("x") instanceof Double x && at.get("y") instanceof Double y) {
					widget.x = (float) Mth.clamp(x, 0, 1);
					widget.y = (float) Mth.clamp(y, 0, 1);
				}
			}
		} catch (IOException | JsonParseException e) {
			LogUtils.getLogger().warn("Could not read {}, using default positions", FILE, e);
		}
	}

	static void save() {
		Map<String, Map<String, Float>> json = new HashMap<>();
		for (Widget widget : values()) json.put(widget.name(), Map.of("x", widget.x, "y", widget.y));
		try {
			Files.writeString(FILE, new Gson().toJson(json));
		} catch (IOException e) {
			LogUtils.getLogger().warn("Could not save {}", FILE, e);
		}
	}
}
