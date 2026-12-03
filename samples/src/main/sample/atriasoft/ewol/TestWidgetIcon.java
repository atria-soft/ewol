package sample.atriasoft.ewol;

import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.Distance;
import org.atriasoft.etk.math.Vector2b;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.LinearLayout.DisplayMode;
import org.atriasoft.ewol.widget.Widget;

/**
 * Test widget for Icon - demonstrates various icon colors and sizes.
 */
public class TestWidgetIcon implements TestWidgetInterface {

	@Override
	public Widget getWidget() {
		// Main vertical sizer
		final var mainSizer = new LinearLayout(DisplayMode.VERTICAL);
		mainSizer.setExpand(Vector2b.TRUE);
		mainSizer.setFill(Vector2b.TRUE);

		// Row 1: Basic icons with different colors
		final var row1 = new LinearLayout(DisplayMode.HORIZONTAL);
		row1.setExpand(Vector2b.TRUE_FALSE);
		row1.setFill(Vector2b.TRUE);
		mainSizer.subWidgetAdd(row1);

		// Home icon - white
		row1.subWidgetAdd(
				Icon.create("home").tint(Color.WHITE).iconSize(new Dimension2f(new Vector2f(48, 48), Distance.PIXEL)));

		// Search icon - blue
		row1.subWidgetAdd(
				Icon.create("search").tint(Color.BLUE).iconSize(new Dimension2f(new Vector2f(48, 48), Distance.PIXEL)));

		// Add icon - green
		row1.subWidgetAdd(
				Icon.create("add").tint(Color.GREEN).iconSize(new Dimension2f(new Vector2f(48, 48), Distance.PIXEL)));

		// Close icon - red
		row1.subWidgetAdd(
				Icon.create("close").tint(Color.RED).iconSize(new Dimension2f(new Vector2f(48, 48), Distance.PIXEL)));

		// cancel icon - aqua
		row1.subWidgetAdd(
				Icon.create("cancel").tint(Color.AQUA).iconSize(new Dimension2f(new Vector2f(48, 48), Distance.PIXEL)));

		// Menu icon - yellow
		row1.subWidgetAdd(
				Icon.create("menu").tint(Color.YELLOW).iconSize(new Dimension2f(new Vector2f(48, 48), Distance.PIXEL)));

		// Row 2: Different sizes
		final var row2 = new LinearLayout(DisplayMode.HORIZONTAL);
		row2.setExpand(Vector2b.TRUE_FALSE);
		row2.setFill(Vector2b.TRUE);
		mainSizer.subWidgetAdd(row2);

		// Small (24px)
		row2.subWidgetAdd(
				Icon.create("settings").tint(Color.WHITE).iconSize(new Dimension2f(new Vector2f(24, 24), Distance.PIXEL)));

		// Medium (32px)
		row2.subWidgetAdd(
				Icon.create("settings").tint(Color.WHITE).iconSize(new Dimension2f(new Vector2f(32, 32), Distance.PIXEL)));

		// Large (48px)
		row2.subWidgetAdd(
				Icon.create("settings").tint(Color.WHITE).iconSize(new Dimension2f(new Vector2f(48, 48), Distance.PIXEL)));

		// Extra large (64px)
		row2.subWidgetAdd(
				Icon.create("settings").tint(Color.WHITE).iconSize(new Dimension2f(new Vector2f(64, 64), Distance.PIXEL)));
		
		// Extra large (128px)
		row2.subWidgetAdd(Icon.create("settings").tint(Color.WHITE)
				.iconSize(new Dimension2f(new Vector2f(128, 128), Distance.PIXEL)));
		
		// Extra large (256px)
		row2.subWidgetAdd(Icon.create("settings").tint(Color.WHITE)
				.iconSize(new Dimension2f(new Vector2f(256, 256), Distance.PIXEL)));

		// Row 3: Navigation arrows
		final var row3 = new LinearLayout(DisplayMode.HORIZONTAL);
		row3.setExpand(Vector2b.TRUE_FALSE);
		row3.setFill(Vector2b.TRUE);
		mainSizer.subWidgetAdd(row3);

		row3.subWidgetAdd(Icon.create("chevron-left").tint(new Color(0.5f, 0.5f, 1.0f))
				.secondaryTint(new Color(0.3f, 0.3f, 0.8f)).iconSize(new Dimension2f(new Vector2f(48, 48), Distance.PIXEL)));

		row3.subWidgetAdd(Icon.create("chevron-up").tint(new Color(0.5f, 0.5f, 1.0f))
				.secondaryTint(new Color(0.3f, 0.3f, 0.8f)).iconSize(new Dimension2f(new Vector2f(48, 48), Distance.PIXEL)));

		row3.subWidgetAdd(Icon.create("chevron-down").tint(new Color(0.5f, 0.5f, 1.0f))
				.secondaryTint(new Color(0.3f, 0.3f, 0.8f)).iconSize(new Dimension2f(new Vector2f(48, 48), Distance.PIXEL)));

		row3.subWidgetAdd(Icon.create("chevron-right").tint(new Color(0.5f, 0.5f, 1.0f))
				.secondaryTint(new Color(0.3f, 0.3f, 0.8f)).iconSize(new Dimension2f(new Vector2f(48, 48), Distance.PIXEL)));

		// Row 4: Action icons
		final var row4 = new LinearLayout(DisplayMode.HORIZONTAL);
		row4.setExpand(Vector2b.TRUE_FALSE);
		row4.setFill(Vector2b.TRUE);
		mainSizer.subWidgetAdd(row4);

		row4.subWidgetAdd(Icon.create("open-in-app").tint(new Color(0.9f, 0.7f, 0.2f))
				.iconSize(new Dimension2f(new Vector2f(48, 48), Distance.PIXEL)));

		row4.subWidgetAdd(Icon.create("delete").tint(new Color(0.9f, 0.3f, 0.3f))
				.iconSize(new Dimension2f(new Vector2f(48, 48), Distance.PIXEL)));

		row4.subWidgetAdd(Icon.create("save").tint(new Color(0.3f, 0.7f, 0.3f))
				.iconSize(new Dimension2f(new Vector2f(48, 48), Distance.PIXEL)));

		row4.subWidgetAdd(Icon.create("check").tint(new Color(0.2f, 0.9f, 0.2f)).secondaryTint(new Color(0.1f, 0.6f, 0.1f))
				.iconSize(new Dimension2f(new Vector2f(48, 48), Distance.PIXEL)));

		// Row 5: File icons
		final var row5 = new LinearLayout(DisplayMode.HORIZONTAL);
		row5.setExpand(Vector2b.TRUE_FALSE);
		row5.setFill(Vector2b.TRUE);
		mainSizer.subWidgetAdd(row5);

		row5.subWidgetAdd(Icon.create("folder").tint(new Color(1.0f, 0.8f, 0.3f))
				.iconSize(new Dimension2f(new Vector2f(48, 48), Distance.PIXEL)));

		row5.subWidgetAdd(Icon.create("file").tint(Color.WHITE).secondaryTint(Color.GRAY)
				.iconSize(new Dimension2f(new Vector2f(48, 48), Distance.PIXEL)));

		return mainSizer;
	}

	@Override
	public String getTitle() {
		return "Icon Widget";
	}

	@Override
	public String getDescription() {
		return "SVG icon rendering";
	}

	@Override
	public String getCategory() {
		return "Basic";
	}
}
