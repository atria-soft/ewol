package t;

import org.atriasoft.ewol.widget.Label;

/** Markup handed to helpers, and a Label subclass computing its text. */
public class Events3 {
	static Label helper(final String text) {
		return Label.create(text);
	}

	static String compute() {
		return "<b>x</b>";
	}

	public void markupToHelper() {
		helper("<b>x</b>");
		helper("plain");
		final StringBuilder sb = new StringBuilder();
		sb.append("<br/>");
		sb.toString().contains("<b>");
	}

	static class Computed extends Label {
		Computed() {
			super(compute());
		}

		void show() {
			setText(compute());
			this.text(compute()).grow();
			setText("literal");
		}
	}

	static class Fixed extends Label {
		Fixed() {
			super("fixed");
		}
	}
}
