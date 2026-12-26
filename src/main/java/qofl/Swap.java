package qofl;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Runs as its own process from the downloaded jar, without Minecraft on the classpath.
 * Older versions start it by this name with these arguments, so neither may change.
 */
public final class Swap {
	private Swap() {
	}

	/** Arguments: game process id, downloaded jar, installed jar, new name for the installed jar. */
	public static void main(String[] args) throws IOException, InterruptedException {
		long game = Long.parseLong(args[0]);
		while (ProcessHandle.of(game).filter(ProcessHandle::isAlive).isPresent()) Thread.sleep(200);
		Path installed = Path.of(args[2]);
		// Not a .jar, so Fabric ignores it if this is interrupted.
		Path copy = installed.resolveSibling("qofl-update.tmp");
		Files.copy(Path.of(args[1]), copy, StandardCopyOption.REPLACE_EXISTING);
		// Replace first and rename after, so there is always exactly one QOFL jar.
		for (int attempt = 0; ; attempt++) {
			try {
				Files.move(copy, installed, StandardCopyOption.REPLACE_EXISTING);
				break;
			} catch (IOException e) {
				// Antivirus or a second game can hold the jar for a while.
				if (attempt == 20) {
					Files.delete(copy);
					throw e;
				}
				Thread.sleep(500);
			}
		}
		Files.move(installed, Path.of(args[3]), StandardCopyOption.REPLACE_EXISTING);
	}
}
