package com.fmradio.lua;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.AssetFileDescriptor;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.media.MediaPlayer;
import android.media.SoundPool;
import android.os.Build;
import android.os.Vibrator;
import android.speech.tts.TextToSpeech;
import android.util.Log;

import java.util.HashMap;
import java.util.Locale;

/** 暴露给 Lua 的原生能力：画布、声音、朗读、振动、存档 */
public class Api {
    private static final String TAG = "FMRadioLua";

    private final Context ctx;
    private final GameView view;

    private Canvas canvas;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF tmpRect = new RectF();
    private int clipDepth = 0;

    private SoundPool pool;
    private final HashMap<String, Integer> soundIds = new HashMap<>();
    private MediaPlayer bgm;
    private String bgmName = "";
    private float bgmVolume = 0.5f;
    private float sfxVolume = 0.7f;

    private TextToSpeech tts;
    private boolean ttsOk = false;
    private boolean ttsReady = false;
    private String pendingSay = null;
    private float speechRate = 1.0f;
    private float speechVolume = 0.9f;

    private final SharedPreferences prefs;
    private Vibrator vib;

    public Api(Context c, GameView v) {
        ctx = c;
        view = v;
        prefs = c.getSharedPreferences("fm_lua", Context.MODE_PRIVATE);

        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        pool = new SoundPool.Builder().setMaxStreams(12).setAudioAttributes(attrs).build();
        vib = (Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE);

        textPaint.setTypeface(Typeface.DEFAULT);
        stroke.setStyle(Paint.Style.STROKE);

        tts = new TextToSpeech(c, status -> {
            if (status == TextToSpeech.SUCCESS) {
                int r = tts.setLanguage(Locale.SIMPLIFIED_CHINESE);
                ttsOk = r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED;
                if (!ttsOk) {
                    int r2 = tts.setLanguage(Locale.CHINA);
                    ttsOk = r2 != TextToSpeech.LANG_MISSING_DATA && r2 != TextToSpeech.LANG_NOT_SUPPORTED;
                }
                ttsReady = true;
                tts.setSpeechRate(speechRate);
                if (pendingSay != null) {
                    speakNow(pendingSay, true);
                    pendingSay = null;
                }
            } else {
                ttsReady = true;
                ttsOk = false;
                Log.w(TAG, "TTS init failed: " + status);
            }
        });
    }

    public void bindCanvas(Canvas c) { canvas = c; clipDepth = 0; }
    public void unbindCanvas() {
        while (clipDepth > 0) { canvas.restore(); clipDepth--; }
        canvas = null;
    }
    public void frameBegin() { }
    public void frameEnd() { }

    public void shutdown() {
        try { radioStop(); } catch (Throwable ignored) { }
        try { toneStop(); } catch (Throwable ignored) { }
        try { if (tts != null) { tts.stop(); tts.shutdown(); } } catch (Throwable ignored) { }
        try { if (bgm != null) { bgm.release(); bgm = null; } } catch (Throwable ignored) { }
        try { if (pool != null) { pool.release(); pool = null; } } catch (Throwable ignored) { }
    }

    /* ---------------- 尺寸 ---------------- */
    public int w() { return view.getWidth() > 0 ? view.getWidth() : view.getResources().getDisplayMetrics().widthPixels; }
    public int h() { return view.getHeight() > 0 ? view.getHeight() : view.getResources().getDisplayMetrics().heightPixels; }
    public double dp(double v) { return v * view.getResources().getDisplayMetrics().density; }

    /* ---------------- 绘制 ---------------- */
    public void clear(double color) {
        if (canvas == null) return;
        canvas.drawColor((int) (long) color);
    }

    public void rect(double x, double y, double w, double h, double color) {
        if (canvas == null) return;
        fill.setStyle(Paint.Style.FILL);
        fill.setColor((int) (long) color);
        canvas.drawRect((float) x, (float) y, (float) (x + w), (float) (y + h), fill);
    }

    public void rrect(double x, double y, double w, double h, double r, double color) {
        if (canvas == null) return;
        fill.setStyle(Paint.Style.FILL);
        fill.setColor((int) (long) color);
        tmpRect.set((float) x, (float) y, (float) (x + w), (float) (y + h));
        canvas.drawRoundRect(tmpRect, (float) r, (float) r, fill);
    }

