package sample.atriasoft.ewol;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector3f;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.property.Property;
import org.atriasoft.ewol.widget.property.PropertyChange;
import org.atriasoft.ewol.widget.property.PropertyGrid;

/** Properties: an inspector bound to a light by getters and setters, a preview of the light and the log of the changes. */
final class ShowcasePropertiesPage extends ShowcasePage {
	private static final int LOG_SLOTS = 4;

	enum Kind { POINT, SPOT, SUN }

	/** The edited object: it changes only through the setters the rows call. */
	static final class Light {
		String name = "Torch";
		boolean enabled = true;
		Kind kind = Kind.POINT;
		Color color = new Color(0xFF, 0xA0, 0x30);
		double intensity = 0.8;
		double range = 12;
		Vector3f position = new Vector3f(2, 3.5f, -1);
		double direction = 40;
		boolean shadows = true;

		void reset() {
			this.name = "Torch";
			this.enabled = true;
			this.kind = Kind.POINT;
			this.color = new Color(0xFF, 0xA0, 0x30);
			this.intensity = 0.8;
			this.range = 12;
			this.position = new Vector3f(2, 3.5f, -1);
			this.direction = 40;
			this.shadows = true;
		}
	}

	/** The light seen from above: a disc of its colour, as bright as its intensity, grey when it is off. */
	static final class Preview extends Widget {
		private final CompositingGC painter = new CompositingGC();
		private final Light light;

		Preview(final Light light) {
			this.light = light;
		}

		@Override
		protected void measure() {
			super.measure();
			this.minSize = px(new Vector2f(160, 160));
		}

		@Override
		protected void onRegenerateDisplay() {
			if (!consumeRedraw()) {
				return;
			}
			final Vector2f size = getSize();
			this.painter.clear();
			this.painter.setPaintFillColor(ThemeManager.color("surfaceVariant", Color.GRAY));
			this.painter.addRectangle(Vector2f.ZERO, size);
			final Vector2f center = new Vector2f(size.x() / 2, size.y() / 2);
			final float radius = Math.min(size.x(), size.y()) * 0.4f;
			if (this.light.enabled) {
				final float level = (float) Math.max(0.15, Math.min(1, this.light.intensity / 1.5));
				this.painter.setPaintFillColor(new Color(this.light.color.r(), this.light.color.g(), this.light.color.b(), level));
			} else {
				this.painter.setPaintFillColor(ThemeManager.color("outline", Color.GRAY));
			}
			this.painter.addCircle(center, radius);
			final double angle = Math.toRadians(this.light.direction);
			this.painter.setPaintFillColor(ThemeManager.color("onSurface", Color.BLACK));
			this.painter.addCircle(new Vector2f(center.x() + (float) Math.cos(angle) * radius * 0.7f,
					center.y() + (float) Math.sin(angle) * radius * 0.7f), radius * 0.08f);
			this.painter.flush();
		}

		@Override
		protected void onDraw() {
			this.painter.draw();
		}

		void changed() {
			requestRedraw();
		}
	}

	/** One change of the log: its text and what undoes it. */
	private record Entry(String text, Runnable undo) {}

	private final Map<Property<?>, Consumer<Object>> setters = new HashMap<>();
	private final ArrayDeque<Entry> log = new ArrayDeque<>();
	private final Label[] logTexts = new Label[LOG_SLOTS];
	private final Row[] logRows = new Row[LOG_SLOTS];
	private final Light light = new Light();
	private PropertyGrid grid;
	private Preview preview;

