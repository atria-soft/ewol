package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.lang.ref.WeakReference;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.ColorPicker;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Entry;
import org.atriasoft.ewol.widget.FieldSet;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.ImageDisplay;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.LabelOnSVG;
import org.atriasoft.ewol.widget.NumberInput;
import org.atriasoft.ewol.widget.RadioButton;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.RadioIndicator;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.SplitPane;
import org.atriasoft.ewol.widget.Tick;
import org.atriasoft.ewol.widget.TreeView;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.menu.MenuItem;
import org.atriasoft.ewol.widget.meta.ColorPickerPopup;
import org.atriasoft.ewol.widget.meta.FileChooser;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * A listener given to a fluent {@code onX(...)} lives as long as its widget: a signal holds the connection of a
 * listener only weakly, and a widget that dropped it lost the listener at the first garbage collection. The widget
 * does not keep itself alive through a listener that captures it, and a destroyed widget lets its listeners go.
 */
class FluentListenerTest {

	/** A widget, the emission of the signal its listener waits for, and the calls of that listener. */
	private record Probe(String name, Widget widget, Runnable emit, AtomicInteger calls) {}

	private final List<Probe> probes = new ArrayList<>();

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	/**
	 * Run the garbage collector until a weakly reachable object is collected: the weak references of the
	 * connections nobody keeps are cleared by the same collection.
	 */
	private static void collectGarbage() {
		collectGarbageUntilCleared(new WeakReference<>(new Object()));
	}

	private static void collectGarbageUntilCleared(final WeakReference<?> reference) {
		for (int iii = 0; iii < 50 && reference.get() != null; iii++) {
			System.gc();
			// allocations push a collection even when System.gc() is only a hint
			final List<byte[]> pressure = new ArrayList<>();
			for (int jjj = 0; jjj < 64; jjj++) {
				pressure.add(new byte[64 * 1024]);
			}
			assertEquals(64, pressure.size());
		}
		System.gc();
	}

	private <T extends Widget> void probe(
			final String name,
			final T widget,
			final BiConsumer<T, Runnable> connect,
			final Consumer<T> emit) {
		final AtomicInteger calls = new AtomicInteger();
		connect.accept(widget, calls::incrementAndGet);
		this.probes.add(new Probe(name, widget, () -> emit.accept(widget), calls));
	}

