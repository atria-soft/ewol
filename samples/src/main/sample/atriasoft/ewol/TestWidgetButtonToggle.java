package sample.atriasoft.ewol;

import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Widget;

public class TestWidgetButtonToggle implements TestWidgetInterface {

	@Override
	public Widget getWidget() {
		// A button that stays checked after a click, and shows another text, until the next click
		final Button button = Button.create("hello, how are you");
		button.onClick(() -> {
			button.setChecked(!button.isChecked());
			button.label(button.isChecked() ? "You clicked me" : "hello, how are you");
		});
		return button;
	}

	@Override
	public String getTitle() {
		return "Simple Button toggle";
	}

	@Override
	public String getDescription() {
		return "Two-state toggle button";
	}

	@Override
	public String getCategory() {
		return "Basic";
	}
}
