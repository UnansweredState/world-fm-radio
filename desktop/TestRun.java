import org.luaj.vm2.*;
import org.luaj.vm2.lib.jse.*;
public class TestRun {
    public static void main(String[] a) throws Exception {
        Globals g = JsePlatform.standardGlobals();
        g.get("dofile").call(LuaValue.valueOf(a[0]));
    }
}
