-- World FM · Lua 版（Android / LuaJ）
-- 英文界面、大字大按钮、系统读屏（TalkBack）虚拟节点
-- 只收录海外电台（美国、英国、德国、法国、日本、韩国、加拿大、澳大利亚、意大利、
-- 西班牙、荷兰、瑞典、新加坡、巴西）；每个电台对应海外 FM 频段 87.5 ~ 108.0 MHz
-- 上的一个固定刻度，播放的是该海外电台的真实网络直播流。
local A = ...
local floor, min, max, abs = math.floor, math.min, math.max, math.abs

local D = A:dp(1)
local function dp(v) return v * D end
local W, H = A:w(), A:h()

local MINF, MAXF = 875, 1080 -- 单位：0.1 MHz，即 87.5 ~ 108.0 MHz（海外 FM 频段）

local C = {
  bg = 0xFF0D1524, card = 0xFF17233A, cardLine = 0xFF2C3F5E,
  text = 0xFFF3F7FF, dim = 0xFF9FB0C9,
  gold = 0xFFFFC61C, goldDark = 0xFF3A2E0A,
  green = 0xFF2E7D4F, greenBright = 0xFF5BD98A,
  red = 0xFF8E2B24, redBright = 0xFFFF8A7A,
  blue = 0xFF2A4A78,
  white = 0xFFFFFFFF,
}

