package sample.atriasoft.ewol;

import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.Widget;

public class TestWidgetRadioButton implements TestWidgetInterface {

	@Override
	public Widget getWidget() {
		final RadioGroup group = RadioGroup.vertical()
				.addRadio("Option A")
				.addRadioWidget(new Label("").markup("Option <b>B</b> (bold)"))
				.addRadio("Option C")
				.selectedIndex(0);
		group.setGrow(1);
		group.setStretch(true);
		return group;
	}

	@Override
	public String getTitle() {
		return "Radio Button";
	}

	@Override
	public String getDescription() {
		return "Exclusive selection radio buttons with text labels";
	}

	@Override
	public String getCategory() {
		return "Basic";
	}
}
