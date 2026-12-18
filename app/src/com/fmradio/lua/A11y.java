package com.fmradio.lua;

import android.content.Context;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeProvider;

import org.luaj.vm2.LuaValue;

import java.util.ArrayList;
import java.util.List;

/**
 * 真正的系统屏幕朗读支持：把 Lua 里的每个可操作元素注册成无障碍虚拟节点，
 * TalkBack / 屏幕朗读 可以直接探索、朗读、双击激活，手势全部归系统。
 */
public class A11y extends AccessibilityNodeProvider {
    private final GameView game;
    private final View host;
    private int focusedId = View.NO_ID;
    private int hoveredId = View.NO_ID;
    private String lastSignature = "";

    private static class Node {
        String id = "";
        String label = "";
        String role = "button";
        int x, y, w, h;
        boolean checked, checkable, clickable;
    }

    public A11y(GameView game, View host) {
        this.game = game;
        this.host = host;
    }

    private List<Node> build() {
        List<Node> out = new ArrayList<>();
        LuaValue fn = game.luaFunc("a11yNodes");
        if (fn == null || fn.isnil()) return out;
        LuaValue t;
        try {
            t = fn.call();
        } catch (Throwable e) {
            return out;
        }
        if (t == null || t.isnil()) return out;
        int n = t.length();
        for (int i = 1; i <= n; i++) {
            LuaValue e = t.get(i);
            if (e.isnil() || !e.istable()) continue;
            Node nd = new Node();
            nd.id = e.get("id").optjstring("");
            nd.label = e.get("label").optjstring("");
            nd.role = e.get("role").optjstring("button");
            nd.x = e.get("x").toint();
            nd.y = e.get("y").toint();
            nd.w = e.get("w").toint();
            nd.h = e.get("h").toint();
            nd.checked = e.get("checked").optboolean(false);
            nd.checkable = "check".equals(nd.role) || e.get("checkable").optboolean(false);
            nd.clickable = !"status".equals(nd.role);
            if (nd.label.length() == 0) nd.label = nd.id;
            out.add(nd);
        }
        return out;
    }

    private void toScreen(Node nd, Rect r) {
        int[] loc = new int[2];
        host.getLocationOnScreen(loc);
        r.set(loc[0] + nd.x, loc[1] + nd.y, loc[0] + nd.x + nd.w, loc[1] + nd.y + nd.h);
    }

    @Override
    public AccessibilityNodeInfo createAccessibilityNodeInfo(int id) {
        if (id == View.NO_ID || id == -1) {
            AccessibilityNodeInfo info = AccessibilityNodeInfo.obtain(host);
            host.onInitializeAccessibilityNodeInfo(info);
            info.setClassName("android.view.View");
            info.setPackageName(host.getContext().getPackageName());
            info.setContentDescription("World FM");
            Rect b = new Rect();
            host.getGlobalVisibleRect(b);
            info.setBoundsInScreen(b);
            info.setVisibleToUser(true);
            host.getLocationOnScreen(new int[2]);
            List<Node> list = build();
            for (int i = 0; i < list.size(); i++) info.addChild(host, i + 1);
            return info;
        }
        List<Node> list = build();
        int idx = id - 1;
        if (idx < 0 || idx >= list.size()) return null;
        Node nd = list.get(idx);
        AccessibilityNodeInfo info = AccessibilityNodeInfo.obtain(host, id);
        info.setPackageName(host.getContext().getPackageName());
        info.setClassName(classNameOf(nd.role));
        info.setText(nd.label);
        info.setContentDescription(nd.label);
        Rect r = new Rect();
        toScreen(nd, r);
        info.setBoundsInScreen(r);
        info.setVisibleToUser(true);
        info.setEnabled(true);
        info.setFocusable(true);
        info.setParent(host);
        info.setCheckable(nd.checkable);
        info.setChecked(nd.checked);
        if (nd.clickable) {
            info.setClickable(true);
            info.addAction(AccessibilityNodeInfo.ACTION_CLICK);
        }
        if ("slider".equals(nd.role)) {
            info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
            info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
            info.setScrollable(true);
        }
        if (focusedId == id) info.setAccessibilityFocused(true);
        return info;
    }

    private static String classNameOf(String role) {
        if ("check".equals(role)) return "android.widget.CheckBox";
        if ("slider".equals(role)) return "android.widget.SeekBar";
        if ("status".equals(role)) return "android.widget.TextView";
        return "android.widget.Button";
    }