------------------------------------------------------------
-- 海外电台表（全部为海外电台；不含任何中国电台）
------------------------------------------------------------
local STATIONS = {
  -- 美国 United States
  { cc = "US", country = "United States", name = "Classic Vinyl HD", url = "https://icecast.walmradio.com:8443/classic" },
  { cc = "US", country = "United States", name = "SomaFM Groove Salad", url = "https://ice6.somafm.com/groovesalad-128-mp3" },
  { cc = "US", country = "United States", name = "SomaFM Secret Agent", url = "https://ice6.somafm.com/secretagent-128-mp3" },
  { cc = "US", country = "United States", name = "MSNBC", url = "https://tunein.cdnstream1.com/3511_96.mp3" },
  { cc = "US", country = "United States", name = "NPR News", url = "https://npr-ice.streamguys1.com/live.mp3" },
  { cc = "US", country = "United States", name = "KEXP Seattle", url = "https://kexp-mp3-128.streamguys1.com/kexp128.mp3" },
  -- 英国 United Kingdom
  { cc = "GB", country = "United Kingdom", name = "Heart 80s", url = "https://media-ssl.musicradio.com/Heart80sMP3" },
  { cc = "GB", country = "United Kingdom", name = "Heart 90s", url = "https://media-ssl.musicradio.com/Heart90sMP3" },
  { cc = "GB", country = "United Kingdom", name = "Gold UK", url = "https://media-ssl.musicradio.com/GoldMP3" },
  { cc = "GB", country = "United Kingdom", name = "Smooth Chill", url = "https://media-ssl.musicradio.com/ChillMP3" },
  { cc = "GB", country = "United Kingdom", name = "Heart Dance", url = "https://media-ssl.musicradio.com/HeartDanceMP3" },
  { cc = "GB", country = "United Kingdom", name = "NME 1", url = "https://listen-msmn.sharp-stream.com/nme1.mp3" },
  -- 德国 Germany
  { cc = "DE", country = "Germany", name = "Deutschlandfunk", url = "https://st01.sslstream.dlf.de/dlf/01/128/mp3/stream.mp3?aggregator=web" },
  { cc = "DE", country = "Germany", name = "1LIVE", url = "https://wdr-1live-live.icecastssl.wdr.de/wdr/1live/live/mp3/128/stream.mp3" },
  { cc = "DE", country = "Germany", name = "Oldie Antenne", url = "https://s1-webradio.oldie-antenne.de/oldie-antenne?aw_0_1st.playerid=OldieAntenneWebPlayer" },
  { cc = "DE", country = "Germany", name = "MANGORADIO", url = "https://mangoradio.stream.laut.fm/mangoradio" },
  -- 法国 France
  { cc = "FR", country = "France", name = "RMC Info Talk Sport", url = "https://audio.bfmtv.com/rmcradio_128.mp3" },
  { cc = "FR", country = "France", name = "NRJ Paris", url = "https://streaming.nrjaudio.fm/ou5k6tirv93h" },
  { cc = "FR", country = "France", name = "Radio Classique", url = "https://radioclassique.ice.infomaniak.ch/radioclassique-high.mp3" },
  { cc = "FR", country = "France", name = "Cherie FM", url = "https://cdnradio.streamakaci.com/cheriefm1.mp3" },
  -- 日本 Japan
  { cc = "JP", country = "Japan", name = "Retro-Ko Radio", url = "https://radio.retroko.com/listen/retroko/radio.mp3" },
  { cc = "JP", country = "Japan", name = "Gensokyo Radio", url = "https://stream.gensokyoradio.net/3" },
  { cc = "JP", country = "Japan", name = "J-Pop Sakura", url = "https://quincy.torontocast.com:2070/stream.mp3" },
  { cc = "JP", country = "Japan", name = "Miku Radio", url = "https://miku.fm/listen/miku/mp3-320" },
  -- 韩国 South Korea
  { cc = "KR", country = "South Korea", name = "Big B Radio Kpop", url = "https://antares.dribbcast.com/proxy/kpop?mp=/s" },
  { cc = "KR", country = "South Korea", name = "Maestro Radio Korea", url = "https://radio.themaestroradio.com/listen/maestro_korea/radio.mp3" },
  -- 加拿大 Canada
  { cc = "CA", country = "Canada", name = "Reggae Chill Cafe", url = "https://maggie.torontocast.com:2020/stream/reggaechillcafe" },
  { cc = "CA", country = "Canada", name = "RdMix Classic Rock", url = "https://cast1.torontocast.com:4610/stream" },
  { cc = "CA", country = "Canada", name = "100% Acid Jazz", url = "https://mpc1.mediacp.eu:8356/stream" },
  -- 澳大利亚 Australia
  { cc = "AU", country = "Australia", name = "Nightride FM Chillsynth", url = "https://stream.nightride.fm/chillsynth.mp3" },
  { cc = "AU", country = "Australia", name = "CNN International", url = "https://tunein.cdnstream1.com/2868_96.mp3" },
  -- 意大利 Italy
  { cc = "IT", country = "Italy", name = "Virgin Radio Italy", url = "https://icy.unitedradio.it/Virgin.mp3" },
  { cc = "IT", country = "Italy", name = "Radio 105", url = "https://icecast.unitedradio.it/Radio105.mp3" },
  { cc = "IT", country = "Italy", name = "Lattemiele", url = "https://sr15.inmystream.it:8000/stream" },
  -- 西班牙 Spain
  { cc = "ES", country = "Spain", name = "RAC 1", url = "https://playerservices.streamtheworld.com/api/livestream-redirect/RAC_MES_1.mp3" },
  { cc = "ES", country = "Spain", name = "80 Exitos", url = "https://80sexitos.stream.laut.fm/80sexitos" },
  -- 荷兰 Netherlands
  { cc = "NL", country = "Netherlands", name = "BNR Nieuwsradio", url = "https://stream.bnr.nl/bnr_mp3_128_20" },
  { cc = "NL", country = "Netherlands", name = "Intense Radio", url = "https://secure.live-streams.nl/main" },
  -- 瑞典 Sweden
  { cc = "SE", country = "Sweden", name = "Mix Megapol", url = "https://live-bauerse-fm.sharp-stream.com/mixmegapol_instream_se_mp3" },
  -- 新加坡 Singapore
  { cc = "SG", country = "Singapore", name = "Kiss 92", url = "https://playerservices.streamtheworld.com/api/livestream-redirect/KISS_92_SC" },
  { cc = "SG", country = "Singapore", name = "Power 98 Love Songs", url = "https://playerservices.streamtheworld.com/api/livestream-redirect/POWER98_LOVESONGS.mp3" },
  -- 巴西 Brazil
  { cc = "BR", country = "Brazil", name = "Smooth Jazz Lounge", url = "https://radio4.vip-radios.fm:18060/stream-128kmp3-SmoothJazzLounge" },
}
for i, s in ipairs(STATIONS) do
  s.fx = MINF + (i - 1) * 5 -- 87.5, 88.0, 88.5 ... 108.0 MHz，每个台一个固定刻度
