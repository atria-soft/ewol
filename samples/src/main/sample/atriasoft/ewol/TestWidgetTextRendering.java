package sample.atriasoft.ewol;

import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ScrollView;
import org.atriasoft.ewol.widget.LinearLayout.DisplayMode;
import org.atriasoft.ewol.widget.Widget;

public class TestWidgetTextRendering implements TestWidgetInterface {

	@Override
	public Widget getWidget() {
		final Column content = Column.create();

		final int[] sizes = {8, 10, 12, 14, 16, 18, 20, 24, 28, 32, 40, 48};

		for (final int size : sizes) {
			// Regular
			final Label regular = new Label("Regular " + size + "px: The quick brown fox jumps over the lazy dog");
			regular.setFontSize(size);
			regular.setStretch(true);
			content.subWidgetAdd(regular);

			// Bold
			final Label bold = new Label("").markup("<b>Bold " + size + "px: The quick brown fox jumps over the lazy dog</b>");
			bold.setFontSize(size);
			bold.setStretch(true);
			content.subWidgetAdd(bold);

			// Italic
			final Label italic = new Label("").markup("<i>Italic " + size + "px: The quick brown fox jumps over the lazy dog</i>");
			italic.setFontSize(size);
			italic.setStretch(true);
			content.subWidgetAdd(italic);

			// Bold + Italic
			final Label boldItalic = new Label("").markup("<b><i>Bold Italic " + size + "px: The quick brown fox</i></b>");
			boldItalic.setFontSize(size);
			boldItalic.setStretch(true);
			content.subWidgetAdd(boldItalic);
		}

		final ScrollView scrollView = ScrollView.create()
				.content(content)
				.showVertical(true)
				.showHorizontal(false);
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
