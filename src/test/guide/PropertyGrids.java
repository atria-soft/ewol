package guide;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector3f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.property.Property;
import org.atriasoft.ewol.widget.property.PropertyGrid;

public final class PropertyGrids {
	enum Kind { POINT, SPOT, SUN }

	/** The object the grid edits: its fields change only through the setters the rows call. */
	static final class Light {
		String name = "Lamp";
		boolean enabled = true;
		Kind kind = Kind.POINT;
		Color color = Color.ORANGE;
		double intensity = 0.8;
		Vector3f position = new Vector3f(0, 2, 0);
	}

	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Light light = new Light();
		final Label last = Label.create("Nothing changed yet");
		final PropertyGrid grid = PropertyGrid.create()
				.add(Property.text("Name", () -> light.name, text -> light.name = text)
						.validate(text -> text.isBlank() ? "A name is needed" : null))     // a message keeps the setter from being called
				.section("Light",
						Property.bool("Enabled", () -> light.enabled, value -> light.enabled = value),
						Property.choice("Kind", Kind.class, () -> light.kind, value -> light.kind = value),
						Property.color("Color", () -> light.color, value -> light.color = value),
						Property.slider("Intensity", () -> light.intensity, value -> light.intensity = value)
								.range(0, 2).step(0.05).decimals(2).defaultValue(0.8).help("1 is the sun at noon"),
						Property.vector3("Position", () -> light.position, value -> light.position = value).step(0.1))
				.onChange(change -> last.setText(change.property().name() + ": " + change.oldValue() + " -> " + change.newValue()));
		return Window.create("Properties").size(420, 420).content(Column.of(grid.grow(), last).gap(8).padding(12));
	}
}
