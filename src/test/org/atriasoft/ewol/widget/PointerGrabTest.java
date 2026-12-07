package org.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.gale.Gale;
import org.atriasoft.gale.key.KeyStatus;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The grab of the pointer ({@code Widget.grabCursor}), as a game that aims uses it: gale hands each move of the
 * grabbed pointer as a position {@code (-dx, +dy)}, that is out of the window for a move to the right or up, and ewol
 * sends it to the widget. The grab is given back by ewol when the widget leaves the window, when the window is
 * replaced and when the widget loses the focus, and gale's grab with it.
 */
class PointerGrabTest {

	/** A widget that keeps the moves it is given. */
	private static final class Aim extends Widget {
		private final List<Vector2f> moves = new ArrayList<>();

		Aim() {
			setStretch(true);
			setFocusable(true);
		}

		@Override
		protected boolean onEventInput(final EventInput event) {
			if (event.status() == KeyStatus.move) {
				this.moves.add(event.pos());
			}
			return true;
		}
	}

	@BeforeAll
	static void startEwol() {
		HeadlessUi.start();
	}

	private static boolean galeGrabbed() {
		return Gale.getContext().isGrabPointerEvents();
	}

	@Test
	void everyMoveOfAGrabbedPointerReachesTheWidgetWhateverItsSign() {
		final Aim aim = new Aim();
		final HeadlessUi ui = HeadlessUi.show(Window.create("grab").content(aim));
		ui.pointerMove(new Vector2f(-40, 0));
		assertTrue(aim.moves.isEmpty(), "free, a position out of the window is under no widget");
		aim.grabCursor();
		try {
			ui.pointerMove(new Vector2f(-40, 0));
			ui.pointerMove(new Vector2f(0, -20));
			ui.pointerMove(new Vector2f(30, 10));
		} finally {
			aim.unGrabCursor();
		}
		assertEquals(List.of(new Vector2f(-40, 0), new Vector2f(0, -20), new Vector2f(30, 10)), aim.moves);
	}

	@Test
	void theGrabAsksGaleAndTheReleaseGivesItBack() {
		final Aim aim = new Aim();
		HeadlessUi.show(Window.create("grab").content(aim));
		assertFalse(aim.getGrabStatus());
		assertFalse(galeGrabbed());
		aim.grabCursor();
		assertTrue(aim.getGrabStatus());
		assertTrue(galeGrabbed(), "ewol takes gale's grab itself");
		aim.unGrabCursor();
		assertFalse(aim.getGrabStatus());
		assertFalse(galeGrabbed(), "and gives it back");
	}

	@Test
	void aWidgetThatDoesNotHoldTheGrabCannotReleaseIt() {
		final Aim holder = new Aim();
		final Aim other = new Aim();
		HeadlessUi.show(Window.create("grab").content(Column.of(holder, other)));
		holder.grabCursor();
		other.unGrabCursor();
		assertTrue(holder.getGrabStatus());
		assertTrue(galeGrabbed());
		other.grabCursor();
		assertFalse(holder.getGrabStatus(), "a widget takes the grab from the one that holds it");
		assertTrue(other.getGrabStatus());
		assertTrue(galeGrabbed());
		other.unGrabCursor();
		assertFalse(galeGrabbed());
	}

	@Test
	void theGrabGoesWhenTheWidgetIsRemoved() {
		final Aim aim = new Aim();
		final Aim stays = new Aim();
		final Column column = Column.of(aim, stays);
		final HeadlessUi ui = HeadlessUi.show(Window.create("grab").content(column));
		aim.grabCursor();
		column.remove(aim);
		assertFalse(aim.getGrabStatus());
		assertFalse(galeGrabbed(), "the widget is gone: gale gets the pointer back");
		ui.pointerMove(new Vector2f(-40, 0));
		assertTrue(stays.moves.isEmpty() && aim.moves.isEmpty());
	}

	@Test
	void theGrabGoesWhenAContainerAboveTheWidgetIsRemoved() {
		final Aim aim = new Aim();
		final Column inner = Column.of(aim);
		final Aim stays = new Aim();
		final Column outer = Column.of(inner, stays);
		HeadlessUi.show(Window.create("grab").content(outer));
		aim.grabCursor();
		outer.remove(inner);
		assertFalse(aim.getGrabStatus());
		assertFalse(galeGrabbed());
	}

	@Test
	void theGrabGoesWhenTheWidgetIsDisposed() {
		final Aim aim = new Aim();
		final Aim stays = new Aim();
		HeadlessUi.show(Window.create("grab").content(Column.of(aim, stays)));
		aim.grabCursor();
		aim.dispose();
		assertFalse(aim.getGrabStatus());
		assertFalse(galeGrabbed());
	}

	@Test
	void theGrabGoesWhenTheWindowIsReplaced() {
		final Aim aim = new Aim();
		HeadlessUi.show(Window.create("game").content(aim));
		aim.grabCursor();
		assertTrue(galeGrabbed());
		final Aim menu = new Aim();
		final HeadlessUi next = HeadlessUi.show(Window.create("menu").content(menu));
		assertFalse(aim.getGrabStatus());
		assertFalse(galeGrabbed(), "the clicks of the window shown must not go to a view nobody sees");
		next.pointerMove(new Vector2f(40, 30));
		assertEquals(List.of(new Vector2f(40, 30)), menu.moves);
		assertTrue(aim.moves.isEmpty());
	}

