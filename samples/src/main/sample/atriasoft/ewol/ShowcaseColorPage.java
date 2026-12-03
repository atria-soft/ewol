package sample.atriasoft.ewol;

import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ColorPicker;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.meta.ColorPickerPopup;
import org.atriasoft.ewol.widget.meta.colorpicker.ColorHex;

/** The color picker: a button that opens it, a preview that follows live, and the Cancel that restores. */
final class ShowcaseColorPage extends ShowcasePage {
	@Override
	String titleKey() {
		return "showcase.page.color";
	}

	@Override
	String[] helpKeys() {
		return helpKeys("color", 4);
	}

	@Override
	void fill(final List<Widget> sections) {
		final Color start = Color.CORAL;
		final Box swatch = new Box().background(start).border(1, Color.GRAY).radius(8);
		swatch.minSizePixel(160, 64);
		swatch.expand(false, false).fill(false, false);
		final Label code = new Label(ColorHex.format(start));
		// The picker follows the user's work live: a Cancel gives the color of before back through the same signal.
		final ColorPicker picker = ColorPicker.create(start);
		keep(picker.signalColorChanged.connect(color -> {
			swatch.background(color);
			code.setPropertyValue(ColorHex.format(color));
		}));
		picker.expand(false, false).fill(false, false);
		sections.add(section(tr("showcase.color.section"),
				row(new Label(tr("showcase.color.pick")), picker),
				row(swatch, code)));

		// The dialog alone: its three outcomes, written in a label.
		final Label events = Label.muted(tr("showcase.color.events.none"));
		final Button open = Button.create(tr("showcase.color.open"), () -> {
			final ColorPickerPopup popup = ColorPickerPopup.create(Color.CORAL);
			keep(popup.signalColorChanged.connect(color -> events.setPropertyValue(
					tr("showcase.color.events.live", ColorHex.format(color)))));
			keep(popup.signalValidate.connect(color -> events.setPropertyValue(
					tr("showcase.color.events.validated", ColorHex.format(color)))));
			keep(popup.signalCancel.connect(() -> events.setPropertyValue(tr("showcase.color.events.canceled"))));
			windows().popUpWidgetPush(popup);
		});
		sections.add(section(tr("showcase.color.popup"), buttons(open), events));
	}
}
