package test.atriasoft.ewol.widget;

import org.atriasoft.ewol.widget.Widget;

/**
 * A widget whose {@code onDraw} is not ewol's, as the 3D views of ege, of dementia and of the editors, which still draw through the facade
 * (see {@code FacadeHandOffTest}).
 */
public class ForeignDrawWidget extends Widget {
	@Override
	protected void onDraw() {
		// nothing to draw
	}
}
