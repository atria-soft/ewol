package org.atriasoft.ewol.widget;

/** Where a {@link Timer} is. */
public enum TimerState {
	/** Not started, or reset: it shows the whole duration (a countdown) or zero (a stopwatch). */
	IDLE,
	/** Time passes. */
	RUNNING,
	/** Stopped by {@link Timer#pause()}: {@link Timer#resume()} goes on from there. */
	PAUSED,
	/** A countdown that reached zero: {@link Timer#start()} or {@link Timer#reset()} begins again. */
	ENDED
}
