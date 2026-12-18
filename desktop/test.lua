-- World FM 逻辑与无障碍节点自测（海外电台版）
local A = {}
local says = {}
local plays, stops = {}, {}
A.state = "idle"
function A:w() return 1080 end
function A:h() return 2340 end
function A:dp(v) return v * 3.0 end
function A:clear(c) end
function A:rect(...) end
function A:rrect(...) end
function A:strokeRrect(...) end
function A:text(...) end
function A:measure(s, size, bold) return #tostring(s) * size * 0.62 end
function A:announce(t) says[#says+1] = tostring(t) end
function A:a11yRefresh() end
function A:get(k, d) return d end
function A:put(k, v) end
function A:radioPlay(url) plays[#plays+1] = url; A.state = "preparing" end
function A:radioStop() stops[#stops+1] = true; A.state = "idle" end
function A:radioState() return A.state end
function A:now() return 1700000000000 end

assert(loadfile("app/src/lua/main.lua"))(A)

local function nodes() return a11yNodes() end
local function find(id)
    for _, n in ipairs(nodes()) do if n.id == id then return n end end
end
local function labels()
    local o = {}
    for _, n in ipairs(nodes()) do o[#o+1] = n.id .. "=[" .. n.label .. "]" end
    return table.concat(o, " | ")
end
local function click(id)
    onDraw()
    assert(find(id), "missing node " .. id)
    a11yClick(id)
    onDraw()
end

onDraw()
print("== 首页节点 ==")
for _, n in ipairs(nodes()) do
    print(string.format("  %-16s %s  (%.0f,%.0f %.0fx%.0f)", n.id, n.label, n.x, n.y, n.w, n.h))
end
local st0 = find("freq_status").label
print("freq:", st0)
assert(st0:find("Classic Vinyl HD") and st0:find("United States") and st0:find("87.5") and st0:find("Paused"))

-- 播放：连接海外流
click("play")
print("after play:", find("freq_status").label, "| plays:", #plays, plays[#plays], "| say:", says[#says])
assert(find("play").label == "Pause")
assert(find("freq_status").label:find("Connecting"))
assert(plays[1] == "https://icecast.walmradio.com:8443/classic")

-- 流准备好
A.state = "playing"
onFrame(0.1); onDraw()
print("after prepared:", find("freq_status").label, "| say:", says[#says])
assert(find("freq_status").label:find("Playing"))
assert(says[#says] == "Playing Classic Vinyl HD")

-- 下一个电台
click("next")
print("after next:", find("freq_status").label, "| plays:", #plays, plays[#plays], "| say:", says[#says])
assert(find("freq_status").label:find("88.0") and find("freq_status").label:find("SomaFM Groove Salad"))
assert(plays[#plays]:find("somafm"))

-- 静音 / 取消静音
click("mute")
print("after mute:", find("freq_status").label, "| stops:", #stops)
assert(find("freq_status").label:find("Muted"))
click("mute")
print("after unmute:", find("freq_status").label, "| plays:", #plays, "| say:", says[#says])
assert(plays[#plays]:find("somafm") and find("freq_status").label:find("Connecting"))

-- 收藏
click("fav")
print("after fav:", find("fav").label, "| list: " .. labels())
assert(find("favitem_880") ~= nil)

-- 输入频率 103.5（Radio 105, Italy）
click("enter")
print("== 输入面板节点 ==")
for _, n in ipairs(nodes()) do print("  " .. n.id .. "=" .. n.label) end
assert(SCR() == "keypad")
for _, k in ipairs({"1","0","3",".","5"}) do a11yClick("key_" .. k); onDraw() end
print("typed:", find("input_status").label)
a11yClick("kp_tune"); onDraw()
print("after tune 103.5:", SCR(), find("freq_status").label, "| say:", says[#says])
assert(SCR() == "main" and find("freq_status").label:find("103.5") and find("freq_status").label:find("Radio 105"))

-- 收藏 103.5
click("fav")
assert(find("favitem_1035") ~= nil)

-- 下一电台：104.0 → Lattemiele, Italy；上一电台回 103.5
click("next")
print("next:", find("freq_status").label)
assert(find("freq_status").label:find("104.0") and find("freq_status").label:find("Lattemiele"))
click("prev")
assert(find("freq_status").label:find("103.5"))

-- 超范围输入
click("enter")
for _, k in ipairs({"1","0","8",".","9"}) do a11yClick("key_" .. k); onDraw() end
a11yClick("kp_tune"); onDraw()
print("after out-of-range:", SCR(), "| says:", says[#says])
assert(SCR() == "keypad" and says[#says]:find("Out of range"))
a11yClick("key_Del"); onDraw()
a11yClick("kp_tune"); onDraw()
print("after 108.0:", SCR(), find("freq_status").label)
assert(SCR() == "main" and find("freq_status").label:find("108.0") and find("freq_status").label:find("Brazil"))

-- 非整刻度 → 吸附到最近电台（87.8 → 88.0）
click("enter")
for _, k in ipairs({"8","7",".","8"}) do a11yClick("key_" .. k); onDraw() end
a11yClick("kp_tune"); onDraw()
print("snap 87.8:", find("freq_status").label, "| say:", says[#says])
assert(find("freq_status").label:find("88.0") and says[#says]:find("Nearest station"))

-- 随机电台
local before = find("freq_status").label
click("random")
print("random:", find("freq_status").label, "| say:", says[#says])
assert(says[#says]:find("Random station"))

-- 编辑收藏：删除 103.5
click("editfav")
print("edit mode label:", find("favitem_1035") and find("favitem_1035").label)
assert(find("favitem_1035").label:find("Remove"))
click("favitem_1035")
print("after delete:", labels())
assert(find("favitem_1035") == nil)
click("editfav")

-- 流出错提示（先确保处于播放请求状态）
onDraw()
if find("play").label == "Pause" then click("play") end
click("play")
assert(A.state == "preparing")
A.state = "error"
onFrame(0.1); onDraw()
print("after error:", find("freq_status").label, "| say:", says[#says])
assert(find("freq_status").label:find("Paused") and says[#says]:find("Stream unavailable"))

-- 触摸路径（TalkBack 关闭）
onDraw()
local n = find("play")
onTouch("down", n.x + 5, n.y + 5, 1, 0)
onTouch("up", n.x + 5, n.y + 5, 1, 100)
onDraw()
print("after touch toggle:", find("freq_status").label)
assert(find("freq_status").label:find("Connecting"))

print("== ALL OK ==")