package test.atriasoft.ewol.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

/**
 * The transparent parts of an {@code Image} show what is behind them, whatever the widgets drawn before it left in the
 * state of OpenGL (a button, a text and an icon switch the blending off when they end). The widgets are drawn for real
 * by OpenGL in {@link ImageRender}, in a virtual X server ({@code xvfb-run}) with the software OpenGL of Mesa. The window is
 * the SDL3 window of gale (since its lot S5.4: SDL's x11 driver, one sample like the AWT canvas it replaced, no session bus, the
 * pointer parked in a corner of the screen, as {@code tools/ui-reference.sh} does): the test is skipped when {@code xvfb-run},
 * {@code xdotool} or libSDL3 is not installed, and never opens a window on a screen.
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

	/** Whether libSDL3 is installed: the window of gale is SDL3's, which refuses to open without it. */
	private static boolean hasSdl3() {
		for (final String folder : List.of("/usr/lib", "/usr/lib64", "/usr/lib/x86_64-linux-gnu", "/lib", "/lib64", "/usr/local/lib")) {
			if (Files.exists(Path.of(folder, "libSDL3.so.0"))) {
				return true;
			}
		}
		try {
			final Process process = new ProcessBuilder("ldconfig", "-p").redirectErrorStream(true).start();
			final String listing = new String(process.getInputStream().readAllBytes());
			process.waitFor();
			return listing.contains("libSDL3.so.0");
		} catch (final IOException e) {
			return false;
		} catch (final InterruptedException e) {
			Thread.currentThread().interrupt();
			return false;
		}
	}

	@Test
	void theTransparentPartsOfABitmapShowTheBackground() throws IOException, InterruptedException {
		assumeTrue(isInstalled("xvfb-run"), "xvfb-run is not installed: no virtual screen to draw on");
		assumeTrue(isInstalled("xdotool"), "xdotool is not installed: the pointer cannot be parked outside the SDL window");
		assumeTrue(hasSdl3(), "libSDL3.so.0 is not installed: the window of gale is SDL3's");
		final Path log = Files.createTempFile("image-render", ".log");
		// a runtime directory of its own, empty: nothing of the session bus of the user is reached
		final Path runtime = Files.createTempDirectory("image-render-xdg", PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
		try {
			final String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
			// the pointer of the X server starts at the middle of the screen, over the window: it is parked in the corner (the screen is 1280x720)
			final ProcessBuilder builder = new ProcessBuilder(List.of("xvfb-run", "-a", "-s",
					"-screen 0 1280x720x24 -ac +extension GLX +render -noreset -nolisten tcp", "sh", "-c",
					"xdotool mousemove 1279 719 && exec \"$@\"", "sh", java, "-Xmx512m",
					"--enable-native-access=ALL-UNNAMED", "-Dgale.backend=gl", "-Dgale.window=sdl", "-Dgale.gl.samples=1", "-Dewol.lang=en", "-cp",
					System.getProperty("java.class.path"), ImageRender.class.getName()));
			builder.environment().remove("WAYLAND_DISPLAY");
			builder.environment().remove("XMODIFIERS");
			builder.environment().remove("GTK_IM_MODULE");
			builder.environment().remove("QT_IM_MODULE");
			builder.environment().remove("SDL_IM_MODULE");
			builder.environment().put("XDG_RUNTIME_DIR", runtime.toString());
			builder.environment().put("DBUS_SESSION_BUS_ADDRESS", "unix:path=" + runtime + "/nobus");
			builder.environment().put("DBUS_SYSTEM_BUS_ADDRESS", "unix:path=" + runtime + "/nosystembus");
			builder.environment().put("NO_AT_BRIDGE", "1");
			builder.environment().put("SDL_VIDEO_DRIVER", "x11");
			builder.environment().put("SDL_VIDEO_ALLOW_SCREENSAVER", "1");
			builder.environment().put("__GLX_VENDOR_LIBRARY_NAME", "mesa");
			if (Files.exists(Path.of("/usr/share/glvnd/egl_vendor.d/50_mesa.json"))) {
				builder.environment().put("__EGL_VENDOR_LIBRARY_FILENAMES", "/usr/share/glvnd/egl_vendor.d/50_mesa.json");
			}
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
			try {
				Files.deleteIfExists(runtime);
			} catch (final IOException e) {
				// something was left in it: a temporary folder, the system cleans it
			}
		}
	}
}
