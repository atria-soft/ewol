/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.render;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.atriasoft.gale.render.GpuTexture;
import org.atriasoft.gale.render.RenderDevice;
import org.atriasoft.gale.render.ResourceBinding;
import org.atriasoft.gale.render.ResourceSet;
import org.atriasoft.gale.render.SamplerDesc;
import org.atriasoft.gale.render.SetLayout;

/**
 * The sets of textures of a drawer of ewol (lot R4.2d of gale/doc/RENDER_R4_EWOL.md section 2.6): one {@link ResourceSet} per
 * (texture, sampler), made at the first draw that asks for it and found again by the draws that follow, so that an interface that
 * shows a few dozen images makes a few dozen sets once and none after. The sampler is the description a resource of gale gives
 * ({@code ResourceTexture2.samplerDesc()}): nearest or linear, clamped, repeated, as the facade's texture parameters were.
 * <p>
 * A set that samples a texture belongs to that texture: a resource that sends its image again with another size makes another
 * texture, and the set of the old one is given back ({@code destroyLater}) at the next miss, as is any set whose texture was
 * destroyed. The cache holds {@link #CAPACITY} sets, the least recently used one leaves first, <b>but never one that was used in the frame
 * being drawn or in the one before</b> ({@link UiFrame#frameNumber()}): the capacity is a soft bound. A frame that shows more textures
 * than that makes a set for each, once, and keeps them: the next frames find them all, and only the sets that no frame has used for
 * two frames leave (the oldest first), once a frame, when the cache is over its capacity. Evicting the least recently used one of a
 * cycle of {@code CAPACITY + 1} textures would make every draw miss, make a set, give another back and scan the cache. Render thread
 * only.
 */
public final class UiTextureSets {
	/** How many sets are kept from one frame to the next: the images, the icons and the theme images a window shows, with room to spare. */
	public static final int CAPACITY = 256;

	private record Key(GpuTexture texture, SamplerDesc sampler) {
	}

	/** A set, its device and the frame it was last asked for in. */
	private static final class Entry {
		private final ResourceSet set;
		private final RenderDevice device;
		private long frame;

		Entry(final ResourceSet set, final RenderDevice device, final long frame) {
			this.set = set;
			this.device = device;
			this.frame = frame;
		}

		ResourceSet set() {
			return this.set;
		}

		RenderDevice device() {
			return this.device;
		}
	}

	private final Map<Key, Entry> entries = new LinkedHashMap<>(64, 0.75f, true);
	private int builds = 0;
	/** The frame the cache was last cleaned in. */
	private long cleanedFrame = -1;

	/**
	 * The set of a texture and its sampler, made when no live one has them.
	 * @param device the device of the frame
	 * @param layout the layout of the set the program declares (a single texture binding)
	 * @param binding the binding of the texture in that set
	 * @param texture the texture of the resource, sent
	 * @param sampler the description of how it is sampled
	 * @return the set
	 */
	public ResourceSet get(final RenderDevice device, final SetLayout layout, final int binding, final GpuTexture texture, final SamplerDesc sampler) {
		final long frame = UiFrame.frameNumber();
		if (frame != this.cleanedFrame) {
			// once a frame: forget what can never be asked for again and trim what the frames before left over the capacity
			this.cleanedFrame = frame;
			prune(device, frame);
		}
		final Key key = new Key(texture, sampler);
		final Entry found = this.entries.get(key);
		if (found != null && found.device() == device && !found.set().isDestroyed() && !texture.isDestroyed()) {
			found.frame = frame;
			return found.set();
		}
		if (found != null) {
			drop(this.entries.remove(key));
		}
		// room for the new set: the least recently used one leaves, unless it was used in this frame or the one before (then so were all
		// of them: the cache grows past its capacity, to be trimmed when they are not used any more)
		while (this.entries.size() >= UiTextureSets.CAPACITY) {
			final Map.Entry<Key, Entry> oldest = this.entries.entrySet().iterator().next();
			if (oldest.getValue().frame >= frame - 1) {
				break;
			}
			drop(this.entries.remove(oldest.getKey()));
		}
		final ResourceSet made = device.createResourceSet(layout, List.of(new ResourceBinding.Textures(binding, List.of(texture), device.sampler(sampler))));
		this.entries.put(key, new Entry(made, device, frame));
		this.builds++;
		return made;
	}

	/** Forget the sets that can never be asked for again (a destroyed texture or set, another device) and trim to the capacity. */
	private void prune(final RenderDevice device, final long frame) {
		final List<Key> gone = new ArrayList<>();
		for (final Map.Entry<Key, Entry> entry : this.entries.entrySet()) {
			if (entry.getKey().texture().isDestroyed() || entry.getValue().set().isDestroyed() || entry.getValue().device() != device) {
				gone.add(entry.getKey());
			}
		}
		for (final Key key : gone) {
			drop(this.entries.remove(key));
		}
		while (this.entries.size() > UiTextureSets.CAPACITY) {
			final Map.Entry<Key, Entry> oldest = this.entries.entrySet().iterator().next();
			if (oldest.getValue().frame >= frame - 1) {
				break;
			}
			drop(this.entries.remove(oldest.getKey()));
		}
	}

	private static void drop(final Entry entry) {
		if (entry != null && !entry.set().isDestroyed()) {
			entry.device().destroyLater(entry.set());
		}
	}

	/**
	 * How many sets were made, for the tests.
	 * @return the count
	 */
	public int builds() {
		return this.builds;
	}

	/**
	 * How many sets are kept, for the tests.
	 * @return the count
	 */
	public int size() {
		return this.entries.size();
	}

	/**
	 * The sets kept, the least recently used first, for the tests.
	 * @return the sets
	 */
	public List<ResourceSet> kept() {
		final List<ResourceSet> out = new ArrayList<>();
		for (final Entry entry : this.entries.values()) {
			out.add(entry.set());
		}
		return out;
	}

	/** Give every set back ({@code destroyLater}); the next {@link #get} makes another. */
	public void release() {
		for (final Entry entry : new ArrayList<>(this.entries.values())) {
			drop(entry);
		}
		this.entries.clear();
		this.builds = 0;
	}
}
