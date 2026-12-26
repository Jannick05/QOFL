package qofl;

import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.Version;

public class UpdaterTest implements FabricClientGameTest {
	private byte[] jar;
	private String digest;

	@Override
	public void runTest(ClientGameTestContext context) {
		try {
			HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
			String base = "http://127.0.0.1:" + server.getAddress().getPort();
			server.createContext("/", exchange -> {
				byte[] body = exchange.getRequestURI().getPath().equals("/jar") ? jar : """
					{"tag_name":"v1.0.10","assets":[{"name":"qofl-1.0.10.jar","browser_download_url":"%s/jar","digest":"%s"}]}"""
					.formatted(base, digest).getBytes();
				exchange.sendResponseHeaders(200, body.length);
				exchange.getResponseBody().write(body);
				exchange.close();
			});
			server.start();
			try {
				check(base);
			} finally {
				server.stop(0);
			}
		} catch (Exception e) {
			throw new AssertionError(e);
		}
	}

	private void check(String url) throws Exception {
		Path folder = Files.createTempDirectory("qofl-test");
		Path download = folder.resolve("download");
		serve("1.21.11");
		check(Updater.download(url, Version.parse("1.0.10"), download) == null && !Files.exists(download), "same version is left alone");
		check("1.0.10".equals(Updater.download(url, Version.parse("1.0.9"), download)), "1.0.10 is newer than 1.0.9");
		check(Arrays.equals(Files.readAllBytes(download), jar), "the whole jar is saved");

		Path mods = Files.createDirectory(folder.resolve("mods"));
		Path old = Files.writeString(mods.resolve("qofl-1.0.9.jar"), "old");
		Process game = new ProcessBuilder(ProcessHandle.current().info().command().orElseThrow(), "-version")
			.redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
		Swap.main(new String[] {Long.toString(game.pid()), download.toString(), old.toString(), mods.resolve("qofl-1.0.10.jar").toString()});
		try (var files = Files.list(mods)) {
			check(files.map(file -> file.getFileName().toString()).toList().equals(java.util.List.of("qofl-1.0.10.jar")), "only the new jar is left");
		}
		check(Arrays.equals(Files.readAllBytes(mods.resolve("qofl-1.0.10.jar")), jar), "the new jar is installed");

		serve("1.99");
		check(Updater.download(url, Version.parse("1.0.9"), download) == null, "another Minecraft version is skipped");
		digest = "sha256:00";
		try {
			Updater.download(url, Version.parse("1.0.9"), download);
		} catch (IOException e) {
			return;
		}
		throw new AssertionError("a damaged jar is refused");
	}

	private void serve(String minecraft) throws Exception {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
			zip.putNextEntry(new ZipEntry("fabric.mod.json"));
			zip.write("{\"depends\":{\"minecraft\":\"%s\"}}".formatted(minecraft).getBytes());
		}
		jar = bytes.toByteArray();
		digest = "sha256:" + HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(jar));
	}

	private static void check(boolean ok, String what) {
		if (!ok) throw new AssertionError(what);
	}
}
