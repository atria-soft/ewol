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
		button.onClick(() -> Events1.onClicked(this));
		button.onClick(this::instanceClicked);
		button.onClick(this::instanceClicked);
		button.onClick(this::instanceClicked);
		// lambdas
		button.onClick(() -> {
			this.amount = 3.0f;
			this.instanceClicked();
		});
		button.onClick(() -> this.instanceClicked());
		button.onClick(() -> other.instanceClicked());
		button.signalClick.connectAuto(this.field, (final Button self) -> self.label("x"));
		button.onClick(() -> this.amount = 4.0f);
		button.onClick(() -> this.amount = 5.0f);
		button.onPress(() -> this.amount = 6.0f);
		button.onRelease(() -> Events1.onClicked(this));
		button.onHoverEnter(() -> this.amount = 7.0f);
		button.onHoverLeave(() -> this.amount = 8.0f);
		// owner that is not simple but unused by the listener
		button.onClick(() -> this.amount = 9.0f);
		// the receiver is an expression
		Button.create("again").onClick(() -> Events1.onClicked(this));
		// connect(owner, f) with the result dropped
		button.onClick(() -> this.amount = 10.0f);
	}

	void values() {
		final Slider slider = Slider.create();
		slider.onChange(value -> Events1.onAmount(this, value.floatValue()));
		slider.onChange(value -> this.instanceAmount(value.floatValue()));
		slider.onChange((final Double v) -> {
			this.amount = v.floatValue();
		});
		slider.onChange(v -> this.amount = v.floatValue());
		slider.onChange(value -> this.instanceAmount(value.floatValue()));
		final Select select = Select.create("a", "b");
		select.onIndexChange(index -> Events1.onIndex(this, index));
		select.onIndexChange((final int index) -> this.amount = index);
		select.onIndexChange(index -> this.amount = index);
		select.onIndexChange((final int index) -> this.amount = index);
		select.onIndexChange((final int index) -> {
			if (index >= 0) {
				this.amount = index;
			}
		});
		final RadioGroup group = new RadioGroup();
		group.onIndexChange(index -> Events1.onIndex(this, index));
		final NumberField number = NumberField.create();
		number.onChange((final Double v) -> this.amount = v.floatValue());
		number.onChange((final Double v) -> this.amount = v.floatValue());
		final FileChooser chooser = FileChooser.create();
		chooser.onValidate(path -> Events1.onPath(this, path.toString()));
		chooser.onValidate(path -> this.instanceText(path.toString()));
		chooser.onValidate((final Path chosenPath) -> { final String filePath = chosenPath.toString(); this.amount = filePath.length(); });
		chooser.onValidate((final Path ignored) -> this.amount = 1.0f);
		chooser.onValidateAll((final java.util.List<Path> paths) -> this.amount = paths.size());
		chooser.onCancel(() -> Events1.onClicked(this));
		final CheckBox check = CheckBox.create("c");
		check.onChange(checked -> Events1.onChecked(this, checked));
		check.onChange((final Boolean on) -> this.amount = on ? 1.0f : 0.0f);
		final TextField text = new TextField();
		text.onChange((final String s) -> this.amount = s.length());
		text.onSubmit((final String typed) -> this.instanceText(typed));
		final ColorPicker picker = ColorPicker.create();
		picker.onChange((final Color c) -> this.amount = c.r());
		final SplitPane split = SplitPane.create();
		split.onChange((final Float f) -> this.amount = f);
		final SelectPopup popup = new SelectPopup();
		popup.onChoose((final int i) -> this.amount = i);
		popup.onClose(() -> this.amount = 0.0f);
		final Label label = Label.create("l");
		label.onClick(() -> Events1.onClicked(this));
		final Section section = Section.create("s");
		section.onCheckedChange(checked -> { if (checked) { this.amount = 1.0f; } });
		section.onCheckedChange(checked -> {
			if (checked) {
				return;
			}
			this.amount = 0.0f;
			instanceClicked();
		});
		section.onCheckedChange(checked -> { if (checked) { Events1.onClicked(this); } });
		ThemeManager.onChange(this, (final Events1 self, final org.atriasoft.ewol.theme.Theme theme) -> self.amount = 1.0f);
	}

	/** A widget of the application: shortcuts and kept connections of the base class. */
	static class Field extends TextField {
		Field(final Connection c) {
			shortCutAdd("ctrl+s", "save");
			shortCutClean();
			keepConnection(c);
			emit(SUBMIT, "a");
			emit(SUBMIT, String.valueOf(1));
		}
	}

	/** A subclass emitting its own event. */
	static class Press extends Button {
		void press() {
			emit(CLICK);
		}
	}

	void nested(final Events1 owner) {
		final Button outer = Button.create("outer");
		outer.onClick(() -> {
			final FileChooser nested = FileChooser.create();
			nested.onValidate((final Path chosenPath) -> { final String p = chosenPath.toString(); this.amount = p.length(); });
			nested.onCancel(() -> this.amount = 0.0f);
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
