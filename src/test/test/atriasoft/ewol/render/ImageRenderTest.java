package test.atriasoft.ewol.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

/**
 * The transparent parts of an {@code Image} show what is behind them, whatever the widgets drawn before it left in the
 * state of OpenGL (a button, a text and an icon switch the blending off when they end). The widgets are drawn for real
 * by OpenGL in {@link ImageRender}, in a virtual X server ({@code xvfb-run}) with the software OpenGL of Mesa: the
 * test is skipped when {@code xvfb-run} is not installed, and never opens a window on a screen.
 */
class ImageRenderTest {
	private static boolean isInstalled(final String program) {
		final String path = System.getenv("PATH");
		if (path == null) {
			return false;
		}
		for (final String folder : path.split(File.pathSeparator)) {
			if (Files.isExecutable(Path.of(folder, program))) {
				return true;
			}
		}
		return false;
	}

	@Test
	void theTransparentPartsOfABitmapShowTheBackground() throws IOException, InterruptedException {
		assumeTrue(isInstalled("xvfb-run"), "xvfb-run is not installed: no virtual screen to draw on");
		final Path log = Files.createTempFile("image-render", ".log");
		try {
			final String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
			final ProcessBuilder builder = new ProcessBuilder(List.of("xvfb-run", "-a", "-s",
					"-screen 0 1280x720x24 -ac +extension GLX +render -noreset -nolisten tcp", java, "-Xmx512m",
					"--enable-native-access=ALL-UNNAMED", "-Dgale.backend=gl", "-Dewol.lang=en", "-cp", System.getProperty("java.class.path"),
					ImageRender.class.getName()));
			builder.environment().remove("WAYLAND_DISPLAY");
			builder.environment().put("LIBGL_ALWAYS_SOFTWARE", "1");
			builder.environment().put("GALLIUM_DRIVER", "llvmpipe");
			builder.environment().put("LP_NUM_THREADS", "2");
			builder.redirectErrorStream(true);
			builder.redirectOutput(log.toFile());
			final Process process = builder.start();
			if (!process.waitFor(90, TimeUnit.SECONDS)) {
				process.descendants().forEach(ProcessHandle::destroyForcibly);
				process.destroyForcibly();
				process.waitFor();
				throw new AssertionError("no picture in 90 s:\n" + Files.readString(log));
			}
			final String output = Files.readString(log);
			assertEquals(0, process.exitValue(), "the pixels of the picture:\n" + output);
		} finally {
			Files.deleteIfExists(log);
		}
	}
}
