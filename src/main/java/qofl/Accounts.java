package qofl;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.loader.api.FabricLoader;

/** Saved accounts. The file is plain text by choice: anyone who gets it can play as these accounts. */
final class Accounts {
	record Account(String name, UUID uuid, String refreshToken) {
		// Keeps the token out of logs.
		@Override
		public String toString() {
			return name;
		}
	}

	static final Path FILE = FabricLoader.getInstance().getGameDir().resolve("qofl-accounts-DO-NOT-SHARE.json");
	static final List<Account> LIST = new ArrayList<>();

	private Accounts() {
	}

	static void load() {
		LIST.clear();
		if (!Files.exists(FILE)) return;
		try {
			Account[] saved = new Gson().fromJson(Files.readString(FILE), Account[].class);
			if (saved == null) return;
			for (Account account : saved) {
				if (account != null && account.name != null && account.uuid != null && account.refreshToken != null) LIST.add(account);
			}
		} catch (IOException | JsonParseException e) {
			// Without the exception, because its message can quote the file.
			LogUtils.getLogger().warn("Could not read the saved accounts in {}", FILE);
		}
	}

	/** Adds the account, or updates it in place when it is already saved. */
	static void put(Account account) throws IOException {
		for (int i = 0; i < LIST.size(); i++) {
			if (LIST.get(i).uuid.equals(account.uuid)) {
				LIST.set(i, account);
				save();
				return;
			}
		}
		LIST.add(account);
		save();
	}

	static void remove(Account account) throws IOException {
		LIST.remove(account);
		save();
	}

	private static void save() throws IOException {
		// Written beside and then swapped in, so a crash cannot lose every login.
		Path temp = FILE.resolveSibling(FILE.getFileName() + ".tmp");
		Files.writeString(temp, new Gson().toJson(LIST));
		Files.move(temp, FILE, StandardCopyOption.REPLACE_EXISTING);
	}
}
