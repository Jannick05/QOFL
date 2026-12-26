package qofl;

import com.google.gson.Gson;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

/** Shows the song Windows reports for Spotify; assets/qofl/spotify.ps1 reads it, so no Spotify login is needed. */
final class Spotify {
	/** cover is a base64 PNG, empty when there is none and null when it has not changed. */
	record Song(String title, String artist, boolean playing, long position, long duration, String cover) {
	}

	private static final Identifier COVER = Identifier.fromNamespaceAndPath("qofl", "spotify_cover");
	private static final int COVER_SIZE = 32, PAD = 4;
	private static volatile Song song;
	private static boolean hasCover;

	private Spotify() {
	}

	static void start() {
		// shortcut: Windows only, add playerctl/AppleScript readers if Linux or Mac players need it
		if (Util.getPlatform() != Util.OS.WINDOWS) return;
		Thread thread = new Thread(Spotify::listen, "QOFL Spotify");
		thread.setDaemon(true);
		thread.start();
	}

	private static void listen() {
		try (InputStream script = Spotify.class.getResourceAsStream("/assets/qofl/spotify.ps1")) {
			// The script stops by itself when this process is gone.
			String command = "$gamePid = " + ProcessHandle.current().pid() + "\n" + new String(script.readAllBytes(), StandardCharsets.UTF_8);
			Process process = new ProcessBuilder(System.getenv("SystemRoot") + "\\System32\\WindowsPowerShell\\v1.0\\powershell.exe",
				"-NoProfile", "-NonInteractive", "-Command", command)
				.redirectError(ProcessBuilder.Redirect.DISCARD).start();
			try (var lines = process.inputReader(StandardCharsets.US_ASCII)) {
				for (String line; (line = lines.readLine()) != null; ) {
					Song next = parse(line);
					if (next != null && next.cover != null) Minecraft.getInstance().execute(() -> setCover(next.cover));
					song = next;
				}
			}
		} catch (IOException | RuntimeException e) {
			LogUtils.getLogger().warn("Spotify widget stopped", e);
		}
		song = null;
	}

	/** Null when Spotify is not open. */
	static Song parse(String line) {
		Song read = new Gson().fromJson(new String(Base64.getDecoder().decode(line), StandardCharsets.UTF_8), Song.class);
		return read.title == null || read.title.isEmpty() ? null : read;
	}

	private static void setCover(String base64) {
		hasCover = false;
		if (base64.isEmpty()) return;
		try {
			NativeImage image = NativeImage.read(Base64.getDecoder().decode(base64));
			Minecraft.getInstance().getTextureManager().register(COVER, new DynamicTexture(() -> "QOFL Spotify cover", image));
			hasCover = true;
		} catch (IOException e) {
			LogUtils.getLogger().warn("Could not read Spotify cover", e);
		}
	}

	static void draw(GuiGraphics graphics, Font font) {
		Song now = song;
		Widget.SPOTIFY.empty = now == null;
		if (now == null) return;
		int x = Widget.SPOTIFY.left(graphics.guiWidth()), y = Widget.SPOTIFY.top(graphics.guiHeight());
		graphics.fill(x, y, x + Widget.SPOTIFY.width, y + Widget.SPOTIFY.height, 0xA0000000);
		int left = x + PAD;
		if (hasCover) {
			graphics.blit(RenderPipelines.GUI_TEXTURED, COVER, left, y + PAD, 0, 0, COVER_SIZE, COVER_SIZE, 64, 64, 64, 64);
			left += COVER_SIZE + PAD;
		}
		int right = x + Widget.SPOTIFY.width - PAD;
		graphics.drawString(font, fit(font, now.title, right - left), left, y + PAD + 1, 0xFFFFFFFF);
		graphics.drawString(font, fit(font, now.artist, right - left), left, y + PAD + 12, 0xFFAAAAAA);
		int bar = y + PAD + COVER_SIZE - 5;
		graphics.fill(left, bar, right, bar + 2, 0xFF555555);
		if (now.duration > 0) {
			graphics.fill(left, bar, left + (int) ((right - left) * Math.clamp(now.position, 0, now.duration) / now.duration), bar + 2, 0xFF1DB954);
		}
	}

	static String fit(Font font, String text, int width) {
		if (text == null) return "";
		return font.width(text) <= width ? text : font.plainSubstrByWidth(text, width - font.width("...")) + "...";
	}
}