    public void strokeRect(double x, double y, double w, double h, double sw, double color) {
        if (canvas == null) return;
        stroke.setColor((int) (long) color);
        stroke.setStrokeWidth((float) sw);
        canvas.drawRect((float) x, (float) y, (float) (x + w), (float) (y + h), stroke);
    }

    public void strokeRrect(double x, double y, double w, double h, double r, double sw, double color) {
        if (canvas == null) return;
        stroke.setColor((int) (long) color);
        stroke.setStrokeWidth((float) sw);
        tmpRect.set((float) x, (float) y, (float) (x + w), (float) (y + h));
        canvas.drawRoundRect(tmpRect, (float) r, (float) r, stroke);
    }

    public void circle(double cx, double cy, double r, double color) {
        if (canvas == null || r <= 0) return;
        fill.setStyle(Paint.Style.FILL);
        fill.setColor((int) (long) color);
        canvas.drawCircle((float) cx, (float) cy, (float) r, fill);
    }

    public void ellipse(double cx, double cy, double rx, double ry, double color) {
        if (canvas == null || rx <= 0 || ry <= 0) return;
        fill.setStyle(Paint.Style.FILL);
        fill.setColor((int) (long) color);
        tmpRect.set((float) (cx - rx), (float) (cy - ry), (float) (cx + rx), (float) (cy + ry));
        canvas.drawOval(tmpRect, fill);
    }

    public void line(double x1, double y1, double x2, double y2, double sw, double color) {
        if (canvas == null) return;
        stroke.setColor((int) (long) color);
        stroke.setStrokeWidth((float) sw);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        canvas.drawLine((float) x1, (float) y1, (float) x2, (float) y2, stroke);
    }

    public void arc(double cx, double cy, double r, double startDeg, double sweepDeg, double sw, double color) {
        if (canvas == null || r <= 0) return;
        stroke.setColor((int) (long) color);
        stroke.setStrokeWidth((float) sw);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        tmpRect.set((float) (cx - r), (float) (cy - r), (float) (cx + r), (float) (cy + r));
        canvas.drawArc(tmpRect, (float) startDeg, (float) sweepDeg, false, stroke);
    }

    public void text(String s, double x, double y, double size, double color, int align, boolean bold) {
        if (canvas == null || s == null) return;
        textPaint.setColor((int) (long) color);
        textPaint.setTextSize((float) size);
        textPaint.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        textPaint.setTextAlign(align == 1 ? Paint.Align.CENTER : (align == 2 ? Paint.Align.RIGHT : Paint.Align.LEFT));
        canvas.drawText(s, (float) x, (float) y, textPaint);
    }

    public double measure(String s, double size, boolean bold) {
        if (s == null) return 0;
        textPaint.setTextSize((float) size);
        textPaint.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        return textPaint.measureText(s);
    }

    public void clip(double x, double y, double w, double h) {
        if (canvas == null) return;
        canvas.save();
        canvas.clipRect((float) x, (float) y, (float) (x + w), (float) (y + h));
        clipDepth++;
    }

    public void unclip() {
        if (canvas == null || clipDepth <= 0) return;
        canvas.restore();
        clipDepth--;
    }

    /* ---------------- 音效 ---------------- */
    private int loadSound(String name) {
        Integer id = soundIds.get(name);
        if (id != null) return id;
        try {
            AssetFileDescriptor fd = ctx.getAssets().openFd("audio/" + name + ".mp3");
            int sid = pool.load(fd, 1);
            fd.close();
            soundIds.put(name, sid);
            return sid;
        } catch (Throwable t) {
            Log.w(TAG, "sfx missing: " + name);
            soundIds.put(name, -1);
            return -1;
        }
    }

    public void sfx(String name, double vol) {
        int id = loadSound(name);
        if (id < 0) return;
        float v = (float) (vol * sfxVolume);
        pool.play(id, v, v, 1, 0, 1f);
    }

    public void setVolumes(double bgmVolIn, double sfxVolIn) {
        bgmVolume = (float) bgmVolIn;
        sfxVolume = (float) sfxVolIn;
        if (bgm != null) bgm.setVolume(bgmVolume, bgmVolume);
    }

