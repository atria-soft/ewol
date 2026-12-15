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

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.Contrast;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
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
		final HeadlessUi ui = show(timeline);
		// show() turns the animations off: they go on after it, or the test proves nothing
		ThemeManager.setAnimations(true);
		ui.frame();
		ui.frame();
		assertTrue(ThemeManager.isAnimations());
		assertFalse(timeline.isPulsing());
		// the control: the same timeline pulses as soon as something is pending
		timeline.pending("Deploy");
		ui.frame();
		ui.frame();
		assertTrue(timeline.isPulsing());
	}

	@Test
	void settingThePendingItemLiveAddsItsDotAndStartsThePulse() {
		final Timeline timeline = three();
		final HeadlessUi ui = show(timeline);
		ThemeManager.setAnimations(true);
		ui.frame();
		assertFalse(timeline.isPulsing());
		final float before = timeline.getDotCenter(2).y();
		timeline.pending("Deploy");
		ui.frame();
		ui.frame();
		assertTrue(timeline.isPulsing());
		assertTrue(timeline.getDotCenter(3).y() < before, "the pending dot is under the last item");
		assertEquals(timeline.getDotCenter(3).y(), timeline.getLineEnd().y(), 0.01f);
		assertEquals(timeline.getDotCenter(3).y(), centerY(label(ui, "Deploy")), EPSILON);
		timeline.pending(null);
		ui.frame();
		assertFalse(timeline.isPulsing());
		assertEquals(timeline.getDotCenter(2).y(), timeline.getLineEnd().y(), 0.01f);
	}

	@Test
	void thePulseStopsWhenTheTimelineIsHiddenTakenOutOrDestroyedAndComesBack() {
		final Timeline timeline = three().pending("Deploy");
		final Column column = Column.of(timeline);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Timeline").size(600, 500).content(column));
		ui.frame();
		ThemeManager.setAnimations(true);
		ui.frame();
		ui.frame();
		assertTrue(timeline.isPulsing());
		timeline.setVisible(false);
		ui.frame();
		assertFalse(timeline.isPulsing(), "hidden");
		timeline.setVisible(true);
		ui.frame();
		ui.frame();
		assertTrue(timeline.isPulsing(), "shown again");
		column.remove(timeline);
		ui.frame();
		assertFalse(timeline.isPulsing(), "taken out of its parent");
		column.add(timeline);
		ui.frame();
		ui.frame();
		assertTrue(timeline.isPulsing(), "put back");
		timeline.dispose();
		ui.frame();
		assertFalse(timeline.isPulsing(), "destroyed");
	}

	@Test
	void aHiddenParentTellsTheTruthAboutThePulse() {
		final Timeline timeline = three().pending("Deploy");
		final Column column = Column.of(timeline);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Timeline").size(600, 500).content(Column.of(column)));
		ui.frame();
		ThemeManager.setAnimations(true);
		ui.frame();
		ui.frame();
		assertTrue(timeline.isPulsing());
		column.setVisible(false);
		ui.frame();
		assertFalse(timeline.isPulsing(), "nothing moves under a hidden parent");
		column.setVisible(true);
		ui.frame();
		ui.frame();
		assertTrue(timeline.isPulsing());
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
		assertFalse(timeline.isFocused(), "the click did not give it the focus");
		assertFalse(ui.getFocusedWidget() == timeline);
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

	@Test
	void removingAnItemBeforeTheCursorKeepsTheCursorOnTheSameItem() {
		final List<Integer> activated = new ArrayList<>();
		final Timeline timeline = three().onActivate((final int index) -> activated.add(index));
		final HeadlessUi ui = show(timeline);
		timeline.requestFocus();
		ui.frame();
		ui.press("end");
		assertEquals("Merged", timeline.getItem(timeline.getActiveItem()).getTitle());
		final Label merged = label(ui, "Merged");
		timeline.removeItem(0);
		ui.frame();
		assertEquals(1, timeline.getActiveItem());
		assertEquals("Merged", timeline.getItem(timeline.getActiveItem()).getTitle(), "the cursor follows its item");
		assertTrue(merged == label(ui, "Merged"), "the widgets of an item stay the ones it had");
		ui.press("enter");
		assertEquals(List.of(1), activated);
		ui.click(center(label(ui, "Reviewed")));
		assertEquals(List.of(1, 0), activated, "the indexes went down by one");
	}

	@Test
	void removingTheCursorItemInTheMiddleKeepsTheSameIndex() {
		final Timeline timeline = three().onActivate((final int index) -> { });
		final HeadlessUi ui = show(timeline);
		timeline.requestFocus();
		ui.frame();
		ui.press("down");
		timeline.removeItem(1);
		ui.frame();
		assertEquals(1, timeline.getActiveItem());
		assertEquals("Merged", timeline.getItem(1).getTitle());
	}

	// ========================================================================
	// Live changes
	// ========================================================================

	@Test
	void anItemAddedAfterTheShowHasItsDotItsTextsAndTheLineReachesIt() {
		final Timeline timeline = three().pending("Deploy");
		final HeadlessUi ui = show(timeline);
		timeline.addItem(TimelineItem.create("Released").label("12:30"));
		ui.frame();
		ui.frame();
		assertEquals(4, timeline.getItemCount());
		assertEquals(4, timeline.getLineSegments().size(), "five dots, four stretches of line");
		assertTrue(timeline.getDotCenter(3).y() < timeline.getDotCenter(2).y());
		assertTrue(timeline.getDotCenter(4).y() < timeline.getDotCenter(3).y(), "the pending dot stays last");
		assertEquals(timeline.getDotCenter(3).y(), centerY(label(ui, "Released")), EPSILON);
		assertTrue(right(label(ui, "12:30")) < timeline.getDotCenter(3).x());
		assertEquals(timeline.getDotCenter(4).y(), timeline.getLineEnd().y(), 0.01f);
	}

	@Test
	void turningReverseOnAndOffAfterTheShowFlipsTheOrder() {
		final Timeline timeline = three();
		final HeadlessUi ui = show(timeline);
		assertTrue(timeline.getDotCenter(0).y() > timeline.getDotCenter(2).y());
		timeline.reverse(true);
		ui.frame();
		ui.frame();
		assertTrue(timeline.getDotCenter(2).y() > timeline.getDotCenter(0).y());
		assertTrue(centerY(label(ui, "Merged")) > centerY(label(ui, "Opened")));
		assertEquals(timeline.getDotCenter(0).y(), timeline.getLineEnd().y(), 0.01f);
		timeline.reverse(false);
		ui.frame();
		ui.frame();
		assertTrue(timeline.getDotCenter(0).y() > timeline.getDotCenter(2).y());
		assertEquals(timeline.getDotCenter(2).y(), timeline.getLineEnd().y(), 0.01f);
	}

	// ========================================================================
	// The line as it is drawn
	// ========================================================================

	@Test
	void theLineIsDrawnFromTheFirstDotToTheLastAndNoFurther() {
		final Timeline timeline = three();
		show(timeline);
		final List<Timeline.LineSegment> segments = timeline.getLineSegments();
		assertEquals(2, segments.size(), "one stretch between two dots");
		final float radius = ThemeManager.style("Timeline").number("dot-size", StyleState.NORMAL, 12.0f) / 2.0f;
		assertEquals(timeline.getDotCenter(0).y() - radius, segments.get(0).from().y(), 0.6f);
		assertEquals(timeline.getDotCenter(1).y() + radius, segments.get(0).to().y(), 0.6f);
		assertEquals(timeline.getDotCenter(1).y() - radius, segments.get(1).from().y(), 0.6f);
		assertEquals(timeline.getDotCenter(2).y() + radius, segments.get(1).to().y(), 0.6f);
		for (final Timeline.LineSegment segment : segments) {
			assertEquals(timeline.getDotCenter(0).x(), segment.from().x(), 0.01f);
			assertEquals(timeline.getDotCenter(0).x(), segment.to().x(), 0.01f);
			assertFalse(segment.dashed());
			assertEquals(1, segment.pieces(), "a solid stretch is one rectangle");
			assertEquals(ThemeManager.style("Timeline.line").color("background", StyleState.NORMAL, null), segment.color());
			assertTrue(segment.to().y() >= timeline.getLineEnd().y(), "nothing under the last dot");
		}
		assertEquals(0, Timeline.create().item("Alone").getLineSegments().size());
	}

	@Test
	void theStretchToThePendingItemIsDashedWithTheDashOfTheTheme() {
		final Timeline timeline = three().pending("Deploy");
		show(timeline);
		final List<Timeline.LineSegment> segments = timeline.getLineSegments();
		assertEquals(3, segments.size());
		assertFalse(segments.get(0).dashed());
		assertFalse(segments.get(1).dashed());
		final Timeline.LineSegment pending = segments.get(2);
		assertTrue(pending.dashed());
		final float radius = ThemeManager.style("Timeline").number("dot-size", StyleState.NORMAL, 12.0f) / 2.0f;
		assertEquals(timeline.getDotCenter(3).y() + radius, pending.to().y(), 0.6f, "it ends at the pending dot");
		final float dash = ThemeManager.style("Timeline").number("dash", StyleState.NORMAL, 4.0f);
		final float length = pending.from().y() - pending.to().y();
		assertEquals((int) Math.ceil(length / (2.0f * dash)), pending.pieces(), "a dash, a gap of the same length, and so on");
		assertTrue(pending.pieces() > 1);
		assertEquals(ThemeManager.style("Timeline.line.pending").color("background", StyleState.NORMAL, null), pending.color());
	}

	@Test
	void theLineToThePendingItemIsDrawnInHorizontalAndReverse() {
		final Timeline horizontal = Timeline.create().horizontal(true).item("09:00", "Opened").item("10:30", "Reviewed").pending("Deploy");
		show(horizontal);
		final List<Timeline.LineSegment> segments = horizontal.getLineSegments();
		assertEquals(2, segments.size());
		assertFalse(segments.get(0).dashed());
		assertTrue(segments.get(1).dashed());
		assertEquals(horizontal.getDotCenter(0).y(), segments.get(0).from().y(), 0.01f, "along the horizontal line");
		assertTrue(segments.get(1).to().x() > segments.get(1).from().x());
		final Timeline reverse = three().pending("Deploy").reverse(true);
		show(reverse);
		final List<Timeline.LineSegment> reversed = reverse.getLineSegments();
		assertEquals(3, reversed.size());
		assertTrue(reversed.get(0).dashed(), "the pending item is first, its stretch too");
		assertFalse(reversed.get(2).dashed());
	}

	// ========================================================================
	// The dot, the wrapping and the sizes
	// ========================================================================

	@Test
	void theDotStaysOnTheFirstLineOfATitleThatWraps() {
		final String longTitle = "A title that is long enough to wrap onto several lines inside the column of the texts of the timeline";
		final Timeline timeline = Timeline.create().item(longTitle).item("Short");
		final HeadlessUi ui = show(timeline);
		final float oneLine = label(ui, "Short").getSize().y();
		final Label title = label(ui, longTitle);
		assertTrue(title.getSize().y() > 1.5f * oneLine, "the title wraps");
		final float firstLineCentre = title.getOrigin().y() + title.getSize().y() - oneLine / 2.0f;
		assertEquals(firstLineCentre, timeline.getDotCenter(0).y(), EPSILON);
		assertEquals(label(ui, "Short").getOrigin().y() + oneLine / 2.0f, timeline.getDotCenter(1).y(), EPSILON);
	}

	@Test
	void thePendingDotIsCentredOnTheFirstLineOfThePendingText() {
		final Timeline timeline = three().pending("Deploy");
		final HeadlessUi ui = show(timeline);
		assertEquals(centerY(label(ui, "Deploy")), timeline.getDotCenter(3).y(), 0.6f);
	}

	@Test
	void theTextsWrapAgainWhenTheWindowIsResized() {
		final String text = "Words that go on and on and on ".repeat(14);
		final Timeline timeline = Timeline.create().item("09:00", "Title", text);
		final HeadlessUi ui = show(timeline);
		final float wide = label(ui, text).getSize().y();
		ui.resize(300, 500);
		ui.frame();
		ui.frame();
		ui.frame();
		final float narrow = label(ui, text).getSize().y();
		assertTrue(narrow > wide, "more lines in a narrow window: " + narrow + " against " + wide);
		assertTrue(right(label(ui, text)) <= timeline.getOrigin().x() + timeline.getSize().x() + 0.5f);
		ui.resize(600, 500);
		ui.frame();
		ui.frame();
		ui.frame();
		assertEquals(wide, label(ui, text).getSize().y(), 0.6f, "back to the lines of the wide window");
	}

	@Test
	void aLabelIsNeverWrappedWhenTheTimelineIsNotStretched() {
		final Timeline timeline = Timeline.create().item("12 March 2024 10:42", "Go");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Timeline").size(600, 500).content(Row.of(timeline)));
		ui.frame();
		ui.frame();
		final Label date = label(ui, "12 March 2024 10:42");
		assertTrue(date.getSize().y() < 1.5f * label(ui, "Go").getSize().y(), "the label is on one line: " + date.getSize().y());
		assertEquals(centerY(date), timeline.getDotCenter(0).y(), EPSILON);
		assertTrue(right(date) < timeline.getDotCenter(0).x());
	}

	@Test
	void aLabelIsNeverWrappedOnTheOtherSidesEither() {
		for (final TimelineSide side : TimelineSide.values()) {
			final Timeline timeline = Timeline.create().contentSide(side).item("12 March 2024 10:42", "Go").item("13 March 2024 11:00",
					"Back");
			final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Timeline").size(600, 500).content(Row.of(timeline)));
			ui.frame();
			ui.frame();
			final float oneLine = label(ui, "Go").getSize().y();
			assertTrue(label(ui, "12 March 2024 10:42").getSize().y() < 1.5f * oneLine, side + " first label");
			assertTrue(label(ui, "13 March 2024 11:00").getSize().y() < 1.5f * oneLine, side + " second label");
			HeadlessUi.reset();
		}
	}

	@Test
	void aContentWidgetThatCannotWrapKeepsItsWidthEvenAboveTheItemWidth() {
		final Label content = Label.create("Content that cannot wrap, wider than the cap");
		final Timeline timeline = Timeline.create().item(TimelineItem.create("Title").content(content)).item("Next");
		show(timeline);
		final float cap = ThemeManager.style("Timeline").number("item-width", StyleState.NORMAL, 180.0f);
		assertTrue(content.getSize().x() > cap + 20.0f, "wider than the cap: " + content.getSize().x());
		assertEquals(content.getMeasuredMinSize().x(), content.getSize().x(), 0.6f, "not squeezed");
		assertTrue(right(content) <= timeline.getOrigin().x() + timeline.getSize().x() + 0.5f, "inside the timeline");
	}

	// ========================================================================
	// The theme
	// ========================================================================

	private static float luminance(final Color color) {
		return 0.2126f * linear(color.r()) + 0.7152f * linear(color.g()) + 0.0722f * linear(color.b());
	}

	private static float linear(final float channel) {
		return channel <= 0.03928f ? channel / 12.92f : (float) Math.pow((channel + 0.055f) / 1.055f, 2.4f);
	}

	private static float contrast(final Color first, final Color second) {
		final float high = Math.max(luminance(first), luminance(second));
		final float low = Math.min(luminance(first), luminance(second));
		return (high + 0.05f) / (low + 0.05f);
	}

	@Test
	void theLineReadsOnTheSurfaceAndTheNeutralDotShowsOnAHoveredRow() {
		final Color line = ThemeManager.style("Timeline.line").color("background", StyleState.NORMAL, null);
		final Color surface = ThemeManager.style("Timeline.dot").color("background", StyleState.NORMAL, null);
		assertTrue(contrast(line, surface) >= 2.9f, "the line is at least 3:1 on the surface: " + contrast(line, surface));
		final Color hover = ThemeManager.style("Timeline.item").color("background", StyleState.HOVER, null);
		assertNotEquals(hover, surface, "the fill of the neutral dot is not the background of a hovered item");
	}

	@Test
	void theDotOfTheMedievalThemeReachesThreeToOneOnTheWood() {
		try {
			ThemeManager.load(Path.of("samples/src/resources/test-ewol/data/theme/medieval"));
			final Color ground = ThemeManager.color("background", null);
			final Color surface = ThemeManager.color("surface", null);
			final Color dot = ThemeManager.style("Timeline.dot.primary").color("background", StyleState.NORMAL, null);
			final Color ring = ThemeManager.style("Timeline.dot.pending").color("border-color", StyleState.NORMAL, null);
			for (final Color shown : new Color[] { dot, ring }) {
				assertTrue(Contrast.ratio(shown, ground) >= 3.0f, "on the window: " + Contrast.ratio(shown, ground));
				assertTrue(Contrast.ratio(shown, surface) >= 3.0f, "on the surface: " + Contrast.ratio(shown, surface));
			}
			final Color icon = ThemeManager.style("Timeline.dot.primary").color("text-color", StyleState.NORMAL, null);
			assertTrue(Contrast.ratio(icon, dot) >= 4.5f, "the icon reads on the dot: " + Contrast.ratio(icon, dot));
		} finally {
			ThemeManager.reset();
		}
	}
}
