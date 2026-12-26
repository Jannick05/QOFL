package qofl;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.zip.ZipFile;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.VersionParsingException;
import net.fabricmc.loader.api.metadata.ModOrigin;
import net.fabricmc.loader.api.metadata.version.VersionPredicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Downloads the newest GitHub release in the background; Swap installs it when the game closes, as Windows locks the jar until then. */
final class Updater {
	private static final Logger LOGGER = LoggerFactory.getLogger("QOFL");
	private static final String LATEST = "https://api.github.com/repos/Jannick05/QOFL/releases/latest";

	private Updater() {
	}

	static void start() {
		FabricLoader loader = FabricLoader.getInstance();
		ModContainer mod = loader.getModContainer("qofl").orElseThrow();
		if (loader.isDevelopmentEnvironment() || mod.getOrigin().getKind() != ModOrigin.Kind.PATH) return;
		Path jar = mod.getOrigin().getPaths().get(0).toAbsolutePath();
		Version current = mod.getMetadata().getVersion();
		Path download = loader.getGameDir().resolve("qofl-update.jar").toAbsolutePath();
		Thread.ofVirtual().name("QOFL updater").start(() -> {
			try {
				String version = download(LATEST, current, download);
				if (version == null) return;
				String java = ProcessHandle.current().info().command().orElseThrow();
				String name = jar.getFileName().toString().replace(current.getFriendlyString(), version);
				ProcessBuilder swap = new ProcessBuilder(java, "-cp", download.toString(), "qofl.Swap",
					Long.toString(ProcessHandle.current().pid()), download.toString(), jar.toString(), jar.resolveSibling(name).toString())
					.redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD);
				Runtime.getRuntime().addShutdownHook(new Thread(() -> {
					try {
						swap.start();
					} catch (IOException e) {
						LOGGER.warn("Could not install the update", e);
					}
				}));
				LOGGER.info("Version {} is installed when the game closes", version);
				Minecraft client = Minecraft.getInstance();
				client.execute(() -> SystemToast.add(client.getToastManager(), new SystemToast.SystemToastId(),
					Component.literal("QOFL " + version), Component.translatable("toast.qofl.update")));
			} catch (Exception e) {
				// No internet or no release must never disturb the game.
				LOGGER.warn("Could not check for updates: {}", e.toString());
			}
		});
	}

	/** Saves the latest release to target and returns its version, or null when there is nothing newer for this Minecraft. */
	static String download(String url, Version current, Path target)
		throws IOException, InterruptedException, VersionParsingException, GeneralSecurityException {
		try (HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(15)).build()) {
			JsonObject release = JsonParser.parseString(new String(get(http, url), StandardCharsets.UTF_8)).getAsJsonObject();
			String version = release.get("tag_name").getAsString().replaceFirst("^v", "");
			if (Version.parse(version).compareTo(current) <= 0) return null;
			for (JsonElement element : release.getAsJsonArray("assets")) {
				JsonObject asset = element.getAsJsonObject();
				if (!asset.get("name").getAsString().equals("qofl-" + version + ".jar")) continue;
				byte[] jar = get(http, asset.get("browser_download_url").getAsString());
				String digest = "sha256:" + HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(jar));
				if (!digest.equals(asset.get("digest").getAsString())) throw new IOException("The download is damaged");
				Files.write(target, jar);
				return fitsMinecraft(target) ? version : null;
			}
			throw new IOException("Release " + version + " has no jar");
		}
	}

	private static boolean fitsMinecraft(Path jar) throws IOException, VersionParsingException {
		try (ZipFile zip = new ZipFile(jar.toFile());
			var reader = new InputStreamReader(zip.getInputStream(zip.getEntry("fabric.mod.json")), StandardCharsets.UTF_8)) {
			String wanted = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("depends").get("minecraft").getAsString();
			return VersionPredicate.parse(wanted).test(FabricLoader.getInstance().getModContainer("minecraft").orElseThrow().getMetadata().getVersion());
		}
	}

	private static byte[] get(HttpClient http, String url) throws IOException, InterruptedException {
		HttpResponse<byte[]> response = http.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(60)).build(), HttpResponse.BodyHandlers.ofByteArray());
		if (response.statusCode() != 200) throw new IOException("GitHub answered with error " + response.statusCode());
		return response.body();
	}
}
