/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Form;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The state of a form: required fields, rules, the modified state, the summary, the submit and reset buttons. */
class FormStateTest {
	private TextField name;
	private TextField email;
	private TextField password;
	private NumberField age;
	private Select<String> country;
	private CheckBox terms;
	private Button save;
	private Button cancel;
	private Form form;
	private final List<Boolean> modified = new ArrayList<>();
	private final List<Map<Widget, Object>> submitted = new ArrayList<>();

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
		ETranslate.setLanguage(null);
	}

	@BeforeEach
	void setUp() {
		this.modified.clear();
		this.submitted.clear();
		this.name = TextField.create().text("Alice");
		this.email = TextField.create().text("alice@example.com");
		this.password = TextField.create().password(true).revealable(true);
		this.age = NumberField.create().range(0, 150).value(30);
		this.country = Select.create("France", "Germany", "Italy").value("France");
		this.terms = CheckBox.create("I accept the terms");
		this.save = Button.primary("Save");
		this.cancel = Button.create("Cancel");
		this.form = Form.create()
				.row("Name", this.name)
				.row("E-mail", this.email)
				.row("Password", this.password)
				.row("Age", this.age)
				.row("Country", this.country)
				.row(this.terms)
				.required(this.name)
				.validate(this.email, text -> text.contains("@") ? null : "An e-mail address has an @")
				.validate(this.age, value -> value >= 18 ? null : "Adults only")
				.submitButton(this.save)
				.resetButton(this.cancel)
				.onModifiedChange(this.modified::add)
				.onSubmit(this.submitted::add);
	}

	private HeadlessUi show() {
		return HeadlessUi.show(() -> Window.create("Form").size(560, 520).content(Column.of(this.form.summary(),
				this.form, Row.of(this.save, this.cancel).gap(8)).gap(8).padding(8)));
	}

	private boolean shows(final HeadlessUi ui, final String text) {
		return !ui.findAll(Label.class, label -> text.equals(label.getDisplayedText())).isEmpty();
	}

	@Test
	void aRequiredFieldHasTheMarkAndIsInErrorWhenEmpty() {
		final HeadlessUi ui = show();
		assertTrue(this.form.isRequired(this.name));
		assertFalse(this.form.isRequired(this.email));
		assertTrue(shows(ui, "Name *"), "the mark of the theme after the label");
		assertEquals("Name", this.form.getLabelText(0), "the text of the application, without the mark");
		ui.clear(this.name);
		assertFalse(this.name.isInvalid(), "no message while the user is in the field");
		ui.click(this.email);
		assertTrue(this.name.isInvalid(), "the message shows when the focus leaves the field");
		assertTrue(shows(ui, "Required"));
		ui.click(this.name).type("B");
		assertFalse(this.name.isInvalid(), "live once shown");
		ETranslate.setLanguage("FR");
		assertEquals("Obligatoire", ETranslate.tr("ewol.form.required"));
	}

	@Test
	void aRuleShowsOnLeaveThenLive() {
		final HeadlessUi ui = show();
		ui.clear(this.email).type("bob");
		assertFalse(this.email.isInvalid(), "not while typing a first time");
		ui.click(this.name);
		assertTrue(this.email.isInvalid());
		assertTrue(shows(ui, "An e-mail address has an @"));
		ui.click(this.email).type("@x");
		assertFalse(this.email.isInvalid(), "the message follows each change once shown");
		assertTrue(ui.findAll(Label.class, label -> "An e-mail address has an @".equals(label.getText())).isEmpty());
		ui.press("backspace").press("backspace");
		assertTrue(this.email.isInvalid());
	}

	@Test
	void aFieldTypedBackToItsStartValueIsNotModified() {
		final HeadlessUi ui = show();
		assertFalse(this.form.isModified());
		assertTrue(this.save.isDisabled(), "nothing to save");
		assertTrue(this.cancel.isDisabled());
		ui.click(this.name).type("x");
		assertTrue(this.form.isModified());
		assertFalse(this.save.isDisabled());
		assertFalse(this.cancel.isDisabled());
		ui.press("backspace");
		assertFalse(this.form.isModified(), "back to its start value");
		assertTrue(this.save.isDisabled());
		assertEquals(List.of(true, false), this.modified);
		ui.select(this.country, "Italy");
		assertTrue(this.form.isModified());
		ui.click(this.terms);
		ui.click(this.terms);
		assertEquals(List.of(true, false, true), this.modified, "one event per change of the state");
	}

	@Test
	void cancelBringsTheStartValuesBack() {
		final HeadlessUi ui = show();
		ui.clear(this.email).type("bob");
		ui.click(this.name);
		assertTrue(this.email.isInvalid());
		ui.click(this.cancel);
		assertEquals("alice@example.com", this.email.getText());
		assertFalse(this.email.isInvalid(), "the messages are cleared");
		assertFalse(this.form.isModified());
		assertTrue(this.save.isDisabled());
		assertTrue(this.cancel.isDisabled());
		assertEquals(List.of(true, false), this.modified, "a reset of the user is told");
	}

	@Test
	void saveChecksThenSubmitsAndTheValuesBecomeTheStart() {
		final HeadlessUi ui = show();
		ui.clear(this.name);
		ui.clear(this.email).type("bob");
		ui.click(this.save);
		assertTrue(this.submitted.isEmpty(), "an invalid form is not submitted");
		assertTrue(this.name.isInvalid());
		assertTrue(this.email.isInvalid());
		assertTrue(this.name.isFocused(), "the first field in error gets the focus");
		assertTrue(shows(ui, "Correct these fields:"), "the summary shows");
		assertTrue(shows(ui, "Name: Required"));
		assertTrue(shows(ui, "E-mail: An e-mail address has an @"));
		ui.type("Bob");
		ui.click(this.email).press("ctrl+a").type("bob@example.com");
		assertFalse(shows(ui, "Correct these fields:"), "no error left: the summary hides");
		ui.click(this.save);
		assertEquals(1, this.submitted.size());
		final Map<Widget, Object> values = this.submitted.get(0);
		assertEquals("Bob", values.get(this.name));
		assertEquals("bob@example.com", values.get(this.email));
		assertEquals(30.0, values.get(this.age));
		assertEquals("France", values.get(this.country));
		assertEquals(Boolean.FALSE, values.get(this.terms));
		assertEquals(List.of(this.name, this.email, this.password, this.age, this.country, this.terms),
				new ArrayList<>(values.keySet()), "in the order of the rows");
		assertFalse(this.form.isModified(), "saved: the values are the new start values");
		assertTrue(this.save.isDisabled());
		assertEquals(Boolean.FALSE, this.modified.get(this.modified.size() - 1));
		ui.click(this.name).type("x");
		ui.click(this.cancel);
		assertEquals("Bob", this.name.getText(), "cancel goes back to the saved values");
	}

	@Test
	void anErrorFromTheSubmitListenerKeepsTheFormModified() {
		this.form.onSubmit(values -> this.form.error(this.name, "This name is taken"));
		final HeadlessUi ui = show();
		ui.click(this.name).type("x");
		ui.click(this.save);
		assertEquals(1, this.submitted.size());
		assertTrue(this.name.isInvalid());
		assertTrue(this.form.isModified(), "not saved");
		assertFalse(this.save.isDisabled());
	}

	@Test
	void aClickOnALineOfTheSummaryFocusesItsField() {
		final HeadlessUi ui = show();
		ui.clear(this.email).type("bob");
		ui.click(this.age);
		final Label line = ui.find(Label.class, label -> "E-mail: An e-mail address has an @".equals(label.getDisplayedText()));
		assertFalse(this.email.isFocused());
		ui.click(line);
		assertTrue(this.email.isFocused());
		assertSame(this.form.summary(), this.form.summary(), "one summary per form");
	}

	/**
	 * The press on a line takes the focus out of a field the user changed, which refreshes the summary: the line stays
	 * the same widget, so the release lands on it and the click goes through.
	 */
	@Test
	void aClickOnALineRightAfterAnEditFocusesItsField() {
		final HeadlessUi ui = show();
		ui.clear(this.name);
		ui.clear(this.email).type("bob");
		ui.click(this.save);
		ui.click(this.email).type("x");
		assertTrue(this.email.isFocused());
		final Label line = ui.find(Label.class, label -> "Name: Required".equals(label.getDisplayedText()));
		final Vector2f point = line.getOrigin().add(line.getSize().multiply(0.5f));
		Ewol.getContext().onPointer(new KeySpecial(), KeyType.mouse, 1, point, KeyStatus.down);
		ui.frame();
		assertSame(line, ui.find(Label.class, label -> "Name: Required".equals(label.getDisplayedText())),
				"the blur of the field refreshed the summary in place");
		Ewol.getContext().onPointer(new KeySpecial(), KeyType.mouse, 1, point, KeyStatus.up);
		Ewol.getContext().resetIOEvent();
		ui.frame();
		assertTrue(this.name.isFocused(), "the click went through");
	}

	@Test
	void theSummaryFollowsTheLanguage() {
		final HeadlessUi ui = show();
		ui.clear(this.name);
		this.form.check();
		ui.frame();
		assertTrue(shows(ui, "Name: Required"));
		ETranslate.setLanguage("FR");
		ui.frame();
		assertTrue(shows(ui, "Corrigez ces champs :"));
		assertTrue(shows(ui, "Name : Obligatoire"), "the line is made again in the new language");
	}

	@Test
	void theRulesOfABoxSeeFalse() {
		final List<Boolean> seen = new ArrayList<>();
		this.form.validate(this.terms, ok -> {
			seen.add(ok);
			return ok ? null : "Accept the terms";
		});
		final HeadlessUi ui = show();
		assertFalse(this.form.isValid(), "an unchecked box is a value its rule refuses");
		assertTrue(seen.contains(Boolean.FALSE));
		assertFalse(this.form.check());
		assertTrue(shows(ui, "Accept the terms"));
		ui.click(this.terms);
		assertTrue(this.form.isValid());
		assertFalse(shows(ui, "Accept the terms"));
	}

	@Test
	void anApplicationErrorHoldsUntilTheUserChangesTheField() {
		final HeadlessUi ui = show();
		assertTrue(this.form.isValid());
		this.form.error(this.email, "This address is taken");
		assertFalse(this.form.isValid(), "the message of the application counts, on a field with rules too");
		ui.click(this.name);
		assertTrue(shows(ui, "This address is taken"), "a blur does not replace it");
		ui.click(this.email).type("m");
		assertFalse(shows(ui, "This address is taken"), "the change of the user takes it away");
		assertFalse(this.email.isInvalid());
		assertTrue(this.form.isValid());
	}

	@Test
	void recheckFollowsAFieldTheRuleReads() {
		final TextField first = TextField.create().text("abc");
		final TextField again = TextField.create().text("abc");
		final Form pair = Form.create().row("Password", first).row("Confirm", again)
				.validate(again, text -> text.equals(first.getText()) ? null : "Differs");
		first.onChange(text -> pair.recheck(again));
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Pair").size(400, 200).content(pair));
		ui.click(first).type("d");
		assertFalse(again.isInvalid(), "nothing shows on a field the user did not touch yet");
		ui.click(again).type("d");
		ui.click(first).press("backspace");
		assertTrue(again.isInvalid(), "the confirmation follows the password once its message shows");
		ui.type("d");
		assertFalse(again.isInvalid());
	}

	@Test
	void loadChecksEveryValueBeforeGivingAny() {
		show();
		final Map<Widget, Object> values = new LinkedHashMap<>();
		values.put(this.name, "Carol");
		values.put(this.age, "forty");
		final IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> this.form.load(values));
		assertTrue(error.getMessage().contains("a Number"), error.getMessage());
		assertEquals("Alice", this.name.getText(), "nothing given");
		values.put(this.age, 40.0);
		values.put(this.terms, "yes");
		assertThrows(IllegalArgumentException.class, () -> this.form.load(values));
		values.put(this.terms, true);
		values.put(Label.create("other"), "x");
		assertThrows(IllegalArgumentException.class, () -> this.form.load(values));
		assertEquals("Alice", this.name.getText());
		assertEquals(30.0, this.age.getValue());
	}

	@Test
	void loadSaveAndResetFromTheCodeEmitNothing() {
		final HeadlessUi ui = show();
		final Map<Widget, Object> values = new LinkedHashMap<>();
		values.put(this.name, "Carol");
		values.put(this.age, 42.0);
		values.put(this.country, "Germany");
		values.put(this.terms, true);
		this.form.load(values);
		assertEquals("Carol", this.name.getText());
		assertEquals(42.0, this.age.getValue());
		assertEquals("Germany", this.country.getValue());
		assertTrue(this.terms.isChecked());
		assertFalse(this.form.isModified(), "loaded: the start values");
		this.name.setText("Dave");
		assertTrue(this.form.isModified(), "a setter changes the values");
		assertTrue(this.save.isDisabled(), "the buttons follow the user, not the setters");
		this.form.reset();
		assertEquals("Carol", this.name.getText());
		this.name.setText("Eve");
		this.form.save();
		assertFalse(this.form.isModified());
		assertTrue(this.modified.isEmpty(), "no event from the code");
		ui.checkLayout();
	}

	@Test
	void checkAndIsValid() {
		show();
		assertTrue(this.form.isValid());
		this.age.setValue(12);
		assertFalse(this.form.isValid());
		assertFalse(this.age.isInvalid(), "isValid shows nothing");
		assertFalse(this.form.check());
		assertTrue(this.age.isInvalid());
		this.age.setValue(20);
		assertTrue(this.form.check());
		assertFalse(this.age.isInvalid());
	}

	@Test
	void aSecretFieldInAForm() {
		final HeadlessUi ui = show();
		ui.click(this.password).type("s3cret");
		assertEquals("s3cret", this.password.getText());
		assertEquals("••••••", this.password.getDisplayedText());
		assertTrue(this.form.isModified());
		this.form.check();
		assertEquals("s3cret", this.form.getValues().get(this.password));
	}

	@Test
	void theSummaryTextsAreTranslated() {
		assertEquals("Correct these fields:", ETranslate.tr("ewol.form.summary.title"));
		assertEquals("Name: Required", ETranslate.tr("ewol.form.summary.entry", "Name", "Required"));
		ETranslate.setLanguage("FR");
		assertEquals("Corrigez ces champs :", ETranslate.tr("ewol.form.summary.title"));
		assertEquals("Nom : Obligatoire", ETranslate.tr("ewol.form.summary.entry", "Nom", "Obligatoire"));
	}

	@Test
	void aWidgetAloneHasNoLabelText() {
		show();
		assertNull(this.form.getLabelText(5));
	}
}
