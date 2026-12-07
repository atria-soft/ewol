/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.resource;

import java.lang.foreign.MemorySegment;
import java.util.Arrays;
import java.util.EnumSet;

import org.atriasoft.gale.render.BufferDesc;
import org.atriasoft.gale.render.BufferUpdate;
import org.atriasoft.gale.render.BufferUsage;
import org.atriasoft.gale.render.GpuBuffer;
import org.atriasoft.gale.render.RenderDevice;
import org.atriasoft.gale.render.RenderPassEncoder;
import org.atriasoft.gale.resource.Resource;

/**
 * The vertices a compositing of ewol draws, kept from one frame to the next in DYNAMIC buffers of the render device (lot R4.2c of
 * gale/doc/RENDER_R4_EWOL.md section 2.7). One buffer per stream, bound to the slots of {@code VertexLayout.SEPARATE_STREAMS}:
 * {@link #POSITIONS} (3 floats), {@link #TEXTURE_COORDINATES} (2) and {@link #COLORS} (4). Most widgets do not change from one frame
 * to the next: the buffers are written again only when the compositing was flushed ({@link #flush()}), once, at the next update of the
 * resources, before the draws of the frame (gale's rule of the DYNAMIC buffers: at most one upload a frame, none after a draw has read
 * them). A buffer is made again, twice the size, only when the data no longer fits. A stream flushed again with the very values its buffer
 * holds is not uploaded again: a widget that rebuilds its compositing at every frame (the text of a 3D view) would otherwise write the
 * buffer twice in one frame (gale updates the resources before the draws and again after the frame, and what the second one sends is
 * counted for the next frame), which the rule of the DYNAMIC buffers refuses. A stream whose values did change but whose buffer was already
 * written, or drawn, in the current frame (a widget flushed twice in a frame with different values, an animated label) stays changed and
 * is sent at the next update: the update returns false, the manager asks again, the draws of the frame keep what the buffers hold.
 * <p>
 * The data given ({@link #set}) is kept by the resource, as arrays of floats: they are not copied, the caller never writes them again.
 */
public final class UiVertices extends Resource {
	/** The slot of the positions (x, y, z): the location 0 of the programs. */
	public static final int POSITIONS = 0;
	/** The slot of the texture coordinates (u, v): the location 1 of the programs. */
	public static final int TEXTURE_COORDINATES = 1;
	/** The slot of the colours (r, g, b, a): the location 3 of the programs. */
	public static final int COLORS = 3;
	/** The floats of a vertex in each slot (the slot 2, the normals, is not used). */
	private static final int[] FLOATS = { 3, 2, 3, 4 };
	/** The smallest buffer, in bytes. */
	private static final long MIN_CAPACITY = 256;

	private final float[][] data = new float[UiVertices.FLOATS.length][];
	private final boolean[] changed = new boolean[UiVertices.FLOATS.length];
	/** What each buffer holds (the array of the last upload, never written again), to leave alone a buffer given the same values. */
	private final float[][] sent = new float[UiVertices.FLOATS.length][];
	private final int[] sentValues = new int[UiVertices.FLOATS.length];
	private final GpuBuffer[] buffers = new GpuBuffer[UiVertices.FLOATS.length];
	/** The device that made the buffers, null before the first upload. */
	private RenderDevice device = null;
	/** The vertices of the data set, then the vertices the buffers hold after the update that follows. */
	private int count = 0;
	private int sentCount = 0;
	private int uploads = 0;
	private int buffersMade = 0;

	private UiVertices(final String name) {
		super(name);
		this.resourceLevel = 3;
	}

	/**
	 * A set of vertices, empty.
	 * @param name the name shown by the debug tools
	 * @return the resource, to release with its owner
	 */
	public static UiVertices create(final String name) {
		return new UiVertices(name);
	}

