package qofl;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;

public class PerspectiveTest implements FabricClientGameTest {
	private record View(float headYaw, float headPitch, float cameraYaw, float cameraPitch, CameraType type) {
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			// Minecraft ignores the first mouse move after grabbing the cursor.
			context.getInput().moveCursor(0, 0);
			View before = view(context);
			context.takeScreenshot("before");

			context.getInput().holdKey(Qofl.PERSPECTIVE_KEY);
			context.waitTicks(2);
			context.getInput().moveCursor(600, 150);
			context.waitTicks(3);
			View held = view(context);
			context.takeScreenshot("held");
			check(held.type == CameraType.THIRD_PERSON_BACK, "third person while held", held);
			check(held.headYaw == before.headYaw && held.headPitch == before.headPitch, "head stays still", held);
			check(held.cameraYaw > before.cameraYaw + 10 && held.cameraPitch > before.cameraPitch, "camera turns", held);

			context.getInput().moveCursor(0, 100000);
			context.waitTicks(3);
			check(view(context).cameraPitch == 90, "pitch stops at 90", view(context));

			context.getInput().releaseKey(Qofl.PERSPECTIVE_KEY);
			context.waitTicks(3);
			check(view(context).equals(before), "view restored on release", view(context));

			context.getInput().moveCursor(100, 0);
			context.waitTicks(3);
			check(view(context).headYaw > before.headYaw, "head turns again", view(context));
		}
	}

	private static View view(ClientGameTestContext context) {
		return context.computeOnClient(client -> {
			var camera = client.gameRenderer.getMainCamera();
			return new View(client.player.getYRot(), client.player.getXRot(), camera.yRot(), camera.xRot(), client.options.getCameraType());
		});
	}

	private static void check(boolean ok, String what, View view) {
		if (!ok) throw new AssertionError(what + ": " + view);
	}
}
