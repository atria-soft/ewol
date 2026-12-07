package test.atriasoft.ewol.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import org.atriasoft.etk.Uri;
import org.atriasoft.ewol.render.UiFrame;
import org.atriasoft.ewol.render.UiTextureSets;
import org.atriasoft.gale.render.Frame;
import org.atriasoft.gale.render.GpuTexture;
import org.atriasoft.gale.render.ResourceSet;
import org.atriasoft.gale.render.SamplerDesc;
import org.atriasoft.gale.render.SetLayout;
import org.atriasoft.gale.render.ShaderProgram;
import org.atriasoft.gale.render.TextureDesc;
import org.atriasoft.gale.render.TextureFormat;
import org.atriasoft.gale.render.TextureKind;
import org.atriasoft.gale.render.TextureUsage;
import org.atriasoft.gale.render.nil.NullDevice;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * The cache of the sets of textures of the drawers of ewol (lot R4.2d, the rule of the frame of the review): the capacity is a soft bound,
 * a set used in the frame being drawn or in the one before is never given back, so that a frame that shows more textures than the capacity
 * makes each set once and not at every draw.
 */
class UiTextureSetsTest {
	private final NullDevice device = new NullDevice();
	private final UiTextureSets sets = new UiTextureSets();
	private SetLayout layout;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@BeforeEach
	void setUp() {
		this.device.setWindowSize(64, 64);
		final ShaderProgram program = this.device.loadProgram(new Uri("DATA", "textured3DNative.vert", "ewol"),
				new Uri("DATA", "textured3DNative.frag", "ewol"));
		this.layout = program.reflection().set(1);
	}

	private List<GpuTexture> textures(final int count) {
		final List<GpuTexture> out = new ArrayList<>();
		for (int iii = 0; iii < count; iii++) {
			out.add(this.device.createTexture(new TextureDesc("t" + iii, TextureKind.TEXTURE_2D, TextureFormat.RGBA8, 4, 4, 1, 1, 1,
					EnumSet.of(TextureUsage.SAMPLED, TextureUsage.TRANSFER_DST))));
		}
		return out;
	}

	private ResourceSet get(final GpuTexture texture) {
		return this.sets.get(this.device, this.layout, 0, texture, SamplerDesc.LINEAR_CLAMP);
	}

	private void frame() {
		try (Frame frame = this.device.beginFrame()) {
			UiFrame.begin(frame).end();
		}
	}

	@Test
	void aFrameThatShowsMoreTexturesThanTheCapacityMakesEachSetOnceAndNeverThrashes() {
		final List<GpuTexture> textures = textures(UiTextureSets.CAPACITY + 1);
		frame();
		final List<ResourceSet> first = new ArrayList<>();
		for (final GpuTexture texture : textures) {
			first.add(get(texture));
		}
		assertEquals(UiTextureSets.CAPACITY + 1, this.sets.builds(), "one set for each texture");
		assertEquals(UiTextureSets.CAPACITY + 1, this.sets.size(), "none was given back: all were used in this frame");
		for (final ResourceSet set : first) {
			assertFalse(set.isDestroyed());
		}
		// the same frame again: every draw finds its set
		for (int iii = 0; iii < textures.size(); iii++) {
			assertSame(first.get(iii), get(textures.get(iii)));
		}
		assertEquals(UiTextureSets.CAPACITY + 1, this.sets.builds(), "no draw missed");
		// the next frames draw the same textures in the same order (the case that makes a least-recently-used cache miss every draw)
		for (int round = 0; round < 3; round++) {
			frame();
			for (int iii = 0; iii < textures.size(); iii++) {
				assertSame(first.get(iii), get(textures.get(iii)));
			}
		}
		assertEquals(UiTextureSets.CAPACITY + 1, this.sets.builds(), "a cycle of CAPACITY + 1 textures does not thrash");
		assertEquals(UiTextureSets.CAPACITY + 1, this.sets.size());
	}

	@Test
	void theSetsNoFrameUsesAnyMoreLeaveOnceTheCacheIsOverItsCapacityTheOldestFirst() {
		final List<GpuTexture> textures = textures(UiTextureSets.CAPACITY + 10);
		frame();
		final List<ResourceSet> made = new ArrayList<>();
		for (final GpuTexture texture : textures) {
			made.add(get(texture));
		}
		assertEquals(UiTextureSets.CAPACITY + 10, this.sets.size());
		// two frames that use only the last texture: the others are stale, the cache trims itself back to its capacity at the next frame
		frame();
		get(textures.get(textures.size() - 1));
		frame();
		get(textures.get(textures.size() - 1));
		frame();
		get(textures.get(textures.size() - 1));
		assertEquals(UiTextureSets.CAPACITY, this.sets.size(), "trimmed to the capacity");
		assertTrue(made.get(0).isDestroyed() || this.sets.kept().stream().noneMatch(set -> set == made.get(0)), "the oldest left first");
		assertTrue(this.sets.kept().contains(made.get(made.size() - 1)), "the one in use stayed");
	}

	@Test
	void aSetIsRemadeWhenItsTextureIsDestroyed() {
		final GpuTexture texture = textures(1).get(0);
		frame();
		final ResourceSet set = get(texture);
		assertSame(set, get(texture));
		this.device.destroyLater(texture);
		this.device.beginFrame().close();
		final GpuTexture other = textures(1).get(0);
		frame();
		assertFalse(get(other) == set);
	}
}