    @Override
    public boolean performAction(int id, int action, Bundle args) {
        List<Node> list = build();
        int idx = id - 1;
        if (idx < 0 || idx >= list.size()) return false;
        Node nd = list.get(idx);
        if (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) {
            game.luaScroll(nd.id, 1);
            sendContentChanged();
            return true;
        }
        if (action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) {
            game.luaScroll(nd.id, -1);
            sendContentChanged();
            return true;
        }
        if (action == AccessibilityNodeInfo.ACTION_CLICK) {
            game.luaClick(nd.id);
            sendContentChanged();
            return true;
        }
        if (action == AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS) {
            focusedId = id;
            sendEvent(AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED, id, nd.label);
            return true;
        }
        if (action == AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS) {
            if (focusedId == id) focusedId = View.NO_ID;
            sendEvent(AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED, id, nd.label);
            return true;
        }
        return false;
    }

    @Override
    public AccessibilityNodeInfo findFocus(int focus) {
        if (focus == AccessibilityNodeInfo.FOCUS_ACCESSIBILITY && focusedId != View.NO_ID) {
            return createAccessibilityNodeInfo(focusedId);
        }
        return null;
    }

    private void sendEvent(int type, int id, String text) {
        try {
            AccessibilityEvent e = AccessibilityEvent.obtain(type);
            e.setSource(host, id);
            e.setClassName(classNameOf("button"));
            e.setPackageName(host.getContext().getPackageName());
            e.setEnabled(true);
            e.getText().add(text);
            if (host.getParent() != null) host.getParent().requestSendAccessibilityEvent(host, e);
            else host.sendAccessibilityEventUnchecked(e);
        } catch (Throwable ignored) {
        }
    }

    private boolean explorationOn() {
        try {
            AccessibilityManager am = (AccessibilityManager) host.getContext().getSystemService(Context.ACCESSIBILITY_SERVICE);
            return am != null && am.isEnabled() && am.isTouchExplorationEnabled();
        } catch (Throwable t) {
            return false;
        }
    }

    private int nodeAt(float x, float y) {
        List<Node> list = build();
        for (int i = 0; i < list.size(); i++) {
            Node nd = list.get(i);
            if (x >= nd.x && x <= nd.x + nd.w && y >= nd.y && y <= nd.y + nd.h) return i + 1;
        }
        return View.NO_ID;
    }

    /** 手指在屏幕上摸索时，把焦点交给对应的节点（系统朗读会念出来） */
    public boolean dispatchHoverEvent(MotionEvent e) {
        if (!explorationOn()) return false;
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_HOVER_MOVE || action == MotionEvent.ACTION_HOVER_ENTER) {
            int id = nodeAt(e.getX(), e.getY());
            if (id != hoveredId) setHovered(id);
            return true;
        }
        if (action == MotionEvent.ACTION_HOVER_EXIT) {
            setHovered(View.NO_ID);
            return true;
        }
        return false;
    }

    private void setHovered(int id) {
        List<Node> list = build();
        if (hoveredId != View.NO_ID && hoveredId - 1 < list.size()) {
            sendEvent(AccessibilityEvent.TYPE_VIEW_HOVER_EXIT, hoveredId, list.get(hoveredId - 1).label);
        }
        hoveredId = id;
        if (id != View.NO_ID && id - 1 < list.size()) {
            sendEvent(AccessibilityEvent.TYPE_VIEW_HOVER_ENTER, id, list.get(id - 1).label);
        }
    }

    /** 界面变化时通知 TalkBack 重新读取 */
    public void sendContentChanged() {
        try {
            AccessibilityEvent e = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);
            e.setSource(host);
            e.setClassName(host.getClass().getName());
            e.setPackageName(host.getContext().getPackageName());
            e.setContentChangeTypes(AccessibilityEvent.CONTENT_CHANGE_TYPE_SUBTREE);
            if (host.getParent() != null) host.getParent().requestSendAccessibilityEvent(host, e);
            else host.sendAccessibilityEventUnchecked(e);
        } catch (Throwable ignored) {
        }
    }

    /** 每帧调用：切换界面时自动刷新节点树 */
    public void sync(String signature) {
        if (!signature.equals(lastSignature)) {
            lastSignature = signature;
            focusedId = View.NO_ID;
            sendContentChanged();
        }
    }
}
