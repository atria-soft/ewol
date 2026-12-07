package org.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.etk.math.Matrix4f;
import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.ewol.render.UiFrame;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.gale.backend3d.FacadeMode;
import org.atriasoft.gale.backend3d.OpenGL;
import org.atriasoft.gale.backend3d.PixelRect;
import org.atriasoft.gale.render.RenderApi;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.widget.ForeignDrawWidget;

/**
 * What ewol still gives to the facade of gale for the widgets that draw through it (lot R4.2f, until lots R4.2g, R4.2h and R4.6): the
 * scope of a widget whose {@code onDraw} is not ewol's, and nothing for a widget of ewol.
 */
class FacadeHandOffTest {
	private static final PixelRect SENTINEL = new PixelRect(1, 2, 3, 4);
	private static final Matrix4f SENTINEL_MATRIX = Matrix4f.createMatrixScale(7.0f, 7.0f, 1.0f);
	private RenderApi previousApi;

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@BeforeEach
	void setUp() {
		// the facade only tracks under the null backend
		this.previousApi = FacadeMode.set(RenderApi.NONE);
		OpenGL.lock();
		OpenGL.setViewPort(new Vector2i(1, 2), new Vector2i(3, 4));
		OpenGL.push();
		OpenGL.setMatrix(FacadeHandOffTest.SENTINEL_MATRIX);
		OpenGL.setCameraMatrix(FacadeHandOffTest.SENTINEL_MATRIX);
		OpenGL.disable(OpenGL.Flag.flag_blend);
		OpenGL.enable(OpenGL.Flag.flag_depthTest);
	}

	@AfterEach
	void tearDown() {
		OpenGL.pop();
		FacadeMode.set(this.previousApi);
	}

	@Test
	void aWidgetIsGivenTheFacadeOnlyWhenItSaysItDrawsThroughIt() {
		assertFalse(FacadeHandOff.wanted(new Button()), "a button of ewol");
		assertTrue(FacadeHandOff.wanted(new ForeignDrawWidget()), "a widget with the marker");
		assertTrue(FacadeHandOff.wanted(new ForeignDrawWidget() {}), "a subclass of it that does not draw itself");
		assertFalse(FacadeHandOff.wanted(new Widget() {
			@Override
			protected void onDraw() {
				// an onDraw outside ewol that draws through the render API: the class name says nothing
			}
		}), "an onDraw outside ewol without the marker");
		assertFalse(FacadeHandOff.wanted(new Popup() {
			@Override
			protected void onDrawBox() {
				// the other way an application draws
			}
		}), "an override of onDrawBox without the marker");
	}

	@Test
	void aWidgetOutsideEwolGetsTheScopeAndTheBlendOfTheWindow() {
		final Matrix4f projection = Matrix4f.createMatrixScale(2.0f, 2.0f, 1.0f);
		final Matrix4f camera = Matrix4f.createMatrixScale(3.0f, 3.0f, 1.0f);
		final UiFrame ui = UiFrame.begin(null);
		try {
			UiFrame.viewport(10, 12, 40, 30);
			UiFrame.push();
			UiFrame.projection(projection);
			UiFrame.camera(camera);
			assertSame(ui, UiFrame.current());
			FacadeHandOff.give(new ForeignDrawWidget());
			assertEquals(new PixelRect(10, 12, 40, 30), OpenGL.getViewport(), "the viewport ewol set for the widget");
			assertSame(projection, OpenGL.getMatrix());
			assertSame(camera, OpenGL.getCameraMatrix());
			assertTrue(OpenGL.isEnabled(OpenGL.Flag.flag_blend), "the blend the window leaves on");
			assertFalse(OpenGL.isEnabled(OpenGL.Flag.flag_depthTest), "no depth test");
			UiFrame.pop();
		} finally {
			ui.end();
		}
	}

	@Test
	void aWidgetOfEwolLeavesTheFacadeAsItIs() {
		final UiFrame ui = UiFrame.begin(null);
		try {
			UiFrame.viewport(10, 12, 40, 30);
			UiFrame.push();
			UiFrame.projection(Matrix4f.createMatrixScale(2.0f, 2.0f, 1.0f));
			UiFrame.camera(Matrix4f.createMatrixScale(3.0f, 3.0f, 1.0f));
			FacadeHandOff.give(new Button());
			assertEquals(FacadeHandOffTest.SENTINEL, OpenGL.getViewport());
			assertSame(FacadeHandOffTest.SENTINEL_MATRIX, OpenGL.getMatrix());
			assertSame(FacadeHandOffTest.SENTINEL_MATRIX, OpenGL.getCameraMatrix());
			assertFalse(OpenGL.isEnabled(OpenGL.Flag.flag_blend));
			assertTrue(OpenGL.isEnabled(OpenGL.Flag.flag_depthTest));
			UiFrame.pop();
		} finally {
			ui.end();
		}
	}

	@Test
	void nothingIsGivenWithoutAFrame() {
		FacadeHandOff.give(new ForeignDrawWidget());
		assertEquals(FacadeHandOffTest.SENTINEL, OpenGL.getViewport());
		assertSame(FacadeHandOffTest.SENTINEL_MATRIX, OpenGL.getMatrix());
	}

	@Test
	void nothingIsGivenWhereTheFacadeCannotRun() {
		FacadeMode.set(RenderApi.VULKAN);
		try {
			FacadeHandOff.give(new ForeignDrawWidget());
		} finally {
			FacadeMode.set(RenderApi.NONE);
		}
		assertEquals(FacadeHandOffTest.SENTINEL, OpenGL.getViewport());
	}
}
