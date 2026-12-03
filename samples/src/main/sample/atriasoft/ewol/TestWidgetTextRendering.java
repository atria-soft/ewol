package sample.atriasoft.ewol;

import org.atriasoft.ewol.widget.Column;
import org.atriasoft.etk.math.Vector2b;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ScrollView;
import org.atriasoft.ewol.widget.LinearLayout.DisplayMode;
import org.atriasoft.ewol.widget.Widget;

public class TestWidgetTextRendering implements TestWidgetInterface {

	@Override
	public Widget getWidget() {
		final Column content = Column.create();
		content.setExpand(Vector2b.TRUE);
		content.setFill(Vector2b.TRUE);

		final int[] sizes = {8, 10, 12, 14, 16, 18, 20, 24, 28, 32, 40, 48};

		for (final int size : sizes) {
			// Regular
			final Label regular = new Label("Regular " + size + "px: The quick brown fox jumps over the lazy dog");
			regular.setFontSize(size);
			regular.setExpand(Vector2b.TRUE_FALSE);
			regular.setFill(Vector2b.TRUE);
			content.subWidgetAdd(regular);

			// Bold
			final Label bold = new Label("<b>Bold " + size + "px: The quick brown fox jumps over the lazy dog</b>");
			bold.setFontSize(size);
			bold.setExpand(Vector2b.TRUE_FALSE);
			bold.setFill(Vector2b.TRUE);
			content.subWidgetAdd(bold);

			// Italic
			final Label italic = new Label("<i>Italic " + size + "px: The quick brown fox jumps over the lazy dog</i>");
			italic.setFontSize(size);
			italic.setExpand(Vector2b.TRUE_FALSE);
			italic.setFill(Vector2b.TRUE);
			content.subWidgetAdd(italic);

			// Bold + Italic
			final Label boldItalic = new Label("<b><i>Bold Italic " + size + "px: The quick brown fox</i></b>");
			boldItalic.setFontSize(size);
			boldItalic.setExpand(Vector2b.TRUE_FALSE);
			boldItalic.setFill(Vector2b.TRUE);
			content.subWidgetAdd(boldItalic);
		}

		final ScrollView scrollView = ScrollView.create()
				.content(content)
				.showVertical(true)
				.showHorizontal(false);
		scrollView.setExpand(Vector2b.TRUE);
		scrollView.setFill(Vector2b.TRUE);
		return scrollView;
	}

	@Override
	public String getTitle() {
		return "Text Rendering";
	}

	@Override
	public String getDescription() {
		return "Font rendering at various sizes with bold, italic and bold-italic";
	}

	@Override
	public String getCategory() {
		return "Basic";
	}
}
