package test.atriasoft.ewol.resource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.etk.Uri;
import org.atriasoft.ewol.compositing.CompositingDrawing;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.resource.OwnedResources;
import org.atriasoft.ewol.resource.ResourceColorFile;
import org.atriasoft.ewol.resource.ResourceTexturedFont;
import org.atriasoft.ewol.resource.UiVertices;
import org.atriasoft.gale.context.GaleContext;
import org.atriasoft.gale.resource.Resource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import test.atriasoft.ewol.EwolTestContext;

/**
 * Release of the resources owned by ewol objects (layers, widgets), without
 * OpenGL: a released resource leaves the manager at once.
 */
class OwnedResourcesTest {

	/** A resource with no OpenGL object. */
	private static final class PlainResource extends Resource {
		PlainResource(final String name) {
			super(name);
		}

		@Override
		public void cleanUp() {}
	}

	/** A shapes layer showing its resources. */
	private static final class ShapesProbe extends CompositingGC {
		UiVertices vertices() {
			return this.vertices;
		}
	}

	/** A text layer showing its resources. */
	private static final class TextProbe extends CompositingText {
		UiVertices vertices() {
			return this.vertices;
		}

		CompositingDrawing background() {
			return this.vectorialDraw;
		}

		ResourceTexturedFont font() {
			return this.font;
		}
	}

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	/** Give {@code resource} to an owner that nothing references once this method returns. */
	private static void ownByForgottenOwner(final Resource resource) {
		new OwnedResources(new Object()).own(resource);
	}

	@Test
	void releaseAllReleasesEachResourceOnce() {
		final OwnedResources owned = new OwnedResources(new Object());
		final PlainResource alone = owned.own(new PlainResource("owned-alone"));
		final PlainResource shared = new PlainResource("owned-shared");
		shared.keep();
		owned.own(shared);
		owned.releaseAll();
		assertTrue(owned.isReleased());
		assertTrue(alone.isReleased());
		assertFalse(shared.isReleased(), "the other user keeps it");
		assertEquals(1, shared.getCount());
		owned.releaseAll();
		assertEquals(1, shared.getCount(), "a second releaseAll does nothing");
		shared.release();
	}

	@Test
	void releaseOwnedReleasesTheReplacedResourceOnly() {
		final OwnedResources owned = new OwnedResources(new Object());
		final PlainResource first = owned.own(new PlainResource("owned-first"));
		final PlainResource second = owned.own(new PlainResource("owned-second"));
		owned.releaseOwned(first);
		assertTrue(first.isReleased());
		assertFalse(second.isReleased());
		owned.releaseOwned(first);
		owned.releaseAll();
		assertTrue(second.isReleased());
	}

	@Test
	void aResourceGivenToAReleasedOwnerIsReleasedAtOnce() {
		final OwnedResources owned = new OwnedResources(new Object());
		owned.releaseAll();
		final PlainResource late = owned.own(new PlainResource("owned-late"));
		assertTrue(late.isReleased());
	}

	@Test
	void theCollectionOfTheOwnerReleasesItsResources() throws InterruptedException {
		final PlainResource resource = new PlainResource("owned-collected");
		ownByForgottenOwner(resource);
		for (int iii = 0; iii < 200 && !resource.isReleased(); iii++) {
			System.gc();
			Thread.sleep(10);
		}
		assertTrue(resource.isReleased(), "released by the cleaner once the owner is collected");
	}

	@Test
	void aShapesLayerReleasesItsVertices() {
		final ShapesProbe keeper = new ShapesProbe();
		final ShapesProbe layer = new ShapesProbe();
		assertNotSame(keeper.vertices(), layer.vertices(), "the vertices are the layer's own");
		layer.release();
		assertTrue(layer.isReleased());
		assertTrue(layer.vertices().isReleased());
		assertFalse(keeper.vertices().isReleased());
		layer.release();
		assertTrue(layer.vertices().isReleased(), "a second release does nothing");
		keeper.release();
		assertTrue(keeper.vertices().isReleased());
	}

	@Test
	void aTextLayerReleasesItsVerticesAndItsFontReference() {
		final TextProbe keeper = new TextProbe();
		final TextProbe text = new TextProbe();
		final ResourceTexturedFont font = text.font();
		assertNotNull(font);
		assertSame(keeper.font(), font, "the font is shared and kept for each user");
		final int users = font.getCount();
		text.release();
		assertTrue(text.vertices().isReleased());
		assertTrue(text.background().isReleased());
		assertEquals(users - 1, font.getCount());
		assertFalse(font.isReleased());
		keeper.release();
	}

	@Test
	void theColorFileFactoryKeepsTheSharedFile() {
		final Uri uri = new Uri("THEME", "/color/Label.json", "ewol");
		final ResourceColorFile first = ResourceColorFile.create(uri);
		final int users = first.getCount();
		final ResourceColorFile second = ResourceColorFile.create(uri);
		assertSame(first, second);
		assertEquals(users + 1, first.getCount());
		second.release();
		assertFalse(first.isReleased(), "the first user still has it");
		first.release();
	}

	/**
	 * The cleaner releases a collected owner's resources after gale's exit (the end of an application): no context, no
	 * manager, nothing to release, and no warning (a smoke test reads an exception in the journal as a failure).
	 */
	@Test
	void aReleaseAfterTheEndOfTheContextIsQuiet() {
		final Logger logger = (Logger) LoggerFactory.getLogger(OwnedResources.class);
		final ListAppender<ILoggingEvent> appender = new ListAppender<>();
		appender.start();
		logger.addAppender(appender);
		final OwnedResources owned = new OwnedResources(new Object());
		final PlainResource late = owned.own(new PlainResource("owned-after-exit"));
		final GaleContext context = GaleContext.getContext();
		GaleContext.setContext(null);
		try {
			owned.releaseAll();
		} finally {
			GaleContext.setContext(context);
			logger.detachAppender(appender);
			appender.stop();
		}
		assertTrue(owned.isReleased());
		assertFalse(late.isReleased(), "no manager counted it down");
		for (final ILoggingEvent event : appender.list) {
			assertTrue(event.getLevel().toInt() < Level.WARN.toInt(), "no warning: " + event.getFormattedMessage());
		}
	}
}