	@Test
	void theGrabGoesWhenTheWidgetLosesTheFocus() {
		final Aim aim = new Aim();
		final Aim other = new Aim();
		HeadlessUi.show(Window.create("grab").content(Column.of(aim, other)));
		aim.requestFocus();
		assertTrue(aim.isFocused());
		aim.grabCursor();
		other.requestFocus();
		assertFalse(aim.isFocused());
		assertFalse(aim.getGrabStatus(), "ewol does not grab again by itself when the focus comes back");
		assertFalse(galeGrabbed());
		aim.requestFocus();
		assertFalse(aim.getGrabStatus());
	}

	@Test
	void aWidgetThatHadNoFocusKeepsTheGrabWhenTheFocusMoves() {
		final Aim aim = new Aim();
		final Aim one = new Aim();
		final Aim two = new Aim();
		HeadlessUi.show(Window.create("grab").content(Column.of(aim, one, two)));
		one.requestFocus();
		aim.grabCursor();
		two.requestFocus();
		assertTrue(aim.getGrabStatus());
		assertTrue(galeGrabbed());
		aim.unGrabCursor();
	}

	/**
	 * Gale applies its grab a frame after it was asked: the moves of the free pointer that were queued before are
	 * served first, as positions of the window, and must not reach the widget as the offsets of a grabbed pointer.
	 */
	@Test
	void aMoveQueuedBeforeGalesGrabIsNotHeardByTheWidgetAsAnOffset() {
		final Aim top = new Aim();
		final Aim aim = new Aim();
		top.minSize(100, 200);
		aim.minSize(100, 200);
		final HeadlessUi ui = HeadlessUi.show(Window.create("grab").content(Column.of(top, aim)));
		final Vector2f overTop = top.getOrigin().add(top.getSize().multiply(0.5f));
		final Vector2f overAim = aim.getOrigin().add(aim.getSize().multiply(0.5f));
		ui.delayGaleGrab(true);
		aim.grabCursor();
		ui.pointerMove(overAim);
		assertTrue(aim.moves.isEmpty(), "a position of the free pointer, over the widget, queued before the grab");
		ui.pointerMove(overTop);
		assertEquals(List.of(overTop), top.moves, "a widget that is not the grab's still hears the free pointer");
		ui.applyGaleGrab();
		ui.pointerMove(new Vector2f(-40, 0));
		ui.pointerMove(overAim);
		assertEquals(List.of(new Vector2f(-40, 0), overAim), aim.moves, "served after gale grabbed, they are offsets");
		aim.unGrabCursor();
	}

	/** What ewol asked of gale itself: the requests gale served, not ewol's own idea of the grab. */
	@Test
	void ewolAsksGaleToGrabAndToReleaseThePointer() {
		final Aim aim = new Aim();
		final HeadlessUi ui = HeadlessUi.show(Window.create("grab").content(aim));
		final int before = ui.galeGrabRequests().size();
		aim.grabCursor();
		aim.unGrabCursor();
		assertEquals(List.of(true, false), ui.galeGrabRequests().subList(before, ui.galeGrabRequests().size()),
				"gale got a grab, then a release (grabPointerEvents), once each");
	}

	/** Gale queues the release as it queues the grab: it serves offsets until it takes the release. */
	@Test
	void galeKeepsTheGrabUntilItServesTheRelease() {
		final Aim aim = new Aim();
		final HeadlessUi ui = HeadlessUi.show(Window.create("grab").content(aim));
		aim.grabCursor();
		assertTrue(galeGrabbed());
		ui.delayGaleGrab(true);
		aim.unGrabCursor();
		assertFalse(aim.getGrabStatus());
		assertTrue(galeGrabbed(), "ewol released, gale still serves the pointer as grabbed");
		ui.applyGaleGrab();
		assertFalse(galeGrabbed());
	}

	/**
	 * Between ewol's release and gale serving it, gale still sends offsets {@code (-dx, +dy)}: they are no position,
	 * a widget near the origin must not hover on them.
	 */
	@Test
	void theOffsetsServedBeforeGaleTakesTheReleaseAreNotHitTested() {
		final Aim top = new Aim();
		final Aim aim = new Aim();
		top.minSize(100, 200);
		aim.minSize(100, 200);
		final HeadlessUi ui = HeadlessUi.show(Window.create("grab").content(Column.of(top, aim)));
		final Vector2f overTop = top.getOrigin().add(top.getSize().multiply(0.5f));
		aim.grabCursor();
		ui.delayGaleGrab(true);
		aim.unGrabCursor();
		ui.pointerMove(overTop);
		assertTrue(top.moves.isEmpty(), "gale still serves offsets: no hover on the widget at that point");
		assertTrue(aim.moves.isEmpty());
		ui.applyGaleGrab();
		ui.pointerMove(overTop);
		assertEquals(List.of(overTop), top.moves, "positions again once gale took the release");
	}
}
