package sample.atriasoft.ewol.ComplexWindow1;

import org.atriasoft.etk.Uri;
import org.atriasoft.ewol.Ewol;

public class ComplexWindow1Main {
	public static void main(final String[] args) {
		Ewol.init();
		//Uri.addLibrary("ne", MainCollisionTest.class, "testDataLoxelEngine/");
		Uri.setApplication(ComplexWindow1Main.class);
		Ewol.run(args, new Appl());
	}
	
	private ComplexWindow1Main() {}
}
