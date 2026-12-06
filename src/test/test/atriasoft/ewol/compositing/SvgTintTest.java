package test.atriasoft.ewol.compositing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.etk.Color;
import org.atriasoft.ewol.compositing.SvgTint;
import org.junit.jupiter.api.Test;

/** The black of a monochrome SVG icon takes the color of the theme, whatever way the SVG writes it. */
class SvgTintTest {
	private static final Color RED = new Color(1.0f, 0.0f, 0.0f, 1.0f);
	private static final Color BLUE = new Color(0.0f, 0.0f, 1.0f, 1.0f);

	@Test
	void everyWriteOfBlackIsTinted() {
		for (final String black : new String[] { "#000000", "#000", "black", "BLACK" }) {
			final String tinted = SvgTint.apply("<svg viewBox=\"0 0 24 24\"><path fill=\"" + black + "\" d=\"M0 0h24v24H0z\"/></svg>", SvgTintTest.RED, null);
			assertTrue(tinted.contains("fill=\"#FF0000\""), black + " gives " + tinted);
			assertFalse(tinted.toLowerCase().contains(black.toLowerCase() + "\""), black + " is gone: " + tinted);
		}
	}

	@Test
	void strokeStopColorAndStyleAreTintedToo() {
		final String svg = "<svg fill=\"none\"><path stroke=\"black\" d=\"M0 0\"/><stop stop-color=\"#000\"/><g style=\"fill:#000000;stroke:black\"/></svg>";
		final String tinted = SvgTint.apply(svg, SvgTintTest.RED, null);
		assertEquals("<svg fill=\"none\"><path stroke=\"#FF0000\" d=\"M0 0\"/><stop stop-color=\"#FF0000\"/><g style=\"fill:#FF0000;stroke:#FF0000\"/></svg>", tinted);
	}

	@Test
	void anSvgWithNoFillGetsOneOnItsRootBecauseSvgDrawsItBlack() {
		final String tinted = SvgTint.apply("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 24 24\"><path d=\"M0 0h24v24H0z\"/></svg>", SvgTintTest.BLUE, null);
		assertEquals("<svg fill=\"#0000FF\" xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 24 24\"><path d=\"M0 0h24v24H0z\"/></svg>", tinted);
	}

	@Test
	void aRootThatHasAFillKeepsItsOwn() {
		final String svg = "<svg fill=\"none\" viewBox=\"0 0 24 24\"><path d=\"M0 0\"/></svg>";
		assertEquals(svg, SvgTint.apply(svg, SvgTintTest.RED, null));
	}

	@Test
	void whiteIsLeftAloneWithoutAReplacementAndReplacedWithOne() {
		final String svg = "<svg fill=\"none\"><rect fill=\"white\"/><path fill=\"#FFF\"/><path fill=\"#000\"/></svg>";
		assertEquals("<svg fill=\"none\"><rect fill=\"white\"/><path fill=\"#FFF\"/><path fill=\"#FF0000\"/></svg>", SvgTint.apply(svg, SvgTintTest.RED, null));
		assertEquals("<svg fill=\"none\"><rect fill=\"#0000FF\"/><path fill=\"#0000FF\"/><path fill=\"#FF0000\"/></svg>", SvgTint.apply(svg, SvgTintTest.RED, SvgTintTest.BLUE));
	}

	@Test
	void nullGivesNullAndAColorGivesItsHex() {
		assertNull(SvgTint.apply(null, SvgTintTest.RED, null));
		assertEquals("#0000FF", SvgTint.hex(SvgTintTest.BLUE));
	}
}
