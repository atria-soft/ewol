package t;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.context.EwolApplication;
import org.atriasoft.ewol.context.EwolContext;

/** Ewol.run(application, args) takes the arguments first now: swapped, or UNDECIDED for an anonymous class. */
public class Starter implements EwolApplication {
	public static int start(final String[] args) {
		return Ewol.run(args, new Starter());
	}

	public static int startAnonymous(final String[] args) {
		return Ewol.run(new EwolApplication() {
			@Override
			public void onCreate(final EwolContext context) {}

			@Override
			public void onDestroy(final EwolContext context) {}

			@Override
			public void onPause(final EwolContext context) {}

			@Override
			public void onResume(final EwolContext context) {}

			@Override
			public void onStart(final EwolContext context) {}

			@Override
			public void onStop(final EwolContext context) {}
		}, args);
	}

	@Override
	public void onCreate(final EwolContext context) {}

	@Override
	public void onDestroy(final EwolContext context) {}

	@Override
	public void onPause(final EwolContext context) {}

	@Override
	public void onResume(final EwolContext context) {}

	@Override
	public void onStart(final EwolContext context) {}

	@Override
	public void onStop(final EwolContext context) {}
}