end

local function stationAt(fx)
  for _, s in ipairs(STATIONS) do
    if s.fx == fx then return s end
  end
  return STATIONS[1]
end

local function nearestStation(fx)
  local best = STATIONS[1]
  local bd = abs(fx - best.fx)
  for _, s in ipairs(STATIONS) do
    local d = abs(fx - s.fx)
    if d < bd then best, bd = s, d end
  end
  return best
end

-- 状态
local S = {
  fx = MINF,
  playing = false,
  muted = false,
  favorites = {},
  inputOpen = false,
  inputText = "",
  keyMsg = "",
  editFav = false,
  msg = "Welcome to World FM. Overseas stations only.",
  maxFav = 9,
  loadedFx = nil,
  streamState = "idle",
}

local function station() return stationAt(S.fx) end

local function fmt(fx) return string.format("%.1f", fx / 10) end

local function say(t)
  if not t or t == "" then return end
  S.msg = t
  A:announce(t)
end

-- 存档
local function saveFavs()
  local parts = {}
  for _, v in ipairs(S.favorites) do parts[#parts + 1] = tostring(v) end
  A:put("favs2", table.concat(parts, ","))
end

local function loadState()
  local f = tonumber(A:get("fx2", tostring(MINF))) or MINF
  f = max(MINF, min(MAXF, floor(f + 0.5)))
  S.fx = nearestStation(f).fx
  S.muted = A:get("muted", "0") == "1"
  local t, seen = {}, {}
  local raw = A:get("favs2", "")
  for part in string.gmatch(raw, "[^,]+") do
    local v = tonumber(part)
    if v and v >= MINF and v <= MAXF then
      local st = nearestStation(floor(v + 0.5))
      if not seen[st.fx] then
        seen[st.fx] = true
        t[#t + 1] = st.fx
      end
    end
  end
  table.sort(t)
  S.favorites = t
end

------------------------------------------------------------
-- 音频：海外电台网络直播流（Java 侧 MediaPlayer）
------------------------------------------------------------
local function stopStream()
  A:radioStop()
  S.loadedFx = nil
  S.streamState = "idle"
end

local function statusInfo()
  if not S.playing then return "Paused", C.dim end
  if S.muted then return "Muted", C.redBright end
  if S.streamState == "preparing" then return "Connecting", C.gold end
  return "Playing", C.greenBright
end

-- 切台
local function tuneTo(st, prefix)
  stopStream()
  S.fx = st.fx
  A:put("fx2", tostring(S.fx))
  local head = (prefix or "Tuned to ") .. fmt(S.fx) .. " MHz, " .. st.name .. ", " .. st.country
  if S.playing and not S.muted then
    A:radioPlay(st.url)
    S.loadedFx = S.fx
    S.streamState = "preparing"
    say(head .. ". Connecting.")
  else
    say(head)
  end
  A:a11yRefresh()
end

local function togglePlay()
  local st = station()
  if S.playing then
    stopStream()
    S.playing = false
    say("Paused at " .. fmt(S.fx) .. " MHz, " .. st.name)
  else
    S.playing = true
    S.muted = false
    A:put("muted", "0")
    A:radioPlay(st.url)
    S.loadedFx = S.fx
    S.streamState = "preparing"
    say("Connecting to " .. st.name .. ", " .. st.country)
  end
  A:a11yRefresh()
end

local function toggleMute()
  S.muted = not S.muted
  A:put("muted", S.muted and "1" or "0")
  local st = station()
  if S.muted then
    stopStream()
    say("Muted")
  elseif S.playing then
    A:radioPlay(st.url)
    S.loadedFx = S.fx
    S.streamState = "preparing"
    say("Unmuted. Connecting to " .. st.name)
  else
    say("Unmuted")
  end
  A:a11yRefresh()
end

local function favIndex(fx)
  for i, v in ipairs(S.favorites) do
    if v == fx then return i end
  end
end

local function toggleFav()
  local st = station()
  local i = favIndex(S.fx)
  if i then
    table.remove(S.favorites, i)
    saveFavs()
    say("Removed " .. fmt(S.fx) .. " MHz, " .. st.name .. " from favorites")
    return
  end
  if #S.favorites >= (S.maxFav or 9) then
    say("Favorites list is full. Remove one first.")
    return
  end
  S.favorites[#S.favorites + 1] = S.fx
  table.sort(S.favorites)
  saveFavs()
  say("Added " .. fmt(S.fx) .. " MHz, " .. st.name .. " to favorites")
end

local function removeFav(fx)
  local i = favIndex(fx)
  if i then
    table.remove(S.favorites, i)
    saveFavs()
    local st = stationAt(fx)
    say("Removed " .. fmt(fx) .. " MHz, " .. st.name .. " from favorites")
  end
end

local function toggleEditFav()
  S.editFav = not S.editFav
  say(S.editFav and "Edit favorites. Tap a frequency to remove it." or "Done editing favorites")
end

local function stationIndex()
  for i, s in ipairs(STATIONS) do
    if s.fx == S.fx then return i end
  end
  return 1
end

-- 上一个 / 下一个电台：遍历全部海外电台
local function cycleStation(dir)
  local n = #STATIONS
  local idx = stationIndex() + dir
  if idx < 1 then idx = n end
  if idx > n then idx = 1 end
  tuneTo(STATIONS[idx])
end

-- 随机海外电台
local function randomStation()
  local n = #STATIONS
  if n <= 1 then return end
  local cur = stationIndex()
  local idx = cur
  for _ = 1, 8 do
    idx = math.random(n)
    if idx ~= cur then break end
  end
  if idx == cur then idx = (cur % n) + 1 end
  tuneTo(STATIONS[idx], "Random station. ")
end

-- 频率输入面板
local function openInput()
  S.inputOpen = true
  S.inputText = ""
  S.keyMsg = ""
  A:announce("Enter frequency, between 87.5 and 108.0 MHz")
  A:a11yRefresh()
end

local function closeInput()
  S.inputOpen = false
  A:a11yRefresh()
end

local function kpPress(k)
  S.keyMsg = ""
  if k == "Del" then
    S.inputText = string.sub(S.inputText, 1, max(0, #S.inputText - 1))
  else
    if #S.inputText >= 5 then
      A:announce("Maximum length reached")
      return
    end
    if k == "." and string.find(S.inputText, ".", 1, true) then
      return
    end
    local nt = S.inputText .. k
    if nt == "." then nt = "0." end
    S.inputText = nt
  end
  A:announce(S.inputText ~= "" and S.inputText or "Empty")
end

local function submitInput()
  local v = tonumber(S.inputText)
  if not v then
    S.keyMsg = "Enter a frequency first"
    A:announce("Enter a frequency first")
    return
  end
  if v < 87.5 or v > 108.0 then
    S.keyMsg = "Out of range. Enter 87.5 to 108.0 MHz"
    A:announce("Out of range. Enter a frequency between 87.5 and 108.0 MHz")
    return
  end
  local fx = floor(v * 10 + 0.5)
  local st = nearestStation(fx)
  S.inputOpen = false
  if st.fx ~= fx then
    tuneTo(st, "Nearest station is ")
  else
    tuneTo(st)
  end
  A:a11yRefresh()
end

------------------------------------------------------------
-- 图元 & 无障碍节点表
------------------------------------------------------------
local items = {}

local function resetItems() items = {} end

local function addItem(o)
  items[#items + 1] = o
  return o
end

local function hitTest(x, y)
  for i = #items, 1, -1 do
    local it = items[i]
    if it.cb and x >= it.x and x <= it.x + it.w and y >= it.y and y <= it.y + it.h then
      return it
    end
  end
end

local function drawFit(txt, cx, baseline, size, color, bold, maxw)
  while size > dp(8) and A:measure(txt, size, bold) > maxw do
    size = size * 0.94
  end
  A:text(txt, cx, baseline, size, color, 1, bold)
end

local function drawBtn(x, y, w, h, text, opts)
  opts = opts or {}
  local bg = opts.bg or C.card
  A:rrect(x, y, w, h, dp(12), bg)
  A:strokeRrect(x + dp(1), y + dp(1), w - dp(2), h - dp(2), dp(11), dp(2), opts.line or C.cardLine)
  local size = opts.size or dp(20)
  while size > dp(10) and A:measure(text, size, true) > w - dp(12) do
    size = size * 0.94
  end
  A:text(text, x + w / 2, y + h / 2 + size * 0.34, size, opts.fg or C.text, 1, true)
end

local function addBtn(id, label, a11y, x, y, w, h, cb, opts)
  local it = addItem({
    id = id, label = label, a11y = a11y or label,
    x = x, y = y, w = w, h = h, cb = cb, role = "button",
  })
  drawBtn(x, y, w, h, label, opts)
  return it
end

------------------------------------------------------------
-- 主界面
------------------------------------------------------------
local function drawMain()
  A:clear(C.bg)
  local pad = dp(12)
  local cw = W - pad * 2
  local gap = dp(6)
  local st = station()
  local statusTxt, statusCol = statusInfo()

  -- 顶部标题与状态
  A:text("World FM", pad, dp(30), dp(19), C.gold, 0, true)
  A:text(statusTxt, W - pad, dp(30), dp(15), statusCol, 2, true)

  -- 频率 + 电台名 + 国家（一整块状态节点，读屏可读）
  local freqTop = dp(34)
  local freqH = dp(60)
  addItem({
    id = "freq_status", role = "status",
    label = "Current station " .. st.name .. ", " .. st.country .. ". Dial " .. fmt(S.fx) .. " MHz, " .. statusTxt,
    x = 0, y = freqTop, w = W - pad, h = freqH + dp(46),
  })
  local ftxt = fmt(S.fx) .. " MHz"
  local fsize = dp(50)
  while fsize > dp(22) and A:measure(ftxt, fsize, true) > cw do fsize = fsize * 0.94 end
  A:text(ftxt, W / 2, freqTop + freqH * 0.78, fsize, C.gold, 1, true)

  local y = freqTop + freqH
  drawFit(st.name, W / 2, y + dp(18), dp(19), C.text, true, cw)
  y = y + dp(24)
  A:text(st.country .. " (Overseas)", W / 2, y + dp(13), dp(13), C.gold, 1, true)
  y = y + dp(19)
  A:text("Range 87.5 - 108.0 MHz", W / 2, y + dp(11), dp(12), C.dim, 1, false)
  y = y + dp(15)
  drawFit(S.msg or "", W / 2, y + dp(12), dp(12.5), C.text, false, cw)
  y = y + dp(20)

  -- 播放 / 静音
  local w2 = (cw - gap) / 2
  addBtn("play", S.playing and "Pause" or "Play", S.playing and "Pause" or "Play",
    pad, y, w2, dp(58), togglePlay,
    { size = dp(24), bg = S.playing and C.red or C.green, line = 0x55FFFFFF })
  addBtn("mute", S.muted and "Unmute" or "Mute", S.muted and "Unmute" or "Mute",
    pad + w2 + gap, y, w2, dp(58), toggleMute,
    { size = dp(22), bg = S.muted and C.red or C.blue, line = 0x55FFFFFF })
  y = y + dp(58) + dp(8)

  -- 上一个 / 下一个电台
  addBtn("prev", "Previous station", "Previous station", pad, y, w2, dp(50),
    function() cycleStation(-1) end, { size = dp(18) })
  addBtn("next", "Next station", "Next station", pad + w2 + gap, y, w2, dp(50),
    function() cycleStation(1) end, { size = dp(18) })
  y = y + dp(50) + dp(8)

  -- 收藏 / 编辑收藏
  local isFav = favIndex(S.fx) ~= nil
  addBtn("fav", isFav and "Remove favorite" or "Add favorite",
    isFav and "Remove favorite" or "Add favorite",
    pad, y, w2, dp(48), toggleFav, { size = dp(18), bg = C.goldDark, fg = C.gold, line = 0x66FFC61C })
  addBtn("editfav", S.editFav and "Done editing" or "Edit favorites",
    S.editFav and "Done editing favorites" or "Edit favorites",
    pad + w2 + gap, y, w2, dp(48), toggleEditFav, { size = dp(18) })
  y = y + dp(48) + dp(8)

  -- 输入频率 / 随机海外电台
  local enterW = floor((cw - gap) * 0.64)
  local rndW = cw - gap - enterW
  addBtn("enter", "Enter frequency", "Enter frequency, between 87.5 and 108.0 MHz",
    pad, y, enterW, dp(46), openInput, { size = dp(18), bg = C.blue, line = 0x5566AAFF })
  addBtn("random", "Random", "Random overseas station",
    pad + enterW + gap, y, rndW, dp(46), randomStation, { size = dp(18), bg = C.card })
  y = y + dp(46) + dp(10)

  -- 收藏列表
  A:text("Favorites (" .. #S.favorites .. ")", pad, y + dp(12), dp(14), C.gold, 0, true)
  local hint = S.editFav and "Tap to remove" or "Tap to tune"
  A:text(hint, W - pad, y + dp(12), dp(12), C.dim, 2, false)
  y = y + dp(18)

  local cols = 3
  local fgap = dp(6)
  local fw = (cw - fgap * (cols - 1)) / cols
  local fh = dp(40)
  local rowsAvail = floor((H - dp(8) - y + fgap) / (fh + fgap))
  if rowsAvail < 1 then rowsAvail = 1 end
  S.maxFav = rowsAvail * cols

  if #S.favorites == 0 then
    drawFit("No favorites yet. Press Add favorite.", W / 2, y + dp(30), dp(14), C.dim, false, cw)
  else
    local shown = 0
    for i, fv in ipairs(S.favorites) do
      local r = floor((i - 1) / cols)
      local c = (i - 1) % cols
      if r < rowsAvail then
        shown = shown + 1
        local x = pad + c * (fw + fgap)
        local yy = y + r * (fh + fgap)
        local fst = stationAt(fv)
        local label = fmt(fv) .. " MHz"
        local a11y = S.editFav
          and ("Remove " .. fmt(fv) .. " MHz, " .. fst.name .. " from favorites")
          or ("Tune to " .. fmt(fv) .. " MHz, " .. fst.name .. ", " .. fst.country)
        local cur = fv == S.fx
        local cb = S.editFav and function() removeFav(fv) end or function() tuneTo(stationAt(fv)) end
        addBtn("favitem_" .. fv, label, a11y, x, yy, fw, fh, cb, {
          size = dp(15),
          bg = S.editFav and C.red or (cur and C.goldDark or C.card),
          fg = (cur and not S.editFav) and C.gold or C.text,
          line = cur and 0x88FFC61C or C.cardLine,
        })
      end
    end
    if shown < #S.favorites then
      A:text("+" .. (#S.favorites - shown) .. " more", W - pad, H - dp(6), dp(11), C.dim, 2, false)
    end
  end
end

------------------------------------------------------------
-- 频率输入面板
------------------------------------------------------------
local keys = { "1", "2", "3", "4", "5", "6", "7", "8", "9", ".", "0", "Del" }

local function keyA11y(k)
  if k == "Del" then return "Delete last digit" end
  if k == "." then return "Decimal point" end
  return "Digit " .. k
end

local function drawKeypad()
  A:clear(C.bg)
  local pad = dp(16)
  local cw = W - pad * 2
  local gap = dp(8)
  local cols = 3
  local kw = (cw - gap * (cols - 1)) / cols

  -- 先算高度，整块垂直居中（矮屏自动压缩按键高度）
  local titleH, boxH, hintH, msgH, tailGap, bh = dp(36), dp(74), dp(30), dp(18), dp(14), dp(52)
  local fixed = titleH + boxH + hintH + msgH + tailGap + bh
  local kh = floor((H - dp(16) - fixed - gap * 3) / 4)
  kh = max(dp(34), min(dp(64), kh))
  local contentH = fixed + 4 * kh + gap * 3
  local top = max(dp(10), floor((H - contentH) / 2))

  A:text("Enter frequency", W / 2, top + dp(26), dp(24), C.gold, 1, true)

  local boxY = top + titleH
  A:rrect(pad, boxY, cw, boxH, dp(12), C.card)
  A:strokeRrect(pad, boxY, cw, boxH, dp(12), dp(2), C.cardLine)
  addItem({
    id = "input_status", role = "status",
    label = "Entered " .. (S.inputText ~= "" and S.inputText or "nothing") .. " MHz",
    x = pad, y = boxY, w = cw, h = boxH,
  })
  local shown = S.inputText ~= "" and S.inputText or "_"
  local isz = dp(40)
  while isz > dp(18) and A:measure(shown, isz, true) > cw - dp(40) do isz = isz * 0.9 end
  A:text(shown, W / 2, boxY + boxH * 0.68, isz, C.text, 1, true)

  local y = boxY + boxH
  A:text("87.5 to 108.0 MHz", W / 2, y + dp(20), dp(13), C.dim, 1, false)
  if S.keyMsg and S.keyMsg ~= "" then
    drawFit(S.keyMsg, W / 2, y + hintH + dp(12), dp(12.5), C.redBright, true, cw)
  end

  local gridTop = y + hintH + msgH + dp(4)
  for i, k in ipairs(keys) do
    local r = floor((i - 1) / cols)
    local c = (i - 1) % cols
    local x = pad + c * (kw + gap)
    local yy = gridTop + r * (kh + gap)
    local bg = C.card
    local fg = C.text
    if k == "Del" then bg = C.red; fg = C.white end
    addBtn("key_" .. k, k, keyA11y(k), x, yy, kw, kh,
      function() kpPress(k) end, { size = dp(24), bg = bg, fg = fg })
  end

  local by = gridTop + 4 * (kh + gap) + tailGap - gap
  local w2 = (cw - gap) / 2
  addBtn("kp_cancel", "Cancel", "Cancel", pad, by, w2, bh,
    function() closeInput(); say("Cancelled") end,
    { size = dp(20), bg = C.card })
  addBtn("kp_tune", "Tune", "Tune to entered frequency", pad + w2 + gap, by, w2, bh,
    submitInput, { size = dp(22), bg = C.green, line = 0x55FFFFFF })
end

------------------------------------------------------------
-- 无障碍接口（Java 侧 A11y 调用，交给 TalkBack）
------------------------------------------------------------
function a11yNodes()
  local out = {}
  for _, it in ipairs(items) do
    out[#out + 1] = {
      id = it.id, role = it.role or "button", label = it.a11y or it.label,
      x = it.x, y = it.y, w = it.w, h = it.h, checked = false,
    }
  end
  return out
end

function a11yClick(id)
  for _, it in ipairs(items) do
    if it.id == id then
      if it.cb then it.cb() end
      return
    end
  end
end

------------------------------------------------------------
-- 生命周期 & 触摸（TalkBack 关闭时直接点按）
------------------------------------------------------------
function SCR()
  return S.inputOpen and "keypad" or "main"
end

local downId = nil

function onTouch(phase, x, y, n, tm)
  if phase == "down" then
    local it = hitTest(x, y)
    downId = it and it.id or nil
  elseif phase == "up" then
    local it = hitTest(x, y)
    if it and it.id == downId and it.cb then it.cb() end
    downId = nil
  elseif phase == "cancel" then
    downId = nil
  end
end

-- 每帧轮询网络流状态：准备完成 / 出错
function onFrame(dt)
  local rs = A:radioState()
  if rs ~= S.streamState then
    S.streamState = rs
    if rs == "playing" then
      if S.playing and not S.muted and S.loadedFx == S.fx then
        say("Playing " .. station().name)
        A:a11yRefresh()
      end
    elseif rs == "error" then
      if S.playing then
        S.playing = false
        S.loadedFx = nil
        say("Stream unavailable. Press Next station or Play to try again.")
        A:a11yRefresh()
      end
    end
  end
end

function onDraw()
  W, H = A:w(), A:h()
  D = A:dp(1)
  resetItems()
  if S.inputOpen then
    drawKeypad()
  else
    drawMain()
  end
end

function onResume()
  if S.playing and not S.muted then
    local st = station()
    A:radioPlay(st.url)
    S.loadedFx = S.fx
    S.streamState = "preparing"
  end
end

function onPause()
  stopStream()
end

function onBack()
  if S.inputOpen then
    closeInput()
    say("Cancelled")
    return true
  end
  return false
end

------------------------------------------------------------
-- 启动
------------------------------------------------------------
pcall(function() math.randomseed(floor((A:now() or 1) % 2147483647)) end)
loadState()