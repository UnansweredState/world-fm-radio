import org.luaj.vm2.*;
import org.luaj.vm2.lib.jse.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import javax.imageio.ImageIO;
import java.io.File;

public class Shot {
    static Globals g;
    static ApiDesktop api;
    static void draw() {
        g.get("onFrame").call(LuaValue.valueOf(0.016));
        g.get("onDraw").call();
    }
    static void click(String id) { draw(); g.get("a11yClick").call(LuaValue.valueOf(id)); }
    static void shot(String dir, String name) throws Exception {
        draw();
        ImageIO.write(api.image(), "png", new File(dir + "/" + name + ".png"));
        System.out.println("shot " + name);
    }
    public static void main(String[] a) throws Exception {
        api = new ApiDesktop(1080, 2340, 3.0);
        g = JsePlatform.standardGlobals();
        g.load(new String(Files.readAllBytes(Paths.get(a[0])), StandardCharsets.UTF_8), "main").call(CoerceJavaToLua.coerce(api));
        Files.createDirectories(Paths.get(a[1]));
        // 首次启动：暂停
        shot(a[1], "f1_main_paused");
        // 播放 → 连接完成
        click("play");
        api.radioStateVal = "playing";
        shot(a[1], "f2_main_playing");
        // 下一个电台（连接中）
        click("next");
        api.radioStateVal = "preparing";
        shot(a[1], "f3_main_connecting");
        // 收藏 + 输入频率面板
        click("fav");
        click("enter");
        shot(a[1], "f4_keypad_empty");
        for (String k : new String[]{"1","0","3",".","5"}) { g.get("a11yClick").call(LuaValue.valueOf("key_" + k)); draw(); }
        shot(a[1], "f5_keypad_typed");
        g.get("a11yClick").call(LuaValue.valueOf("kp_tune"));
        api.radioStateVal = "playing";
        shot(a[1], "f6_main_after_tune");
        g.get("a11yClick").call(LuaValue.valueOf("fav"));
        shot(a[1], "f7_main_two_favs");
        g.get("a11yClick").call(LuaValue.valueOf("enter"));
        draw();
        for (String k : new String[]{"1","0","8",".","9"}) { g.get("a11yClick").call(LuaValue.valueOf("key_" + k)); draw(); }
        g.get("a11yClick").call(LuaValue.valueOf("kp_tune"));
        shot(a[1], "f8_keypad_error");
        g.get("a11yClick").call(LuaValue.valueOf("kp_cancel"));
        g.get("a11yClick").call(LuaValue.valueOf("editfav"));
        shot(a[1], "f9_main_edit_fav");
    }
}
