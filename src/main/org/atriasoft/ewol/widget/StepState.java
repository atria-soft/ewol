package org.atriasoft.ewol.widget;

/**
 * The state of a step of a {@link Stepper}. Unless the application gives one with
 * {@link Stepper#setStepState(int, StepState)}, the steps before the current one are {@link #DONE}, the current one is
 * {@link #CURRENT} and the steps after it are {@link #UPCOMING}.
 */
public enum StepState {
	/** The step is over: a check mark in its circle; the user can go back to it. */
	DONE,
	/** The step the user is in. */
	CURRENT,
	/** A step to come. */
	UPCOMING,
	/** The step failed (a form that does not validate): an alert in its circle; the user can go back to it. */
	ERROR,
	/** The step cannot be reached: no click, no focus. */
	DISABLED
}
