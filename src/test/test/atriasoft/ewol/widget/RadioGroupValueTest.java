package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.RadioButton;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.TestAccess;
import org.atriasoft.ewol.widget.Widget;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import test.atriasoft.ewol.UserInput;

/** {@code RadioGroup<T>}: a value per radio, the value of the group, and a group that holds radios only. */
class RadioGroupValueTest {
	private enum Quality {
		LOW, HIGH
	}

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@Test
	void eachRadioStandsForAValueAndShowsItsText() {
		final RadioGroup<Quality> group = RadioGroup.<Quality>vertical().add(Quality.LOW, "Low").add(Quality.HIGH, "High")
				.value(Quality.HIGH);
		assertEquals(Quality.HIGH, group.getValue());
		assertEquals(1, group.getSelectedIndex());
		assertEquals("Low", group.getRadioButtons().get(0).getText());
		assertSame(group.getRadioButtons().get(1), group.getSelectedRadio());
		// a value alone: its text is String.valueOf
		final RadioGroup<Integer> numbers = RadioGroup.<Integer>horizontal().add(1).add(2);
		assertEquals("2", numbers.getRadioButtons().get(1).getText());
		assertNull(numbers.getValue(), "nothing checked yet");
	}

	@Test
	void theUserChoiceComesAsTheValue() {
		final List<Quality> chosen = new ArrayList<>();
		final RadioGroup<Quality> group = RadioGroup.<Quality>vertical().add(Quality.LOW, "Low")
				.add(Quality.HIGH, new Label("High")).onChange(quality -> chosen.add(quality));
		UserInput.click(group.getRadioButtons().get(1).getIndicator());
		assertEquals(List.of(Quality.HIGH), chosen);
		assertEquals(Quality.HIGH, group.getValue());
	}

	@Test
	void aValueGivenBeforeItsRadioIsCheckedWhenItArrives() {
		final RadioGroup<Quality> group = RadioGroup.<Quality>vertical().value(Quality.HIGH);
		assertNull(group.getValue());
		group.add(Quality.LOW, "Low");
		assertNull(group.getValue());
		group.add(Quality.HIGH, "High");
		assertEquals(Quality.HIGH, group.getValue());
		group.setValue(null);
		assertEquals(-1, group.getSelectedIndex());
	}

	@Test
	void aGroupHoldsRadiosOnlyAndARadioHasAValue() {
		final RadioGroup<String> group = RadioGroup.<String>vertical();
		final IllegalArgumentException value = assertThrows(IllegalArgumentException.class, () -> group.add(null, "x"));
		assertTrue(value.getMessage().contains("setValue(null)"), value.getMessage());
		assertThrows(IllegalArgumentException.class, () -> group.add("a", (Label) null));
		assertEquals(0, group.getRadioButtons().size());
	}

	@Test
	void theRadiosAreInTheLayoutOfTheGroupWhichFollowsThem() {
		// no add(widget), insert, remove(widget), setChildren: a group is a compound widget (CompoundContentTest)
		final RadioGroup<String> group = RadioGroup.<String>vertical().add("a").add("b").value("b");
		final RadioButton first = group.getRadioButtons().get(0);
		final List<Widget> radios = TestAccess.treeChildren(group).get(0).getChildren();
		assertEquals(List.<Widget>of(first, group.getRadioButtons().get(1)), radios);
		// a radio moved elsewhere leaves the group: the group forgets it, the selection follows its radio
		Column.of(first);
		assertEquals(1, group.getRadioButtons().size());
		assertEquals("b", group.getValue());
		assertEquals(0, group.getSelectedIndex());
		// a radio checked by the code still unchecks the others of its group
		group.add("c");
		group.getRadioButtons().get(1).setChecked(true);
		assertEquals("c", group.getValue());
		assertFalse(group.getRadioButtons().get(0).isChecked());
	}

	@Test
	void removeTakesTheRadioOfAValueAwayAndTheSelectionFollowsItsRadio() {
		final List<String> chosen = new ArrayList<>();
		final RadioGroup<String> group = RadioGroup.<String>vertical().add("a").add("b").add("c").value("c");
		group.onChange(value -> chosen.add(value));
		final RadioButton removed = group.getRadioButtons().get(0);
		assertTrue(group.remove("a"));
		assertTrue(removed.isDisposed());
		assertEquals(List.of("b", "c"), List.of(group.getRadioButtons().get(0).getText(), group.getRadioButtons().get(1).getText()));
		assertEquals(2, TestAccess.treeChildren(group).get(0).getChildren().size());
		assertEquals("c", group.getValue());
		assertEquals(1, group.getSelectedIndex(), "the index followed its radio");
		assertEquals(false, group.remove("zzz"));
		assertEquals(false, group.remove((String) null), "remove(getValue()) is safe with none checked");
		// the radio kept its place for the user: clicking the first radio left gives "b", not a ghost
		UserInput.click(group.getRadioButtons().get(0).getIndicator());
		assertEquals(List.of("b"), chosen);
		assertEquals("b", group.getValue());
		// removing the radio checked checks none, and tells nothing
		assertTrue(group.remove("b"));
		assertNull(group.getValue());
		assertEquals(-1, group.getSelectedIndex());
		assertEquals(List.of("b"), chosen);
		assertEquals(1, group.getRadioButtons().size());
		// a radio added again is a new radio
		group.add("a").value("a");
		assertEquals("a", group.getValue());
		assertEquals(2, TestAccess.treeChildren(group).get(0).getChildren().size());
	}

	@Test
	void removeAndClearDestroyTheRadiosButNotTheWidgetGivenToAdd() {
		final RadioGroup<String> group = RadioGroup.<String>vertical();
		final Label first = new Label("first");
		final Label second = new Label("second");
		group.add("a", first).add("b", second);
		final RadioButton radio = group.getRadioButtons().get(0);
		assertTrue(group.remove("a"));
		assertTrue(radio.isDisposed());
		assertFalse(first.isDisposed(), "the widget given to add(value, widget) is not destroyed");
		// it goes elsewhere
		final Column column = Column.of(first);
		assertSame(first, column.getChildren().get(0));
		final RadioButton other = group.getRadioButtons().get(0);
		group.clear();
		assertTrue(other.isDisposed());
		assertFalse(second.isDisposed());
		assertEquals(List.of(), group.getChildren());
	}

	@Test
	void clearTakesAllTheRadiosAndTheSelectionAway() {
		final RadioGroup<String> group = RadioGroup.<String>vertical().add("a").add("b").value("b");
		final List<RadioButton> radios = group.getRadioButtons();
		group.clear();
		assertEquals(0, group.getRadioButtons().size());
		assertEquals(0, TestAccess.treeChildren(group).get(0).getChildren().size());
		assertNull(group.getValue());
		assertEquals(-1, group.getSelectedIndex());
		assertTrue(radios.stream().allMatch(RadioButton::isDisposed));
		// a value waiting for its radio is forgotten too
		final RadioGroup<String> waiting = RadioGroup.<String>vertical().value("x");
		waiting.clear();
		waiting.add("x");
		assertNull(waiting.getValue(), "clear() forgot the value that waited");
		group.add("z");
		assertNull(group.getValue());
	}

	@Test
	void aRadioTakenToAnotherContainerLeavesTheGroupInStep() {
		final RadioGroup<String> group = RadioGroup.<String>vertical().add("a").add("b").value("b");
		final RadioButton moved = group.getRadioButtons().get(0);
		Row.of(moved);
		assertEquals(1, group.getRadioButtons().size());
		assertEquals("b", group.getValue());
		assertEquals(0, group.getSelectedIndex());
	}
}
