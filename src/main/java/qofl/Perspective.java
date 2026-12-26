package qofl;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

/** Third-person camera that turns with the mouse while the player's head stays still. */
public final class Perspective {
	public static boolean active;
	public static float yaw;
	public static float pitch;
	private static CameraType previous;

	private Perspective() {
	}

	static void update(Minecraft client, boolean wanted) {
		if (wanted == active) return;
		if (wanted) {
			previous = client.options.getCameraType();
			yaw = client.player.getYRot();
			pitch = client.player.getXRot();
		}
		client.options.setCameraType(wanted ? CameraType.THIRD_PERSON_BACK : previous);
		active = wanted;
		client.levelRenderer.needsUpdate();
	}

	/** Same scaling and pitch limit as Entity.turn. */
	public static void turn(double dx, double dy) {
		yaw += (float) dx * 0.15F;
		pitch = Mth.clamp(pitch + (float) dy * 0.15F, -90.0F, 90.0F);
	}
}
