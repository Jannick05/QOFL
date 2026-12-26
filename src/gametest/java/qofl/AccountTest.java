package qofl;

import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;

/** Uses made-up accounts, so the Microsoft login itself is not covered. */
public class AccountTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		Accounts.Account alex = new Accounts.Account("Alex", UUID.randomUUID(), "token-a");
		Accounts.Account steve = new Accounts.Account("Steve", UUID.randomUUID(), "token-s");
		Accounts.Account renamed = new Accounts.Account("Alex2", alex.uuid(), "token-b");
		try {
			context.runOnClient(client -> {
				Accounts.LIST.clear();
				Accounts.put(alex);
				Accounts.put(steve);
				Accounts.put(renamed);
				Accounts.load();
			});
			check(Accounts.LIST.equals(List.of(renamed, steve)), "accounts are saved and updated in place: " + Accounts.LIST);
			check(!renamed.toString().contains("token"), "tokens stay out of logs");

			// Blocks on the network like the real switch, so not on the render thread.
			var switched = context.computeOnClient(client -> java.util.concurrent.CompletableFuture.supplyAsync(() -> Login.apply(client, new Login.Session(steve, "fake"))));
			context.waitFor(client -> client.getUser().getName().equals("Steve"), 1200);
			context.runOnClient(client -> {
				switched.join().join();
				check(client.getUser().getProfileId().equals(steve.uuid()) && client.getUser().getAccessToken().equals("fake"), "session is switched");
			});

			context.setScreen(TitleScreen::new);
			context.waitTicks(30);
			context.takeScreenshot("title");
			context.clickScreenButton("Account: Steve");
			context.waitForScreen(AccountScreen.class);
			context.takeScreenshot("accounts");

			context.runOnClient(client -> {
				Accounts.remove(steve);
				Accounts.load();
				check(Accounts.LIST.equals(List.of(renamed)), "account is removed");
				Files.writeString(Accounts.FILE, "{broken");
				Accounts.load();
				check(Accounts.LIST.isEmpty(), "broken file does not crash");
			});
			context.clickScreenButton("gui.back");
			context.waitForScreen(TitleScreen.class);

			context.setScreen(() -> new JoinMultiplayerScreen(new TitleScreen()));
			context.clickScreenButton("Account: Steve");
			context.waitForScreen(AccountScreen.class);
			context.clickScreenButton("gui.back");
			context.waitForScreen(JoinMultiplayerScreen.class);
			context.waitTick();
			context.takeScreenshot("multiplayer");
			long buttons = context.computeOnClient(client -> Screens.getButtons(client.screen).stream().filter(button -> button.getMessage().getString().startsWith("Account:")).count());
			check(buttons == 1, "one account button after coming back: " + buttons);
			context.setScreen(TitleScreen::new);
		} catch (IOException e) {
			throw new AssertionError(e);
		} finally {
			Accounts.FILE.toFile().delete();
		}
	}

	private static void check(boolean ok, String what) {
		if (!ok) throw new AssertionError(what);
	}
}
