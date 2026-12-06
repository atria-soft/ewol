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

/** Reference solution of task 07: a lamp drawn by the widget itself, toggled by a click, colored by the theme. */
public final class Lamp extends Widget {
	public static final WidgetEvent<Boolean> CHANGE = WidgetEvent.of(Lamp.class, "CHANGE");

	static {
		ThemeKeys.declare("Lamp", "lamp-color", ThemeKeys.Type.COLOR);
	}

	private final CompositingGC painter = new CompositingGC();
	private boolean on;
	private boolean hover;

	public Lamp() {
		setMaxClickCount(1);
		setStyleName("Lamp");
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
		int state = super.getStyleState(disabled);
		if (this.hover) {
			state |= StyleState.HOVER;
		}
		if (this.on) {
			state |= StyleState.CHECKED;
		}
		return state;
	}

	@Override
	protected void onThemeChange() {
		requestRedraw();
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
		final Vector2f size = getSize();
		this.painter.clear();
		this.painter.setPaintFillColor(getLampColor());
		this.painter.addRectangle(Vector2f.ZERO, size);
		this.painter.flush();
	}

	@Override
	protected void onDraw() {
		this.painter.draw();
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		if (event.status() == KeyStatus.leave) {
			this.hover = false;
			requestRedraw();
			return true;
		}
		if (event.inputId() == 0) {
			final boolean over = relativePosition(event.pos()).x() >= 0 && relativePosition(event.pos()).x() <= getSize().x()
					&& relativePosition(event.pos()).y() >= 0 && relativePosition(event.pos()).y() <= getSize().y();
			if (over != this.hover) {
				this.hover = over;
				requestRedraw();
			}
			return over;
		}
		if (event.inputId() == 1 && event.status() == KeyStatus.pressSingle) {
			this.on = !this.on;
			requestRedraw();
			emit(CHANGE, this.on);
			return true;
		}
		return false;
	}
}