	/**
	 * Set the data of a stream, to send with the next {@link #flush()}.
	 * @param slot {@link #POSITIONS}, {@link #TEXTURE_COORDINATES} or {@link #COLORS}
	 * @param floats the values, {@code vertices} times the floats of a vertex; null for a stream without data. Kept as it is.
	 */
	public synchronized void set(final int slot, final float[] floats) {
		checkSlot(slot);
		this.data[slot] = floats;
		this.changed[slot] = true;
	}

	/**
	 * Set how many vertices the streams hold.
	 * @param vertices the count (0 for nothing to draw)
	 */
	public synchronized void setCount(final int vertices) {
		this.count = Math.max(vertices, 0);
	}

	/**
	 * Forget every stream and the count (the buffers stay as they were, until the next {@link #flush()}).
	 */
	public synchronized void clear() {
		for (int slot = 0; slot < this.data.length; slot++) {
			this.data[slot] = null;
			this.changed[slot] = false;
		}
		this.count = 0;
	}

	/**
	 * How many vertices the data set holds: what the compositing registered, not what the buffers hold yet.
	 * @return the count
	 */
	public synchronized int count() {
		return this.count;
	}

	/**
	 * Send the data set to the device at the next update of the resources, once whatever the number of calls before it.
	 */
	public void flush() {
		Resource.getManager().update(this);
	}

	/**
	 * What a draw needs: the buffer of a stream as of the last update (a draw is recorded in the frame it is asked for, the buffer is
	 * never kept).
	 * @param slot {@link #POSITIONS}, {@link #TEXTURE_COORDINATES} or {@link #COLORS}
	 * @return the buffer, null for a stream without data or before the first update
	 */
	public synchronized GpuBuffer buffer(final int slot) {
		checkSlot(slot);
		return this.buffers[slot];
	}

	/**
	 * How many vertices the buffers hold, the count of the draw.
	 * @return the vertices of the last update, 0 before the first one
	 */
	public synchronized int sentCount() {
		return this.sentCount;
	}

	/**
	 * Bind the buffers of the given slots to the pass: the slot is the vertex binding.
	 * @param pass the pass being recorded
	 * @param slots the slots to bind
	 * @return false when a slot has no buffer (nothing to draw), the pass is left as it was for the slots bound before it
	 */
	public synchronized boolean bind(final RenderPassEncoder pass, final int... slots) {
		for (final int slot : slots) {
			checkSlot(slot);
			if (this.buffers[slot] == null || this.buffers[slot].isDestroyed()) {
				return false;
			}
		}
		for (final int slot : slots) {
			pass.setVertexBuffer(slot, this.buffers[slot], 0);
		}
		return this.sentCount > 0;
	}

	/**
	 * How many uploads were made into buffers already there, for the tests (an interface that does not change costs none).
	 * @return the count
	 */
	public synchronized int uploadCount() {
		return this.uploads;
	}

	/**
	 * How many buffers were made, for the tests (the first of each stream, then one each time the data outgrows the buffer).
	 * @return the count
	 */
	public synchronized int bufferCount() {
		return this.buffersMade;
	}