	@Override
	void fill(final List<Widget> sections) {
		this.preview = new Preview(this.light);
		this.grid = PropertyGrid.create().searchable(true).id("grid").onChange(this::record);
		this.grid.add(prop(Property.text(tr("showcase.properties.name"), () -> this.light.name, value -> this.light.name = value)
				.validate(value -> value.isBlank() ? tr("showcase.properties.name.error") : null)
				.help(tr("showcase.properties.name.help")).defaultValue("Torch"), value -> this.light.name = value));
		this.grid.section(tr("showcase.properties.section.light"),
				prop(Property.bool(tr("showcase.properties.enabled"), () -> this.light.enabled, value -> this.light.enabled = value),
						value -> this.light.enabled = value),
				prop(Property.choice(tr("showcase.properties.kind"), Kind.class, () -> this.light.kind, value -> this.light.kind = value),
						value -> this.light.kind = value),
				prop(Property.color(tr("showcase.properties.color"), () -> this.light.color, value -> this.light.color = value)
						.defaultValue(new Color(0xFF, 0xA0, 0x30)).help(tr("showcase.properties.color.help")), value -> this.light.color = value),
				prop(Property.slider(tr("showcase.properties.intensity"), () -> this.light.intensity, value -> this.light.intensity = value)
						.range(0, 2).step(0.05).decimals(2).defaultValue(0.8), value -> this.light.intensity = value),
				prop(Property.number(tr("showcase.properties.range"), () -> this.light.range, value -> this.light.range = value)
						.range(0, 100).step(0.5).decimals(1).unit("m").defaultValue(12.0)
						.help(tr("showcase.properties.range.help")), value -> this.light.range = value),
				prop(Property.vector3(tr("showcase.properties.position"), () -> this.light.position, value -> this.light.position = value)
						.step(0.1).decimals(1), value -> this.light.position = value),
				prop(Property.angle(tr("showcase.properties.direction"), () -> this.light.direction, value -> this.light.direction = value),
						value -> this.light.direction = value));
		this.grid.section(tr("showcase.properties.section.shadows"),
				prop(Property.bool(tr("showcase.properties.shadows"), () -> this.light.shadows, value -> this.light.shadows = value),
						value -> this.light.shadows = value),
				Property.info(tr("showcase.properties.cost"), () -> tr(this.light.shadows ? "showcase.properties.cost.on" : "showcase.properties.cost.off")),
				Property.action(tr("showcase.properties.resetall"), tr("showcase.properties.resetall.button"), () -> {
					this.light.reset();
					this.grid.refresh();
					this.preview.changed();
				}));
		this.grid.stretch().minHeight(420);

		final LinearLayout log = logSection();
		sections.add(section(tr("showcase.properties.title"), Label.muted(tr("showcase.properties.about")), this.grid,
				Row.of(this.preview, log.grow()).gap(12)));
	}

	/** Registers the setter of a row for the undo of the log and gives the row back. */
	@SuppressWarnings("unchecked")
	private <T> Property<T> prop(final Property<T> property, final Consumer<T> setter) {
		this.setters.put(property, value -> setter.accept((T) value));
		return property;
	}

	private LinearLayout logSection() {
		final LinearLayout box = stack(Label.muted(tr("showcase.properties.log.title")));
		for (int i = 0; i < LOG_SLOTS; i++) {
			final int slot = i;
			this.logTexts[i] = Label.create("");
			this.logTexts[i].grow();
			final Button undo = Button.icon("history", () -> undo(slot)).tooltip(tr("showcase.properties.log.undo"));
			this.logRows[i] = Row.of(this.logTexts[i], undo).gap(8);
			this.logRows[i].visible(false);
			box.add(this.logRows[i]);
		}
		return box;
	}

	private void record(final PropertyChange change) {
		final Consumer<Object> setter = this.setters.get(change.property());
		final String text = tr("showcase.properties.log.line", change.property().name(), shown(change.oldValue()),
				shown(change.newValue()));
		this.log.addFirst(new Entry(text, () -> {
			if (setter != null) {
				setter.accept(change.oldValue());
			}
		}));
		while (this.log.size() > LOG_SLOTS) {
			this.log.removeLast();
		}
		this.preview.changed();
		showLog();
	}

	private void undo(final int slot) {
		final Entry[] entries = this.log.toArray(new Entry[0]);
		if (slot < entries.length) {
			entries[slot].undo().run();
			this.grid.refresh();
			this.preview.changed();
		}
	}

	private void showLog() {
		final Entry[] entries = this.log.toArray(new Entry[0]);
		for (int i = 0; i < LOG_SLOTS; i++) {
			this.logRows[i].visible(i < entries.length);
			this.logTexts[i].setText(i < entries.length ? entries[i].text() : "");
		}
	}

	private static String shown(final Object value) {
		if (value instanceof Color color) {
			return color.toStringSharp();
		}
		if (value instanceof Double number) {
			return String.format("%.2f", number);
		}
		if (value instanceof Vector3f vector) {
			return String.format("(%.1f, %.1f, %.1f)", vector.x(), vector.y(), vector.z());
		}
		return String.valueOf(value);
	}
}
