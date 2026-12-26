package qofl;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public class Qofl implements ClientModInitializer {
	public static final KeyMapping PERSPECTIVE_KEY =
		new KeyMapping("key.qofl.perspective", GLFW.GLFW_KEY_LEFT_ALT, KeyMapping.Category.MISC);

	public static final KeyMapping HUD_KEY =
		new KeyMapping("key.qofl.hud", GLFW.GLFW_KEY_RIGHT_SHIFT, KeyMapping.Category.MISC);

	public static final RenderStateDataKey<Component> HEALTH = RenderStateDataKey.create(() -> "qofl health");

	private static Button accountButton;

	@Override
	public void onInitializeClient() {
		Widget.load();
		Accounts.load();
		Updater.start();
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (screen instanceof TitleScreen || screen instanceof JoinMultiplayerScreen) {
				// The multiplayer screen keeps its buttons when it is shown again, so replace the old one.
				Screens.getButtons(screen).remove(accountButton);
				accountButton = Button.builder(Component.translatable("screen.qofl.accounts.button", client.getUser().getName()),
					button -> client.setScreen(new AccountScreen(screen))).bounds(4, 4, 130, 20).build();
				Screens.getButtons(screen).add(accountButton);
			}
		});
		Spotify.start();
		KeyBindingHelper.registerKeyBinding(PERSPECTIVE_KEY);
		KeyBindingHelper.registerKeyBinding(HUD_KEY);
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			Perspective.update(client, client.player != null && PERSPECTIVE_KEY.isDown());
			if (client.player != null && client.screen == null && HUD_KEY.consumeClick()) client.setScreen(new HudScreen());
		});

		HudElementRegistry.replaceElement(VanillaHudElements.STATUS_EFFECTS, vanilla ->
			(graphics, delta) -> Effects.draw(graphics, delta, vanilla));
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("qofl", "hud"), (graphics, delta) -> {
			Minecraft client = Minecraft.getInstance();
			// F3 has its own FPS and covers much of the screen.
			if (client.options.hideGui || client.gui.getDebugOverlay().showDebugScreen()) return;
			String fps = client.getFps() + " FPS";
			Widget.FPS.width = client.font.width(fps);
			graphics.drawString(client.font, fps, Widget.FPS.left(graphics.guiWidth()), Widget.FPS.top(graphics.guiHeight()), 0xFFFFFFFF);
			Spotify.draw(graphics, client.font);
		});
	}
}
