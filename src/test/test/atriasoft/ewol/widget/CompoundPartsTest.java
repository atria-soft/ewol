package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.CheckMark;
import org.atriasoft.ewol.widget.ColorPicker;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Form;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.Popup;
import org.atriasoft.ewol.widget.RadioButton;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.RadioMark;
import org.atriasoft.ewol.widget.Section;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.SingleContainer;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.TestAccess;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.meta.ColorPickerDialog;
import org.atriasoft.ewol.widget.meta.FileChooser;
import org.atriasoft.ewol.widget.meta.filechooser.FilePreview;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * The parts of a compound widget (the row of the radios of a group, the buttons of a number field, the header of a
 * section...) are out of the application's reach: {@code getChildren()} does not give them, so no call can add to them,
 * take a widget out of them or clear them behind the back of the compound widget. Tab and the walks of the tree of ewol
 * still go through them.
 */
class CompoundPartsTest {

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	/** Every compound widget with something inside, built the way an application builds it. */
	private static Map<String, Widget> compounds() {
		final Map<String, Widget> out = new LinkedHashMap<>();
		final RadioGroup<String> group = RadioGroup.<String>vertical();
		group.add("a", "A");
		group.add("b", "B");
		out.put("RadioGroup", group);
		out.put("NumberField", new NumberField());
		out.put("CheckBox", CheckBox.create("check"));
		out.put("Select", Select.<String>create("a", "b"));
		out.put("ColorPicker", ColorPicker.create());
		final Section section = Section.create("Title").checkable(true).add(new Label("in the body"));
		out.put("Section", section);
		out.put("Form", Form.create().row("Name", new Spacer()).row(new Spacer()));
		out.put("FilePreview", new FilePreview(null));
		out.put("TextField", TextField.create());
		out.put("CheckMark", new CheckMark());
		out.put("RadioMark", new RadioMark());
		out.put("PromptDialog", Dialog.prompt("Name", "Your name"));
		out.put("FileChooser", new FileChooser());
		out.put("ColorPickerDialog", new ColorPickerDialog());
		return out;
	}

	@Test
	void aCompoundWidgetGivesNoChildAndNothingToChangeThem() {
		for (final Map.Entry<String, Widget> entry : compounds().entrySet()) {
			final String who = entry.getKey();
			final Widget compound = entry.getValue();
			assertEquals(List.of(), compound.getChildren(), who + ": its parts are its own");
			// the list given cannot be changed either
			final List<Widget> given = compound.getChildren();
			assertThrows(UnsupportedOperationException.class, () -> given.add(new Label("intruder")), who);
			assertThrows(UnsupportedOperationException.class, given::clear, who);
		}
	}

	@Test
	void theWalksOfTheTreeStillGoThroughTheParts() {
		for (final String who : List.of("RadioGroup", "NumberField", "CheckBox", "Select", "ColorPicker", "Section", "Form",
				"FilePreview")) {
			final Widget compound = compounds().get(who);
			assertEquals(1, TestAccess.treeChildren(compound).size(), who + ": its part");
		}
		// the entry of a number field and the radios of a group are found from the outside, as Tab walks to them
		assertTrue(test.atriasoft.ewol.UserInput.find(compounds().get("NumberField"), TextField.class) != null);
		assertTrue(test.atriasoft.ewol.UserInput.find(compounds().get("RadioGroup"), RadioButton.class) != null);
	}

	@Test
	void aWidgetThatHoldsTheContentOfTheApplicationGivesIt() {
		final Label label = new Label("content");
		// the content of a container, a box, a button, a pop-up, a dialog or a radio is what getChildren gives
		assertEquals(List.<Widget>of(label), Box.panel(label).getChildren());
		assertEquals(List.<Widget>of(label), new SingleContainer(label).getChildren());
		assertEquals(List.<Widget>of(label), Button.create().content(label).getChildren());
		assertEquals(List.<Widget>of(label), Popup.create().content(label).getChildren());
		assertEquals(List.<Widget>of(label), Dialog.create().content(label).getChildren());
		assertEquals(List.<Widget>of(label), new RadioButton(label).getChildren());
		assertEquals(List.of(), Box.panel().getChildren());
		assertEquals(List.of(), Dialog.create().getChildren());
		// a dialog is walked through its frame, once
		final Dialog dialog = Dialog.create().content(label);
		assertEquals(1, TestAccess.treeChildren(dialog).size());
		assertFalse(TestAccess.treeChildren(dialog).contains(label));
		assertSame(label, dialog.getContent());
	}
}
