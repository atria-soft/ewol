package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.context.EwolApplication;
import org.atriasoft.ewol.context.EwolContext;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ProgressBar;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.SplitPane;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.menu.MenuSeparator;
import org.atriasoft.ewol.widget.meta.SelectList;
import org.atriasoft.ewol.widget.meta.colorpicker.ColorPreview;
import org.atriasoft.ewol.widget.meta.filechooser.PathBar;
import org.atriasoft.ewol.widget.meta.filechooser.PathCrumb;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import org.atriasoft.ewol.internal.WidgetInternals;

/** The UI scale: every size in logical pixels, of the application and of the theme, multiplied at once. */
class UiScaleTest {

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@AfterEach
	void backToOne() {
		Ewol.setUiScale(1.0f);
	}

	private static Vector2f leastSize(final Column column) {
		WidgetInternals.measure(column);
		return column.getMeasuredMinSize();
	}

	@Test
	void theSizesGapsPaddingsFontsIconsAndThemeFollowTheScale() {
		final Column column = Column.of(Spacer.create().minSize(40, 10), Label.create("Hello world"),
				Row.of(Icon.create("close"), Button.create("OK")).gap(3), Box.panel(Label.create("card"))).gap(5)
				.padding(10);
		final Vector2f one = leastSize(column);
		Ewol.setUiScale(2.0f);
		final Vector2f two = leastSize(column);
		// a text is made of whole pixels at each size: a few pixels of rounding on the way
		assertEquals(2.0f * one.x(), two.x(), 6.0f, "twice as wide");
		assertEquals(2.0f * one.y(), two.y(), 8.0f, "twice as high");
		Ewol.setUiScale(1.0f);
		assertEquals(one, leastSize(column), "back to the same sizes");
	}

	@Test
	void aChangeOfTheScaleLaysTheWindowOutAndDrawsItAgain() {
		final List<String> seen = new ArrayList<>();
		final Subscription subscription = ThemeManager.onChange(seen,
				(final List<String> names, final Theme theme) -> names.add(theme.getName()));
		final long before = ThemeManager.generation();
		Ewol.setUiScale(1.5f);
		assertEquals(1, seen.size(), "the context hears it as a change of theme: a new layout, a new drawing");
		assertNotEquals(before, ThemeManager.generation(), "every widget takes its style again");
		Ewol.setUiScale(1.5f);
		assertEquals(1, seen.size(), "the same scale changes nothing");
		assertEquals(Ewol.MAX_UI_SCALE, clamp(100.0f), 0.0f);
		assertEquals(Ewol.MIN_UI_SCALE, clamp(0.0f), 0.0f);
		subscription.unsubscribe();
	}

	private static final class NoApplication implements EwolApplication {
		@Override
		public void onCreate(final EwolContext context) {}

		@Override
		public void onDestroy(final EwolContext context) {}

		@Override
		public void onPause(final EwolContext context) {}

		@Override
		public void onResume(final EwolContext context) {}

		@Override
		public void onStart(final EwolContext context) {}

		@Override
		public void onStop(final EwolContext context) {}
	}

	private static final class TestWindow extends Window {}

	@Test
	void aWindowOnScreenIsLaidOutAgainAtTheNewScale() {
		final EwolContext context = new EwolContext(new NoApplication()) {};
		try {
			final Label label = Label.create("Hello world");
			final Spacer spacer = Spacer.create().minSize(40, 10);
			final TestWindow window = new TestWindow();
			window.setSubWidget(Column.of(label, spacer).gap(5));
			context.show(window);
			context.setSize(new Vector2f(800, 600));
			context.forceRedrawAll();
			final Vector2f labelOne = label.getSize();
			Ewol.setUiScale(2.0f);
			// what gale runs, serialized with the drawing, once the context heard the change
			context.forceRedrawAll();
			assertEquals(new Vector2f(80, 20), spacer.getSize(), "a size of the application");
			assertEquals(2.0f * labelOne.x(), label.getSize().x(), 6.0f, "a text, with its font made again");
			assertEquals(2.0f * labelOne.y(), label.getSize().y(), 6.0f);
		} finally {
			context.onDestroy(null);
		}
	}

	@Test
	void aTextKeepsItsPositionAndMeasureWhenItsFontIsMadeAgain() {
		final CompositingText text = new CompositingText();
		text.setFont("", 0);
		final float widthOne = text.calculateSize("Hello world").x();
		text.clear();
		text.setPos(new Vector2f(10, 20));
		Ewol.setUiScale(2.0f);
		// the first glyph after the change makes the font again, in the middle of the print
		text.print("A");
		assertEquals(20, text.getPos().y(), 0.01f, "the position set before the print is kept");
		assertTrue(text.getPos().x() > 10, "the print starts where it was put and moves on");
		assertEquals(2.0f * widthOne, text.calculateSize("Hello world").x(), 4.0f, "the measure follows the scale");
	}

	private static Vector2f leastSize(final Widget widget) {
		WidgetInternals.measure(widget);
		return widget.getMeasuredMinSize();
	}

	@Test
	void theLengthsOfTheWidgetsAndOfTheThemeDoubleWithTheScale() {
		final List<String> items = new ArrayList<>();
		for (int iii = 0; iii < 30; iii++) {
			items.add("Item " + iii);
		}
		final SelectList list = new SelectList();
		list.setContent(items, 0);
		final PathBar pathBar = new PathBar();
		pathBar.setCrumbs(PathCrumb.split(Path.of("/usr/share"), Path.of("/home")));
		final ProgressBar progress = ProgressBar.create();
		final SplitPane split = SplitPane.horizontal();
		split.setFirstWidget(Spacer.create().minSize(10, 10));
		split.setSecondWidget(Spacer.create().minSize(10, 10));
		final Slider slider = Slider.create();
		final MenuSeparator separator = MenuSeparator.create();
		final ColorPreview preview = ColorPreview.create();
		final Widget[] widgets = { list, pathBar, progress, split, slider, separator, preview };
		final Vector2f[] one = new Vector2f[widgets.length];
		for (int iii = 0; iii < widgets.length; iii++) {
			one[iii] = leastSize(widgets[iii]);
		}
		final float rowOne = list.getRowHeight();
		Ewol.setUiScale(2.0f);
		for (int iii = 0; iii < widgets.length; iii++) {
			final Vector2f two = leastSize(widgets[iii]);
			final String name = widgets[iii].getClass().getSimpleName();
			// a text is made of whole pixels at each size: a few pixels of rounding on the way
			assertEquals(2.0f * one[iii].x(), two.x(), 6.0f, name + " twice as wide");
			assertEquals(2.0f * one[iii].y(), two.y(), 6.0f, name + " twice as high");
		}
		assertEquals(2.0f * rowOne, list.getRowHeight(), 0.01f, "a row of the list, from the theme");
		assertEquals(2.0f * 9.0f, leastSize(separator).y(), 0.01f, "a constant of a widget");
		assertEquals(2.0f * (10.0f + 10.0f + 8.0f), leastSize(split).x(), 0.01f, "the separator of a split pane");
		Ewol.setUiScale(1.0f);
		for (int iii = 0; iii < widgets.length; iii++) {
			assertEquals(one[iii], leastSize(widgets[iii]), widgets[iii].getClass().getSimpleName() + " back to the same size");
		}
	}

	private static float clamp(final float scale) {
		Ewol.setUiScale(scale);
		return Ewol.getUiScale();
	}
}
