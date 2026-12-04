package org.atriasoft.ewol.object;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import org.atriasoft.ewol.context.EwolContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */

public class ObjectManager {
	private static final Logger LOGGER = LoggerFactory.getLogger(ObjectManager.class);
	private EwolContext context = null;

	private final List<WeakReference<EwolObject>> eObjectList = new ArrayList<>(); // all widget allocated  == > all time increment ... never removed ...

	private final List<EwolObject> workerList = new ArrayList<>();

	public ObjectManager(final EwolContext context) {
		this.context = context;
		LOGGER.debug(" == > init Object-Manager");
	}

	/**
	 * Internal API that used only with Object toi reference itself in the manager.
	 * @note The manager remove the object when the refecence Low down 1 (last keeper)
	 * @param object Reference shared pointer on the object
	 */
	public synchronized void add(final EwolObject object) {
		if (object == null) {
			LOGGER.error("try to add an inexistant Object in manager");
		}
		this.eObjectList.add(new WeakReference<>(object));
	}

	/**
	 * clean the weak pointer list (remove weakptr that is remoed)
	 */
	public synchronized void cleanInternalRemoved() {
		final int nbObject = this.eObjectList.size();
		//LOGGER.trace("Clean Object List (if needed) : " + this.eObjectList.size() + " elements");
		final Iterator<WeakReference<EwolObject>> iterator = this.eObjectList.iterator();
		while (iterator.hasNext()) {
			final WeakReference<EwolObject> elem = iterator.next();
			if (elem.get() == null) {
				iterator.remove();
			}
		}
		if (this.eObjectList.size() != nbObject) {
			LOGGER.trace(" remove {} deprecated objects", (nbObject - this.eObjectList.size()));
		}
	}

	/**
	 * Display all object Open.
	 */
	public synchronized void displayListObject() {
		LOGGER.info("List loaded object : ");
		for (final WeakReference<EwolObject> it : this.eObjectList) {
			final EwolObject element = it.get();
			if (element != null) {
				LOGGER.info("  [{}] name='{}' type={}", element.getId(), element.getName(), element.getClass().getCanonicalName());
			}
		}
	}

	/**
	 * Retrive an Object with his name
	 * @param name Name of the Object
	 * @return Pointer on the finded Object.
	 */
	public synchronized EwolObject get(final String name) {
		if (name.isEmpty()) {
			return null;
		}
		for (final WeakReference<EwolObject> it : this.eObjectList) {
			final EwolObject element = it.get();
			if (element != null && element.getName().contentEquals(name)) {
				return element;
			}
		}
		return null;
	}

	/**
	 * Get the number of loaded object in the system
	 * @return number of Object
	 */
	public synchronized int getNumberObject() {
		return this.eObjectList.size();
	}

	/**
	 * retrive an object with his name
	 * @param name Name of the object
	 * @return the requested object or null
	 */
	public synchronized EwolObject getObjectNamed(final String name) {
		return get(name);
	}

	/**
	 * remove all resources (un-init) out of the destructor (due to the system implementation)
	 */
	public synchronized void unInit() {
		LOGGER.debug(" == > Un-Init Object-Manager");
		if (this.workerList.size() > 0) {
			LOGGER.debug(" == > Remove all workers");
			this.workerList.clear();
		}
		// The objects have no destruction step: the garbage collector frees them once nothing references them
		// (their OpenGL resources with them). The ones left are still referenced (the application keeps its
		// windows) or not collected yet; it is not a leak.
		int living = 0;
		for (final WeakReference<EwolObject> it : this.eObjectList) {
			if (it.get() != null) {
				living++;
			}
		}
		if (living != 0) {
			LOGGER.info("{} objects not collected yet at the end (still referenced, or no garbage collection since)",
					living);
		}
		this.eObjectList.clear();
	}

	/**
	 * Add a worker on the system list.
	 * @param worker Worker to add in the list.
	 */
	public synchronized void workerAdd(final EwolObject worker) {
		this.workerList.add(worker);
	}

	/**
	 * Remove a worker on the system list.
	 * @param worker Worker to add in the list.
	 */
	public synchronized void workerRemove(final EwolObject worker) {
		final Iterator<EwolObject> iterator = this.workerList.iterator();
		while (iterator.hasNext()) {
			final EwolObject elem = iterator.next();
			if (elem == worker) {
				iterator.remove();
			}
		}
	}

}
