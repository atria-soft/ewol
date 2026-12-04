package sample;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.atriasoft.ewol.widget.Widget;

/** Code that is not a widget's, with the names of the old API: the tool leaves it alone. */
public class Negatives {
	/** A class that is not a widget and has the old names. */
	public static class Resource {
		public void destroy() {
		}

		public boolean isDestroyed() {
			return false;
		}

		public void markToRedraw() {
		}

		public int subWidgetAdd(final Widget widget) {
			return 0;
		}

		public void clear() {
		}
	}

	public static void collections(final List<Widget> list, final Map<String, Widget> map, final Widget widget, final Resource resource) {
		list.remove(widget);
		list.clear();
		map.remove("a");
		map.clear();
		new ArrayList<Widget>().remove(0);
		new HashMap<String, Widget>().clear();
		resource.destroy();
		resource.isDestroyed();
		resource.markToRedraw();
		resource.subWidgetAdd(widget);
		resource.clear();
	}
}