	@Test
	void everyFluentListenerSurvivesTheGarbageCollector() {
		probe("CheckBox.onValueChange", CheckBox.create("c"), (w, hit) -> w.onValueChange(v -> hit.run()), w -> w.signalValue.emit(true));
		probe("CheckBox.onClick", CheckBox.create("c"), (w, hit) -> w.onClick(hit), w -> w.signalClick.emit());
		probe("Slider.onValueChange", Slider.create(), (w, hit) -> w.onValueChange(v -> hit.run()), w -> w.signalValue.emit(1.0f));
		probe("Entry.onModify", Entry.create(), (w, hit) -> w.onModify(v -> hit.run()), w -> w.signalModify.emit("x"));
		probe("Entry.onEnter", Entry.create(), (w, hit) -> w.onEnter(v -> hit.run()), w -> w.signalEnter.emit("x"));
		probe("Label.onPressed", Label.create("l"), (w, hit) -> w.onPressed(hit), w -> w.signalPressed.emit());
		probe("RadioGroup.onSelectionChanged", RadioGroup.vertical(), (w, hit) -> w.onSelectionChanged(v -> hit.run()),
				w -> w.signalSelectionChanged.emit(0));
		probe("RadioButton.onValueChange", RadioButton.create("r"), (w, hit) -> w.onValueChange(v -> hit.run()),
				w -> w.signalValue.emit(true));
		probe("RadioButton.onClick", RadioButton.create("r"), (w, hit) -> w.onClick(hit), w -> w.signalClick.emit());
		probe("NumberInput.onValueChange", NumberInput.create(), (w, hit) -> w.onValueChange(v -> hit.run()),
				w -> w.signalValue.emit(1L));
		probe("NumberInput.onDoubleValueChange", NumberInput.create(), (w, hit) -> w.onDoubleValueChange(v -> hit.run()),
				w -> w.signalValueDouble.emit(1.0));
		probe("ColorPicker.onColorChanged", ColorPicker.create(), (w, hit) -> w.onColorChanged(v -> hit.run()),
				w -> w.signalColorChanged.emit(Color.RED));
		probe("ColorPickerPopup.onColorChanged", ColorPickerPopup.create(), (w, hit) -> w.onColorChanged(v -> hit.run()),
				w -> w.signalColorChanged.emit(Color.RED));
		probe("ColorPickerPopup.onValidate", ColorPickerPopup.create(), (w, hit) -> w.onValidate(v -> hit.run()),
				w -> w.signalValidate.emit(Color.RED));
		probe("ColorPickerPopup.onCancel", ColorPickerPopup.create(), (w, hit) -> w.onCancel(hit), w -> w.signalCancel.emit());
		probe("FieldSet.onActivate", FieldSet.create("f"), (w, hit) -> w.onActivate(hit), w -> w.signalActivate.emit());
		probe("FieldSet.onDeactivate", FieldSet.create("f"), (w, hit) -> w.onDeactivate(hit), w -> w.signalDeactivate.emit());
		probe("SplitPane.onSplitChange", SplitPane.create(), (w, hit) -> w.onSplitChange(v -> hit.run()),
				w -> w.signalSplitChanged.emit(0.5f));
		probe("ImageDisplay.onPressed", ImageDisplay.create(), (w, hit) -> w.onPressed(hit), w -> w.signalPressed.emit());
		probe("LabelOnSVG.onPressed", LabelOnSVG.create("l"), (w, hit) -> w.onPressed(hit), w -> w.signalPressed.emit());
		probe("Tick.onValueChange", Tick.create(), (w, hit) -> w.onValueChange(v -> hit.run()), w -> w.signalValue.emit(true));
		probe("Tick.onClick", Tick.create(), (w, hit) -> w.onClick(hit), w -> w.signalClick.emit());
		probe("RadioIndicator.onValueChange", RadioIndicator.create(), (w, hit) -> w.onValueChange(v -> hit.run()),
				w -> w.signalValue.emit(true));
		probe("RadioIndicator.onClick", RadioIndicator.create(), (w, hit) -> w.onClick(hit), w -> w.signalClick.emit());
		// the widgets that kept their connections each in a list of their own
		probe("Button.onClick", Button.create("b"), (w, hit) -> w.onClick(hit), w -> w.signalClick.emit());
		probe("Button.onDown", Button.create("b"), (w, hit) -> w.onDown(hit), w -> w.signalDown.emit());
		probe("Button.onUp", Button.create("b"), (w, hit) -> w.onUp(hit), w -> w.signalUp.emit());
		probe("Icon.onPressed", Icon.create("add"), (w, hit) -> w.onPressed(hit), w -> w.signalPressed.emit());
		probe("TreeView.onSelect", TreeView.create(), (w, hit) -> w.onSelect(v -> hit.run()), w -> w.signalSelect.emit(null));
		probe("TreeView.onActivate", TreeView.create(), (w, hit) -> w.onActivate(v -> hit.run()), w -> w.signalActivate.emit(null));
		probe("TreeView.onExpand", TreeView.create(), (w, hit) -> w.onExpand(v -> hit.run()), w -> w.signalExpand.emit(null));
		probe("TreeView.onCollapse", TreeView.create(), (w, hit) -> w.onCollapse(v -> hit.run()), w -> w.signalCollapse.emit(null));
		probe("TreeView.onColumnAction", TreeView.create(), (w, hit) -> w.onColumnAction(v -> hit.run()),
				w -> w.signalColumnAction.emit(null));
		probe("MenuItem.onSelect", MenuItem.create("m"), (w, hit) -> w.onSelect(hit), w -> w.signalClick.emit());
		probe("Dialog.onClose", Dialog.create(), (w, hit) -> w.onClose(hit), w -> w.signalClose.emit());
		probe("FileChooser.onValidate", FileChooser.create(), (w, hit) -> w.onValidate(v -> hit.run()),
				w -> w.signalValidatePaths.emit(List.of(Path.of("a"))));
		probe("FileChooser.onValidateAll", FileChooser.create(), (w, hit) -> w.onValidateAll(v -> hit.run()),
				w -> w.signalValidatePaths.emit(List.of(Path.of("a"))));
		probe("FileChooser.onCancel", FileChooser.create(), (w, hit) -> w.onCancel(hit), w -> w.signalCancel.emit());
		probe("Select.onSelectionChanged(index)", Select.create(), (w, hit) -> w.onSelectionChanged((final Integer v) -> hit.run()),
				w -> w.signalSelectionChanged.emit(0));
		probe("Select.onSelectionChanged(index, value)", Select.create(),
				(w, hit) -> w.onSelectionChanged((final Integer v, final String s) -> hit.run()), w -> w.signalSelectionChanged.emit(0));

		collectGarbage();

		final List<String> lost = new ArrayList<>();
		for (final Probe probe : this.probes) {
			probe.emit().run();
			if (probe.calls().get() != 1) {
				lost.add(probe.name() + " (" + probe.calls().get() + " call)");
			}
		}
		assertEquals(List.of(), lost, "listeners lost at the garbage collection");
	}

	private static WeakReference<Button> buttonListeningToItself() {
		final Button button = Button.create("b");
		button.onClick(() -> button.setPropertyStyle("Button.flat"));
		return new WeakReference<>(button);
	}

	@Test
	void aListenerCapturingItsWidgetDoesNotKeepTheWidget() {
		final WeakReference<Button> button = buttonListeningToItself();
		collectGarbageUntilCleared(button);
		assertNull(button.get(), "the button is kept alive by its own listener");
	}

	private static WeakReference<Object> listenWithPayload(final Dialog dialog, final AtomicInteger calls) {
		final Object payload = new Object();
		dialog.onClose(() -> calls.addAndGet(payload.hashCode() == 0 ? 2 : 1));
		return new WeakReference<>(payload);
	}

	@Test
	void aDestroyedWidgetLetsItsListenersGo() {
		final Dialog dialog = Dialog.create();
		final AtomicInteger calls = new AtomicInteger();
		final WeakReference<Object> payload = listenWithPayload(dialog, calls);
		collectGarbage();
		assertNotNull(payload.get(), "the listener of a live widget was collected");
		// the close is emitted before the end of the dialog: its listener runs
		dialog.cancel();
		assertEquals(1, calls.get());
		// the dialog, still referenced here, holds its listener no more
		collectGarbageUntilCleared(payload);
		assertNull(payload.get(), "a destroyed dialog still holds its listener");
	}
}
