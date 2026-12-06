package bench.runner;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;

import org.junit.platform.engine.TestExecutionResult;
import org.junit.platform.engine.discovery.DiscoverySelectors;
import org.junit.platform.launcher.Launcher;
import org.junit.platform.launcher.LauncherDiscoveryRequest;
import org.junit.platform.launcher.TestExecutionListener;
import org.junit.platform.launcher.TestIdentifier;
import org.junit.platform.launcher.core.LauncherDiscoveryRequestBuilder;
import org.junit.platform.launcher.core.LauncherFactory;

/**
 * Runs the JUnit tests of the classes named on the command line and prints a short result: one line per failed test
 * (its message, the first frame of the agent's code), then PASS or FAIL. The exit code is 0 when every test passed.
 * With {@code --expect-fail} the exit code is 0 when at least one test failed (a test must catch a mutant).
 */
public final class BenchRunner {
	private BenchRunner() {
	}

	public static void main(final String[] args) {
		boolean expectFail = false;
		final List<String> classes = new ArrayList<>();
		for (final String arg : args) {
			if (arg.equals("--expect-fail")) {
				expectFail = true;
			} else {
				classes.add(arg);
			}
		}
		final LauncherDiscoveryRequestBuilder builder = LauncherDiscoveryRequestBuilder.request();
		for (final String name : classes) {
			builder.selectors(DiscoverySelectors.selectClass(name));
		}
		final LauncherDiscoveryRequest request = builder.build();
		final Launcher launcher = LauncherFactory.create();
		final PrintStream out = System.out;
		final int[] counts = new int[3]; // run, failed, skipped
		final List<String> failures = new ArrayList<>();
		launcher.execute(request, new TestExecutionListener() {
			@Override
			public void executionFinished(final TestIdentifier id, final TestExecutionResult result) {
				if (id.isTest()) {
					counts[0]++;
				}
				if (result.getStatus() == TestExecutionResult.Status.SUCCESSFUL) {
					return;
				}
				if (id.isTest()) {
					counts[1]++;
				}
				final Throwable error = result.getThrowable().orElse(null);
				failures.add(describe(id, error));
			}

			@Override
			public void executionSkipped(final TestIdentifier id, final String reason) {
				counts[2]++;
			}
		});
		for (final String failure : failures) {
			out.println(failure);
		}
		final boolean passed = failures.isEmpty() && counts[0] > 0;
		if (counts[0] == 0 && failures.isEmpty()) {
			out.println("no test found in " + classes);
		}
		if (expectFail) {
			out.println(passed ? "the tests PASSED but they had to fail" : "the tests failed, as expected (" + counts[1] + " of " + counts[0] + ")");
		} else {
			out.println((passed ? "tests passed: " : "tests failed: ") + (counts[0] - counts[1]) + " passed, " + counts[1] + " failed, of " + counts[0]);
		}
		System.exit(passed != expectFail ? 0 : 1);
	}

	private static String describe(final TestIdentifier id, final Throwable error) {
		final StringBuilder out = new StringBuilder("  FAILED ").append(id.getDisplayName());
		if (error == null) {
			return out.toString();
		}
		String message = String.valueOf(error.getMessage());
		if (!(error instanceof AssertionError)) {
			message = error.getClass().getName() + ": " + message;
		}
		message = message.replace("\r", "");
		final String[] lines = message.split("\n");
		out.append(": ").append(lines[0]);
		for (int iii = 1; iii < Math.min(lines.length, 4); iii++) {
			out.append("\n      ").append(lines[iii].strip());
		}
		for (final StackTraceElement frame : error.getStackTrace()) {
			if (frame.getClassName().startsWith("bench.") && !frame.getClassName().startsWith("bench.acceptance.")
					&& !frame.getClassName().startsWith("bench.runner.")) {
				out.append("\n      at ").append(frame.getClassName()).append('.').append(frame.getMethodName()).append(" (")
						.append(frame.getFileName()).append(':').append(frame.getLineNumber()).append(')');
				break;
			}
		}
		return out.toString();
	}
}
