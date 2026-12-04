package sample.atriasoft.ewol;

import org.atriasoft.etk.Color;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.RadioButton;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Widget;

public class TestWidgetRadioButtonWidget implements TestWidgetInterface {

	@Override
	public Widget getWidget() {
		final RadioGroup group = RadioGroup.vertical();
		group.setGrow(1);
		group.setStretch(true);

		// Option 1: Label with colored text
		final Label coloredLabel = new Label("").markup("<font color='#E91E63'>Pink option</font> with <b>formatted</b> text");
		coloredLabel.setAlign(Alignment.LEFT);
		group.addRadio(new RadioButton(coloredLabel));

		// Option 2: Horizontal sizer with icon + label
		final Row iconRow = Row.create();
		final Icon icon = Icon.create("home");
		icon.setAlign(Alignment.CENTER);
		iconRow.subWidgetAdd(icon);
		final Label iconLabel = new Label("Home option");
		iconLabel.setGrow(1);
		iconLabel.setAlign(Alignment.LEFT);
		iconRow.subWidgetAdd(iconLabel);
		group.addRadio(new RadioButton(iconRow));

		// Option 3: Multi-line label
		final Label multiLine = new Label("").markup("Multi-line option<br/><font color='#808080'>with a description below</font>");
		multiLine.setAlign(Alignment.LEFT);
		group.addRadio(new RadioButton(multiLine));

		group.selectedIndex(0);
		return group;
	}

	@Override
	public String getTitle() {
		return "Radio Button (Widget)";
	}

	@Override
	public String getDescription() {
		return "Radio buttons with custom widget content";
	}

	@Override
	public String getCategory() {
		return "Basic";
	}
}
