package t;

import java.nio.file.Path;
import java.util.function.Consumer;
import org.atriasoft.esignal.Connection;
import org.atriasoft.esignal.Signal;
import org.atriasoft.esignal.SignalEmpty;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.ColorPicker;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.ProgressBar;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.Section;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.SplitPane;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.meta.FileChooser;
import org.atriasoft.ewol.widget.meta.SelectPopup;
import org.atriasoft.etk.Color;

/** The connections of ewol signals, in every shape seen downstream. */
public class Events1 {
	/** An application's own signals: never touched. */
	public final SignalEmpty signalCancel = new SignalEmpty();
	public final Signal<String> signalValidate = new Signal<>();
	private Connection kept = null;
	private float amount = 0.0f;
	private final Button field = Button.create("field");

	private static void onClicked(final Events1 self) {
		self.amount = 1.0f;
	}

	private static void onAmount(final Events1 self, final float value) {
		self.amount = value;
	}

	private static void onIndex(final Events1 self, final Integer index) {
		self.amount = index;
	}

	private static void onPath(final Events1 self, final String path) {
		self.amount = path.length();
	}

	private static void onChecked(final Events1 self, final Boolean value) {
		self.amount = value ? 1.0f : 0.0f;
	}

	private void instanceClicked() {
		this.amount = 2.0f;
	}

	private void instanceAmount(final float value) {
		this.amount = value;
	}

	private void instanceText(final String text) {
		this.amount = text.length();
	}

	void connections(final Events1 other) {
		final Button button = Button.create("go");
		// method references
		button.signalClick.connectAuto(this, Events1::onClicked);
		button.signalClick.connectAuto(this, Events1::instanceClicked);
		button.signalClick.connectAutoRemoveObject(this, this::instanceClicked);
		button.signalClick.connect(this::instanceClicked);
		// lambdas
		button.signalClick.connectAuto(this, (final Events1 self) -> {
			self.amount = 3.0f;
			self.instanceClicked();
		});
		button.signalClick.connectAuto(this, (final Events1 self) -> self.instanceClicked());
		button.signalClick.connectAuto(other, (final Events1 self) -> self.instanceClicked());
		button.signalClick.connectAuto(this.field, (final Button self) -> self.label("x"));
		button.signalClick.connectAutoRemoveObject(this, () -> this.amount = 4.0f);
		button.signalClick.connect(() -> this.amount = 5.0f);
		button.signalDown.connectAuto(this, (final Events1 self) -> self.amount = 6.0f);
		button.signalUp.connectAuto(this, Events1::onClicked);
		button.signalEnter.connectAutoRemoveObject(this, () -> this.amount = 7.0f);
		button.signalLeave.connectAutoRemoveObject(this, () -> this.amount = 8.0f);
		// owner that is not simple but unused by the listener
		button.signalClick.connectAuto(this.field, (final Button self) -> this.amount = 9.0f);
		// the receiver is an expression
		Button.create("again").signalClick.connectAuto(this, Events1::onClicked);
		// connect(owner, f) with the result dropped
		button.signalClick.connect(this, (final Events1 self) -> self.amount = 10.0f);
	}

