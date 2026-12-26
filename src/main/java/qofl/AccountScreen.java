package qofl;

import java.io.IOException;
import java.net.URI;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/** Click an account to switch to it, or add one through Microsoft's login page. */
class AccountScreen extends Screen {
	private final Screen parent;
	private Component status = Component.empty();
	private boolean busy;
	private volatile boolean closed;

	AccountScreen(Screen parent) {
		super(Component.translatable("screen.qofl.accounts"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		int left = width / 2 - 100, y = 50;
		// shortcut: no scrolling, about 6 accounts fit at the smallest window size; use a list widget if you need more
		for (Accounts.Account account : Accounts.LIST) {
			boolean current = account.uuid().equals(minecraft.getUser().getProfileId());
			Button use = addRenderableWidget(Button.builder(Component.literal(current ? "✔ " + account.name() : account.name()), button -> use(account)).bounds(left, y, 176, 20).build());
			use.active = !busy && !current;
			addRenderableWidget(Button.builder(Component.literal("X"), button -> remove(account)).bounds(left + 180, y, 20, 20)
				.createNarration(text -> Component.translatable("screen.qofl.accounts.remove", account.name())).build()).active = !busy;
			y += 24;
		}
		addRenderableWidget(Button.builder(Component.translatable("screen.qofl.accounts.add"), button -> add()).bounds(left, height - 28, 98, 20).build()).active = !busy;
		addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, button -> onClose()).bounds(left + 102, height - 28, 98, 20).build());
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		super.render(graphics, mouseX, mouseY, delta);
		graphics.drawCenteredString(font, title, width / 2, 14, 0xFFFFFFFF);
		graphics.drawCenteredString(font, status, width / 2, 32, 0xFFFFFF55);
	}

	private void add() {
		show(Component.translatable("screen.qofl.accounts.wait"), true);
		Login.run(minecraft, () -> {
			Login.DeviceCode code = Login.start();
			minecraft.execute(() -> {
				if (closed) return;
				minecraft.keyboardHandler.setClipboard(code.userCode());
				show(Component.translatable("screen.qofl.accounts.code", code.userCode()), true);
				Util.getPlatform().openUri(URI.create(code.url()));
			});
			Login.Session session = Login.finish(code, () -> closed);
			if (session != null) use(session);
		}, this::fail);
	}

	private void use(Accounts.Account account) {
		show(Component.translatable("screen.qofl.accounts.wait"), true);
		Login.run(minecraft, () -> use(Login.refresh(account)), this::fail);
	}

	private void use(Login.Session session) {
		// Saved first: Microsoft may already have replaced the old refresh token.
		minecraft.submit(() -> {
			try {
				Accounts.put(session.account());
			} catch (IOException e) {
				throw new IllegalStateException("Could not save the account");
			}
		}).join();
		Login.apply(minecraft, session).join();
		minecraft.execute(() -> show(Component.translatable("screen.qofl.accounts.done", session.account().name()), false));
	}

	private void remove(Accounts.Account account) {
		try {
			Accounts.remove(account);
			show(Component.empty(), false);
		} catch (IOException e) {
			fail("Could not save the accounts");
		}
	}

	private void fail(String message) {
		show(Component.literal(message), false);
	}

	private void show(Component text, boolean busy) {
		status = text;
		this.busy = busy;
		if (!closed) rebuildWidgets();
	}

	@Override
	public void onClose() {
		minecraft.setScreen(parent);
	}

	@Override
	public void removed() {
		closed = true;
	}
}
