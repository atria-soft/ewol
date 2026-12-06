/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.theme;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Reads the light or dark preference of the system, through the tools the system has (subprocesses: no Java
 * dependency).
 *
 * <p><b>Linux</b>, in this order, the first source that tells wins:</p>
 * <ol>
 *   <li>the freedesktop portal, key {@code org.freedesktop.appearance color-scheme} (1 dark, 2 light, 0 no
 *       preference), read through {@code gdbus}, else {@code busctl}, else {@code dbus-send};</li>
 *   <li>{@code gsettings get org.gnome.desktop.interface color-scheme} ({@code prefer-dark}, {@code prefer-light},
 *       {@code default});</li>
 *   <li>{@code gsettings get org.gnome.desktop.interface gtk-theme}: dark when the name contains "dark";</li>
 *   <li>else light.</li>
 * </ol>
 * <p><b>macOS</b>: {@code defaults read -g AppleInterfaceStyle} ({@code Dark}). <b>Windows</b>: the registry value
 * {@code AppsUseLightTheme}. Anything else, or a tool that is missing, gives light.</p>
 *
 * <p>The commands go through a {@link Commands} (a test gives its own: no process starts).</p>
 */
public final class SystemThemeReader implements SystemThemeProbe {
	private static final Logger LOGGER = LoggerFactory.getLogger(SystemThemeReader.class);
	/** The longest a command may run: a stuck tool must not hold the watcher. */
	private static final long COMMAND_TIMEOUT_SECONDS = 3;
	private static final Pattern PORTAL_VALUE = Pattern.compile("(?:uint32|\\bu)\\s+(\\d+)");
	private static final Pattern WINDOWS_VALUE = Pattern.compile("AppsUseLightTheme\\s+REG_DWORD\\s+0x([0-9a-fA-F]+)");
	private static final String GSETTINGS_SCHEMA = "org.gnome.desktop.interface";

	/** How long the reader leaves the portal alone after it failed or timed out (a stuck portal answers no better). */
	public static final Duration PORTAL_BACKOFF = Duration.ofMinutes(1);

	/** What came of a command. */
	public enum Status {
		/** It ran and exited normally: the output is its standard output. */
		OK,
		/** The tool is not installed (it could not start): another tool may do. */
		MISSING,
		/** It started but took too long or exited with an error: the same service behind it is probably stuck. */
		FAILED
	}

	/**
	 * The outcome of a command.
	 * @param status how it went
	 * @param output its standard output ({@link Status#OK} only, else empty)
	 */
	public record Result(Status status, String output) {
		/**
		 * @param output what the command wrote
		 * @return a command that ran
		 */
		public static Result ok(final String output) {
			return new Result(Status.OK, output == null ? "" : output);
		}

		/** @return a tool that is not installed */
		public static Result missing() {
			return new Result(Status.MISSING, "");
		}

		/** @return a command that took too long or exited with an error */
		public static Result failed() {
			return new Result(Status.FAILED, "");
		}
	}

	/** How a command runs. */
	@FunctionalInterface
	public interface Commands {
		/**
		 * @param command the program and its arguments
		 * @return its output, or why there is none (not installed, or failed or too slow)
		 */
		Result run(List<String> command);
	}

	private final Commands commands;
	private final String os;
	private final LongSupplier nanos;
	private long portalRetryAt;
	private boolean portalBackedOff;

	/**
	 * A reader that runs the commands it needs.
	 * @param commands how a command runs (not null)
	 * @param os the name of the operating system, as {@code os.name} gives it ("Linux", "Mac OS X", "Windows 11")
	 */
	public SystemThemeReader(final Commands commands, final String os) {
		this(commands, os, System::nanoTime);
	}

	/**
	 * A reader with a clock of its own (a test moves the time of the portal back-off).
	 * @param commands how a command runs (not null)
	 * @param os the name of the operating system
	 * @param nanos the clock, in nanoseconds
	 */
	public SystemThemeReader(final Commands commands, final String os, final LongSupplier nanos) {
		if (commands == null || nanos == null) {
			throw new IllegalArgumentException("A SystemThemeReader needs the way commands run and a clock");
		}
		this.commands = commands;
		this.os = os == null ? "" : os.toLowerCase(Locale.ROOT);
		this.nanos = nanos;
	}

	/** The output of a command that ran, null otherwise. */
	private String output(final List<String> command) {
		final Result result = this.commands.run(command);
		return result.status() == Status.OK ? result.output() : null;
	}

	/**
	 * The reader of this machine: its real commands, its operating system.
	 * @return the reader
	 */
	public static SystemThemeReader system() {
		return new SystemThemeReader(SystemThemeReader::runProcess, System.getProperty("os.name", ""));
	}

	@Override
	public boolean isDark() {
		if (this.os.contains("linux") || this.os.contains("bsd")) {
			return readLinux();
		}
		if (this.os.contains("mac")) {
			final String style = output(List.of("defaults", "read", "-g", "AppleInterfaceStyle"));
			return style != null && style.trim().equalsIgnoreCase("dark");
		}
		if (this.os.contains("windows")) {
			final String value = output(List.of("reg", "query",
					"HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize", "/v", "AppsUseLightTheme"));
			return parseWindows(value) == Boolean.TRUE;
		}
		return false;
	}

