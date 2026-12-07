package org.atriasoft.etranslate;

import java.io.IOException;
import java.nio.file.ClosedWatchServiceException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The language of the user's session, followed while the application runs: the desktop writes the user's
 * {@code locale.conf} ({@code $XDG_CONFIG_HOME/locale.conf}, {@code ~/.config/locale.conf} by default, the format of
 * systemd's {@code locale.conf(5)}) when the user changes the language, and this class watches it.
 *
 * <p>The parsing is {@link #parse(String)}; the watcher is a daemon thread that reads the file when it is created or
 * modified (a rename over it is a creation) and hands the language to an {@link Executor}, the UI thread of ewol.</p>
 */
final class SessionLanguage {
	private static final Logger LOGGER = LoggerFactory.getLogger(SessionLanguage.class);
	/** The time without event after which the file is read: a writer that does not rename leaves it half written. */
	private static final long SETTLE_MS = 100L;
	/** The variables that name the language, the strongest first. */
	private static final String[] VARIABLES = { "LC_ALL", "LC_MESSAGES", "LANG" };

	/** The file the desktop writes: {@code $XDG_CONFIG_HOME/locale.conf}, else {@code ~/.config/locale.conf}. */
	static Path defaultFile() {
		final String xdg = System.getenv("XDG_CONFIG_HOME");
		if (xdg != null && !xdg.isBlank() && Path.of(xdg).isAbsolute()) {
			return Path.of(xdg, "locale.conf");
		}
		return Path.of(System.getProperty("user.home", ""), ".config", "locale.conf");
	}

	/**
	 * The language a {@code locale.conf} names: the first non-empty value of {@code LC_ALL}, {@code LC_MESSAGES},
	 * {@code LANG}, read as a language ({@code fr_FR.UTF-8} is French). Lines are {@code KEY=value} (the value may be
	 * in quotes), {@code #} and {@code ;} start a comment, a variable written twice keeps its last value.
	 * @param content the text of the file
	 * @return the upper-case code of the language ("FR"), empty for none ({@code C}, {@code POSIX}, nothing set)
	 */
	static String parse(final String content) {
		final String[] values = new String[VARIABLES.length];
		for (final String rawLine : content.split("\\R")) {
			String line = rawLine.strip();
			if (line.isEmpty() || line.charAt(0) == '#' || line.charAt(0) == ';') {
				continue;
			}
			if (line.startsWith("export ")) {
				line = line.substring("export ".length()).stripLeading();
			}
			final int equal = line.indexOf('=');
			if (equal <= 0) {
				continue;
			}
			final String key = line.substring(0, equal).strip();
			for (int iii = 0; iii < VARIABLES.length; iii++) {
				if (VARIABLES[iii].equals(key)) {
					values[iii] = unquote(line.substring(equal + 1).strip());
				}
			}
		}
		for (final String value : values) {
			if (value != null && !value.isEmpty()) {
				return ETranslate.normalizeLanguage(value);
			}
		}
		return "";
	}

	private static String unquote(final String value) {
		if (value.length() >= 2) {
			final char first = value.charAt(0);
			if ((first == '"' || first == '\'') && value.charAt(value.length() - 1) == first) {
				return value.substring(1, value.length() - 1).strip();
			}
		}
		return value;
	}

	private final Path file;
	private final Executor uiThread;
	private final WatchService service;
	private final Thread thread;

	/**
	 * Start watching the directory of a file.
	 * @param file the {@code locale.conf}
	 * @param uiThread where the language is applied
	 * @return the watcher, null when the directory does not exist or can not be watched (nothing to follow)
	 */
	static SessionLanguage start(final Path file, final Executor uiThread) {
		final Path absolute = file.toAbsolutePath();
		final Path dir = absolute.getParent();
		if (dir == null || !Files.isDirectory(dir)) {
			LOGGER.debug("No directory '{}': the session language is not followed", dir);
			return null;
		}
		try {
			final WatchService service = FileSystems.getDefault().newWatchService();
			try {
				dir.register(service, StandardWatchEventKinds.ENTRY_CREATE, StandardWatchEventKinds.ENTRY_MODIFY);
			} catch (final IOException | RuntimeException e) {
				service.close();
				throw e;
			}
			final SessionLanguage watcher = new SessionLanguage(absolute, uiThread, service);
			watcher.thread.start();
			LOGGER.debug("Follow the session language in '{}'", absolute);
			return watcher;
		} catch (final IOException | RuntimeException e) {
			LOGGER.warn("Can not watch '{}', the session language is not followed: {}", dir, e.toString());
			return null;
		}
	}

	private SessionLanguage(final Path file, final Executor uiThread, final WatchService service) {
		this.file = file;
		this.uiThread = uiThread;
		this.service = service;
		this.thread = new Thread(this::run, "ewol-session-language");
		this.thread.setDaemon(true);
	}

	/** Stop the watch. */
	void stop() {
		try {
			this.service.close();
		} catch (final IOException e) {
			LOGGER.debug("Can not close the watch of '{}': {}", this.file, e.toString());
		}
	}

	private boolean concerns(final WatchKey key) {
		boolean found = false;
		for (final WatchEvent<?> event : key.pollEvents()) {
			if (event.kind() == StandardWatchEventKinds.OVERFLOW) {
				found = true;
			} else if (event.context() instanceof Path && this.file.getFileName().equals(event.context())) {
				found = true;
			}
		}
		return found;
	}

	private void run() {
		try {
			while (true) {
				WatchKey key = this.service.take();
				boolean changed = concerns(key);
				key.reset();
				// let the writer finish: read once after the events stopped
				while (changed) {
					key = this.service.poll(SETTLE_MS, TimeUnit.MILLISECONDS);
					if (key == null) {
						break;
					}
					concerns(key);
					key.reset();
				}
				if (changed) {
					readAndPost();
				}
			}
		} catch (final ClosedWatchServiceException e) {
			LOGGER.debug("The watch of '{}' is closed", this.file);
		} catch (final InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	private void readAndPost() {
		final String language;
		try {
			language = parse(Files.readString(this.file));
		} catch (final IOException | RuntimeException e) {
			LOGGER.warn("Can not read '{}', the language stays: {}", this.file, e.toString());
			return;
		}
		this.uiThread.execute(() -> ETranslate.applySessionLanguage(language));
	}
}
