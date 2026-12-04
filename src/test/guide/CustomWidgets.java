package guide;

import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.CompoundWidget;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.key.KeyStatus;

public final class CustomWidgets {
	/** A widget that draws itself: a bar filled to its value; a click sets the value. */
	public static final class Gauge extends Widget {
		public static final WidgetEvent<Double> CHANGE = WidgetEvent.of(Gauge.class, "CHANGE");
		private final CompositingGC painter = new CompositingGC();
		private double value = 0.5;

		public Gauge() {
			setMaxClickCount(1);                        // each click is a pressSingle, a quick second one too
		}

		public double getValue() {
			return this.value;
		}

		public Gauge value(final double value) {
			this.value = Math.max(0, Math.min(1, value));
			requestRedraw();                            // a setter redraws and never emits
			return this;
		}

		public Gauge onChange(final Consumer<Double> listener) {
			subscribe(CHANGE, listener);
			return this;
		}

		@Override
		protected void measure() {
			super.measure();
			this.minSize = px(new Vector2f(120, 16));   // logical pixels to pixels of the screen
		}

		@Override
		protected void onRegenerateDisplay() {
			if (!consumeRedraw()) {                     // true after a change, a resize or a theme switch
				return;
			}
			final Vector2f size = getSize();            // pixels of the screen; (0, 0) is the bottom left corner
			this.painter.clear();
			this.painter.setPaintFillColor(ThemeManager.color("surfaceVariant", Color.GRAY));
			this.painter.addRectangle(Vector2f.ZERO, size);
			this.painter.setPaintFillColor(ThemeManager.color("primary", Color.BLUE));
			this.painter.addRectangle(Vector2f.ZERO, new Vector2f((float) (size.x() * this.value), size.y()));
			this.painter.flush();
		}

		@Override
		protected void onDraw() {
			this.painter.draw();
		}

		@Override
		protected boolean onEventInput(final EventInput event) {
			if (event.inputId() == 1 && event.status() == KeyStatus.pressSingle) {   // 1: the left button
				value(relativePosition(event.pos()).x() / getSize().x());
				emit(CHANGE, this.value);               // only the user's input emits
				return true;
			}
			return false;
		}
	}

	/** A widget built from widgets: a name, and a value the application sets. */
	public static final class Readout extends CompoundWidget {
		private final Label value = Label.create("");

		public Readout(final String name) {
			setPart(Row.of(Label.muted(name), Spacer.flex(), this.value).gap(8));
		}

		public Readout value(final String text) {
			this.value.setText(text);
			return this;
		}
	}

	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Readout readout = new Readout("Level").value("50 %");
		final Gauge gauge = new Gauge().onChange(level -> readout.value(Math.round(level * 100) + " %"));
		// stretch() comes from Widget and returns a Widget: call it last, where a Widget is enough
		return Window.create("Custom widgets").size(400, 160).content(
				Column.of(gauge.stretch(), readout.stretch()).gap(12).padding(12));
	}
}