	private boolean readLinux() {
		// the portal: the first tool that is there answers; "no preference" goes on to gsettings. A tool that is
		// there but fails or times out means the portal is stuck: the other tools would wait on it too, so none is
		// tried, and the portal is left alone for PORTAL_BACKOFF
		final Boolean fromPortal = readPortal();
		if (fromPortal != null) {
			return fromPortal;
		}
		final String scheme = output(List.of("gsettings", "get", GSETTINGS_SCHEMA, "color-scheme"));
		final Boolean fromScheme = parseColorScheme(scheme);
		if (fromScheme != null) {
			return fromScheme;
		}
		final String gtk = output(List.of("gsettings", "get", GSETTINGS_SCHEMA, "gtk-theme"));
		return gtk != null && gtk.toLowerCase(Locale.ROOT).contains("dark");
	}

	/** The portal's answer: true dark, false light, null for no preference, no tool, or a portal that is stuck. */
	private Boolean readPortal() {
		if (this.portalBackedOff && this.nanos.getAsLong() - this.portalRetryAt < 0) {
			return null;
		}
		final List<List<String>> portal = List.of(
				List.of("gdbus", "call", "--session", "--dest", "org.freedesktop.portal.Desktop", "--object-path",
						"/org/freedesktop/portal/desktop", "--method", "org.freedesktop.portal.Settings.Read",
						"org.freedesktop.appearance", "color-scheme"),
				List.of("busctl", "--user", "call", "org.freedesktop.portal.Desktop", "/org/freedesktop/portal/desktop",
						"org.freedesktop.portal.Settings", "Read", "ss", "org.freedesktop.appearance", "color-scheme"),
				List.of("dbus-send", "--session", "--print-reply", "--dest=org.freedesktop.portal.Desktop",
						"/org/freedesktop/portal/desktop", "org.freedesktop.portal.Settings.Read",
						"string:org.freedesktop.appearance", "string:color-scheme"));
		for (final List<String> command : portal) {
			final Result result = this.commands.run(command);
			if (result.status() == Status.MISSING) {
				continue;
			}
			if (result.status() == Status.FAILED) {
				this.portalBackedOff = true;
				this.portalRetryAt = this.nanos.getAsLong() + PORTAL_BACKOFF.toNanos();
				return null;
			}
			this.portalBackedOff = false;
			return parsePortal(result.output());
		}
		return null;
	}

	/**
	 * The answer of the portal for {@code color-scheme}, as {@code gdbus} ({@code (<<uint32 1>>,)}), {@code busctl}
	 * ({@code v v u 1}) or {@code dbus-send} ({@code variant variant uint32 1}) print it.
	 * @param output what the tool printed
	 * @return true for dark (1), false for light (2), null for no preference (0) or an answer it can not read
	 */
	static Boolean parsePortal(final String output) {
		if (output == null) {
			return null;
		}
		final Matcher match = PORTAL_VALUE.matcher(output);
		if (!match.find()) {
			return null;
		}
		return switch (match.group(1)) {
			case "1" -> Boolean.TRUE;
			case "2" -> Boolean.FALSE;
			default -> null;
		};
	}

	/**
	 * The {@code color-scheme} of gsettings.
	 * @param output what {@code gsettings get} printed ({@code 'prefer-dark'})
	 * @return true for dark, false for {@code prefer-light}, null for {@code default} or an unknown answer
	 */
	static Boolean parseColorScheme(final String output) {
		if (output == null) {
			return null;
		}
		final String text = output.toLowerCase(Locale.ROOT);
		if (text.contains("prefer-dark")) {
			return Boolean.TRUE;
		}
		if (text.contains("prefer-light")) {
			return Boolean.FALSE;
		}
		return null;
	}

	/**
	 * The registry value of Windows.
	 * @param output what {@code reg query} printed
	 * @return true for dark ({@code 0x0}), false for light, null when it can not be read
	 */
	static Boolean parseWindows(final String output) {
		if (output == null) {
			return null;
		}
		final Matcher match = WINDOWS_VALUE.matcher(output);
		if (!match.find()) {
			return null;
		}
		return Integer.parseInt(match.group(1), 16) == 0 ? Boolean.TRUE : Boolean.FALSE;
	}

	/** Run a program and read its standard output: not installed, failed or too slow, or what it wrote. */
	private static Result runProcess(final List<String> command) {
		Process process = null;
		try {
			// the input is a pipe closed at once (no /dev/null: Windows has none): the tool reads nothing
			process = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD).start();
			process.getOutputStream().close();
			// the answer is a few bytes: it fits the pipe, so the wait comes first and a stuck tool is cut at the timeout
			if (!process.waitFor(COMMAND_TIMEOUT_SECONDS, TimeUnit.SECONDS) || process.exitValue() != 0) {
				return Result.failed();
			}
			return Result.ok(new String(process.getInputStream().readNBytes(4096), StandardCharsets.UTF_8));
		} catch (final IOException ex) {
			// the tool is not installed
			return Result.missing();
		} catch (final InterruptedException ex) {
			Thread.currentThread().interrupt();
			return Result.failed();
		} catch (final RuntimeException ex) {
			LOGGER.debug("System theme: {} failed: {}", command.get(0), ex.toString());
			return Result.failed();
		} finally {
			if (process != null) {
				process.destroyForcibly();
			}
		}
	}
}
