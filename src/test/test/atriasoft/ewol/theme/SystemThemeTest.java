package test.atriasoft.ewol.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongSupplier;

import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.SystemThemeReader;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The theme that follows the light or dark preference of the system: the order of the sources of the Linux reader
 * (the commands are faked: nothing depends on the machine) and the watcher of the ThemeManager.
 */
class SystemThemeTest {
	private static final String GDBUS = "gdbus";
	private static final String BUSCTL = "busctl";
	private static final String DBUS_SEND = "dbus-send";

	@BeforeEach
	void setUp() {
		HeadlessUi.start();
		ThemeManager.reset();
	}

	@AfterEach
	void tearDown() {
		ThemeManager.setSystemProbe(null);
		ThemeManager.setSystemPollPeriod(null);
		ThemeManager.reset();
	}

	/** The commands of a fake system: the output by program name (a program absent from the map is not installed). */
	private static SystemThemeReader linux(final Map<String, String> outputs, final List<String> asked) {
		return linux(outputs, asked, System::nanoTime);
	}

	/** A program whose output is {@link #HANGS} took too long (or failed): a stuck service. */
	private static SystemThemeReader linux(final Map<String, String> outputs, final List<String> asked,
			final LongSupplier clock) {
		return new SystemThemeReader(command -> {
			final String program = command.get(0);
			final String key = program.equals("gsettings") ? "gsettings " + command.get(command.size() - 1) : program;
			asked.add(key);
			final String output = outputs.get(key);
			if (output == null) {
				return SystemThemeReader.Result.missing();
			}
			return output == HANGS ? SystemThemeReader.Result.failed() : SystemThemeReader.Result.ok(output);
		}, "Linux", clock);
	}

	/** The output that stands for a command that timed out (compared by identity). */
	private static final String HANGS = new String("hangs");

	private static SystemThemeReader fixed(final String output, final String os) {
		return new SystemThemeReader(command -> SystemThemeReader.Result.ok(output), os);
	}

	private static SystemThemeReader linux(final Map<String, String> outputs) {
		return linux(outputs, new ArrayList<>());
	}

	@Test
	void thePortalOfGdbusTellsDarkOrLight() {
		assertTrue(linux(Map.of(GDBUS, "(<<uint32 1>>,)\n")).isDark());
		assertFalse(linux(Map.of(GDBUS, "(<<uint32 2>>,)\n")).isDark());
	}

	@Test
	void busctlAnswersWhenGdbusIsMissing() {
		assertTrue(linux(Map.of(BUSCTL, "v v u 1\n")).isDark());
		assertFalse(linux(Map.of(BUSCTL, "v v u 2\n")).isDark());
	}

	@Test
	void dbusSendAnswersWhenTheOthersAreMissing() {
		final String reply = "method return time=1.5 sender=:1.7 -> destination=:1.99 serial=3 reply_serial=2\n"
				+ "   variant       variant          uint32 1\n";
		assertTrue(linux(Map.of(DBUS_SEND, reply)).isDark());
	}

	@Test
	void thePortalWinsOverGsettings() {
		final List<String> asked = new ArrayList<>();
		final SystemThemeReader reader = linux(Map.of(GDBUS, "(<<uint32 2>>,)\n", "gsettings color-scheme", "'prefer-dark'\n"), asked);
		assertFalse(reader.isDark(), "the portal said light");
		assertEquals(List.of(GDBUS), asked, "nothing else was asked");
	}

	@Test
	void noPreferenceOfThePortalGoesOnToGsettings() {
		assertTrue(linux(Map.of(GDBUS, "(<<uint32 0>>,)\n", "gsettings color-scheme", "'prefer-dark'\n")).isDark());
		assertFalse(linux(Map.of(GDBUS, "(<<uint32 0>>,)\n", "gsettings color-scheme", "'prefer-light'\n")).isDark());
	}

	@Test
	void gsettingsColorSchemeWithoutAPortal() {
		assertTrue(linux(Map.of("gsettings color-scheme", "'prefer-dark'\n")).isDark());
		assertFalse(linux(Map.of("gsettings color-scheme", "'prefer-light'\n", "gsettings gtk-theme", "'Adwaita-dark'\n")).isDark(),
				"the color scheme comes before the name of the gtk theme");
	}

	@Test
	void theGtkThemeNameIsTheLastResort() {
		assertTrue(linux(Map.of("gsettings color-scheme", "'default'\n", "gsettings gtk-theme", "'Adwaita-dark'\n")).isDark());
		assertTrue(linux(Map.of("gsettings gtk-theme", "'Arc-DARK'\n")).isDark());
		assertFalse(linux(Map.of("gsettings color-scheme", "'default'\n", "gsettings gtk-theme", "'Adwaita'\n")).isDark());
	}

