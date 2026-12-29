/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.bench;

import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.compositing.CompositingSVG;
import org.atriasoft.ewol.resource.ResourceTexturedFont;
import org.atriasoft.ewol.resource.font.FontMode;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.context.GaleContext;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;

/**
 * What the start of an application asks of ewol: the atlases of the fonts, the icons, the first layout of a window with hidden
 * panels. It asserts nothing and is not of the suite (its name is not one of a test):
 * {@code mvn test -Dtest=StartCostBench}. Each line gives the processor time of the thread, then the time of the clock.
 */
class StartCostBench {
	private static final int[] SIZES = { 11, 12, 14, 15, 16, 20 };
	private static final String EXTRA = "éèàçùâêîôûëïüœæÉÈÀÇ«»—–’…€°×→↑↓";
	private static final int PANELS = 30;
	private static final int LINES = 20;
	private static final float WIDTH = 1600.0f;
	private static final float HEIGHT = 1600.0f;

	/** Run a step and print what it cost this thread. */
	private static void step(final String name, final Runnable work) {
		final long processor = ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime();
		final long clock = System.nanoTime();
		work.run();
		final double wall = (System.nanoTime() - clock) / 1e6;
		final double cpu = (ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime() - processor) / 1e6;
		System.out.println(String.format("BENCH %-46s processor %8.1f ms   clock %8.1f ms", name, cpu, wall));
	}

	private static Uri font(final int size) {
		final Uri uri = new Uri("FONTS", "FreeSherif.svg", "esvg");
		uri.setProperty("size", Integer.toString(size));
		return uri;
	}

	private static String svg(final int index, final String color) {
		return "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 24 24\" width=\"24\" height=\"24\"><path fill=\"" + color
				+ "\" d=\"M12 2L2 " + (7 + index % 5) + "l10 5 10-5-10-5zM2 17l10 5 10-5M2 12l10 5 10-5\"/></svg>";
	}

	private static Column panel(final int size) {
		final Column lines = new Column();
		for (int iii = 0; iii < LINES; iii++) {
			lines.add(new Row().add(new Label("line " + iii).fontSize(size)).add(new Label("value").fontSize(size + 1)));
		}
		return lines;
	}

	@Test
	void whatAStartCosts() {
		// the tests log ewol at TRACE: a line per glyph would be a part of what is measured
		((Logger) LoggerFactory.getLogger("org.atriasoft.ewol")).setLevel(Level.WARN);
		HeadlessUi.start();
		final List<ResourceTexturedFont> kept = new ArrayList<>();
		step("the files of the font, and its first size", () -> kept.add(ResourceTexturedFont.create(font(9))));
		for (final int size : SIZES) {
			step("atlas of the size " + size, () -> kept.add(ResourceTexturedFont.create(font(size))));
		}
		step("30 other letters in each atlas", () -> {
			for (final ResourceTexturedFont it : kept) {
				for (int iii = 0; iii < EXTRA.length(); iii++) {
					it.getGlyph(EXTRA.charAt(iii), FontMode.REGULAR);
				}
			}
		});
		final List<Object> hold = new ArrayList<>();
		step("the first CompositingSVG", () -> hold.add(new CompositingSVG()));
		step("100 blank CompositingSVG", () -> {
			for (int iii = 0; iii < 100; iii++) {
				hold.add(new CompositingSVG());
			}
		});
		final String[] passes = { "40 icons, first time", "the same 40 icons again", "the same 40 icons, third time" };
		for (final String pass : passes) {
			step(pass, () -> {
				for (int iii = 0; iii < 40; iii++) {
					CompositingSVG.render(svg(iii, "#1080" + (10 + iii)), new Vector2i(24, 24));
				}
			});
		}
		step("40 Icon widgets created", () -> {
			for (int iii = 0; iii < 40; iii++) {
				hold.add(new Icon().tint(Color.ORANGE));
			}
		});
		step("a Window created", () -> hold.add(Window.create("bench")));
		final Row row = new Row();
		row.add(panel(22));
		for (int iii = 0; iii < PANELS; iii++) {
			// eight looks of text: hidden panels use sizes nothing on the screen shows
			row.add(new Box().content(panel(24 + 2 * (iii % 4))).visible(false));
		}
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("bench").size(WIDTH, HEIGHT).content(row));
		GaleContext.getContext().operatingSystemResize(new Vector2f(WIDTH, HEIGHT));
		ui.applyGaleGrab();
		step("a whole layout again, " + PANELS + " hidden panels", () -> Ewol.getContext().forceRedrawAll());
		final Row other = new Row();
		other.add(panel(32));
		for (int iii = 0; iii < PANELS; iii++) {
			other.add(new Box().content(panel(33 + 2 * (iii % 4))).visible(false));
		}
		final Window second = Window.create("bench 2").size(WIDTH, HEIGHT).content(other);
		step("first layout, " + PANELS + " hidden panels, 8 new sizes", () -> {
			Ewol.getContext().show(second);
			Ewol.getContext().forceRedrawAll();
		});
		HeadlessUi.reset();
	}
}
