package test.atriasoft.ewol.compositing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector3f;
import org.atriasoft.ewol.compositing.CompositingText;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/** A text printed turned: its glyph quads are the straight ones turned around the point, and nothing else changes. */
class TextRotationTest {
	/** Gives the positions of the quads. */
	private static final class Quads extends CompositingText {
		List<Vector3f> positions() {
			return new ArrayList<>(this.pointPositions);
		}
	}

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	private static Quads print(final float angle, final boolean turn) {
		final Quads text = new Quads();
		text.setFont("FreeSherif", 14);
		text.clear();
		text.reset();
		if (turn) {
			text.setRotation(angle, 50.0f, 60.0f);
		}
		text.setPos(new Vector2f(30, 60));
		text.print("Ag fit");
		text.clearRotation();
		return text;
	}

	@Test
	void aTurnedPrintIsTheStraightOneTurned() {
		final float angle = 0.7f;
		final List<Vector3f> straight = print(angle, false).positions();
		final List<Vector3f> turned = print(angle, true).positions();
		assertTrue(straight.size() > 0);
		assertEquals(straight.size(), turned.size());
		final float cos = (float) Math.cos(angle);
		final float sin = (float) Math.sin(angle);
		for (int iii = 0; iii < straight.size(); iii++) {
			final float dx = straight.get(iii).x() - 50.0f;
			final float dy = straight.get(iii).y() - 60.0f;
			assertEquals(50.0f + cos * dx - sin * dy, turned.get(iii).x(), 1e-3f, "x of " + iii);
			assertEquals(60.0f + sin * dx + cos * dy, turned.get(iii).y(), 1e-3f, "y of " + iii);
		}
	}

	@Test
	void aPrintAfterTheResetIsStraightAgain() {
		final Quads text = print(1.2f, true);
		text.clear();
		text.reset();
		text.setPos(new Vector2f(30, 60));
		text.print("Ag fit");
		final List<Vector3f> again = text.positions();
		final List<Vector3f> straight = print(0.0f, false).positions();
		assertEquals(straight.size(), again.size());
		for (int iii = 0; iii < straight.size(); iii++) {
			assertEquals(straight.get(iii).x(), again.get(iii).x(), 0.0f);
			assertEquals(straight.get(iii).y(), again.get(iii).y(), 0.0f);
		}
	}
}
