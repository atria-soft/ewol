/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.theme;

import java.nio.file.Path;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;
import java.util.function.LongSupplier;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Uri;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.internal.OwnerListeners;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The current theme of the application, and the styles the application
 * defined on top of every theme.
 * <pre>{@code
 * ThemeManager.set(Theme.DARK);                                    // every widget takes its style again
 * ThemeManager.defineStyle("Button.success", StyleDefinition.create()
 *         .extend("Button.primary").set("background", "@success"));
 * button.style("Button.success");
 * }</pre>
 * <p>
 * Switching theme ({@link #set(Theme)}) bumps a generation number: every
 * widget compares it with the one it was drawn with, takes its style again,
 * is laid out and drawn again (the {@code EwolContext} asks for a new layout
 * of the window on {@link #onChange}). The values an application
 * set on a widget ({@code setBackground}...) are not the theme's: they stay.
 * <p>
 * Threads: {@link #set}, {@link #load}, {@link #defineStyle} and
 * {@link #removeStyle} may be called from any thread. The theme is swapped
 * under a lock; the {@code EwolContext} only notes the change and posts the
 * new layout of its window to gale ({@code requestLayout}), which runs it
 * serialized with the drawing, and the widgets read their new style when they
 * are drawn. The listeners of {@link #onChange} run on the thread
 * that made the change: one that touches widgets needs the change made where
 * gale runs the events (an event callback), serialized with the drawing too.
 * <p>
 * The first theme is {@code light}, or the built-in one named by the system
 * property {@code ewol.theme} ({@code -Dewol.theme=dark}).
 */
public final class ThemeManager {
	private static final Logger LOGGER = LoggerFactory.getLogger(ThemeManager.class);
	/** The listeners of {@link #onChange}, alive as long as their owner. */
	private static final OwnerListeners<Theme> CHANGE_LISTENERS = new OwnerListeners<>("ThemeManager.onChange");
	private static final OwnerListeners<Boolean> ANIMATIONS_LISTENERS = new OwnerListeners<>("ThemeManager.onAnimationsChange");
	private static final Map<String, StyleDefinition> APP_STYLES = new LinkedHashMap<>();
	private static Theme base = null;
	private static Theme effective = null;
	private static volatile long generation = 1;

	/**
	 * Listen to the changes of the theme (a new theme, a style defined or removed) for as long as {@code owner} lives:
	 * the owner is held weakly and given back to the listener, which must not capture it (a listener that captures
	 * its owner keeps it alive for ever). A widget that only redraws needs nothing: it takes its new style when it is
	 * drawn ({@code onThemeChange()}).
	 *
	 * <pre>{@code
	 * ThemeManager.onChange(this, (self, theme) -> self.showThemeName(theme.getName()));
	 * }</pre>
	 *
	 * The listener may be called on any thread (the one that changed the theme): it must not touch the widgets, only
	 * ask for a redraw or a layout.
	 * @param owner the object the listener works for, held weakly (not null)
	 * @param listener called with the owner and the new theme (not null)
	 * @param <O> the type of the owner
	 * @return the subscription that removes the listener before its owner goes
	 */
	public static <O> Subscription onChange(final O owner, final BiConsumer<? super O, ? super Theme> listener) {
		return CHANGE_LISTENERS.add(owner, listener);
	}

	/**
	 * The current theme, with the styles of the application merged in.
	 * @return the theme
	 */
	public static synchronized Theme get() {
		if (effective == null) {
			base = defaultTheme();
			effective = base.withStyles(APP_STYLES);
		}
		return effective;
	}

	private static Theme defaultTheme() {
		final String wanted = System.getProperty("ewol.theme", Theme.LIGHT);
		try {
			return Theme.builtin(wanted);
		} catch (final IllegalArgumentException ex) {
			LOGGER.error("Can not load the theme '{}', fall back on '{}': {}", wanted, Theme.LIGHT, ex.getMessage());
			return Theme.builtin(Theme.LIGHT);
		}
	}

	/**
	 * The current theme as set, without the styles of the application.
	 * @return the theme
	 */
	public static synchronized Theme getBase() {
		get();
		return base;
	}

	/**
	 * Switch to a theme: every widget takes its new style, laid out and drawn again.
	 * @param theme the theme (not null)
	 */
	public static void set(final Theme theme) {
		if (theme == null) {
			throw new IllegalArgumentException("A theme can not be null");
		}
		// a theme chosen by hand ends the following of the system
		stopFollowingSystem();
		apply(theme);
	}

	private static void apply(final Theme theme) {
		final Theme current;
		synchronized (ThemeManager.class) {
			base = theme;
			effective = base.withStyles(APP_STYLES);
			generation++;
			current = effective;
		}
		LOGGER.debug("Theme set: {}", theme.getName());
		CHANGE_LISTENERS.emit(current);
	}

	/**
	 * Switch to a built-in theme.
	 * @param builtinName {@link Theme#LIGHT} or {@link Theme#DARK}
	 */
	public static void set(final String builtinName) {
		set(Theme.builtin(builtinName));
	}

	/**
	 * Read a theme pack (or the theme file) of an application and switch to it: every widget restyles itself. Its
	 * problems are logged, and kept in {@link Theme#validate()}.
	 * @param uri a folder holding {@code theme.json} and its files ({@code DATA:/theme/medieval}), a {@code .json} file,
	 *     or a {@code .zip} on the disk; it may extend a built-in theme or another pack
	 * @return the theme read
	 * @throws IllegalArgumentException if the theme can not be read (the current theme stays)
	 */
	public static Theme load(final Uri uri) {
		final Theme theme = Theme.load(uri);
		set(theme);
		return theme;
	}

	/**
	 * Read a theme pack from the disk and switch to it, as {@link #load(Uri)}.
	 * @param pack a folder holding {@code theme.json} and its files, a {@code .zip} of the same tree, or a
	 *     {@code .json} file
	 * @return the theme read
	 * @throws IllegalArgumentException if the theme can not be read (the current theme stays)
	 */
	public static Theme load(final Path pack) {
		final Theme theme = Theme.load(pack);
		set(theme);
		return theme;
	}

	/**
	 * Check a theme pack without switching to it: every problem a {@link #load(Uri)} would log (an unknown key with the
	 * nearest known one, a value that does not fit its key, a missing file).
	 * @param uri the pack, as {@link #load(Uri)} reads it
	 * @return the problems, empty when the pack is clean; a pack that can not be read gives one problem
	 */
	public static List<String> validate(final Uri uri) {
		try {
			return Theme.load(uri).validate();
		} catch (final RuntimeException ex) {
			return List.of(ex.getMessage());
		}
	}

	/**
	 * Check a theme pack on the disk without switching to it, as {@link #validate(Uri)}.
	 * @param pack a folder, a {@code .zip} or a {@code .json} file
	 * @return the problems, empty when the pack is clean
	 */
	public static List<String> validate(final Path pack) {
		try {
			return Theme.load(pack).validate();
		} catch (final RuntimeException ex) {
			return List.of(ex.getMessage());
		}
	}

	/**
	 * Define a named style of the application ("modèle"), kept over theme
	 * switches; its references resolve against the current theme. A name the
	 * theme has already ({@code "Button"}) is merged property by property on top
	 * of the theme's style.
	 * @param name the name, given to {@code Widget.setStyleName}
	 * @param definition the style
	 */
	public static void defineStyle(final String name, final StyleDefinition definition) {
		final Theme current;
		synchronized (ThemeManager.class) {
			APP_STYLES.put(name, definition.copy());
			get();
			effective = base.withStyles(APP_STYLES);
			generation++;
			current = effective;
		}
		CHANGE_LISTENERS.emit(current);
	}

	/**
	 * Remove a style the application defined.
	 * @param name its name
	 */
	public static void removeStyle(final String name) {
		final Theme current;
		synchronized (ThemeManager.class) {
			if (APP_STYLES.remove(name) == null) {
				return;
			}
			get();
			effective = base.withStyles(APP_STYLES);
			generation++;
			current = effective;
		}
		CHANGE_LISTENERS.emit(current);
	}

	/**
	 * Back to the default theme, without the styles of the application (tests).
	 */
	public static void reset() {
		stopFollowingSystem();
		systemProbe = null;
		systemPollPeriod = SYSTEM_POLL_PERIOD;
		synchronized (ThemeManager.class) {
			APP_STYLES.clear();
			base = null;
			effective = null;
			generation++;
		}
		CHANGE_LISTENERS.emit(get());
	}

	/**
	 * Every widget takes its style, size and look again, as after a switch of theme, with the same theme: the UI scale
	 * changed ({@code Ewol.setUiScale}). Bumps the generation and tells the listeners of {@link #onChange}
	 * (the context lays the window out again and draws it).
	 */
	public static void refresh() {
		final Theme current;
		synchronized (ThemeManager.class) {
			generation++;
			current = effective;
		}
		CHANGE_LISTENERS.emit(current != null ? current : get());
	}

	/**
	 * The number of the current theme: it changes at each switch.
	 * @return the generation
	 */
	public static long generation() {
		return generation;
	}

	/**
	 * A style of the current theme.
	 * @param name its name
	 * @return the style (see {@link Theme#style})
	 */
	public static Style style(final String name) {
		return get().style(name);
	}

	/**
	 * A color of the current palette.
	 * @param token its name ("primary", "text"...)
	 * @param fallback the color if the palette has no such entry
	 * @return the color
	 */
	public static Color color(final String token, final Color fallback) {
		return get().color(token, fallback);
	}

	/**
	 * A metric of the current theme.
	 * @param name its name ("spacing", "radius"...)
	 * @param fallback the value if the theme has no such metric
	 * @return the value
	 */
	public static float metric(final String name, final float fallback) {
		return get().metric(name, fallback);
	}

	/**
	 * The image of an icon in the current theme ({@link Theme#iconUri(String)}): the theme's own, else ewol's.
	 * @param name the name of the icon ("check", "arrow-down"...)
	 * @return its image
	 */
	public static Uri iconUri(final String name) {
		return get().iconUri(name);
	}

	private static volatile SoundPlayer soundPlayer = null;
	private static volatile boolean animations = true;
	private static volatile LongSupplier clock = System::nanoTime;

	/**
	 * Set what plays the sounds of the interface (the {@code sound-*} keys of the styles, see {@link SoundPlayer}):
	 * ewol plays nothing itself. {@code ThemeManager.setSoundPlayer(sound -> mixer.play(sound))}.
	 * @param player the player, null for a silent interface (the default)
	 */
	public static void setSoundPlayer(final SoundPlayer player) {
		soundPlayer = player;
	}

	/** @return the player of the sounds of the interface, null when it is silent */
	public static SoundPlayer getSoundPlayer() {
		return soundPlayer;
	}

	/**
	 * Play the sound a style gives to an event, when a player is set and the style names one ({@code none} or no key:
	 * nothing). An exception of the player is logged, never thrown.
	 * @param style the style of the widget
	 * @param key the sound key ({@link SoundPlayer#CLICK_KEY}...)
	 * @param state the state of the widget (a mask of {@link StyleState} bits)
	 */
	public static void playSound(final Style style, final String key, final int state) {
		final SoundPlayer player = soundPlayer;
		if (player == null || style == null) {
			return;
		}
		if (!(style.get(key, state) instanceof final Uri sound)) {
			return;
		}
		try {
			player.play(sound);
		} catch (final Throwable ex) {
			LOGGER.error("The sound player failed on {} ({} of the style '{}')", sound, key, style.getName(), ex);
		}
	}

	/**
	 * Turn the animated transitions on or off (the {@code transition} and {@code open-animation} keys of the themes):
	 * off, every change of state is instant. On by default; a test without a screen ({@code HeadlessUi}) turns them
	 * off, so that what it reads does not depend on time.
	 * @param enabled true to animate
	 */
	public static void setAnimations(final boolean enabled) {
		final boolean changed = animations != enabled;
		animations = enabled;
		if (changed) {
			ANIMATIONS_LISTENERS.emit(enabled);
		}
	}

	/**
	 * Listen to the animations being turned on or off ({@link #setAnimations(boolean)}), for what runs by itself (a
	 * spinner) and has to start or stop. Same rules as {@link #onChange}: the owner is held weakly, the listener may
	 * be called on any thread, so it only asks for a layout or a redraw.
	 * @param owner the object the listener works for, held weakly (not null)
	 * @param listener called with the owner and whether the animations are on (not null)
	 * @param <O> the type of the owner
	 * @return the subscription that removes the listener before its owner goes
	 */
	public static <O> Subscription onAnimationsChange(final O owner, final BiConsumer<? super O, ? super Boolean> listener) {
		return ANIMATIONS_LISTENERS.add(owner, listener);
	}

	/** @return whether the transitions are animated */
	public static boolean isAnimations() {
		return animations;
	}

	/**
	 * The clock of the animations, in nanoseconds ({@link System#nanoTime()} by default): a test sets its own to read
	 * a transition at a given time.
	 * @param nanos the clock, null for the system's
	 */
	public static void setAnimationClock(final LongSupplier nanos) {
		clock = nanos == null ? System::nanoTime : nanos;
	}

	/** @return the time of the animations, in nanoseconds */
	public static long animationTime() {
		return clock.getAsLong();
	}

	// ========================================================================
	// Following the light or dark preference of the system
	// ========================================================================

	/** How often the watcher asks the system, by default. */
	public static final Duration SYSTEM_POLL_PERIOD = Duration.ofSeconds(3);
	private static volatile SystemThemeProbe systemProbe = null;
	private static volatile Duration systemPollPeriod = SYSTEM_POLL_PERIOD;
	private static SystemFollower follower = null;

	/**
	 * Follow the light or dark preference of the system: the theme is {@code light} while the system is light, and
	 * {@code dark} when it goes dark, now and at each change (the user switches the desktop, the sun sets). It reads
	 * the preference with {@link SystemThemeReader} (Linux: the freedesktop portal through {@code gdbus} /
	 * {@code busctl} / {@code dbus-send}, else {@code gsettings}, else light; macOS and Windows: their own setting).
	 *
	 * <pre>{@code
	 * ThemeManager.followSystem(Theme.load(DATA_THEME_LIGHT), Theme.load(DATA_THEME_DARK));
	 * ThemeManager.followSystem();                 // the built-in light and dark themes
	 * }</pre>
	 *
	 * <p>The call returns at once and asks nothing on the calling thread (a desktop service that hangs must not freeze
	 * the UI): the current theme stays until the first answer. A daemon watcher asks the system right away, then every
	 * {@link #SYSTEM_POLL_PERIOD} (a subprocess, a few milliseconds), and applies each theme on the UI thread
	 * ({@code Ewol.runLater}). It stops with the subscription, {@link #stopFollowingSystem()}, a theme chosen with
	 * {@link #set(Theme)} or {@link #reset()}. Following again replaces the previous pair.</p>
	 * @param light the theme of a light system (not null)
	 * @param dark the theme of a dark system (not null)
	 * @return the subscription that stops following the system
	 * @throws IllegalArgumentException for a null theme
	 */
	public static Subscription followSystem(final Theme light, final Theme dark) {
		if (light == null || dark == null) {
			throw new IllegalArgumentException("followSystem needs a light theme and a dark theme");
		}
		final SystemThemeProbe probe = systemProbe != null ? systemProbe : SystemThemeReader.system();
		final SystemFollower next;
		final SystemFollower previous;
		synchronized (ThemeManager.class) {
			previous = follower;
			next = new SystemFollower(light, dark, probe, systemPollPeriod);
			follower = next;
		}
		if (previous != null) {
			previous.stop();
		}
		next.start();
		return () -> {
			synchronized (ThemeManager.class) {
				if (follower != next) {
					return;
				}
				follower = null;
			}
			next.stop();
		};
	}

	/**
	 * Follow the system with the built-in themes {@link Theme#LIGHT} and {@link Theme#DARK}.
	 * @return the subscription that stops following the system
	 * @see #followSystem(Theme, Theme)
	 */
	public static Subscription followSystem() {
		return followSystem(Theme.builtin(Theme.LIGHT), Theme.builtin(Theme.DARK));
	}

	/**
	 * Stop following the system: the theme stays as it is, the watcher stops. Does nothing when it was not followed.
	 */
	public static void stopFollowingSystem() {
		final SystemFollower old;
		synchronized (ThemeManager.class) {
			old = follower;
			follower = null;
		}
		if (old != null) {
			old.stop();
		}
	}

	/**
	 * @return true while the theme follows the system ({@link #followSystem(Theme, Theme)})
	 */
	public static synchronized boolean isFollowingSystem() {
		return follower != null;
	}

	/**
	 * The probe of the system preference, for a test or an application with its own source. It is read at the next
	 * {@link #followSystem(Theme, Theme)}.
	 * @param probe the probe, null for the system's own ({@link SystemThemeReader#system()})
	 */
	public static void setSystemProbe(final SystemThemeProbe probe) {
		systemProbe = probe;
	}

	/**
	 * How often the watcher asks the probe (tests: a few milliseconds). Read at the next
	 * {@link #followSystem(Theme, Theme)}.
	 * @param period the time between two questions, positive; null for {@link #SYSTEM_POLL_PERIOD}
	 * @throws IllegalArgumentException for a zero or negative period
	 */
	public static void setSystemPollPeriod(final Duration period) {
		if (period != null && (period.isZero() || period.isNegative())) {
			throw new IllegalArgumentException("The poll period must be positive: " + period);
		}
		systemPollPeriod = period == null ? SYSTEM_POLL_PERIOD : period;
	}

	/**
	 * Whether the system is dark now, by the probe ({@link #setSystemProbe}) or the system's own reader.
	 * @return true for a dark system
	 */
	public static boolean isSystemDark() {
		final SystemThemeProbe probe = systemProbe;
		return (probe != null ? probe : SystemThemeReader.system()).isDark();
	}

	/** The watcher: a daemon thread that asks the probe, and posts the new theme to the UI thread. */
	private static final class SystemFollower {
		private final Theme light;
		private final Theme dark;
		private final SystemThemeProbe probe;
		private final Duration period;
		private final AtomicBoolean stopped = new AtomicBoolean(false);
		/** What the last question answered; null until the first answer. */
		private volatile Boolean lastDark = null;
		private ScheduledExecutorService executor = null;

		SystemFollower(final Theme light, final Theme dark, final SystemThemeProbe probe, final Duration period) {
			this.light = light;
			this.dark = dark;
			this.probe = probe;
			this.period = period;
		}

		/**
		 * Starts the watcher. Nothing is asked on the calling thread (the UI thread): a portal that hangs would
		 * freeze it. The current theme stays until the first answer, which comes from the watcher at once.
		 */
		void start() {
			final ScheduledThreadPoolExecutor pool = new ScheduledThreadPoolExecutor(1, task -> {
				final Thread thread = new Thread(task, "ewol-system-theme");
				thread.setDaemon(true);
				return thread;
			});
			pool.setRemoveOnCancelPolicy(true);
			synchronized (this) {
				if (this.stopped.get()) {
					pool.shutdownNow();
					return;
				}
				this.executor = pool;
			}
			final long millis = Math.max(1, this.period.toMillis());
			pool.scheduleWithFixedDelay(this::poll, 0, millis, TimeUnit.MILLISECONDS);
		}

		private void poll() {
			if (this.stopped.get()) {
				return;
			}
			final boolean isDark;
			try {
				isDark = this.probe.isDark();
			} catch (final Throwable ex) {
				LOGGER.debug("System theme: the probe failed: {}", ex.toString());
				return;
			}
			if (this.lastDark != null && isDark == this.lastDark.booleanValue()) {
				return;
			}
			this.lastDark = Boolean.valueOf(isDark);
			Ewol.runLater(() -> {
				if (!this.stopped.get()) {
					LOGGER.debug("System theme: {}", isDark ? "dark" : "light");
					apply(isDark ? this.dark : this.light);
				}
			});
		}

		synchronized void stop() {
			this.stopped.set(true);
			if (this.executor != null) {
				this.executor.shutdownNow();
				this.executor = null;
			}
		}
	}

	private ThemeManager() {}
}
