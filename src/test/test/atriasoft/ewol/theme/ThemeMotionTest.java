package test.atriasoft.ewol.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Uri;
import org.atriasoft.ewol.compositing.Gradient;
import org.atriasoft.ewol.internal.OverlayMotion;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.Easing;
import org.atriasoft.ewol.theme.OpenAnimation;
import org.atriasoft.ewol.theme.SoundPlayer;
import org.atriasoft.ewol.theme.StateTransition;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleDefinition;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.theme.Transition;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.notification.NotificationManager;
import org.atriasoft.ewol.widget.notification.Toast;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

/**
 * The motion and the sounds of the interface: the easings of CSS, the values between two states, a transition that
 * ends on the new state and asks for no frame once idle, the animations turned off, the opening of an overlay, and the
 * sounds the theme names (once per entry of the pointer, on the click). A broken value is logged and dropped.
 */
class ThemeMotionTest {
	private static final float EPSILON = 1e-3f;
	private static final String MOTION = "test-motion-button";
	private static final String MOTION_DIALOG = "test-motion-dialog";
	private static final Color BLACK = new Color(0.0f, 0.0f, 0.0f, 1.0f);
	private static final Color WHITE = new Color(1.0f, 1.0f, 1.0f, 1.0f);
	private final ListAppender<ILoggingEvent> appender = new ListAppender<>();
	private final AtomicLong clock = new AtomicLong(1_000_000_000L);
	private final List<String> sounds = new ArrayList<>();
	private Logger logger;

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
		ThemeManager.defineStyle(MOTION, StyleDefinition.create().extend("Button").set("background", "#000000")
				.set(StyleState.HOVER, "background", "#ffffff").set("transition", "background 100ms linear")
				.set("sound-hover", "url(hover.wav)").set("sound-click", "click.wav"));
		ThemeManager.defineStyle(MOTION_DIALOG, StyleDefinition.create().extend("Dialog")
				.set("open-animation", "fade scale(0.9) 100ms linear").set("close-animation", "fade 50ms")
				.set("sound-open", "open.wav").set("sound-close", "close.wav"));
	}

	@AfterAll
	static void tearDownClass() {
		ThemeManager.removeStyle(MOTION);
		ThemeManager.removeStyle(MOTION_DIALOG);
	}

	@BeforeEach
	void attach() {
		this.logger = (Logger) LoggerFactory.getLogger(Theme.class);
		this.appender.start();
		this.logger.addAppender(this.appender);
		ThemeManager.setAnimationClock(this.clock::get);
		ThemeManager.setSoundPlayer(sound -> this.sounds.add(sound.toString()));
	}

	@AfterEach
	void detach() {
		this.logger.detachAppender(this.appender);
		this.appender.stop();
		ThemeManager.setAnimations(false);
		ThemeManager.setAnimationClock(null);
		ThemeManager.setSoundPlayer(null);
		OverlayMotion.clear();
	}

	/** The animations on, on the clock of the test: after HeadlessUi.show, which turns them off. */
	private void animate() {
		ThemeManager.setAnimations(true);
		ThemeManager.setAnimationClock(this.clock::get);
	}

	private void advance(final long millis) {
		this.clock.addAndGet(millis * 1_000_000L);
	}

	private long count(final String name) {
		return this.sounds.stream().filter(sound -> sound.endsWith(name)).count();
	}

	private boolean logged(final String part) {
		return this.appender.list.stream()
				.anyMatch(event -> event.getLevel() == Level.ERROR && event.getFormattedMessage().contains(part));
	}

	private static Object value(final String key, final String json) {
		return Theme.parse("""
				{ "styles": { "S": { "%s": %s } } }
				""".formatted(key, json)).style("S").get(key, StyleState.NORMAL);
	}

	@Test
	void easingsFollowCss() {
		for (final Easing easing : List.of(Easing.LINEAR, Easing.EASE, Easing.EASE_IN, Easing.EASE_OUT,
				Easing.EASE_IN_OUT)) {
			assertEquals(0.0f, easing.apply(0.0f), EPSILON, easing + " starts at 0");
			assertEquals(1.0f, easing.apply(1.0f), EPSILON, easing + " ends at 1");
		}
		assertEquals(0.3f, Easing.LINEAR.apply(0.3f), EPSILON);
		assertEquals(0.5f, Easing.EASE_IN_OUT.apply(0.5f), EPSILON, "ease-in-out is symmetric");
		// the values of the browsers for ease, ease-in and ease-out at half time
		assertEquals(0.8024f, Easing.EASE.apply(0.5f), 2e-3f);
		assertEquals(0.3153f, Easing.EASE_IN.apply(0.5f), 2e-3f);
		assertEquals(0.6847f, Easing.EASE_OUT.apply(0.5f), 2e-3f);
		assertTrue(Easing.EASE_IN.apply(0.25f) < 0.25f, "ease-in starts slow");
		final Easing custom = Easing.parse("cubic-bezier(0.25, 0.1, 0.25, 1)");
		assertEquals(Easing.EASE.apply(0.37f), custom.apply(0.37f), EPSILON, "cubic-bezier of ease is ease");
		assertThrows(IllegalArgumentException.class, () -> Easing.parse("cubic-bezier(2, 0, 1, 1)"));
		assertThrows(IllegalArgumentException.class, () -> Easing.parse("bouncy"));
	}

	@Test
	void transitionsParseAsCss() {
		final Transition transition = Transition.parse("background 150ms ease-out, glow-color 0.3s");
		assertEquals(2, transition.getItems().size());
		assertEquals(150.0f, transition.find("background").duration(), EPSILON);
		assertSame(Easing.EASE_OUT, transition.find("background").easing());
		assertEquals(300.0f, transition.find("glow-color").duration(), EPSILON);
		assertNull(transition.find("border-color"), "a key not named does not move");
		final Transition all = Transition.parse("all 200ms");
		assertNotNull(all.find("text-color"));
		assertFalse(StateTransition.KEYS.contains("padding"), "the layout never moves");
		assertFalse(StateTransition.KEYS.contains("border-width"), "the layout never moves");
		assertTrue(Transition.parse("none").isEmpty());
		assertThrows(IllegalArgumentException.class, () -> Transition.parse("background fast"));
		final OpenAnimation open = OpenAnimation.parse("fade scale(0.95) 150ms ease-out");
		assertTrue(open.isFade());
		assertEquals(0.95f, open.getScale(), EPSILON);
		assertEquals(150.0f, open.getDuration(), EPSILON);
		assertEquals(0.0f, open.opacityAt(open.shown(0.0f, false)), EPSILON);
		assertEquals(1.0f, open.opacityAt(open.shown(150.0f, false)), EPSILON, "opened: shown exactly");
		assertEquals(1.0f, open.scaleAt(open.shown(500.0f, false)), EPSILON);
		assertEquals(0.0f, open.opacityAt(open.shown(150.0f, true)), EPSILON, "closed: gone exactly");
	}

	@Test
	void theThemeLogsAndDropsABrokenValue() {
		assertInstanceOf(Transition.class, value("transition", "\"all 120ms ease-out\""));
		assertInstanceOf(OpenAnimation.class, value("open-animation", "\"fade 100ms\""));
		assertInstanceOf(Uri.class, value("sound-click", "\"url(click.wav)\""));
		assertEquals("none", value("sound-hover", "\"none\""));
		assertNull(value("transition", "\"background banana\""));
		assertTrue(logged("'transition'"), "the bad transition is logged");
		assertNull(value("open-animation", "\"fade\""));
		assertTrue(logged("no duration"), "the animation without duration is logged");
		assertNull(value("sound-open", "\"url(a b) c\""));
		assertTrue(logged("'sound-open'"), "the bad sound is logged");
		assertNull(value("transition-timing-function", "\"wobbly\""));
	}

	@Test
	void eachAnimationKeyTakesItsOwnWords() {
		// slide is the carousel's: an overlay would ignore it
		assertNull(value("open-animation", "\"slide 100ms\""));
		assertTrue(logged("slide is for slide-animation"), "slide in open-animation is logged");
		assertNull(value("close-animation", "\"fade slide 100ms\""));
		// the carousel's key takes slide (or none), never fade or scale alone
		assertNull(value("slide-animation", "\"fade 100ms\""));
		assertTrue(logged("slide-animation is slide"), "fade in slide-animation is logged");
		assertNull(value("slide-animation", "\"slide scale(0.9) 100ms\""));
		assertInstanceOf(OpenAnimation.class, value("slide-animation", "\"slide 300ms ease-in-out\""));
		assertTrue(((OpenAnimation) value("slide-animation", "\"none\"")).isNone());
		assertTrue(((OpenAnimation) value("open-animation", "\"none\"")).isNone());
	}

	@Test
	void aMotionOrASoundMayBeAMetricOfTheTheme() {
		final Style style = Theme.parse("""
				{ "metrics": { "motion": "all 120ms ease-out", "pop": "fade 80ms", "tick": "url(tick.wav)", "gap": 4 },
				  "styles": { "S": { "transition": "@motion", "open-animation": "@pop", "sound-click": "@tick",
				                     "sound-hover": "@nothing" } } }
				""").style("S");
		final Object transition = style.get("transition", StyleState.NORMAL);
		assertInstanceOf(Transition.class, transition, "the text of the metric, parsed");
		assertEquals(120.0f, ((Transition) transition).find("background").duration(), EPSILON);
		assertInstanceOf(OpenAnimation.class, style.get("open-animation", StyleState.NORMAL));
		assertInstanceOf(Uri.class, style.get("sound-click", StyleState.NORMAL));
		assertNull(style.get("sound-hover", StyleState.NORMAL));
		assertTrue(logged("unknown reference '@nothing'"), "an unknown name is logged");
	}

	@Test
	void colorsGradientsAndShadowsMix() {
		final Color middle = (Color) StateTransition.mix(BLACK, WHITE, 0.5f);
		assertEquals(0.5f, middle.r(), EPSILON);
		assertSame(BLACK, StateTransition.mix(BLACK, WHITE, 0.0f));
		assertSame(WHITE, StateTransition.mix(BLACK, WHITE, 1.0f), "the end is the target exactly");
		final Color fading = (Color) StateTransition.mix(WHITE, null, 0.25f);
		assertEquals(0.75f, fading.a(), EPSILON, "a color goes out by its alpha");
		assertEquals(1.0f, fading.r(), EPSILON, "keeping its hue");
		// two gradients mix stop by stop, their angle with them
		final Gradient from = Gradient.linear(0.0f, BLACK, WHITE);
		final Gradient to = Gradient.linear(90.0f, WHITE, BLACK);
		final Gradient between = (Gradient) StateTransition.mix(from, to, 0.5f);
		assertEquals(45.0f, between.getAngle(), EPSILON);
		assertEquals(0.5f, between.getStops().get(0).color().r(), EPSILON);
		assertEquals(0.5f, between.getStops().get(1).color().r(), EPSILON);
		// a color against a gradient is that color at each stop
		final Gradient toPlain = (Gradient) StateTransition.mix(from, WHITE, 0.5f);
		assertEquals(0.5f, toPlain.getStops().get(0).color().r(), EPSILON);
		assertEquals(1.0f, toPlain.getStops().get(1).color().r(), EPSILON);
		// gradients that do not mix jump at half way
		final Gradient three = Gradient.linear(0.0f, BLACK, WHITE, BLACK);
		assertSame(from, StateTransition.mix(from, three, 0.4f));
		assertSame(three, StateTransition.mix(from, three, 0.6f));
		// a shadow: its blur, and its offset (a number stands for [0, n])
		assertEquals(15.0f, (Float) StateTransition.mix(10.0f, 20.0f, 0.5f), EPSILON);
		assertEquals(List.of(0.0f, 7.0f), StateTransition.mix(4.0f, List.of(0.0f, 10.0f), 0.5f));
	}

	@Test
	void aTransitionEndsOnTheTarget() {
		ThemeManager.setAnimations(true);
		final Style style = Theme.parse("""
				{ "styles": { "S": { "background": "#000000", "transition": "background 100ms linear",
				  "states": { "hover": { "background": "#ffffff" } } } } }
				""").style("S");
		final StateTransition motion = new StateTransition();
		assertFalse(motion.update(style, StyleState.NORMAL, null, 0L), "the first state shows at once");
		final long start = 5_000_000L;
		assertTrue(motion.update(style, StyleState.HOVER, Transition.of(style, StyleState.HOVER), start));
		assertEquals(0.0f, ((Color) motion.value("background")).r(), EPSILON);
		assertTrue(motion.update(style, StyleState.HOVER, null, start + 40_000_000L));
		assertEquals(0.4f, ((Color) motion.value("background")).r(), EPSILON);
		assertFalse(motion.update(style, StyleState.HOVER, null, start + 100_000_000L), "ended: no more frame");
		assertEquals(style.get("background", StyleState.HOVER), motion.value("background"), "exactly the target");
		// back before the end: it leaves from where it is
		assertTrue(motion.update(style, StyleState.NORMAL, Transition.of(style, StyleState.NORMAL), start + 200_000_000L));
		assertTrue(motion.update(style, StyleState.NORMAL, null, start + 250_000_000L));
		assertEquals(0.5f, ((Color) motion.value("background")).r(), EPSILON);
		// turned back at 60 ms: from 0.4, where it is then, not from the target nor from the end
		assertTrue(motion.update(style, StyleState.HOVER, Transition.of(style, StyleState.HOVER), start + 260_000_000L));
		assertEquals(0.4f, ((Color) motion.value("background")).r(), EPSILON, "no jump when it turns back");
	}

	@Test
	void aButtonMovesThenAsksForNothing() {
		final Button button = Button.create("Motion", () -> {});
		button.setStyleName(MOTION);
		final Button other = Button.create("Other", () -> {});
		final HeadlessUi ui = HeadlessUi.show(
				() -> Window.create("Motion").size(400, 300).content(Column.of(button, other).gap(8))).frame();
		animate();
		ui.frame();
		assertEquals(0.0f, button.getBackground().r(), EPSILON);
		ui.hover(button);
		assertEquals(0.0f, button.getBackground().r(), EPSILON, "the transition starts from the old state");
		assertTrue(button.isRedrawNeeded(), "a running transition asks for a frame");
		advance(50);
		ui.frame();
		assertEquals(0.5f, button.getBackground().r(), 0.02f, "half way at half time (linear)");
		advance(60);
		ui.frame();
		assertEquals(1.0f, button.getBackground().r(), EPSILON, "the end is the target");
		assertFalse(button.isRedrawNeeded(), "ended: no frame asked");
		ui.frame();
		assertFalse(button.isRedrawNeeded(), "idle: no frame asked");
	}

	@Test
	void animationsOffAreInstant() {
		final Button button = Button.create("Motion", () -> {});
		button.setStyleName(MOTION);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Motion").size(400, 300).content(button)).frame();
		ui.hover(button);
		assertEquals(1.0f, button.getBackground().r(), EPSILON, "the new state at once");
		assertFalse(button.isRedrawNeeded(), "no frame asked");
	}

	@Test
	void aSoundOncePerHoverAndOnTheClick() {
		final int[] clicks = { 0 };
		final Button button = Button.create("Sound", () -> clicks[0]++);
		button.setStyleName(MOTION);
		final Button other = Button.create("Other", () -> {});
		final HeadlessUi ui = HeadlessUi.show(
				() -> Window.create("Sound").size(400, 300).content(Column.of(button, other).gap(8))).frame();
		ui.hover(button).frame().frame();
		ui.hover(button);
		assertEquals(1, count("hover.wav"), "once per entry, not per frame nor per move");
		ui.hover(other).hover(button);
		assertEquals(2, count("hover.wav"), "again after leaving");
		assertEquals(0, count("click.wav"));
		ui.click(button);
		assertEquals(1, clicks[0]);
		assertEquals(1, count("click.wav"), "on the release that clicks");
		ThemeManager.setSoundPlayer(null);
		ui.click(button);
		assertEquals(1, count("click.wav"), "no player: silent");
	}

	@Test
	void anOverlayFadesInAndOut() {
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Overlay").size(500, 400)).frame();
		animate();
		final Dialog dialog = Dialog.create().title("Motion");
		dialog.setStyleName(MOTION_DIALOG);
		dialog.show(ui.getWindow());
		ui.frame();
		assertEquals(1, count("open.wav"));
		assertTrue(OverlayMotion.isRunning(), "it opens");
		advance(50);
		ui.frame();
		assertTrue(OverlayMotion.tick(ui.getWindow()), "the window asks for a frame while it opens");
		advance(60);
		ui.frame();
		assertFalse(OverlayMotion.isRunning(), "opened");
		dialog.close();
		assertEquals(1, count("close.wav"));
		assertTrue(OverlayMotion.isRunning(), "a ghost fades out");
		advance(60);
		ui.frame();
		assertFalse(OverlayMotion.isRunning(), "gone");
		assertFalse(OverlayMotion.tick(ui.getWindow()), "idle: no frame asked");
	}

	@Test
	void onlyTheToastsShownOpenAndClose() {
		ThemeManager.defineStyle("Toast.info", StyleDefinition.create().extend("Toast")
				.set("sound-open", "toast-open.wav").set("sound-close", "toast-close.wav"));
		try {
			final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Toasts").size(600, 500)).frame();
			final NotificationManager manager = ui.getWindow().notifications();
			manager.getConfig().maxVisibleToasts(3);
			final List<Toast> toasts = new ArrayList<>();
			for (int index = 0; index < 6; index++) {
				toasts.add(manager.info("Toast " + index, "queued"));
			}
			ui.frame();
			assertEquals(3, count("toast-open.wav"), "the three shown open, not the three queued");
			toasts.get(5).close();
			assertEquals(0, count("toast-close.wav"), "a toast never shown does not close");
			assertEquals(3, count("toast-open.wav"));
			toasts.get(0).close();
			assertEquals(1, count("toast-close.wav"));
			assertEquals(4, count("toast-open.wav"), "the next one enters the shown ones");
		} finally {
			ThemeManager.removeStyle("Toast.info");
		}
	}

	@Test
	void anOverlayWithoutAnimationsOpensAtOnce() {
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Overlay").size(500, 400)).frame();
		final Dialog dialog = Dialog.create().title("Motion");
		dialog.setStyleName(MOTION_DIALOG);
		dialog.show(ui.getWindow());
		ui.frame();
		assertFalse(OverlayMotion.isRunning());
		assertEquals(1, count("open.wav"), "the sound plays without the animations");
		dialog.close();
		assertFalse(OverlayMotion.isRunning());
		assertEquals(1, count("close.wav"));
	}

	@Test
	void aSoundPlayerThatFailsIsLogged() {
		ThemeManager.setSoundPlayer(sound -> {
			throw new IllegalStateException("no device");
		});
		final Style style = ThemeManager.style(MOTION);
		ThemeManager.playSound(style, SoundPlayer.CLICK_KEY, StyleState.NORMAL);
		ThemeManager.playSound(style, SoundPlayer.CLICK_KEY, StyleState.NORMAL);
	}
}
