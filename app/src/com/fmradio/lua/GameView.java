package com.fmradio.lua;

import android.content.Context;
import android.graphics.Canvas;
import android.util.Log;
import android.view.Choreographer;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityManager;
import android.view.accessibility.AccessibilityNodeProvider;

import org.luaj.vm2.Globals;
import org.luaj.vm2.LuaError;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.lib.jse.JsePlatform;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

public class GameView extends View implements Choreographer.FrameCallback {
    private static final String TAG = "FMRadioLua";

    private Globals g;
    private Api api;
    private A11y a11y;
    private boolean loop = false;
    private long lastNs = 0;
    private String fatal = null;

    public GameView(Context c) {
        super(c);
        setKeepScreenOn(true);
        setFocusable(true);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        a11y = new A11y(this, this);
        setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public AccessibilityNodeProvider getAccessibilityNodeProvider(View v) {
                return a11y;
            }
        });
        api = new Api(c, this);
        bootLua();
    }

    private String readAsset(String name) throws Exception {
        InputStream in = getContext().getAssets().open(name);
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
        in.close();
        return new String(bo.toByteArray(), "UTF-8");
    }

    private void bootLua() {
        try {
            g = JsePlatform.standardGlobals();
            String src = readAsset("game.lua");
            LuaValue chunk = g.load(src, "game");
            chunk.call(org.luaj.vm2.lib.jse.CoerceJavaToLua.coerce(api));
            fatal = null;
        } catch (Throwable t) {
            fatal = "启动失败：" + t.getMessage();
            Log.e(TAG, "boot", t);
        }
    }

    /** 取出 Lua 全局函数，供无障碍层调用 */
    public LuaValue luaFunc(String name) {
        if (g == null) return LuaValue.NIL;
        return g.get(name);
    }

    /** 无障碍双击：交给 Lua 执行 */
    public void luaScroll(String nodeId, int dir) {
        LuaValue f = luaFunc("a11yScroll");
        if (f.isnil()) return;
        try {
            f.invoke(new LuaValue[]{ LuaValue.valueOf(nodeId), LuaValue.valueOf(dir) });
        } catch (LuaError e) {
            Log.e(TAG, "luaScroll: " + e.getMessage());
        }
    }

    public void luaClick(String nodeId) {
        LuaValue f = luaFunc("a11yClick");
        if (f.isnil()) return;
        try {
            f.call(LuaValue.valueOf(nodeId));
        } catch (LuaError e) {
            Log.e(TAG, "luaClick " + nodeId + ": " + e.getMessage());
        }
    }

    /** 系统朗读是否开启（TalkBack / 屏幕朗读） */
    public boolean touchExploration() {
        try {
            AccessibilityManager am = (AccessibilityManager) getContext().getSystemService(Context.ACCESSIBILITY_SERVICE);
            return am != null && am.isEnabled() && am.isTouchExplorationEnabled();
        } catch (Throwable t) {
            return false;
        }
    }

    /** 把一句话交给系统的屏幕朗读去读 */
    public void announce(String text) {
        if (text == null || text.length() == 0) return;
        try {
            announceForAccessibility(text);
        } catch (Throwable ignored) {
        }
    }

    public void refreshA11y() {
        if (a11y != null) a11y.sendContentChanged();
    }

    private void safeCall(String fn, LuaValue... args) {
        if (g == null) return;
        LuaValue f = g.get(fn);
        if (f.isnil()) return;
        try {
            f.invoke(args);
        } catch (LuaError e) {
            Log.e(TAG, "lua error in " + fn + ": " + e.getMessage());
            fatal = e.getMessage();
            loop = false;
        }
    }

    public void resume() {
        if (g == null) return;
        safeCall("onResume");
        if (!loop) {
            loop = true;
            lastNs = 0;
            Choreographer.getInstance().postFrameCallback(this);
        }
    }

    public void pause() {
        if (g == null) return;
        safeCall("onPause");
        loop = false;
        try { Choreographer.getInstance().removeFrameCallback(this); } catch (Throwable ignored) { }
    }

    public void dispose() {
        loop = false;
        api.shutdown();
        g = null;
    }

    public boolean onBack() {
        if (g == null) return false;
        LuaValue f = g.get("onBack");
        if (f.isnil()) return false;
        try {
            return f.call().toboolean();
        } catch (LuaError e) {
            Log.e(TAG, "back", e);
            return false;
        }
    }

    @Override
    public void doFrame(long ns) {
        if (!loop) return;
        float dt = lastNs == 0 ? 0.016f : (ns - lastNs) / 1e9f;
        lastNs = ns;
        if (dt > 0.1f) dt = 0.1f;
        api.frameBegin();
        safeCall("onFrame", LuaValue.valueOf(dt));
        api.frameEnd();
        if (a11y != null) {
            LuaValue scr = luaFunc("SCR").isnil() ? LuaValue.NIL : g.get("SCR").call();
            String sig = scr.isnil() ? "" : scr.tojstring();
            a11y.sync(sig + "#" + touchExploration());
        }
        invalidate();
        if (loop) Choreographer.getInstance().postFrameCallback(this);
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        if (g == null) {
            c.drawColor(0xFF101010);
            return;
        }
        api.bindCanvas(c);
        if (fatal != null) {
            android.graphics.Paint p = new android.graphics.Paint();
            p.setColor(0xFFFF5555);
            p.setTextSize(28f);
            c.drawColor(0xFF101010);
            c.drawText(fatal, 24f, 80f, p);
            api.unbindCanvas();
            return;
        }
        safeCall("onDraw");
        api.unbindCanvas();
        if (fatal != null) {
            android.graphics.Paint p = new android.graphics.Paint();
            p.setColor(0xFFFF5555);
            p.setTextSize(26f);
            c.drawColor(0xFF101010);
            c.drawText(fatal, 24f, 80f, p);
        }
    }

    private String phaseOf(int action) {
        switch (action & MotionEvent.ACTION_MASK) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN:
                return "down";
            case MotionEvent.ACTION_MOVE:
                return "move";
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
                return "up";
            case MotionEvent.ACTION_CANCEL:
                return "cancel";
            default:
                return "move";
        }
    }

    @Override
    public boolean dispatchHoverEvent(MotionEvent e) {
        if (a11y != null && a11y.dispatchHoverEvent(e)) return true;
        return super.dispatchHoverEvent(e);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (g == null) return true;
        String ph = phaseOf(e.getAction());
        int n = e.getPointerCount();
        int x = (int) e.getX();
        int y = (int) e.getY();
        // 用第一个手指作为主手指；抬起时用 changed 手指的位置
        if ((e.getAction() & MotionEvent.ACTION_MASK) == MotionEvent.ACTION_POINTER_UP) {
            int idx = e.getActionIndex();
            x = (int) e.getX(idx);
            y = (int) e.getY(idx);
        }
        api.frameBegin();
        safeCall("onTouch", LuaValue.valueOf(ph), LuaValue.valueOf(x), LuaValue.valueOf(y),
                LuaValue.valueOf(n), LuaValue.valueOf(System.currentTimeMillis()));
        api.frameEnd();
        return true;
    }
}
