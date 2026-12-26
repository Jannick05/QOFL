package qofl;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

public class HealthTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			RemotePlayer other = context.computeOnClient(client -> {
				RemotePlayer player = new RemotePlayer(client.level, new GameProfile(UUID.randomUUID(), "Steve"));
				player.setId(-1234);
				player.snapTo(client.player.getX(), client.player.getY(), client.player.getZ() + 3, 180, 0);
				player.setHealth(6.5F);
				client.level.addEntity(player);
				return player;
			});
			context.waitTicks(5);
			context.takeScreenshot("health");
			context.runOnClient(client -> {
				var state = (AvatarRenderState) client.getEntityRenderDispatcher().getRenderer(other).createRenderState(other, 1);
				String text = state.getData(Qofl.HEALTH).getString();
				if (!text.equals(Hearts.FULL.repeat(3) + Hearts.HALF + Hearts.EMPTY.repeat(6))) throw new AssertionError("6.5 health above name: " + text);
				if (!Hearts.of(20, 20).getString().equals(Hearts.FULL.repeat(10))) throw new AssertionError("full health");
				if (!Hearts.of(0, 20).getString().equals(Hearts.EMPTY.repeat(10))) throw new AssertionError("no health");
				if (!Hearts.of(20, 40).getString().equals(Hearts.FULL.repeat(5) + Hearts.EMPTY.repeat(5))) throw new AssertionError("raised max health");
			});
		}
	}
}
