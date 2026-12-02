package test.atriasoft.ewol;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * Ratchet guarding the goal "no org.lwjgl outside gale": the allowlist can only shrink.
 */
public class LwjglImportRatchetTest {
	private static final String SOURCE_FOLDER = "src/main";

	/** Files still importing org.lwjgl. Each entry is debt to remove by lot R1 of gale/doc/RENDER_BACKENDS.md. */
	private static final List<String> ALLOWED = Arrays.asList(
	);

	private static boolean importsLwjgl(final Path file) throws IOException {
		for (final String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
			final String trimmed = line.trim();
			if (trimmed.startsWith("import org.lwjgl") || trimmed.startsWith("import static org.lwjgl")) {
				return true;
			}
		}
		return false;
	}

	@Test
	public void noNewRawLwjglImport() throws IOException {
		final Path root = Paths.get(SOURCE_FOLDER);
		assertTrue(Files.isDirectory(root), "source folder not found: " + root.toAbsolutePath());
		final Set<String> found = new TreeSet<>();
		try (Stream<Path> walk = Files.walk(root)) {
			final List<Path> files = walk.filter(p -> p.toString().endsWith(".java")).collect(Collectors.toList());
			for (final Path file : files) {
				if (importsLwjgl(file)) {
					found.add(root.relativize(file).toString().replace('\\', '/'));
				}
			}
		}
		final List<String> errors = new ArrayList<>();
		for (final String path : found) {
			if (!ALLOWED.contains(path)) {
				errors.add("new raw LWJGL import in " + path + ": go through gale (see gale/doc/RENDER_BACKENDS.md)");
			}
		}
		for (final String path : ALLOWED) {
			if (!found.contains(path)) {
				errors.add(path + " no longer imports LWJGL: remove it from the allowlist");
			}
		}
		assertTrue(errors.isEmpty(), String.join("\n", errors));
	}
}