	void values() {
		final Slider slider = Slider.create();
		slider.signalValue.connectAuto(this, Events1::onAmount);
		slider.signalValue.connectAuto(this, Events1::instanceAmount);
		slider.signalValue.connectAutoRemoveObject(this, (final Float v) -> {
			this.amount = v;
		});
		slider.signalValue.connectAutoRemoveObject(this, v -> this.amount = v);
		slider.signalValue.connect(this::instanceAmount);
		final Select select = Select.create("a", "b");
		select.signalSelectionChanged.connectAuto(this, Events1::onIndex);
		select.signalSelectionChanged.connectAutoRemoveObject(this, (final Integer index) -> this.amount = index);
		select.signalSelectionChanged.connectAutoRemoveObject(this, index -> this.amount = index);
		select.signalSelectionChanged.connectAuto(this, (final Events1 self, final Integer index) -> self.amount = index);
		select.signalSelectionChanged.connectAutoRemoveObject(this, (final Integer index) -> {
			if (index != null && index >= 0) {
				this.amount = index;
			}
		});
		final RadioGroup group = new RadioGroup();
		group.signalSelectionChanged.connectAuto(this, Events1::onIndex);
		final NumberField number = NumberField.create();
		number.signalValue.connectAutoRemoveObject(this, (final Long v) -> this.amount = v);
		number.signalValueDouble.connectAutoRemoveObject(this, (final Double v) -> this.amount = v.floatValue());
		final FileChooser chooser = FileChooser.create();
		chooser.signalValidate.connectAuto(this, Events1::onPath);
		chooser.signalValidate.connectAuto(this, Events1::instanceText);
		chooser.signalValidate.connectAutoRemoveObject(this, (final String filePath) -> this.amount = filePath.length());
		chooser.signalValidate.connectAutoRemoveObject(this, (final String ignored) -> this.amount = 1.0f);
		chooser.signalValidatePaths.connectAutoRemoveObject(this, (final java.util.List<Path> paths) -> this.amount = paths.size());
		chooser.signalCancel.connectAuto(this, Events1::onClicked);
		final CheckBox check = CheckBox.create("c");
		check.signalValue.connectAuto(this, Events1::onChecked);
		check.signalValue.connectAutoRemoveObject(this, (final Boolean on) -> this.amount = on ? 1.0f : 0.0f);
		final TextField text = new TextField();
		text.signalModify.connectAutoRemoveObject(this, (final String s) -> this.amount = s.length());
		text.signalEnter.connectAuto(this, (final Events1 self, final String typed) -> self.instanceText(typed));
		final ColorPicker picker = ColorPicker.create();
		picker.signalColorChanged.connectAutoRemoveObject(this, (final Color c) -> this.amount = c.r());
		final SplitPane split = SplitPane.create();
		split.signalSplitChanged.connectAutoRemoveObject(this, (final Float f) -> this.amount = f);
		final SelectPopup popup = new SelectPopup();
		popup.signalSelectionChanged.connectAutoRemoveObject(this, (final Integer i) -> this.amount = i);
		popup.signalClosed.connectAutoRemoveObject(this, () -> this.amount = 0.0f);
		final Label label = Label.create("l");
		label.signalPressed.connectAuto(this, Events1::onClicked);
		final Section section = Section.create("s");
		section.signalActivate.connectAutoRemoveObject(this, () -> this.amount = 1.0f);
		section.signalDeactivate.connectAutoRemoveObject(this, () -> {
			this.amount = 0.0f;
			instanceClicked();
		});
		section.signalActivate.connectAuto(this, Events1::onClicked);
		ThemeManager.signalThemeChanged.connectAuto(this, (final Events1 self, final org.atriasoft.ewol.theme.Theme theme) -> self.amount = 1.0f);
	}

	/** A widget of the application: shortcuts and kept connections of the base class. */
	static class Field extends TextField {
		Field(final Connection c) {
			shortCutAdd("ctrl+s", "save");
			shortCutClean();
			keepConnection(c);
			signalEnter.emit("a");
			this.signalEnter.emit(String.valueOf(1));
		}
	}

	/** A subclass emitting its own event. */
	static class Press extends Button {
		void press() {
			this.signalClick.emit();
		}
	}

	void nested(final Events1 owner) {
		final Button outer = Button.create("outer");
		outer.signalClick.connectAutoRemoveObject(this, () -> {
			final FileChooser nested = FileChooser.create();
			nested.signalValidate.connectAutoRemoveObject(this, (final String p) -> this.amount = p.length());
			nested.signalCancel.connectAutoRemoveObject(this, () -> this.amount = 0.0f);
		});
	}

	void undecided(final Button button, final Slider slider, final Consumer<Float> keptListener) {
		this.kept = button.signalClick.connect(this, (final Events1 self) -> self.amount = 1.0f);
		final Connection local = button.signalDown.connect(this, (final Events1 self) -> self.amount = 1.0f);
		button.signalClick.emit();
		button.signalClick.disconnect(this.kept);
		button.signalClick.connectWeak(() -> this.amount = 1.0f);
		slider.signalValue.emit(1.0f);
		slider.signalValue.connectAutoRemoveObject(this, keptListener);
		final SignalEmpty asValue = button.signalClick;
		final CheckBox check = CheckBox.create("c");
		check.signalClick.connectAutoRemoveObject(this, () -> this.amount = 1.0f);
		check.signalDown.connectAutoRemoveObject(this, () -> this.amount = 1.0f);
		final ProgressBar progress = new ProgressBar();
		progress.signalValue.connectAutoRemoveObject(this, (final Float v) -> this.amount = v);
		final TextField text = new TextField();
		text.signalClick.connectAutoRemoveObject(this, () -> this.amount = 1.0f);
		text.signalShortcut.connectAuto(this, (final Events1 self, final String message) -> self.amount = 1.0f);
		ThemeManager.signalThemeChanged.connectAutoRemoveObject(this, (final org.atriasoft.ewol.theme.Theme theme) -> this.amount = 1.0f);
		// the application's own signals are not ewol's
		this.signalCancel.emit();
		this.signalValidate.connectAuto(this, (final Events1 self, final String v) -> self.amount = 1.0f);
	}
}