    public void bgm(String name, double vol) {
        if (name.equals(bgmName) && bgm != null && bgm.isPlaying()) return;
        bgmStop();
        try {
            MediaPlayer mp = new MediaPlayer();
            AssetFileDescriptor fd = ctx.getAssets().openFd("audio/" + name + ".mp3");
            mp.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
            fd.close();
            mp.setLooping(true);
            mp.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            mp.setVolume(bgmVolume, bgmVolume);
            mp.prepare();
            mp.start();
            bgm = mp;
            bgmName = name;
        } catch (Throwable t) {
            Log.w(TAG, "bgm fail " + name + " " + t);
            bgmName = "";
        }
    }

    public void bgmStop() {
        if (bgm != null) {
            try { bgm.stop(); } catch (Throwable ignored) { }
            try { bgm.release(); } catch (Throwable ignored) { }
            bgm = null;
        }
        bgmName = "";
    }

    public void bgmVol(double v) {
        bgmVolume = (float) v;
        if (bgm != null) bgm.setVolume(bgmVolume, bgmVolume);
    }

    public boolean bgmPlaying() { return bgm != null && bgm.isPlaying(); }

    /** 立体声提示音：用于“从左/右/远处来”的空间线索 */
    public void beep(double freq, double ms, double left, double right) {
        try {
            int sr = 22050;
            int n = (int) (sr * ms / 1000.0);
            if (n <= 0) return;
            short[] buf = new short[n * 2];
            for (int i = 0; i < n; i++) {
                double t = i / (double) sr;
                double env = Math.min(1.0, Math.min(i / 200.0, (n - i) / 200.0));
                double s = Math.sin(2 * Math.PI * freq * t) * 0.5 * env;
                buf[i * 2] = (short) (s * left * 32767);
                buf[i * 2 + 1] = (short) (s * right * 32767);
            }
            AudioTrack at = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sr)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
                    .setBufferSizeInBytes(buf.length * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build();
            at.write(buf, 0, buf.length);
            at.play();
            final AudioTrack tmp = at;
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                try { tmp.stop(); tmp.release(); } catch (Throwable ignored) { }
            }, (long) ms + 120);
        } catch (Throwable t) {
            Log.w(TAG, "beep fail " + t);
        }
    }

    /* ---------------- 朗读 ---------------- */
    private void speakNow(String text, boolean interrupt) {
        if (tts == null) return;
        tts.setSpeechRate(speechRate);
        int q = interrupt ? TextToSpeech.QUEUE_FLUSH : TextToSpeech.QUEUE_ADD;
        if (Build.VERSION.SDK_INT >= 21) {
            tts.speak(text, q, null, "pvz" + System.nanoTime());
        } else {
            tts.speak(text, q, null);
        }
    }

    public void say(String text, boolean interrupt) {
        if (text == null || text.length() == 0) return;
        if (!ttsReady) { pendingSay = text; return; }
        if (!ttsOk) { Log.w(TAG, "tts unsupported"); return; }
        speechVolume = speechVolume;
        speakNow(text, interrupt);
    }

    public void stopSay() {
        if (tts != null) tts.stop();
    }

    public boolean ttsReady() { return ttsOk; }

    public void setSpeech(double rate, double vol) {
        speechRate = (float) rate;
        speechVolume = (float) vol;
        if (tts != null) tts.setSpeechRate(speechRate);
    }

    /* ---------------- 振动 / 存档 ---------------- */
    public void vibrate(double ms) {
        if (vib == null || !vib.hasVibrator()) return;
        try { vib.vibrate((long) ms); } catch (Throwable ignored) { }
    }

    public double now() { return System.currentTimeMillis(); }

    public String get(String k, String def) { return prefs.getString(k, def); }
    public void put(String k, String v) { prefs.edit().putString(k, v).apply(); }
    public void log(String s) { Log.i(TAG, s); }
    public void exit() { view.post(() -> ((android.app.Activity) ctx).finish()); }

    // ---------------- 无障碍：交给系统屏幕朗读 ----------------
    public boolean touchExploration() { return view.touchExploration(); }

    public void announce(String text) { view.announce(text); }

    public void a11yRefresh() { view.refreshA11y(); }

    // ---------------- 音频：可调音高的演示音（真实 FM 需要硬件调谐器，标准安卓无公开 API） ----------------
    private Thread toneThread;
    private volatile boolean toneRunning = false;
    private volatile double toneHz = 440;
    private volatile float toneGain = 0.12f;
    private AudioTrack toneTrack;

    public synchronized void toneStart(double hz, double gain) {
        toneHz = hz;
        toneGain = (float) gain;
        if (toneRunning) return;
        toneRunning = true;
        final int sr = 44100;
        final int minBuf = AudioTrack.getMinBufferSize(sr, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
        try {
            toneTrack = new AudioTrack(AudioManager.STREAM_MUSIC, sr, AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, Math.max(minBuf * 2, 4096), AudioTrack.MODE_STREAM);
            toneTrack.play();
            toneThread = new Thread(() -> {
                short[] buf = new short[1024];
                double phase = 0;
                while (toneRunning) {
                    double f = toneHz;
                    float g = toneGain;
                    for (int i = 0; i < buf.length; i++) {
                        phase += 2 * Math.PI * f / sr;
                        if (phase > 2 * Math.PI) phase -= 2 * Math.PI;
                        buf[i] = (short) (Math.sin(phase) * g * 32767);
                    }
                    try {
                        AudioTrack t = toneTrack;
                        if (t != null) t.write(buf, 0, buf.length);
                    } catch (Throwable t) {
                        break;
                    }
                }
            }, "fm-tone");
            toneThread.start();
        } catch (Throwable t) {
            toneRunning = false;
            Log.w(TAG, "toneStart fail " + t);
        }
    }

    public boolean toneRunning() { return toneRunning; }

    public synchronized void toneStop() {
        toneRunning = false;
        try {
            if (toneTrack != null) { toneTrack.pause(); toneTrack.flush(); toneTrack.release(); }
        } catch (Throwable ignored) { }
        toneTrack = null;
    }

    // ---------------- 海外网络电台：真实音频流（MediaPlayer 流媒体） ----------------
    private volatile MediaPlayer radioMp = null;
    private volatile String radioState = "idle"; // idle / preparing / playing / error
    private volatile long radioGen = 0;
    private volatile boolean radioWantPlay = false;

    /** 播放一个电台流地址（后台线程准备，Lua 每帧轮询 radioState） */
    public synchronized void radioPlay(final String url) {
        radioStopLocked();
        final long gen = ++radioGen;
        radioWantPlay = true;
        radioState = "preparing";
        Thread t = new Thread(() -> {
            MediaPlayer mp = null;
            try {
                mp = new MediaPlayer();
                mp.setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
                mp.setDataSource(url);
                mp.setOnPreparedListener(p -> {
                    synchronized (Api.this) {
                        if (gen != radioGen || !radioWantPlay) {
                            try { p.release(); } catch (Throwable ignored) { }
                            return;
                        }
                        try {
                            p.start();
                            radioState = "playing";
                        } catch (Throwable ex) {
                            Log.w(TAG, "radio start fail " + ex);
                            radioState = "error";
                            radioWantPlay = false;
                        }
                    }
                });
                mp.setOnErrorListener((p, what, extra) -> {
                    Log.w(TAG, "radio error " + what + "/" + extra);
                    synchronized (Api.this) {
                        if (gen == radioGen) {
                            radioState = "error";
                            radioWantPlay = false;
                        }
                    }
                    try { p.release(); } catch (Throwable ignored) { }
                    return true;
                });
                mp.setOnCompletionListener(p -> {
                    synchronized (Api.this) {
                        if (gen == radioGen) {
                            radioState = "idle";
                            radioWantPlay = false;
                        }
                    }
                });
                mp.prepareAsync();
                boolean stale;
                synchronized (Api.this) {
                    if (gen != radioGen) {
                        stale = true;
                    } else {
                        radioMp = mp;
                        stale = false;
                    }
                }
                if (stale) { try { mp.release(); } catch (Throwable ignored) { } }
            } catch (Throwable ex) {
                Log.w(TAG, "radioPlay fail " + ex);
                synchronized (Api.this) {
                    if (gen == radioGen) {
                        radioState = "error";
                        radioWantPlay = false;
                    }
                }
                if (mp != null) { try { mp.release(); } catch (Throwable ignored) { } }
            }
        }, "fm-stream");
        t.setDaemon(true);
        t.start();
    }

    private void radioStopLocked() {
        radioGen++;
        radioWantPlay = false;
        MediaPlayer m = radioMp;
        radioMp = null;
        radioState = "idle";
        if (m != null) {
            try { m.stop(); } catch (Throwable ignored) { }
            try { m.release(); } catch (Throwable ignored) { }
        }
    }

    public synchronized void radioStop() { radioStopLocked(); }

    public String radioState() { return radioState; }
}
