package bench;

import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeKeys;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.gale.key.KeyStatus;

/**
 * Reference solution of task 07: a lamp drawn by the widget itself, toggled by a click, colored by the theme. It takes
 * the style "Lamp" by its class name, and hover comes from the base widget.
 */
public final class Lamp extends Widget {
	public static final WidgetEvent<Boolean> CHANGE = WidgetEvent.of(Lamp.class, "CHANGE");

	static {
		ThemeKeys.declare("Lamp", "lamp-color", ThemeKeys.Type.COLOR);
	}

	private final CompositingGC painter = new CompositingGC();
	private boolean on;

	public Lamp() {
		setMaxClickCount(1);
	}

	public boolean isOn() {
		return this.on;
	}

	public Lamp on(final boolean value) {
		this.on = value;
		requestRedraw();
		return this;
	}

	public Lamp onChange(final Consumer<Boolean> listener) {
		subscribe(CHANGE, listener);
		return this;
	}

	public Color getLampColor() {
		return getStyle().color("lamp-color", getStyleState(), Color.GRAY);
	}

	@Override
	protected int getStyleState(final boolean disabled) {
		return super.getStyleState(disabled) | (this.on ? StyleState.CHECKED : 0);
	}

	@Override
	protected void measure() {
		super.measure();
		this.minSize = px(new Vector2f(32, 32));
	}

	@Override
	protected void onRegenerateDisplay() {
		if (!consumeRedraw()) {
			return;
		}
		this.painter.clear();
		this.painter.setPaintFillColor(getLampColor());
		this.painter.addRectangle(Vector2f.ZERO, getSize());
		this.painter.flush();
	}

	@Override
	protected void onDraw() {
		this.painter.draw();
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		if (event.inputId() == 1 && event.status() == KeyStatus.pressSingle) {
			this.on = !this.on;
			requestRedraw();
			emit(CHANGE, this.on);
			return true;
		}
		return false;
	}
}