	@Test
	void nothingAtAllIsLight() {
		assertFalse(linux(Map.of()).isDark());
		assertFalse(linux(Map.of(GDBUS, "garbage\n")).isDark());
	}

	@Test
	void macAndWindows() {
		assertTrue(fixed("Dark\n", "Mac OS X").isDark());
		assertFalse(new SystemThemeReader(command -> SystemThemeReader.Result.failed(), "Mac OS X").isDark(),
				"no AppleInterfaceStyle is light");
		final String dark = "\r\nHKEY_CURRENT_USER\\Software\\...\\Personalize\r\n    AppsUseLightTheme    REG_DWORD    0x0\r\n";
		assertTrue(fixed(dark, "Windows 11").isDark());
		assertFalse(fixed(dark.replace("0x0", "0x1"), "Windows 11").isDark());
		assertFalse(fixed("x", "Plan 9").isDark());
	}

	@Test
	void aStuckPortalIsNotAskedAgainByTheOtherToolsNorForAWhile() {
		final List<String> asked = new ArrayList<>();
		final AtomicLong now = new AtomicLong(1_000_000_000L);
		final SystemThemeReader reader = linux(Map.of(GDBUS, HANGS, BUSCTL, "v v u 1\n", DBUS_SEND, "uint32 1",
				"gsettings color-scheme", "'prefer-light'\n"), asked, now::get);
		assertFalse(reader.isDark(), "gsettings answers when the portal hangs");
		assertEquals(List.of(GDBUS, "gsettings color-scheme"), asked, "busctl and dbus-send were not tried");
		asked.clear();
		now.addAndGet(Duration.ofSeconds(30).toNanos());
		assertFalse(reader.isDark());
		assertEquals(List.of("gsettings color-scheme"), asked, "the portal is left alone for a while");
		asked.clear();
		now.addAndGet(SystemThemeReader.PORTAL_BACKOFF.toNanos());
		reader.isDark();
		assertEquals(GDBUS, asked.get(0), "the portal is asked again after the back-off");
	}

	@Test
	void aMissingToolIsNotAFailure() {
		final List<String> asked = new ArrayList<>();
		final SystemThemeReader reader = linux(Map.of(BUSCTL, "v v u 1\n"), asked);
		assertTrue(reader.isDark());
		assertEquals(List.of(GDBUS, BUSCTL), asked, "gdbus is not installed: busctl is tried");
		asked.clear();
		assertTrue(reader.isDark());
		assertEquals(List.of(GDBUS, BUSCTL), asked, "no back-off for a missing tool");
	}

	@Test
	void theRealReaderNeverThrows() {
		// whatever this machine has: an answer, and no exception. It starts real subprocesses (gdbus, gsettings...):
		// opt in with -Dewol.test.realSystemTheme=true
		Assumptions.assumeTrue(Boolean.getBoolean("ewol.test.realSystemTheme"), "opt-in: -Dewol.test.realSystemTheme=true");
		SystemThemeReader.system().isDark();
	}

	@Test
	void followSystemAppliesNowAndAtEachChange() {
		final AtomicBoolean dark = new AtomicBoolean(true);
		ThemeManager.setSystemProbe(dark::get);
		ThemeManager.setSystemPollPeriod(Duration.ofMillis(10));
		final HeadlessUi ui = HeadlessUi.show(Window.create("Theme").size(300, 200).content(Label.create("Hello")));
		final Subscription follow = ThemeManager.followSystem();
		assertTrue(ThemeManager.isFollowingSystem());
		ui.waitUntil(() -> ThemeManager.getBase().getName().equals(Theme.DARK), Duration.ofSeconds(5), "dark at the first answer");
		dark.set(false);
		ui.waitUntil(() -> ThemeManager.getBase().getName().equals(Theme.LIGHT), Duration.ofSeconds(5), "the theme went light");
		dark.set(true);
		ui.waitUntil(() -> ThemeManager.getBase().getName().equals(Theme.DARK), Duration.ofSeconds(5), "the theme went dark");
		follow.unsubscribe();
		assertFalse(ThemeManager.isFollowingSystem());
	}

