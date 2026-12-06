package guide;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.theme.StyleDefinition;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeKeys;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;

public final class ThemedWidget {
	/** A square in a color of its style: lighter under the pointer, with no input code. */
	public static final class Swatch extends Widget {
		static {
			// a key of its own: a theme that sets it is not reported, and its value is checked as a color
			ThemeKeys.declare("Swatch", "swatch-color", ThemeKeys.Type.COLOR);
		}

		private final CompositingGC painter = new CompositingGC();

		public Color getSwatchColor() {
			// the style "Swatch" (named after the class), in the states of the widget: hover comes from the base widget
			return getStyle().color("swatch-color", getStyleState(), Color.GRAY);
		}

		@Override
		protected void measure() {
			super.measure();
			this.minSize = px(new Vector2f(48, 48));
		}

		@Override
		protected void onRegenerateDisplay() {
			if (!consumeRedraw()) {                     // hover, a theme switch: drawn again
				return;
			}
			this.painter.clear();
			this.painter.setPaintFillColor(getSwatchColor());
			this.painter.addRectangle(Vector2f.ZERO, getSize());
			this.painter.flush();
		}

		@Override
		protected void onDraw() {
			this.painter.draw();
		}
	}

	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		// the style of the class, in every theme (a theme file of the application may write it instead)
		ThemeManager.defineStyle("Swatch", StyleDefinition.create()
				.set("swatch-color", "@primary")
				.set(StyleState.HOVER, "swatch-color", "mix(@primary, @surface, 0.4)"));
		return Window.create("Swatch").size(240, 160).content(
				Column.of(new Swatch(), Label.create("Hover the square")).gap(12).padding(12));
	}
}
