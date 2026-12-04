package sample.atriasoft.ewol;

import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Test widget for the Dialog component.
 *
 * Demonstrates how to use Dialog with title, content, footer buttons,
 * close behavior, and custom sizing.
 *
 * The onX(...) listeners of the widgets are kept by the widget, as long as it lives.
 */
public class TestWidgetDialog implements TestWidgetInterface {
	private static final Logger LOGGER = LoggerFactory.getLogger(TestWidgetDialog.class);

	private Button openButton;
	private Dialog currentDialog;
	private TextField nameEntry;
	private Slider volumeSlider;
	private CheckBox enableCheck;

	// --- Callbacks ---

	private void onOpenButtonClick() {
		LOGGER.info("Opening Dialog popup...");

		this.nameEntry = TextField.create().text("").placeholder("Enter your name...");
		this.nameEntry.stretch();

		final Label volumeLabel = Label.create("50");
		this.volumeSlider = Slider.create().range(0, 100).value(50).step(1);
		this.volumeSlider.grow();
		this.volumeSlider.onChange(this::onVolumeChanged);

		this.enableCheck = CheckBox.create("Enable feature").checked(false);
		this.enableCheck.stretch();

		// Build content
		final Column content = Column.create();
		content.subWidgetAdd(Label.create("Name:").stretch());
		content.subWidgetAdd(this.nameEntry);
		content.subWidgetAdd(Label.create("Volume:").stretch());
		final Row sliderRow = Row.create();
		sliderRow.subWidgetAdd(this.volumeSlider);
		sliderRow.subWidgetAdd(volumeLabel);
		content.subWidgetAdd(sliderRow);
		content.subWidgetAdd(this.enableCheck);

		// Build dialog
		this.currentDialog = Dialog.create().title("Sample Dialog");
		this.currentDialog.content(content);

		// Footer buttons
		final Button btnOk = Button.create("OK");
		btnOk.onClick(this::onOkClicked);
		this.currentDialog.footer(btnOk);

		final Button btnCancel = Button.create("Cancel");
		btnCancel.onClick(this::onCancelClicked);
		this.currentDialog.footer(btnCancel);

		// Show as popup
		final Window windows = this.openButton.getWindows();
		if (windows != null) {
			windows.popUpWidgetPush(this.currentDialog);
			LOGGER.info("Dialog pushed to popup stack");
		} else {
			LOGGER.error("Cannot open Dialog: windows is null");
		}
	}

	private void onVolumeChanged(final Double value) {
		LOGGER.info("Volume changed: {}", value);
	}

	private void onOkClicked() {
		LOGGER.info("Dialog OK clicked - name={}, volume={}, enabled={}",
				this.nameEntry.getText(),
				this.volumeSlider.getValue(),
				this.enableCheck.isChecked());
		this.currentDialog.destroy();
		this.currentDialog = null;
	}

	private void onCancelClicked() {
		LOGGER.info("Dialog Cancel clicked");
		this.currentDialog.destroy();
		this.currentDialog = null;
	}

	@Override
	public Widget getWidget() {
		this.openButton = Button.createLabelButton("Open Dialog");
		this.openButton.onClick(this::onOpenButtonClick);
		return this.openButton;
	}

	@Override
	public String getTitle() {
		return "Dialog";
	}

	@Override
	public String getDescription() {
		return "Structured popup with title, content and footer";
	}

	@Override
	public String getCategory() {
		return "Dialog";
	}
}
