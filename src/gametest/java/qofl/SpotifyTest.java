package qofl;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

public class SpotifyTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		check(parse("{}") == null, "nothing without Spotify");
		check(new Spotify.Song("Rødgrød", "Æ", true, 5, 10, null)
			.equals(parse("{\"title\":\"Rødgrød\",\"artist\":\"Æ\",\"playing\":true,\"position\":5,\"duration\":10}")), "song is read");
		context.runOnClient(client -> {
			String fitted = Spotify.fit(client.font, "A very long song title that cannot fit", 80);
			check(fitted.endsWith("...") && client.font.width(fitted) <= 80, "long title is cut: " + fitted);
			check(Spotify.fit(client.font, "Short", 80).equals("Short"), "short title is kept");
		});
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			// Shows the widget only if Spotify is open on this computer.
			context.takeScreenshot("spotify");
		}
	}

	private static Spotify.Song parse(String json) {
		return Spotify.parse(Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8)));
	}

	private static void check(boolean ok, String what) {
		if (!ok) throw new AssertionError(what);
	}
}
