package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.RadioButton;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.Row;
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
		final IllegalStateException widget = assertThrows(IllegalStateException.class, () -> group.add(new Label("x")));
		assertTrue(widget.getMessage().contains("add(value, widget)"), widget.getMessage());
		final IllegalArgumentException value = assertThrows(IllegalArgumentException.class, () -> group.add(null, "x"));
		assertTrue(value.getMessage().contains("setValue(null)"), value.getMessage());
		assertThrows(IllegalArgumentException.class, () -> group.add("a", (Label) null));
		assertEquals(0, group.getRadioButtons().size());
	}

	@Test
	void theInheritedMutatorsThrowAndNameTheCallToUse() {
		final RadioGroup<String> group = RadioGroup.<String>vertical().add("a").add("b");
		final RadioButton first = group.getRadioButtons().get(0);
		final Label other = new Label("x");
		final Map<String, Runnable> calls = new LinkedHashMap<>();
		calls.put("subWidgetAdd", () -> group.subWidgetAdd(other));
		calls.put("subWidgetAddStart", () -> group.subWidgetAddStart(other));
		calls.put("subWidgetAddFront", () -> group.subWidgetAddFront(other));
		calls.put("subWidgetRemove", () -> group.subWidgetRemove(first));
		calls.put("subWidgetRemoveAll", group::subWidgetRemoveAll);
		calls.put("subWidgetRemoveAllDelayed", group::subWidgetRemoveAllDelayed);
		calls.put("subWidgetReplace", () -> group.subWidgetReplace(first, other));
		calls.put("subWidgetUnLink", () -> group.subWidgetUnLink(first));
		calls.put("setSubWidgets", () -> group.setSubWidgets(List.of(other)));
		calls.put("addChildWidget", () -> group.addChildWidget("x", other));
		calls.put("the live list", () -> group.getSubWidgets().clear());
		for (final Map.Entry<String, Runnable> call : calls.entrySet()) {
			final RuntimeException refused = assertThrows(RuntimeException.class, () -> call.getValue().run(), call.getKey());
			if (refused instanceof IllegalStateException) {
				assertTrue(refused.getMessage().contains("add(value") || refused.getMessage().contains("remove(value)")
						|| refused.getMessage().contains("clear()"), call.getKey() + ": " + refused.getMessage());
			}
		}
		// nothing changed: the group and its radios are in step
		assertEquals(2, group.getRadioButtons().size());
		assertEquals(2, group.getSubWidgets().size());
		assertSame(first, group.getSubWidgets().get(0));
	}

	@Test
	void removeTakesTheRadioOfAValueAwayAndTheSelectionFollowsItsRadio() {
		final List<String> chosen = new ArrayList<>();
		final RadioGroup<String> group = RadioGroup.<String>vertical().add("a").add("b").add("c").value("c");
		group.onChange(value -> chosen.add(value));
		final RadioButton removed = group.getRadioButtons().get(0);
		assertTrue(group.remove("a"));
		assertTrue(removed.isDestroyed());
		assertEquals(List.of("b", "c"), List.of(group.getRadioButtons().get(0).getText(), group.getRadioButtons().get(1).getText()));
		assertEquals(2, group.getSubWidgets().size());
		assertEquals("c", group.getValue());
		assertEquals(1, group.getSelectedIndex(), "the index followed its radio");
		assertEquals(false, group.remove("zzz"));
		assertEquals(false, group.remove(null), "remove(getValue()) is safe with none checked");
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
		assertEquals(2, group.getSubWidgets().size());
	}

	@Test
	void clearTakesAllTheRadiosAndTheSelectionAway() {
		final RadioGroup<String> group = RadioGroup.<String>vertical().add("a").add("b").value("b");
		final List<RadioButton> radios = group.getRadioButtons();
		group.clear();
		assertEquals(0, group.getRadioButtons().size());
		assertEquals(0, group.getSubWidgets().size());
		assertNull(group.getValue());
		assertEquals(-1, group.getSelectedIndex());
		assertTrue(radios.stream().allMatch(RadioButton::isDestroyed));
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
