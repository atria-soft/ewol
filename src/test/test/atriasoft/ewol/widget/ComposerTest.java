package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.dataformat.xml.XmlMapper;
import org.atriasoft.ewol.internal.EwolJacksonModule;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Composer;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.Widget;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

class ComposerTest {

	private static final XmlMapper XML_MAPPER = XmlMapper.builder()
			.addModule(new EwolJacksonModule())
			.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
			.build();

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@Test
	void testDeserializeWidgetAsSizer() throws Exception {
		// When deserializing Widget.class, the root element name identifies the type
		final String xml = """
			<Sizer mode="VERTICAL">
				<Label>Hello</Label>
			</Sizer>
			""";
		final Widget widget = XML_MAPPER.readValue(xml, Widget.class);
		assertNotNull(widget, "Widget should not be null");
		assertInstanceOf(LinearLayout.class, widget, "Widget should be a LinearLayout");
	}

	@Test
	void testComposerWithSizerChild() {
		final String xml = """
			<Composer>
				<Sizer mode="VERTICAL" grow="1">
					<Label>Hello</Label>
				</Sizer>
			</Composer>
			""";
		final Widget result = Composer.composerGenerateString(xml);
		assertNotNull(result, "Result should not be null");
		// The <Composer> wrapper is stripped, so the result is the LinearLayout directly
		assertInstanceOf(LinearLayout.class, result, "Result should be a LinearLayout");
	}

	@Test
	void testComposerWithoutWrapper() {
		final String xml = """
			<Sizer mode="HORIZONTAL">
				<Label>Test</Label>
				<Spacer/>
			</Sizer>
			""";
		final Widget result = Composer.composerGenerateString(xml);
		assertNotNull(result, "Result should not be null");
		assertInstanceOf(LinearLayout.class, result, "Result should be a LinearLayout");
	}

	@Test
	void testSizerWithChildren() throws Exception {
		// Test that LinearLayout children are deserialized correctly
		final String xml = """
			<Sizer mode="VERTICAL">
				<Label>First</Label>
				<Spacer/>
			</Sizer>
			""";
		final Widget result = XML_MAPPER.readValue(xml, Widget.class);
		assertNotNull(result, "Result should not be null");
		assertInstanceOf(LinearLayout.class, result, "Result should be a LinearLayout");
		final LinearLayout sizer = (LinearLayout) result;
		assertFalse(sizer.getSubWidgets().isEmpty(), "LinearLayout should have children");
		assertEquals(2, sizer.getSubWidgets().size(), "LinearLayout should have 2 children");
	}

	@Test
	void testBoxWithLabelChild() throws Exception {
		// Test that Box (extends SingleContainer) correctly deserializes its child widget
		final String xml = """
			<Box>
				<Label>Hello</Label>
			</Box>
			""";
		final Widget result = XML_MAPPER.readValue(xml, Widget.class);
		assertNotNull(result, "Result should not be null");
		assertInstanceOf(Box.class, result, "Result should be a Box");
		final Box box = (Box) result;
		assertNotNull(box.getSubWidget(), "Box should have a sub widget");
		assertInstanceOf(Label.class, box.getSubWidget(), "Sub widget should be a Label");
	}

	@Test
	void testToolMapHeightLikeXml() {
		// Mirror the structure of ToolMapHeight.xml
		final String xml = """
			<Composer>
				<Sizer mode="VERTICAL" grow="1">
					<Label name="[555]file-chooser:title-label" align="center">Change height</Label>
					<Sizer mode="HORIZONTAL">
						<Image src="THEME:/icon/edit.svg?lib=ewol" image-size="48,48"/>
						<Spacer min-width="8"/>
						<Slider name="[555]HeighMap:slider-width"
								grow="1"
								minimum="0.1"
								maximum="40" />
					</Sizer>
				</Sizer>
			</Composer>
			""";
		final Widget result = Composer.composerGenerateString(xml);
		assertNotNull(result, "Result should not be null");
		assertInstanceOf(LinearLayout.class, result, "Result should be a LinearLayout");
		// Check we can find named sub-objects
		assertNotNull(result.getSubObjectNamed("[555]HeighMap:slider-width"),
				"Should find the slider by name");
		// the layout attributes: grow, stretch, align, sizes in logical pixels
		assertEquals(1.0f, result.getGrow());
		assertEquals(1.0f, ((Widget) result.getSubObjectNamed("[555]HeighMap:slider-width")).getGrow());
		assertEquals(Alignment.CENTER, ((Widget) result.getSubObjectNamed("[555]file-chooser:title-label")).getAlign());
	}

	@Test
	void testSizerWithMultipleChildrenViaComposer() {
		// Test LinearLayout with multiple children loaded through composerGenerateString
		final String xml = """
			<Composer>
				<Sizer mode="HORIZONTAL">
					<Label>First</Label>
					<Spacer/>
					<Label>Last</Label>
				</Sizer>
			</Composer>
			""";
		final Widget result = Composer.composerGenerateString(xml);
		assertNotNull(result, "Result should not be null");
		assertInstanceOf(LinearLayout.class, result, "Result should be a LinearLayout");
		final LinearLayout sizer = (LinearLayout) result;
		assertEquals(3, sizer.getSubWidgets().size(), "LinearLayout should have 3 children");
	}
}
