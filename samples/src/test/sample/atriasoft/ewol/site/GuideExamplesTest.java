package sample.atriasoft.ewol.site;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

import sample.atriasoft.ewol.site.GuideExamples.GuideExample;

/** The examples of the showcase site: read from the guide of the repository (the samples module sits in it). */
class GuideExamplesTest {
	private static final Path REPO = Path.of("..");

	@Test
	void everyMarkerOfTheGuideGivesAnExample() throws IOException {
		final String guide = Files.readString(REPO.resolve("doc").resolve("GUIDE.md"));
		final long markers = guide.lines().filter(line -> line.startsWith("<!-- example: ")).count();
		final List<GuideExample> examples = GuideExamples.read(REPO);
		assertEquals(markers, examples.size());
		for (final GuideExample example : examples) {
			assertFalse(example.code().isBlank(), example.file());
			assertFalse(example.anchor().isEmpty(), example.file());
			assertFalse(example.sectionId().isEmpty(), example.file());
		}
	}

	@Test
	void theTitleIsTheNearestHeadingAndTheAnchorIsGitHubs() throws IOException {
		final List<GuideExample> examples = GuideExamples.read(REPO);
		final GuideExample hello = examples.get(0);
		assertEquals("Hello.java", hello.file());
		assertEquals("1. Start", hello.title());
		assertEquals("1-start", hello.anchor());
		boolean subsection = false;
		for (final GuideExample example : examples) {
			if (example.file().equals("CodeBlocks.java")) {
				assertEquals("Source code: CodeBlock", example.title());
				assertEquals("source-code-codeblock", example.anchor());
				assertTrue(example.section().startsWith("5. "), example.section());
				subsection = true;
			}
		}
		assertTrue(subsection, "CodeBlocks.java is an example of the guide");
	}
}
