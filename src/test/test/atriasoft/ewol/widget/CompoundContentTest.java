package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.CheckMark;
import org.atriasoft.ewol.widget.ColorPicker;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Form;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.RadioButton;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.RadioMark;
import org.atriasoft.ewol.widget.Section;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.TestAccess;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.meta.ColorPickerDialog;
import org.atriasoft.ewol.widget.meta.FileChooser;
import org.atriasoft.ewol.widget.model.SpinPosition;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * A compound widget (made of widgets of its own) keeps its parts: it has no children call that would break them (no
 * setContent, add, remove...: they do not compile), the one that has a place for the user's widget (the content of a
 * radio, the body of a section) puts it there, and a select shows its selection in the widget its author gives.
 */
class CompoundContentTest {

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	/** A select that shows its selection in a widget of its own (here a label that counts its updates). */
	private static final class CountedSelect extends Select<String> {
		private final Label shown;
		int updates = 0;

		CountedSelect() {
			final Label label = new Label("");
			this.shown = label;
			setDisplay(label);
		}

		@Override
		protected void updateDisplay() {
			// the constructor of the select calls it before this one has its label
			if (this.shown == null) {
				return;
			}
			this.updates++;
			final int index = getSelectedIndex();
			this.shown.setText(index >= 0 ? "> " + getItem(index) : "-");
		}

		Label shown() {
			return this.shown;
		}
	}

	@Test
	void aSelectShowsItsSelectionInTheWidgetItsAuthorGives() {
		final CountedSelect select = new CountedSelect();
		assertEquals("-", select.shown().getText());
		select.items("a", "b", "c").selectedIndex(2);
		assertEquals("> c", select.shown().getText());
		assertTrue(select.updates >= 2);
		// it took the place of the label of the select, before the arrow
		final List<Widget> row = TestAccess.treeChildren(select).get(0).getChildren();
		assertSame(select.shown(), row.get(0));
		assertEquals(2, row.size());
	}

	@Test
	void aSelectRefusesANullDisplay() {
		assertThrows(IllegalArgumentException.class, () -> new Select<String>() {
			{
				setDisplay(null);
			}
		});
	}

	/** The children calls of the containers: none is on a compound widget, but the ones it declares itself. */
	private static final Set<String> CHILDREN_CALLS = Set.of("setContent", "getContent", "content", "clearContent", "add",
			"insert", "remove", "clear", "replace", "setChildren");

	/**
	 * The public children calls of a class taking a widget, or none (clear, getContent): the ones it would inherit from
	 * a container.
	 */
	private static List<String> childrenCalls(final Class<?> type) {
		final List<String> found = new ArrayList<>();
		for (final Method method : type.getMethods()) {
			if (!CHILDREN_CALLS.contains(method.getName())) {
				continue;
			}
			final Class<?>[] parameters = method.getParameterTypes();
			final boolean takesWidget = Arrays.stream(parameters)
					.anyMatch(parameter -> Widget.class.isAssignableFrom(parameter.isArray() ? parameter.getComponentType() : parameter)
							|| parameter == List.class);
			if (parameters.length == 0 || takesWidget) {
				found.add(method.getDeclaringClass().getSimpleName() + "." + method.getName() + Arrays.toString(parameters));
			}
		}
		return found;
	}

	@Test
	void theCompoundsHaveNoChildrenCall() {
		for (final Class<?> type : List.of(ColorPicker.class, CheckBox.class, Form.class, NumberField.class, TextField.class,
				CheckMark.class, RadioMark.class)) {
			assertEquals(List.of(), childrenCalls(type), type.getSimpleName());
		}
		// clear() of a select takes its items away
		assertEquals(List.of("Select.clear[]"), childrenCalls(Select.class));
		// a section has a body: add(widgets...) fills it
		assertEquals(List.of("Section.add[class [Lorg.atriasoft.ewol.widget.Widget;]"), childrenCalls(Section.class));
		// a group makes its radios: add(value, widget) makes one of a widget, clear() takes them all away
		final List<String> group = childrenCalls(RadioGroup.class);
		group.sort(null);
		assertEquals(List.of("RadioGroup.add[class java.lang.Object, class org.atriasoft.ewol.widget.Widget]", "RadioGroup.clear[]"), group);
	}

	@Test
	void theBuiltDialogsRefuseTheContentOfTheDialog() {
		// the exception that stays: a Dialog keeps its content API, and these three are dialogs built of their own
		for (final Dialog dialog : List.of(Dialog.prompt("Name", "Your name"), new FileChooser(), new ColorPickerDialog())) {
			final String name = dialog.getClass().getSimpleName();
			final Widget body = dialog.getContent();
			final IllegalStateException set = assertThrows(IllegalStateException.class, () -> dialog.content(new Spacer()), name);
			assertTrue(set.getMessage().contains("Dialog.create().content(widget)"), set.getMessage());
			assertThrows(IllegalStateException.class, dialog::clearContent, name);
			assertSame(body, dialog.getContent(), name + ": nothing changed");
			assertNull(body, name + ": its body is its own, not given");
			assertEquals(List.of(), dialog.getChildren(), name);
		}
	}

	@Test
	void aNumberFieldKeepsItsEntryAndItsButtons() {
		final NumberField field = new NumberField();
		// one part, the row of the entry and its two buttons (on the right by default)
		assertEquals(1, TestAccess.treeChildren(field).size());
		final List<Widget> row = TestAccess.treeChildren(field).get(0).getChildren();
		assertEquals(3, row.size());
		assertTrue(row.get(0) instanceof TextField);
		field.setSpinMode(SpinPosition.LEFT_RIGHT);
		assertEquals(3, TestAccess.treeChildren(field).get(0).getChildren().size());
		assertTrue(TestAccess.treeChildren(field).get(0).getChildren().get(1) instanceof TextField);
	}

	@Test
	void theContentOfARadioGoesNextToItsMark() {
		final RadioButton radio = RadioButton.create("first");
		final Label second = new Label("second");
		radio.content(second);
		assertSame(second, radio.getContent());
		assertEquals(List.<Widget>of(second), radio.getChildren());
		assertEquals("second", radio.getText());
		// the mark stays, the first label left
		final List<Widget> row = TestAccess.treeChildren(radio).get(0).getChildren();
		assertEquals(2, row.size());
		assertSame(radio.getIndicator(), row.get(0));
		assertSame(second, row.get(1));
		assertThrows(IllegalArgumentException.class, () -> radio.setContent(null));
		radio.clearContent();
		assertNull(radio.getContent());
		assertEquals(1, TestAccess.treeChildren(radio).get(0).getChildren().size());
		// what the application sees in a radio is its content, not the row of the mark and the content
		assertEquals(List.of(), radio.getChildren());
	}

	@Test
	void theCompoundWidgetsAreFinal() {
		for (final Class<?> type : List.of(Button.class, CheckBox.class, RadioButton.class, RadioGroup.class, Section.class)) {
			assertTrue(Modifier.isFinal(type.getModifiers()), type.getSimpleName() + " is final");
		}
	}
}
