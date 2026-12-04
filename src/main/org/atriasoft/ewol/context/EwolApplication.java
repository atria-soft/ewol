package org.atriasoft.ewol.context;

/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */

/**
 * An application of ewol: {@link #onCreate} builds the interface ({@code context.show(window)}); the other callbacks
 * have an empty default (override the ones you need). An application with nothing but {@code onCreate} is
 * {@code Ewol.run(args, app -> app.show(...))}.
 */
@FunctionalInterface
public interface EwolApplication {
	/**
	 * The application is created, on the UI thread: build the interface and show it ({@code context.show(window)}).
	 * @param context Current ewol context.
	 */
	void onCreate(EwolContext context);
	
	/**
	 * The application is removed (nothing by default).
	 * @param context Current ewol context.
	 */
	default void onDestroy(final EwolContext context) {}
	
	/**
	 * The user request application removing.
	 * @param context Current ewol context.
	 */
	default void onKillDemand(final EwolContext context) {
		context.exit(0);
	}
	
	/**
	 * The application is Hide / not visible.
	 * @param context Current ewol context.
	 */
	default void onPause(final EwolContext context) {}
	
	/**
	 * The application is resumed (now visible).
	 * @param context Current ewol context.
	 */
	default void onResume(final EwolContext context) {}
	
	/**
	 * The application is started.
	 * @param context Current ewol context.
	 */
	default void onStart(final EwolContext context) {}
	
	/**
	 * The application is stopped.
	 * @param context Current ewol context.
	 */
	default void onStop(final EwolContext context) {}
}