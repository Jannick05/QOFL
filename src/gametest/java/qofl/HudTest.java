package qofl;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import org.lwjgl.glfw.GLFW;

public class HudTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			context.runOnClient(client -> {
				Widget.EFFECTS.x = 1;
				Widget.EFFECTS.y = 0;
			});
			for (String effect : new String[] {"speed", "strength", "poison"}) world.getServer().runCommand("effect give @a " + effect + " 60");
			context.waitFor(client -> client.player.getActiveEffects().size() == 3);
			context.waitTick();
			check(!Widget.EFFECTS.empty && Widget.EFFECTS.width == 50, "effects are two icons wide");
			context.getInput().pressKey(Qofl.HUD_KEY);
			context.waitForScreen(HudScreen.class);
			drag(context, Widget.SPOTIFY, 10000, 10000);
			check(Widget.SPOTIFY.x == 1 && Widget.SPOTIFY.y == 1, "Spotify stops in the corner");
			drag(context, Widget.FPS, 200, 100);
			check(Widget.FPS.x > 0.3F && Widget.FPS.x < 0.7F && Widget.FPS.y > 0.3F && Widget.FPS.y < 0.7F, "FPS follows the mouse");
			drag(context, Widget.EFFECTS, 40, 30);
			check(context.computeOnClient(client -> Widget.EFFECTS.left(client.screen.width) == 40 && Widget.EFFECTS.top(client.screen.height) == 30), "effects follow the mouse");
			context.takeScreenshot("hud");

			float x = Widget.FPS.x, y = Widget.FPS.y, effectsX = Widget.EFFECTS.x;
			context.setScreen(() -> null);
			context.runOnClient(client -> {
				Widget.FPS.x = Widget.FPS.y = Widget.SPOTIFY.x = Widget.EFFECTS.x = 0;
				Widget.load();
			});
			check(Widget.FPS.x == x && Widget.FPS.y == y && Widget.SPOTIFY.x == 1 && Widget.EFFECTS.x == effectsX, "positions are saved");
		}
	}

	/** Grabs the widget 3 pixels inside its corner and drags that corner to left, top. */
	private static void drag(ClientGameTestContext context, Widget widget, int left, int top) {
		double scale = context.computeOnClient(client -> (double) client.getWindow().getGuiScale());
		int[] from = context.computeOnClient(client -> new int[] {widget.left(client.screen.width), widget.top(client.screen.height)});
		context.getInput().setCursorPos((from[0] + 3) * scale, (from[1] + 3) * scale);
		context.waitTick();
		context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTick();
		context.getInput().setCursorPos((left + 3) * scale, (top + 3) * scale);
		context.waitTicks(2);
		context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTick();
	}

	private static void check(boolean ok, String what) {
		if (!ok) throw new AssertionError(what + ": FPS " + Widget.FPS.x + "," + Widget.FPS.y + " Spotify " + Widget.SPOTIFY.x + "," + Widget.SPOTIFY.y
			+ " effects " + Widget.EFFECTS.x + "," + Widget.EFFECTS.y + " width " + Widget.EFFECTS.width);
	}
}
