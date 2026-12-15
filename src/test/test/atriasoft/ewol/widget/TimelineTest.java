/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Timeline;
import org.atriasoft.ewol.widget.TimelineItem;
import org.atriasoft.ewol.widget.TimelineSide;
import org.atriasoft.ewol.widget.TimelineTone;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The timeline: the dots on one line, the line between the first and the last dot, the sides of the texts and the
 * labels, the icons and the tones, the pending item, the horizontal form, the reverse order, and the activation by
 * the pointer and the keys (none without a listener).
 */
class TimelineTest {
	private static final float EPSILON = 1.5f;

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		ThemeManager.setAnimations(false);
		HeadlessUi.reset();
	}

	private static HeadlessUi show(final Timeline timeline) {
		timeline.stretch();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Timeline").size(600, 500).content(Column.of(timeline)));
		ui.frame();
		ui.frame();
		return ui;
	}

	private static Label label(final HeadlessUi ui, final String text) {
		return ui.find(Label.class, (final Label found) -> text.equals(found.getText()));
	}

	private static float centerY(final Label label) {
		return label.getOrigin().y() + label.getSize().y() / 2.0f;
	}

	private static Vector2f center(final Label label) {
		return new Vector2f(label.getOrigin().x() + label.getSize().x() / 2.0f, centerY(label));
	}

	private static float left(final Label label) {
		return label.getOrigin().x();
	}

	private static float right(final Label label) {
		return label.getOrigin().x() + label.getSize().x();
	}

	private static Timeline three() {
		return Timeline.create().item("09:00", "Opened").item("10:30", "Reviewed").item("11:45:10", "Merged");
	}

	// ========================================================================
	// The items
	// ========================================================================

	@Test
	void itemsAreKeptInTheOrderOfAdding() {
		final Timeline timeline = Timeline.create().item("One").item("2024", "Two").item("2025", "Three", "Words");
		assertEquals(3, timeline.getItemCount());
		assertEquals("One", timeline.getItem(0).getTitle());
		assertNull(timeline.getItem(0).getLabel());
		assertEquals("2024", timeline.getItem(1).getLabel());
		assertEquals("Words", timeline.getItem(2).getDescription());
		assertEquals(TimelineTone.PRIMARY, timeline.getItem(0).getTone());
		timeline.removeItem(1);
		assertEquals(2, timeline.getItemCount());
		assertEquals("Three", timeline.getItem(1).getTitle());
		timeline.clearItems();
		assertEquals(0, timeline.getItemCount());
		assertThrows(IndexOutOfBoundsException.class, () -> timeline.getItem(0));
		assertThrows(IndexOutOfBoundsException.class, () -> timeline.removeItem(0));
		assertThrows(IndexOutOfBoundsException.class, () -> timeline.setItemTone(0, TimelineTone.DANGER));
		assertThrows(IllegalArgumentException.class, () -> timeline.addItem(null));
	}

	@Test
	void anItemTakesItsFieldsFromTheBuilder() {
		final Label content = Label.create("content");
		final TimelineItem item = TimelineItem.create("Title").label("Today").description("Text").icon("check").tone(TimelineTone.SUCCESS)
				.content(content);
		assertEquals("Title", item.getTitle());
		assertEquals("Today", item.getLabel());
		assertEquals("Text", item.getDescription());
		assertEquals("check", item.getIcon());
		assertEquals(TimelineTone.SUCCESS, item.getTone());
		assertEquals(content, item.getContent());
		assertEquals(TimelineTone.PRIMARY, TimelineItem.create("x").tone(null).getTone());
	}

	@Test
	void tonesHaveADotStyleEach() {
		for (final TimelineTone tone : TimelineTone.values()) {
			assertTrue(tone.styleName().startsWith("Timeline.dot"), tone.styleName());
		}
		assertNotEquals(
				ThemeManager.style(TimelineTone.SUCCESS.styleName()).color("background", StyleState.NORMAL, null),
				ThemeManager.style(TimelineTone.DANGER.styleName()).color("background", StyleState.NORMAL, null));
		final Timeline timeline = three();
		timeline.setItemTone(1, TimelineTone.WARNING);
		assertEquals(TimelineTone.WARNING, timeline.getItem(1).getTone());
		assertEquals(TimelineTone.PRIMARY, timeline.getItem(0).getTone());
	}

	// ========================================================================
	// Vertical
	// ========================================================================

	@Test
	void theDotsAreOnOneVerticalLineFromTopToBottom() {
		final Timeline timeline = three();
		show(timeline);
		final Vector2f first = timeline.getDotCenter(0);
		final Vector2f second = timeline.getDotCenter(1);
		final Vector2f third = timeline.getDotCenter(2);
		assertEquals(first.x(), second.x(), 0.01f);
		assertEquals(first.x(), third.x(), 0.01f);
		assertTrue(first.y() > second.y() && second.y() > third.y(), "the first item is on top (y goes up)");
	}

	@Test
	void theLineJoinsTheCentresOfTheDotsAndStopsAtTheLastOne() {
		final Timeline timeline = three();
		show(timeline);
		assertEquals(timeline.getDotCenter(0).y(), timeline.getLineStart().y(), 0.01f);
		assertEquals(timeline.getDotCenter(2).y(), timeline.getLineEnd().y(), 0.01f);
		assertEquals(timeline.getDotCenter(2).x(), timeline.getLineEnd().x(), 0.01f);
		assertTrue(timeline.getLineEnd().y() >= timeline.getOrigin().y(), "no line below the last dot, in the widget");
	}

	@Test
	void theDotIsCentredOnTheFirstLineOfTheTitle() {
		final Timeline timeline = Timeline.create().item("09:00", "Opened", "A second line of text under the title");
		final HeadlessUi ui = show(timeline);
		final Label title = label(ui, "Opened");
		assertEquals(centerY(title), timeline.getDotCenter(0).y(), EPSILON);
		final Label description = label(ui, "A second line of text under the title");
		assertTrue(centerY(description) < centerY(title), "the description is under the title");
	}

	@Test
	void textsAreAfterTheLineByDefaultAndTheLabelsBefore() {
		final Timeline timeline = three();
		final HeadlessUi ui = show(timeline);
		final float lineX = timeline.getDotCenter(0).x();
		assertEquals(TimelineSide.AFTER, timeline.getContentSide());
		assertTrue(left(label(ui, "Opened")) > lineX);
		assertTrue(right(label(ui, "09:00")) < lineX);
	}

	@Test
	void labelsFormAColumnAsWideAsTheWidest() {
		final Timeline timeline = three();
		final HeadlessUi ui = show(timeline);
		final float edge = right(label(ui, "11:45:10"));
		assertEquals(edge, right(label(ui, "09:00")), 0.6f);
		assertEquals(edge, right(label(ui, "10:30")), 0.6f);
		assertTrue(edge < timeline.getDotCenter(0).x(), "the column is before the line");
	}

	@Test
	void withoutLabelsTheLineHugsItsSide() {
		final Timeline timeline = Timeline.create().item("One").item("Two");
		show(timeline);
		assertTrue(timeline.getDotCenter(0).x() - timeline.getOrigin().x() < 14.0f, "the line is on the left edge");
		final Timeline before = Timeline.create().contentSide(TimelineSide.BEFORE).item("One").item("Two");
		show(before);
		assertTrue(before.getOrigin().x() + before.getSize().x() - before.getDotCenter(0).x() < 14.0f, "the line is on the right edge");
	}

	@Test
	void textsBeforeTheLinePutTheLabelsAfter() {
		final Timeline timeline = three().contentSide(TimelineSide.BEFORE);
		final HeadlessUi ui = show(timeline);
		final float lineX = timeline.getDotCenter(0).x();
		assertTrue(right(label(ui, "Opened")) < lineX);
		assertTrue(left(label(ui, "09:00")) > lineX);
	}

	@Test
	void alternateStartsAfterAndEachLabelFacesItsOwnTexts() {
		final Timeline timeline = three().contentSide(TimelineSide.ALTERNATE);
		final HeadlessUi ui = show(timeline);
		final float lineX = timeline.getDotCenter(0).x();
		assertTrue(left(label(ui, "Opened")) > lineX, "the first item is after");
		assertTrue(right(label(ui, "09:00")) < lineX);
		assertTrue(right(label(ui, "Reviewed")) < lineX, "the second item is before");
		assertTrue(left(label(ui, "10:30")) > lineX);
		assertTrue(left(label(ui, "Merged")) > lineX, "the third is after again");
		assertTrue(right(label(ui, "11:45:10")) < lineX);
	}

	@Test
	void anIconGivesItsItemABiggerDotThatHoldsIt() {
		final Timeline timeline = Timeline.create().item("One").item(TimelineItem.create("Two").icon("check")).item("Three");
		final HeadlessUi ui = show(timeline);
		final List<Icon> icons = ui.findAll(Icon.class);
		assertEquals(1, icons.size());
		final Icon icon = icons.get(0);
		assertEquals(timeline.getDotCenter(1).x(), icon.getOrigin().x() + icon.getSize().x() / 2.0f, EPSILON);
		assertEquals(timeline.getDotCenter(1).y(), icon.getOrigin().y() + icon.getSize().y() / 2.0f, EPSILON);
		assertTrue(timeline.getDotCenter(0).y() - timeline.getDotCenter(1).y() > 0.0f);
	}

	@Test
	void aContentWidgetTakesThePlaceOfTheDescription() {
		final Label content = Label.create("Custom content");
		final Timeline timeline = Timeline.create().item(TimelineItem.create("Title").content(content));
		final HeadlessUi ui = show(timeline);
		assertTrue(centerY(content) < centerY(label(ui, "Title")), "under the title");
		assertEquals(left(label(ui, "Title")), left(content), EPSILON);
	}

	@Test
	void aLongDescriptionWrapsInsteadOfOverflowing() {
		final String text = "Words that go on and on and on ".repeat(12);
		final Timeline timeline = Timeline.create().item("09:00", "Title", text);
		final HeadlessUi ui = show(timeline);
		final Label description = label(ui, text);
		assertTrue(right(description) <= timeline.getOrigin().x() + timeline.getSize().x() + 0.5f, "inside the timeline");
		assertTrue(description.getSize().y() > 2 * label(ui, "Title").getSize().y(), "on several lines");
	}

	// ========================================================================
	// Pending
	// ========================================================================

	@Test
	void theLastDotIsThePendingOneAndPendingNullTakesItOut() {
		final Timeline timeline = three().pending("Deploy");
		final HeadlessUi ui = show(timeline);
		assertEquals("Deploy", timeline.getPending());
		assertEquals(3, timeline.getItemCount(), "the pending item is not counted");
		assertTrue(timeline.getDotCenter(3).y() < timeline.getDotCenter(2).y());
		assertEquals(timeline.getDotCenter(3).y(), timeline.getLineEnd().y(), 0.01f);
		assertEquals(timeline.getDotCenter(3).x(), timeline.getDotCenter(0).x(), 0.01f);
		assertTrue(label(ui, "Deploy") != null);
		timeline.pending(null);
		ui.frame();
		assertNull(timeline.getPending());
		assertEquals(timeline.getDotCenter(2).y(), timeline.getLineEnd().y(), 0.01f);
		assertThrows(IndexOutOfBoundsException.class, () -> timeline.getDotCenter(3));
	}

	@Test
	void thePendingDotPulsesOnlyWithTheAnimations() {
		final Timeline timeline = three().pending("Deploy");
		ThemeManager.setAnimations(false);
		final HeadlessUi ui = show(timeline);
		assertFalse(timeline.isPulsing(), "still when the animations are off");
		ThemeManager.setAnimations(true);
		ui.frame();
		ui.frame();
		assertTrue(timeline.isPulsing());
		ThemeManager.setAnimations(false);
		ui.frame();
		assertFalse(timeline.isPulsing());
		ThemeManager.setAnimations(true);
		ui.frame();
		assertTrue(timeline.isPulsing());
		timeline.pending(null);
		ui.frame();
		assertFalse(timeline.isPulsing(), "nothing pending, nothing to pulse");
	}

	@Test
	void aTimelineWithoutPendingNeverPulses() {
		final Timeline timeline = three();
		ThemeManager.setAnimations(true);
		final HeadlessUi ui = show(timeline);
		ui.frame();
		assertFalse(timeline.isPulsing());
	}

	// ========================================================================
	// Reverse
	// ========================================================================

	@Test
	void reverseShowsTheLastItemFirstAndKeepsTheIndexes() {
		final Timeline timeline = three().reverse(true);
		final HeadlessUi ui = show(timeline);
		assertTrue(timeline.isReverse());
		assertTrue(timeline.getDotCenter(2).y() > timeline.getDotCenter(1).y());
		assertTrue(timeline.getDotCenter(1).y() > timeline.getDotCenter(0).y());
		assertEquals("Opened", timeline.getItem(0).getTitle(), "an index stays the order of adding");
		assertTrue(centerY(label(ui, "Merged")) > centerY(label(ui, "Opened")));
	}

	@Test
	void reverseShowsThePendingItemFirst() {
		final Timeline timeline = three().pending("Deploy").reverse(true);
		show(timeline);
		assertTrue(timeline.getDotCenter(3).y() > timeline.getDotCenter(2).y());
		assertEquals(timeline.getDotCenter(0).y(), timeline.getLineEnd().y(), 0.01f);
		assertEquals(timeline.getDotCenter(3).y(), timeline.getLineStart().y(), 0.01f);
	}

	// ========================================================================
	// Horizontal
	// ========================================================================

	@Test
	void horizontalPutsTheDotsOnOneLineInColumns() {
		final Timeline timeline = three().horizontal(true);
		final HeadlessUi ui = show(timeline);
		assertTrue(timeline.isHorizontal());
		assertEquals(timeline.getDotCenter(0).y(), timeline.getDotCenter(1).y(), 0.01f);
		assertEquals(timeline.getDotCenter(0).y(), timeline.getDotCenter(2).y(), 0.01f);
		assertTrue(timeline.getDotCenter(1).x() - timeline.getDotCenter(0).x() >= 180.0f, "a column of item-width at least");
		assertEquals(timeline.getDotCenter(0).x(), timeline.getLineStart().x(), 0.01f);
		assertEquals(timeline.getDotCenter(2).x(), timeline.getLineEnd().x(), 0.01f);
		assertTrue(centerY(label(ui, "Opened")) < timeline.getDotCenter(0).y(), "the texts are under the line");
		assertTrue(centerY(label(ui, "09:00")) > timeline.getDotCenter(0).y(), "the labels above");
	}

	@Test
	void horizontalTextsWrapInTheirColumn() {
		final String text = "A long text that has to wrap inside the column of its item and never reach the next one";
		final Timeline timeline = Timeline.create().horizontal(true).item("09:00", "Title", text).item("10:00", "Next");
		final HeadlessUi ui = show(timeline);
		final Label description = label(ui, text);
		assertTrue(description.getSize().x() <= 180.5f, "wrapped at item-width: " + description.getSize().x());
		assertTrue(right(description) < left(label(ui, "Next")), "does not reach the next item");
	}

	@Test
	void horizontalBeforeAndAlternate() {
		final Timeline before = three().horizontal(true).contentSide(TimelineSide.BEFORE);
		final HeadlessUi ui = show(before);
		assertTrue(centerY(label(ui, "Opened")) > before.getDotCenter(0).y(), "the texts are above the line");
		assertTrue(centerY(label(ui, "09:00")) < before.getDotCenter(0).y());
		final Timeline alternate = three().horizontal(true).contentSide(TimelineSide.ALTERNATE);
		final HeadlessUi alternateUi = show(alternate);
		assertTrue(centerY(label(alternateUi, "Opened")) < alternate.getDotCenter(0).y(), "the first is under");
		assertTrue(centerY(label(alternateUi, "Reviewed")) > alternate.getDotCenter(1).y(), "the second above");
		assertTrue(centerY(label(alternateUi, "Merged")) < alternate.getDotCenter(2).y(), "the third under again");
	}

	// ========================================================================
	// Activation
	// ========================================================================

	@Test
	void withoutAListenerNothingTakesTheFocusOrReactsToAClick() {
		final Timeline timeline = three();
		final HeadlessUi ui = show(timeline);
		assertFalse(timeline.isActivatable());
		assertFalse(timeline.isFocusable());
		assertFalse(timeline.isTabStop());
		ui.click(label(ui, "Reviewed"));
		ui.hover(label(ui, "Reviewed"));
		assertEquals(-1, timeline.getHoverIndex());
	}

	@Test
	void aListenerMakesItActivatableAndATabStop() {
		final Timeline timeline = three().onActivate((final int index) -> { });
		assertTrue(timeline.isActivatable());
		assertTrue(timeline.isFocusable());
		assertTrue(timeline.isTabStop());
		timeline.setActivatable(false);
		assertFalse(timeline.isFocusable());
		assertFalse(timeline.isTabStop());
		assertTrue(Timeline.create().activatable(true).isTabStop());
	}

	@Test
	void aClickActivatesTheItemUnderThePointer() {
		final List<Integer> activated = new ArrayList<>();
		final Timeline timeline = three().onActivate((final int index) -> activated.add(index));
		final HeadlessUi ui = show(timeline);
		ui.click(center(label(ui, "Reviewed")));
		assertEquals(List.of(1), activated);
		ui.click(center(label(ui, "09:00")));
		assertEquals(List.of(1, 0), activated);
		assertEquals(0, timeline.getActiveItem());
		ui.click(timeline.getDotCenter(2));
		assertEquals(List.of(1, 0, 2), activated);
	}

	@Test
	void theItemUnderThePointerTakesTheHoverLook() {
		final Timeline timeline = three().onActivate((final int index) -> { });
		final HeadlessUi ui = show(timeline);
		ui.pointerMove(center(label(ui, "Reviewed")));
		assertEquals(1, timeline.getHoverIndex());
		ui.pointerMove(center(label(ui, "Merged")));
		assertEquals(2, timeline.getHoverIndex());
	}

	@Test
	void theKeysMoveTheCursorAndActivate() {
		final List<Integer> activated = new ArrayList<>();
		final Timeline timeline = three().onActivate((final int index) -> activated.add(index));
		final HeadlessUi ui = show(timeline);
		timeline.requestFocus();
		ui.frame();
		assertEquals(0, timeline.getActiveItem());
		ui.press("down");
		assertEquals(1, timeline.getActiveItem());
		ui.press("enter");
		assertEquals(List.of(1), activated);
		ui.press("end");
		assertEquals(2, timeline.getActiveItem());
		ui.press("down");
		assertEquals(2, timeline.getActiveItem(), "stops at the end");
		ui.press("space");
		assertEquals(List.of(1, 2), activated);
		ui.press("home");
		assertEquals(0, timeline.getActiveItem());
		ui.press("up");
		assertEquals(0, timeline.getActiveItem(), "stops at the start");
		ui.press("right");
		assertEquals(0, timeline.getActiveItem(), "Right does nothing on a vertical timeline");
	}

	@Test
	void horizontalUsesLeftAndRight() {
		final Timeline timeline = three().horizontal(true).onActivate((final int index) -> { });
		final HeadlessUi ui = show(timeline);
		timeline.requestFocus();
		ui.frame();
		ui.press("right");
		assertEquals(1, timeline.getActiveItem());
		ui.press("down");
		assertEquals(1, timeline.getActiveItem(), "Down does nothing on a horizontal timeline");
		ui.press("left");
		assertEquals(0, timeline.getActiveItem());
	}

	@Test
	void reverseKeepsTheIndexOfAddingForTheKeysAndTheClick() {
		final List<Integer> activated = new ArrayList<>();
		final Timeline timeline = three().reverse(true).onActivate((final int index) -> activated.add(index));
		final HeadlessUi ui = show(timeline);
		timeline.requestFocus();
		ui.frame();
		assertEquals(2, timeline.getActiveItem(), "the cursor starts on the first item shown");
		ui.press("down");
		assertEquals(1, timeline.getActiveItem());
		ui.press("enter");
		ui.click(center(label(ui, "Merged")));
		assertEquals(List.of(1, 2), activated);
	}

	@Test
	void thePendingItemIsNeverActivated() {
		final List<Integer> activated = new ArrayList<>();
		final Timeline timeline = three().pending("Deploy").onActivate((final int index) -> activated.add(index));
		final HeadlessUi ui = show(timeline);
		timeline.requestFocus();
		ui.frame();
		ui.press("end");
		assertEquals(2, timeline.getActiveItem());
		ui.click(center(label(ui, "Deploy")));
		assertTrue(activated.isEmpty());
	}

	@Test
	void removingTheCursorItemKeepsTheCursorInside() {
		final Timeline timeline = three().onActivate((final int index) -> { });
		final HeadlessUi ui = show(timeline);
		timeline.requestFocus();
		ui.frame();
		ui.press("end");
		timeline.removeItem(2);
		ui.frame();
		assertEquals(1, timeline.getActiveItem());
		timeline.clearItems();
		assertEquals(-1, timeline.getActiveItem());
	}
}
