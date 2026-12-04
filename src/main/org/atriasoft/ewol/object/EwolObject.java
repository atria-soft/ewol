package org.atriasoft.ewol.object;

import java.lang.ref.WeakReference;

import org.atriasoft.ewol.Ewol;

import org.atriasoft.ewol.context.EwolContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */

/**
 * Basic message classes for ewol system
 * this class permit at every Object to communicate between them.
 */
public class EwolObject {
	private static final Logger LOGGER = LoggerFactory.getLogger(EwolObject.class);
	private static Integer valUID = 0; //!< Static used for the unique ID definition

	/**
	 * get the current the system interface.
	 * @return current reference on the instance.
	 */
	protected static EwolContext getContext() {
		return Ewol.getContext();
	}

	/**
	 * @breif get the current Object manager.
	 * @return the requested object manager.
	 */
	public static ObjectManager getObjectManager() {
		return Ewol.getContext().getObjectManager();
	}

	/** Set by {@code dispose()}: {@link #isDisposed()}. */
	private boolean destroy = false;

	/** The id of {@code findById} ({@code Widget.id(...)}). */
	private String name = "";

	/** The parent, held weakly: {@link #getParentObject()}; set by {@code setParent}, cleared by {@code removeParent}. */
	private WeakReference<EwolObject> parent = null;

	private final int uniqueId; //!< Object UniqueID  == > TODO : Check if it use is needed

	/**
	 * Constructor.
	 */
	public EwolObject() {
		// note this is nearly atomic ... (but it is enough)
		synchronized (EwolObject.valUID) {
			this.uniqueId = EwolObject.valUID++;
		}
		LOGGER.trace("new Object: [{}]", this.uniqueId);
		final EwolContext context = Ewol.getContext();
		if (context == null) {
			throw new IllegalStateException("No ewol context to create a " + getClass().getSimpleName()
					+ ": create the widgets in EwolApplication.onCreate(...) or later, once Ewol.run(...) is running"
					+ " (not in main() nor in a static field); a test calls HeadlessUi.start() first");
		}
		context.getObjectManager().add(this);
	}

	/**
	 * Auto-destroy the object
	 */
	protected void onDispose() {
		LOGGER.trace("Destroy object: [{}] type: {}", getUid(), this.getClass().getCanonicalName());
		if (this.parent != null) {
			final EwolObject parent = this.parent.get();
			// TODO : set a signal to do this ...
			if (parent != null) {
				LOGGER.trace("Destroy object: Call parrent");
				parent.requestDestroyFromChild(this);
			}
		}
		//if no parent ==> noting to do ...
		this.destroy = true;

	}

	/**
	 * Destroy the current object
	 */
	public void dispose() {
		onDispose();
	}

	/**
	 * get the UniqueId of the Object
	 * @return the requested ID
	 */
	public int getUid() {
		return this.uniqueId;
	}

	public String getId() {
		return this.name;
	}

	/**
	 * Retrive an object with his name (in the global list)
	 * @param name Name of the object
	 * @return the requested object or null
	 */
	public EwolObject findById(final String objectName) {
		LOGGER.trace("check if name: {} ?= {}", objectName, this.name);
		if (objectName.equals(this.name)) {
			return this;
		}
		return null;
	}

	/**
	 * Check if the current objetc his destroy (in removing)
	 * @return true The object is removed
	 * @return false The object is not removed
	 */
	public boolean isDisposed() {
		return this.destroy;
	}

	/**
	 * The object this one is in (for a widget: its container), null for a root or once it left its parent.
	 * @return the parent, or null
	 */
	protected final EwolObject getParentObject() {
		return this.parent == null ? null : this.parent.get();
	}

	/**
	 * Remove the current parenting.
	 */
	protected void removeParent() {
		this.parent = null;
	}

	/**
	 * Called by a whild that want to remove pointer of itself from the current list of his parrent
	 * @param child Object of the child that want to remove itself
	 */
	protected void requestDestroyFromChild(final EwolObject child) {
		// The child is marked destroyed all the same; only its parent keeps a reference on it.
		LOGGER.error("[{}] {} cannot remove its destroyed child [{}] {}: it must implement requestDestroyFromChild(...)",
				getUid(), getClass().getCanonicalName(), child.getUid(), child.getClass().getCanonicalName());
	}

	public void setId(final String name) {
		this.name = name;
	}

	/**
	 * Set the Object has new parrent.
	 * @param newParent Object that requesting the parenting
	 */
	protected void setParent(final EwolObject newParent) {
		// TODO : Implement change of parent ...
		this.parent = new WeakReference<>(newParent);
	}

}
