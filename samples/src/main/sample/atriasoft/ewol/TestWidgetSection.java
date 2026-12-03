package sample.atriasoft.ewol;

import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Section;
import org.atriasoft.ewol.widget.Widget;

/**
 * Simple Section with title only (no checkbox, no icon).
 */
public class TestWidgetSection implements TestWidgetInterface {

	@Override
	public Widget getWidget() {
		final Section fieldSet = Section.create("General Settings")
				.add(Label.create("Option A"))
				.add(CheckBox.create("Enable feature"));
		fieldSet.setGrow(1);
		fieldSet.setStretch(false);
		return fieldSet;
	}

	@Override
	public String getTitle() {
		return "Section";
	}

	@Override
	public String getDescription() {
		return "Grouping container with border and legend";
	}

	@Override
	public String getCategory() {
		return "Basic";
	}
}