	@Override
	public synchronized boolean updateContext() {
		boolean any = false;
		for (final boolean flag : this.changed) {
			any |= flag;
		}
		if (!any) {
			return true;
		}
		final RenderDevice current = Resource.getManager().getRenderDevice();
		if (current == null) {
			// no device yet: asked again at the next update
			return false;
		}
		if (this.device != null && this.device != current) {
			removeContext();
		}
		this.device = current;
		boolean deferred = false;
		for (int slot = 0; slot < this.data.length; slot++) {
			if (!this.changed[slot]) {
				continue;
			}
			final float[] floats = this.data[slot];
			final long bytes = floats == null ? 0 : (long) Math.min(floats.length, (long) this.count * UiVertices.FLOATS[slot]) * Float.BYTES;
			if (bytes <= 0) {
				this.changed[slot] = false;
				continue;
			}
			GpuBuffer buffer = this.buffers[slot];
			final int values = (int) (bytes / Float.BYTES);
			final float[] held = this.sent[slot];
			if (buffer != null && !buffer.isDestroyed() && held != null && this.sentValues[slot] == values
					&& Arrays.equals(held, 0, values, floats, 0, values)) {
				// the buffer already holds these values
				this.changed[slot] = false;
				continue;
			}
			final MemorySegment content = MemorySegment.ofArray(floats).asSlice(0, bytes);
			if (buffer == null || buffer.isDestroyed() || buffer.desc().size() < bytes) {
				if (buffer != null && !buffer.isDestroyed()) {
					current.destroyLater(buffer);
				}
				long capacity = UiVertices.MIN_CAPACITY;
				while (capacity < bytes) {
					capacity <<= 1;
				}
				buffer = current.createBuffer(new BufferDesc(getName() + "." + slot, capacity, EnumSet.of(BufferUsage.VERTEX), BufferUpdate.DYNAMIC),
						null);
				this.buffers[slot] = buffer;
				this.buffersMade++;
			}
			try {
				current.upload(buffer, 0, content);
			} catch (final IllegalStateException ex) {
				if (!UiVertices.isFrameRule(ex)) {
					throw ex;
				}
				// the buffer was written (or drawn) already in this frame, as gale's DYNAMIC rule says: it is written at the next update, the
				// one after the frame or the one of the frame that follows; the draws of this frame keep what the buffer holds
				deferred = true;
				continue;
			}
			// the stream is sent only now: an upload that throws leaves it changed, so that the next update sends it again
			this.changed[slot] = false;
			this.sent[slot] = floats;
			this.sentValues[slot] = values;
			this.uploads++;
		}
		if (deferred) {
			// the vertices are not all there: the count of the draws is the one of the buffers as they are, and gale asks again at the next update
			return false;
		}
		this.sentCount = this.count;
		return true;
	}

	/** Whether the device refused an upload because of the rule of the DYNAMIC buffers: a write or a draw already made in this frame. */
	private static boolean isFrameRule(final IllegalStateException ex) {
		final String message = ex.getMessage();
		return message != null && (message.contains("at most one upload per frame") || message.contains("already drawn in this frame"));
	}

	/** The buffers go back to the device, and everything is sent again at the next update (a context loss, a reload). */
	@Override
	public synchronized void removeContext() {
		for (int slot = 0; slot < this.buffers.length; slot++) {
			final GpuBuffer buffer = this.buffers[slot];
			if (buffer != null && this.device != null && !buffer.isDestroyed()) {
				this.device.destroyLater(buffer);
			}
			this.buffers[slot] = null;
			this.sent[slot] = null;
			this.changed[slot] = this.data[slot] != null;
		}
		this.device = null;
		this.sentCount = 0;
	}

	/** The context is gone and its objects with it: nothing to give back, everything is sent again at the next update. */
	@Override
	public synchronized void removeContextToLate() {
		for (int slot = 0; slot < this.buffers.length; slot++) {
			this.buffers[slot] = null;
			this.sent[slot] = null;
			this.changed[slot] = this.data[slot] != null;
		}
		this.device = null;
		this.sentCount = 0;
	}

	@Override
	public void reload() {
		removeContext();
		updateContext();
	}

	@Override
	public synchronized void cleanUp() {
		for (int slot = 0; slot < this.buffers.length; slot++) {
			final GpuBuffer buffer = this.buffers[slot];
			if (buffer != null && this.device != null && !buffer.isDestroyed()) {
				this.device.destroyLater(buffer);
			}
			this.buffers[slot] = null;
			this.sent[slot] = null;
			this.data[slot] = null;
			this.changed[slot] = false;
		}
		this.device = null;
		this.sentCount = 0;
		this.count = 0;
	}

	private static void checkSlot(final int slot) {
		if (slot != UiVertices.POSITIONS && slot != UiVertices.TEXTURE_COORDINATES && slot != UiVertices.COLORS) {
			throw new IllegalArgumentException("the slot " + slot + " is not a stream of UiVertices");
		}
	}
}