	@Test
	void theProbeIsAskedFromAThreadOfItsOwnAndTheThemeChangesOnTheUiThread() {
		final AtomicBoolean dark = new AtomicBoolean(false);
		final List<Thread> askedBy = new ArrayList<>();
		ThemeManager.setSystemProbe(() -> {
			synchronized (askedBy) {
				askedBy.add(Thread.currentThread());
			}
			return dark.get();
		});
		ThemeManager.setSystemPollPeriod(Duration.ofMillis(10));
		final HeadlessUi ui = HeadlessUi.show(Window.create("Theme").size(300, 200).content(Label.create("Hello")));
		final AtomicBoolean onUiThread = new AtomicBoolean(true);
		final Thread ui0 = Thread.currentThread();
		ThemeManager.onChange(this, (self, theme) -> {
			if (Thread.currentThread() != ui0) {
				onUiThread.set(false);
			}
		});
		ThemeManager.followSystem();
		dark.set(true);
		ui.waitUntil(() -> ThemeManager.getBase().getName().equals(Theme.DARK), Duration.ofSeconds(5), "the theme went dark");
		assertTrue(onUiThread.get(), "the change was applied on the UI thread");
		synchronized (askedBy) {
			assertFalse(askedBy.isEmpty());
			assertTrue(askedBy.stream().allMatch(thread -> thread != ui0 && thread.isDaemon()),
					"every question, the first too, comes from the daemon watcher, not the UI thread");
		}
	}

	@Test
	void aProbeThatHangsDoesNotFreezeTheCaller() throws InterruptedException {
		final CountDownLatch release = new CountDownLatch(1);
		final CountDownLatch asked = new CountDownLatch(1);
		ThemeManager.setSystemProbe(() -> {
			asked.countDown();
			try {
				release.await();
			} catch (final InterruptedException ex) {
				Thread.currentThread().interrupt();
			}
			return true;
		});
		final HeadlessUi ui = HeadlessUi.show(Window.create("Theme").size(300, 200).content(Label.create("Hello")));
		final long start = System.nanoTime();
		ThemeManager.followSystem();
		assertTrue(Duration.ofNanos(System.nanoTime() - start).compareTo(Duration.ofSeconds(1)) < 0,
				"followSystem returns while the probe is stuck");
		assertTrue(asked.await(5, TimeUnit.SECONDS), "the watcher asked");
		assertEquals(Theme.LIGHT, ThemeManager.getBase().getName(), "the current theme stays until the answer");
		release.countDown();
		ui.waitUntil(() -> ThemeManager.getBase().getName().equals(Theme.DARK), Duration.ofSeconds(5), "the answer is applied");
	}


	@Test
	void aThemeChosenByHandStopsTheWatcher() throws InterruptedException {
		final AtomicInteger asked = new AtomicInteger();
		final AtomicBoolean dark = new AtomicBoolean(false);
		ThemeManager.setSystemProbe(() -> {
			asked.incrementAndGet();
			return dark.get();
		});
		ThemeManager.setSystemPollPeriod(Duration.ofMillis(10));
		final HeadlessUi ui = HeadlessUi.show(Window.create("Theme").size(300, 200).content(Label.create("Hello")));
		ThemeManager.followSystem();
		ui.waitUntil(() -> asked.get() >= 3, Duration.ofSeconds(5), "the watcher asks");
		ThemeManager.set(Theme.DARK);
		assertFalse(ThemeManager.isFollowingSystem());
		waitForNoWatcher();
		final int after = asked.get();
		Thread.sleep(100);
		assertEquals(after, asked.get(), "no question after the stop");
		dark.set(false);
		ui.waitFor(Duration.ofMillis(100));
		assertEquals(Theme.DARK, ThemeManager.getBase().getName(), "the choice by hand stays");
	}

	@Test
	void stoppingLeavesNoThread() throws InterruptedException {
		ThemeManager.setSystemProbe(() -> false);
		ThemeManager.setSystemPollPeriod(Duration.ofMillis(10));
		ThemeManager.followSystem();
		assertTrue(watcherCount() >= 1, "the watcher runs");
		ThemeManager.followSystem();
		ThemeManager.followSystem();
		ThemeManager.stopFollowingSystem();
		waitForNoWatcher();
		assertEquals(0, watcherCount(), "no watcher left after the stop, even after following three times");
	}

	@Test
	void aProbeThatThrowsKeepsTheTheme() {
		ThemeManager.setSystemProbe(() -> {
			throw new IllegalStateException("no bus");
		});
		ThemeManager.setSystemPollPeriod(Duration.ofMillis(10));
		final HeadlessUi ui = HeadlessUi.show(Window.create("Theme").size(300, 200).content(Label.create("Hello")));
		ThemeManager.followSystem();
		ui.waitFor(Duration.ofMillis(100));
		assertEquals(Theme.LIGHT, ThemeManager.getBase().getName());
	}

	private static int watcherCount() {
		int count = 0;
		for (final Thread thread : Thread.getAllStackTraces().keySet()) {
			if (thread.getName().equals("ewol-system-theme") && thread.isAlive()) {
				count++;
			}
		}
		return count;
	}

	private static void waitForNoWatcher() throws InterruptedException {
		final long end = System.nanoTime() + Duration.ofSeconds(5).toNanos();
		while (watcherCount() > 0 && System.nanoTime() < end) {
			Thread.sleep(10);
		}
	}
}
