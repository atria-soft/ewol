package test.atriasoft.ewol.widget;

import org.atriasoft.ewol.widget.DrawsThroughFacade;
import org.atriasoft.ewol.widget.Widget;

/**
 * A widget that says it draws through the facade, as the 3D views of ege, of dementia and of the editors do (see {@code FacadeHandOffTest}).
 */
@SuppressWarnings("deprecation")
public class ForeignDrawWidget extends Widget implements DrawsThroughFacade {
	@Override
	protected void onDraw() {
		// nothing to draw
	}
}
