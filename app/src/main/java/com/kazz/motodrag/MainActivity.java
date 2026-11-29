package com.kazz.motodrag;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Random;

public class MainActivity extends Activity {
    GameView gv;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        gv = new GameView(this);
        setContentView(gv);
        immersive();
    }

    void immersive() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    @Override
    public void onWindowFocusChanged(boolean f) {
        super.onWindowFocusChanged(f);
        if (f) immersive();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (gv != null) gv.pauseGame();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (gv != null) gv.release();
    }

    @Override
    public void onBackPressed() {
        if (gv == null || !gv.back()) super.onBackPressed();
    }

    static class Snd {
        static final int RATE = 22050;
        AudioTrack t;

        Snd(float f0, float f1, float dur, float vol, float noise) {
            try {
                int n = (int) (RATE * dur);
                short[] d = new short[n];
                Random r = new Random();
                double ph = 0;
                for (int i = 0; i < n; i++) {
                    float k = i / (float) n;
                    float f = f0 + (f1 - f0) * k;
                    ph += 2 * Math.PI * f / RATE;
                    double s = Math.sin(ph) * (1 - noise) + (r.nextFloat() * 2 - 1) * noise;
                    double env = (1 - k) * Math.min(1f, i / 200f);
                    d[i] = (short) (s * env * vol * 32000);
                }
                t = new AudioTrack(AudioManager.STREAM_MUSIC, RATE,
                        AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT,
                        n * 2, AudioTrack.MODE_STATIC);
                t.write(d, 0, n);
            } catch (Exception e) { t = null; }
        }

        void play() {
            try {
                if (t == null) return;
                t.stop();
                t.reloadStaticData();
                t.play();
            } catch (Exception e) { }
        }

        void release() {
            try { if (t != null) t.release(); } catch (Exception e) { }
        }
    }

    static class Engine {
        static final int RATE = 22050;
        AudioTrack t;
        boolean on;

        Engine() {
            try {
                int per = 210, cyc = 24, n = per * cyc;
                short[] d = new short[n];
                for (int i = 0; i < n; i++) {
                    double ph = 2.0 * Math.PI * (i % per) / per;
                    double s = Math.sin(ph) * 0.5 + Math.sin(2 * ph) * 0.3
                            + Math.sin(3 * ph + 0.6) * 0.2 + Math.sin(5 * ph) * 0.1;
                    double am = 0.78 + 0.22 * Math.sin(2.0 * Math.PI * 3.0 * i / n);
                    d[i] = (short) (s * am * 0.35 * 32000 / 1.1);
                }
                t = new AudioTrack(AudioManager.STREAM_MUSIC, RATE,
                        AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT,
                        n * 2, AudioTrack.MODE_STATIC);
                t.write(d, 0, n);
                t.setLoopPoints(0, n, -1);
            } catch (Exception e) { t = null; }
        }

        void start() {
            try { if (t != null && !on) { t.play(); on = true; } } catch (Exception e) { }
        }

        void stop() {
            try { if (t != null && on) { t.pause(); on = false; } } catch (Exception e) { }
        }

        void rate(float f) {
            try { if (t != null) t.setPlaybackRate((int) (RATE * f)); } catch (Exception e) { }
        }

        void release() {
            try { if (t != null) t.release(); } catch (Exception e) { }
        }
    }

    static class Btn {
        float x, y, w, h;
        int id;
    }

    // =====================================================================
    static class GameView extends View {
        static final int PH_INTRO = 0, PH_MENU = 1, PH_GARAGE = 2, PH_CHAR = 3, PH_MISS = 4, PH_SEL = 5, PH_PLAY = 6;
        static final int PS_COUNT = 0, PS_RUN = 1, PS_DONE = 2;
        static final float LEN = 1200f, CB = 6f, CURVE_K = 4.5e-4f;
        static final float[] LANES = {-0.75f, -0.25f, 0.25f, 0.75f};
        static final int WHITE = 0xFFFFFFFF, TXT2 = 0xFFB8BCC8, ORANGE = 0xFFFF6D00, GOLD = 0xFFFFC107;
        static final Paint.Align LEFT = Paint.Align.LEFT, CENTER = Paint.Align.CENTER, RIGHT = Paint.Align.RIGHT;

        static final String[] M_NAME = {"DRAG", "NINJA", "BEAT", "AEROX", "VARIO", "MOTOGP"};
        static final String[] M_DESC = {
                "Motor awal yang ringan. Cocok untuk belajar.",
                "Motor sport lincah dengan kecepatan tinggi.",
                "Matic gesit, akselerasi cepat dan stabil.",
                "Matic sporty, tangguh di tikungan.",
                "Matic bertenaga dengan nitro paling awet.",
                "Motor balap tercepat. Raja lintasan!"};
        static final int[] M_PRICE = {0, 1000, 5000, 10000, 15000, 25000};
        static final int[] M_TYPE = {0, 0, 1, 1, 1, 0};
        static final float[] M_TOP = {170f, 200f, 215f, 235f, 255f, 320f};
        static final float[] M_ACC = {11f, 12f, 12.5f, 13.5f, 14.5f, 18f};
        static final float[] M_HND = {1.2f, 1.35f, 1.6f, 1.5f, 1.45f, 1.4f};
        static final float[] M_NIT = {2.5f, 3f, 3.5f, 3.5f, 4f, 4.5f};
        static final int[] M_C1 = {0xFFFF6D00, 0xFF39C934, 0xFFE53935, 0xFF1E88E5, 0xFFECEFF1, 0xFFF5F5F5};
        static final int[] M_C2 = {0xFF212121, 0xFF1B1B1B, 0xFFFFFFFF, 0xFFFFD600, 0xFFD32F2F, 0xFFD32F2F};

        static final String[] CH_NAME = {"Rian", "Dewi", "Bayu", "Sari"};
        static final boolean[] CH_FEM = {false, true, false, true};
        static final int[] COL = {0xFFE53935, 0xFF1E88E5, 0xFF43A047, 0xFFFFB300, 0xFF8E24AA, 0xFF212121};

        static final String[] MS_NAME = {
                "Menang lawan robot 1x", "Tempuh jarak total 10 km", "Capai kecepatan 200 km/j",
                "Menang lawan robot 5x", "Balapan di Gurun 3x", "Balapan di Tol 3x",
                "Tempuh jarak total 50 km", "Capai kecepatan 300 km/j", "Menang lawan robot 10x"};
        static final int[] MS_TARGET = {1, 10, 200, 5, 3, 3, 50, 300, 10};
        static final int[] MS_REWARD = {500, 1000, 800, 1500, 700, 700, 4000, 5000, 3000};
        static final int[] CAR_COL = {0xFFE53935, 0xFF1E88E5, 0xFFFDD835, 0xFFECEFF1, 0xFF455A64, 0xFF43A047, 0xFFFF7043};

        Activity act;
        SharedPreferences sp;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Path path = new Path();
        RectF rf = new RectF();
        Random rnd = new Random();
        Btn[] pool = new Btn[48];
        int nb;
        Snd sClick, sBeep, sGo, sNitro, sCrash, sWin, sLose, sRev;
        Engine eng;

        // data tersimpan
        int coins, owned, bike, ch, jk, hm, wins, maxKmh, dRaces, tRaces, claimed;
        long totDist;

        // layar
        int phase, playState, selMap, gview, lastSec;
        boolean freeMode, paused, won, nitroOn, aiOn;
        float W, H, u, hz, yb, span, RH, bs, xwP;
        int step, rows, kp;
        float[] xwT = new float[4];
        float[][] ctl = new float[5][];
        Shader[] skySh = new Shader[2], hazeSh = new Shader[2];
        Shader shadeSh;
        float t, intro, toastT, countT, goT, shakeT, crashT, invT, raceT, bgOff;
        String toast = "";
        long last;

        // balapan
        float dist, v, px, lean, nitro, maxKmhRun, spawnT, birdT, laneT;
        int reward;
        boolean bL, bR, bGas, bNit, bBrk;
        ArrayList<float[]> traffic = new ArrayList<>();
        ArrayList<float[]> birds = new ArrayList<>();
        ArrayList<float[]> dust = new ArrayList<>();
        ArrayList<float[]> draws = new ArrayList<>();

        // lawan robot
        float aiZ, aiV, aiLat, aiTgt, aiTop, aiAcc, aiLean, aiNitT, aiNextNit, aiMist, gapSpd;
        int aiBike, aiJ, aiH;
        boolean aiFem;

        // scroll misi
        float msScroll, msMax, downY, lastY;
        boolean msDown, dragged;

        GameView(Context c) {
            super(c);
            act = (Activity) c;
            sp = c.getSharedPreferences("motodrag", Context.MODE_PRIVATE);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            load();
            sClick = new Snd(520, 560, 0.05f, 0.3f, 0f);
            sBeep = new Snd(660, 660, 0.14f, 0.4f, 0f);
            sGo = new Snd(990, 990, 0.35f, 0.45f, 0f);
            sNitro = new Snd(300, 900, 0.5f, 0.35f, 0.5f);
            sCrash = new Snd(200, 50, 0.35f, 0.6f, 0.7f);
            sWin = new Snd(520, 1300, 0.5f, 0.4f, 0f);
            sLose = new Snd(400, 120, 0.6f, 0.4f, 0.1f);
            sRev = new Snd(100, 600, 1.3f, 0.35f, 0.35f);
            eng = new Engine();
            phase = PH_INTRO;
        }

        void release() {
            sClick.release(); sBeep.release(); sGo.release(); sNitro.release();
            sCrash.release(); sWin.release(); sLose.release(); sRev.release();
            eng.release();
        }

        void load() {
            coins = sp.getInt("coins", 0);
            owned = sp.getInt("owned", 1) | 1;
            bike = sp.getInt("bike", 0);
            if ((owned & (1 << bike)) == 0) bike = 0;
            ch = sp.getInt("ch", 0);
            jk = sp.getInt("jk", 0);
            hm = sp.getInt("hm", 5);
            wins = sp.getInt("wins", 0);
            maxKmh = sp.getInt("maxk", 0);
            dRaces = sp.getInt("dr", 0);
            tRaces = sp.getInt("tr", 0);
            claimed = sp.getInt("claimed", 0);
            totDist = sp.getLong("dist", 0L);
            selMap = sp.getInt("map", 0);
            freeMode = sp.getBoolean("free", false);
        }

        void save() {
            sp.edit().putInt("coins", coins).putInt("owned", owned).putInt("bike", bike)
                    .putInt("ch", ch).putInt("jk", jk).putInt("hm", hm).putInt("wins", wins)
                    .putInt("maxk", maxKmh).putInt("dr", dRaces).putInt("tr", tRaces)
                    .putInt("claimed", claimed).putLong("dist", totDist).putInt("map", selMap)
                    .putBoolean("free", freeMode).apply();
        }

        // ---------- util ----------
        static int al(int col, float a) {
            int na = (int) (((col >>> 24) & 255) * Math.max(0f, Math.min(1f, a)));
            return (na << 24) | (col & 0xFFFFFF);
        }

        static int mix(int a, int b, float f) {
            int r = (int) (((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * f);
            int g = (int) (((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * f);
            int bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * f);
            return 0xFF000000 | (r << 16) | (g << 8) | bl;
        }

        static float clamp01(float v) { return Math.max(0f, Math.min(1f, v)); }

        static String num(int n) {
            String s = Integer.toString(n);
            StringBuilder b = new StringBuilder();
            int c = 0;
            for (int i = s.length() - 1; i >= 0; i--) {
                b.append(s.charAt(i));
                if (++c % 3 == 0 && i > 0) b.append('.');
            }
            return b.reverse().toString();
        }

        static int hash(long n) {
            long x = n * 0x9E3779B97F4A7C15L;
            x ^= (x >>> 29);
            x *= 0xBF58476D1CE4E5B9L;
            x ^= (x >>> 32);
            return (int) (x & 0x7fffffffL);
        }

        void toast(String s) {
            toast = s;
            toastT = 2.2f;
        }

        int progress(int i) {
            switch (i) {
                case 1: case 6: return (int) (totDist / 1000L);
                case 2: case 7: return maxKmh;
                case 4: return dRaces;
                case 5: return tRaces;
                default: return wins;
            }
        }

        // ---------- ukuran ----------
        @Override
        protected void onSizeChanged(int w, int h, int ow, int oh) {
            W = w;
            H = h;
            u = H / 10f;
            hz = H * 0.36f;
            yb = H * 0.9f;
            span = yb - hz;
            RH = H * 1.05f;
            bs = H * 0.28f;
            step = Math.max(3, Math.round(H / 300f));
            rows = (int) ((H - hz) / step) + 2;
            xwT = new float[rows];
            kp = (int) (span / step);
            skySh[0] = new LinearGradient(0, 0, 0, hz, 0xFF3C8DE8, 0xFFBFE6FF, Shader.TileMode.CLAMP);
            skySh[1] = new LinearGradient(0, 0, 0, hz, 0xFFE8742C, 0xFFFFD98A, Shader.TileMode.CLAMP);
            hazeSh[0] = new LinearGradient(0, hz - H * 0.04f, 0, hz + H * 0.14f,
                    new int[]{0x00CFE9FF, 0xCCCFE9FF, 0x00CFE9FF}, new float[]{0f, 0.3f, 1f}, Shader.TileMode.CLAMP);
            hazeSh[1] = new LinearGradient(0, hz - H * 0.04f, 0, hz + H * 0.14f,
                    new int[]{0x00FFE0A8, 0xCCFFE0A8, 0x00FFE0A8}, new float[]{0f, 0.3f, 1f}, Shader.TileMode.CLAMP);
            shadeSh = new LinearGradient(0, 0, W * 0.5f, 0, 0xCC000000, 0x00000000, Shader.TileMode.CLAMP);
            float s = 2.2f * u, g = 2.9f * u, n = 2.0f * u;
            ctl[0] = new float[]{0.6f * u, H - 0.5f * u - s, s, s};
            ctl[1] = new float[]{0.6f * u + s + 0.4f * u, H - 0.5f * u - s, s, s};
            ctl[2] = new float[]{W - 0.6f * u - g, H - 0.5f * u - g, g, g};
            ctl[3] = new float[]{ctl[2][0] - 0.4f * u - n, H - 0.5f * u - n, n, n};
            ctl[4] = new float[]{ctl[3][0] - 0.4f * u - n, H - 0.5f * u - n, n, n};
        }

        // ---------- sentuhan ----------
        @Override
        public boolean onTouchEvent(MotionEvent e) {
            int a = e.getActionMasked();
            if (phase == PH_PLAY) {
                boolean live = playState != PS_DONE && !paused;
                boolean[] st = new boolean[5];
                if (live && a != MotionEvent.ACTION_UP && a != MotionEvent.ACTION_CANCEL) {
                    for (int i = 0; i < e.getPointerCount(); i++) {
                        if (a == MotionEvent.ACTION_POINTER_UP && i == e.getActionIndex()) continue;
                        float x = e.getX(i), y = e.getY(i), m = 0.3f * u;
                        for (int k = 0; k < 5; k++) {
                            float[] r = ctl[k];
                            if (r != null && x >= r[0] - m && x <= r[0] + r[2] + m && y >= r[1] - m && y <= r[1] + r[3] + m) st[k] = true;
                        }
                    }
                }
                bL = st[0]; bR = st[1]; bGas = st[2]; bNit = st[3]; bBrk = st[4];
            }
            if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_POINTER_DOWN) {
                int i = e.getActionIndex();
                float x = e.getX(i), y = e.getY(i);
                if (phase == PH_INTRO) {
                    if (intro > 1f) phase = PH_MENU;
                    return true;
                }
                if (phase == PH_MISS) {
                    downY = y; lastY = y; dragged = false; msDown = true;
                    return true;
                }
                hit(x, y);
            } else if (a == MotionEvent.ACTION_MOVE && phase == PH_MISS && msDown) {
                float y = e.getY();
                if (Math.abs(y - downY) > 0.25f * u) dragged = true;
                if (dragged) msScroll -= (y - lastY);
                lastY = y;
            } else if (a == MotionEvent.ACTION_UP && phase == PH_MISS && msDown) {
                msDown = false;
                if (!dragged) hit(e.getX(), e.getY());
            } else if (a == MotionEvent.ACTION_CANCEL) {
                msDown = false;
            }
            return true;
        }

        void reg(int id, float x, float y, float w, float h) {
            Btn b = pool[nb];
            if (b == null) {
                b = new Btn();
                pool[nb] = b;
            }
            nb++;
            b.x = x; b.y = y; b.w = w; b.h = h; b.id = id;
        }

        void regClip(int id, float x, float y, float w, float h, float top, float bot) {
            float y0 = Math.max(y, top), y1 = Math.min(y + h, bot);
            if (y1 > y0) reg(id, x, y0, w, y1 - y0);
        }

        void hit(float x, float y) {
            for (int i = nb - 1; i >= 0; i--) {
                Btn b = pool[i];
                if (x >= b.x && x <= b.x + b.w && y >= b.y && y <= b.y + b.h) {
                    sClick.play();
                    onButton(b.id);
                    return;
                }
            }
        }

        void onButton(int id) {
            if (id >= 50 && id < 59) { claim(id - 50); return; }
            if (id >= 30 && id < 36) { jk = id - 30; save(); return; }
            if (id >= 40 && id < 46) { hm = id - 40; save(); return; }
            switch (id) {
                case 1: phase = PH_SEL; break;
                case 2: phase = PH_GARAGE; gview = bike; break;
                case 3: phase = PH_CHAR; break;
                case 4: phase = PH_MISS; msScroll = 0f; break;
                case 5: phase = PH_MENU; break;
                case 10:
                    if (phase == PH_GARAGE) gview = (gview + 5) % 6;
                    else { ch = (ch + 3) % 4; save(); }
                    break;
                case 11:
                    if (phase == PH_GARAGE) gview = (gview + 1) % 6;
                    else { ch = (ch + 1) % 4; save(); }
                    break;
                case 12: garageAction(); break;
                case 20: selMap = 0; break;
                case 21: selMap = 1; break;
                case 22: freeMode = false; break;
                case 23: freeMode = true; break;
                case 24: startRun(); break;
                case 60:
                    paused = true;
                    bL = false; bR = false; bGas = false; bNit = false; bBrk = false;
                    eng.stop();
                    break;
                case 61: paused = false; eng.start(); break;
                case 62: exitRun(); break;
                case 63: startRun(); break;
                case 64: phase = PH_MENU; eng.stop(); break;
                default: break;
            }
        }

        void claim(int i) {
            boolean done = progress(i) >= MS_TARGET[i];
            if ((claimed & (1 << i)) != 0) toast("Sudah diklaim");
            else if (!done) toast("Misi belum selesai");
            else {
                claimed |= 1 << i;
                coins += MS_REWARD[i];
                save();
                sWin.play();
                toast("+" + num(MS_REWARD[i]) + " koin!");
            }
        }

        void garageAction() {
            int i = gview;
            if ((owned & (1 << i)) != 0) {
                bike = i;
                save();
                toast("Motor dipakai: " + M_NAME[i]);
            } else if (coins >= M_PRICE[i]) {
                coins -= M_PRICE[i];
                owned |= 1 << i;
                bike = i;
                save();
                sWin.play();
                toast("Berhasil membeli " + M_NAME[i] + "!");
            } else {
                toast("Koin belum cukup, butuh " + num(M_PRICE[i] - coins) + " lagi");
            }
        }

        boolean back() {
            if (phase == PH_INTRO) { phase = PH_MENU; return true; }
            if (phase == PH_MENU) return false;
            if (phase == PH_PLAY) {
                if (playState == PS_DONE) { phase = PH_MENU; eng.stop(); }
                else if (paused) { paused = false; eng.start(); }
                else onButton(60);
                return true;
            }
            phase = PH_MENU;
            return true;
        }

        void pauseGame() {
            if (phase == PH_PLAY && playState != PS_DONE) onButton(60);
            else eng.stop();
            save();
        }

        // ---------- logika balapan ----------
        void startRun() {
            phase = PH_PLAY; playState = PS_COUNT; paused = false; won = false;
            dist = 0f; v = 0f; px = 0.25f; lean = 0f; nitro = M_NIT[bike]; nitroOn = false;
            crashT = 0f; shakeT = 0f; invT = 0f; raceT = 0f; goT = 0f;
            countT = 3.99f; lastSec = 4; maxKmhRun = 0f; reward = 0;
            traffic.clear(); birds.clear(); dust.clear();
            spawnT = 0.6f; birdT = 2f; laneT = 0f;
            aiOn = !freeMode;
            if (aiOn) initAi();
            if (selMap == 0) {
                for (float z = 45f; z < 250f; z += 32f + rnd.nextFloat() * 18f) spawnCar(z);
            }
            save();
            eng.start();
        }

        void initAi() {
            aiTop = (M_TOP[bike] / 3.6f) * (0.93f + rnd.nextFloat() * 0.11f);
            aiAcc = M_ACC[bike] * (0.9f + rnd.nextFloat() * 0.16f);
            aiBike = rnd.nextInt(6); aiJ = rnd.nextInt(6); aiH = rnd.nextInt(6);
            aiFem = rnd.nextBoolean();
            aiZ = 0f; aiV = 0f; aiLat = -0.25f; aiTgt = -0.25f; aiLean = 0f;
            aiNitT = 0f; aiNextNit = 4f + rnd.nextFloat() * 4f; aiMist = 0f;
        }

        void spawnCar(float z) {
            float lat = LANES[rnd.nextInt(4)];
            for (int i = 0; i < traffic.size(); i++) {
                float[] k = traffic.get(i);
                if (Math.abs(k[1] - lat) < 0.1f && Math.abs(k[0] - z) < 30f) return;
            }
            int type = rnd.nextInt(10) < 3 ? 1 : 0;
            float sp2 = type == 1 ? 15f + rnd.nextFloat() * 8f : 20f + rnd.nextFloat() * 12f;
            traffic.add(new float[]{z, lat, sp2, type, rnd.nextInt(CAR_COL.length)});
        }

        float gapAhead(float lat, float z) {
            float best = 90f;
            gapSpd = 99f;
            for (int i = 0; i < traffic.size(); i++) {
                float[] k = traffic.get(i);
                if (Math.abs(k[1] - lat) < 0.3f) {
                    float g = k[0] - z;
                    if (g > 0f && g < best) { best = g; gapSpd = k[2]; }
                }
            }
            return best;
        }

        float curveAt(float wz) {
            float f = Math.max(0f, Math.min(1f, wz / 250f));
            float amp = selMap == 1 ? 1.0f : 0.75f;
            return f * amp * (float) (0.7 * Math.sin(wz * 0.0042) + 0.3 * Math.sin(wz * 0.0011 + 1.3));
        }

        void endRunStats() {
            totDist += (long) dist;
            if ((int) maxKmhRun > maxKmh) maxKmh = (int) maxKmhRun;
        }

        void finish(boolean win) {
            playState = PS_DONE;
            won = win;
            reward = win ? 600 : 150;
            coins += reward;
            if (win) wins++;
            if (selMap == 1) dRaces++; else tRaces++;
            endRunStats();
            save();
            (win ? sWin : sLose).play();
            bL = false; bR = false; bGas = false; bNit = false; bBrk = false;
        }

        void exitRun() {
            if (playState != PS_DONE) {
                endRunStats();
                if (freeMode) {
                    reward = (int) (dist / 10f);
                    coins += reward;
                    toast("Jalan bebas selesai: +" + reward + " koin");
                }
            }
            save();
            eng.stop();
            paused = false;
            phase = PH_MENU;
        }

        void updateAi(float dt) {
            if (!aiOn || playState != PS_RUN) return;
            aiNextNit -= dt;
            if (aiNextNit <= 0f) { aiNitT = 2.2f; aiNextNit = 7f + rnd.nextFloat() * 5f; }
            boolean nit = aiNitT > 0f;
            if (nit) aiNitT -= dt;
            if (aiMist > 0f) aiMist -= dt;
            else if (rnd.nextFloat() < dt * 0.1f) aiMist = 0.8f;
            float vmax = aiTop * (nit ? 1.18f : 1f) * (aiMist > 0f ? 0.87f : 1f);
            if (selMap == 0) {
                laneT -= dt;
                if (laneT <= 0f) {
                    laneT = 0.3f;
                    float bestScore = -1f, bestLane = aiTgt;
                    for (int i = 0; i < 4; i++) {
                        float L = LANES[i];
                        if (Math.abs(L - aiLat) > 0.55f) continue;
                        float sc = gapAhead(L, aiZ) + (Math.abs(L - aiLat) < 0.15f ? 18f : 0f);
                        if (sc > bestScore) { bestScore = sc; bestLane = L; }
                    }
                    aiTgt = bestLane;
                }
                float g = gapAhead(aiLat, aiZ);
                if (g < 18f) vmax = Math.min(vmax, gapSpd * 0.96f);
            }
            float a = aiAcc * (1f - (float) Math.pow(Math.min(1f, aiV / vmax), 1.6f));
            if (aiV > vmax) a = -18f;
            aiV = Math.max(0f, aiV + a * dt);
            float dl = aiTgt - aiLat, mv = 1.1f * dt;
            float st = Math.max(-mv, Math.min(mv, dl));
            aiLat += st;
            aiLean += (st / Math.max(dt, 0.001f) * 0.6f - aiLean) * Math.min(1f, dt * 8f);
            aiZ += aiV * dt;
        }

        void spawnDust() {
            int n = (int) (v / 9f) + 1;
            for (int i = 0; i < n && dust.size() < 220; i++) {
                float side = rnd.nextFloat() - 0.5f;
                float m = 0.7f + rnd.nextFloat() * 0.6f;
                dust.add(new float[]{W / 2f + side * bs * 0.45f, yb - bs * 0.08f,
                        side * u * 2.5f + (rnd.nextFloat() - 0.5f) * u,
                        -(0.6f + rnd.nextFloat() * 1.8f) * u, m, m, (0.25f + rnd.nextFloat() * 0.4f) * u});
            }
        }

        void updatePlay(float dt) {
            if (shakeT > 0f) shakeT -= dt;
            if (crashT > 0f) crashT -= dt;
            if (invT > 0f) invT -= dt;
            if (goT > 0f) goT -= dt;
            float top = M_TOP[bike] / 3.6f;
            bgOff += curveAt(dist) * v * dt * 0.6f;

            if (playState == PS_COUNT) {
                countT -= dt;
                int sec = (int) Math.ceil(countT);
                if (sec != lastSec && sec >= 1 && sec <= 3) { lastSec = sec; sBeep.play(); }
                if (countT <= 0f) { playState = PS_RUN; goT = 1f; raceT = 0f; sGo.play(); }
                eng.rate(bGas ? 1.5f : 0.75f);
                return;
            }

            boolean ctrl = playState == PS_RUN;
            boolean gas = ctrl && bGas, brk = ctrl && bBrk;
            boolean wasN = nitroOn;
            nitroOn = ctrl && bNit && nitro > 0.02f && v > 6f;
            if (nitroOn) {
                nitro -= dt;
                if (!wasN) sNitro.play();
            } else if (nitro < M_NIT[bike]) {
                nitro = Math.min(M_NIT[bike], nitro + dt * 0.15f);
            }
            float steer = ctrl ? ((bR ? 1f : 0f) - (bL ? 1f : 0f)) : 0f;
            boolean sand = selMap == 1 && Math.abs(px) > 0.97f;
            float vmax = top * (nitroOn ? 1.22f : 1f);
            if (sand) vmax = Math.min(vmax, top * 0.5f);
            float a;
            if (gas) {
                a = M_ACC[bike] * (1f - (float) Math.pow(Math.min(1f, v / vmax), 1.6f)) + (nitroOn ? M_ACC[bike] * 0.7f : 0f);
            } else {
                a = playState == PS_DONE ? -10f : -3f;
            }
            if (brk) a -= 28f;
            if (v > vmax) a -= 22f;
            v = Math.max(0f, v + a * dt);
            float spf = Math.min(1f, v / 18f);
            px += steer * M_HND[bike] * dt * (0.25f + 0.75f * spf);
            px -= curveAt(dist) * (v / 50f) * dt * 0.55f;
            lean += (steer - lean) * Math.min(1f, dt * 9f);
            if (selMap == 0) {
                if (px > 1.06f) { px = 1.06f; v = Math.max(0f, v - 25f * dt); shakeT = 0.15f; }
                if (px < -1.06f) { px = -1.06f; v = Math.max(0f, v - 25f * dt); shakeT = 0.15f; }
            } else {
                px = Math.max(-2.4f, Math.min(2.4f, px));
            }
            dist += v * dt;
            if (ctrl) raceT += dt;
            float kmhNow = v * 3.6f;
            if (kmhNow > maxKmhRun) maxKmhRun = kmhNow;

            // debu pasir
            if (sand && v > 3f) spawnDust();
            for (int i = dust.size() - 1; i >= 0; i--) {
                float[] d = dust.get(i);
                d[4] -= dt;
                if (d[4] <= 0f) { dust.remove(i); continue; }
                d[0] += d[2] * dt;
                d[1] += d[3] * dt;
                d[3] *= (1f - dt * 1.2f);
            }

            // lalu lintas tol
            if (selMap == 0) {
                spawnT -= dt;
                if (spawnT <= 0f) {
                    if (traffic.size() < 14) spawnCar(dist + 230f + rnd.nextFloat() * 40f);
                    spawnT = 0.5f + rnd.nextFloat() * 0.7f;
                }
                for (int i = traffic.size() - 1; i >= 0; i--) {
                    float[] k = traffic.get(i);
                    k[0] += k[2] * dt;
                    if (k[0] < dist - 40f) { traffic.remove(i); continue; }
                    if (invT <= 0f && ctrl) {
                        float rz = k[0] - dist;
                        float cw = (k[3] == 1f ? 0.22f : 0.19f) + 0.09f;
                        if (rz > -1.2f && rz < 2.6f && Math.abs(k[1] - px) < cw) {
                            crashT = 0.9f; invT = 1.0f; shakeT = 0.5f;
                            v = Math.min(v, k[2] * 0.6f);
                            px += (px >= k[1] ? 1f : -1f) * 0.18f;
                            nitroOn = false;
                            sCrash.play();
                        }
                    }
                }
                // burung menyeberang
                birdT -= dt;
                if (birdT <= 0f && birds.size() < 5) {
                    float dir = rnd.nextBoolean() ? 1f : -1f;
                    birds.add(new float[]{dist + 70f + rnd.nextFloat() * 140f, -dir * 3.2f, dir,
                            0.45f + rnd.nextFloat() * 0.55f, rnd.nextFloat() * 6f, 0.9f + rnd.nextFloat() * 0.5f});
                    birdT = 1.5f + rnd.nextFloat() * 2.5f;
                }
                for (int i = birds.size() - 1; i >= 0; i--) {
                    float[] b = birds.get(i);
                    b[1] += b[2] * b[5] * dt;
                    if (Math.abs(b[1]) > 3.5f || b[0] < dist - 10f) birds.remove(i);
                }
            }

            updateAi(dt);
            if (aiOn && ctrl) {
                float rel = aiZ - dist;
                if (Math.abs(rel) < 1.8f && Math.abs(aiLat - px) < 0.2f) {
                    float dir = px >= aiLat ? 1f : -1f;
                    px += dir * 0.04f;
                    aiLat -= dir * 0.04f;
                }
                if (dist >= LEN) finish(true);
                else if (aiZ >= LEN) finish(false);
            }

            eng.rate(0.7f + 1.9f * Math.min(1f, v / top) + (bGas ? 0.12f : 0f) + (nitroOn ? 0.25f : 0f));
            if (playState == PS_DONE && v < 0.5f) eng.stop();
        }

        // ---------- helper gambar ----------
        void fil(int col) {
            p.setShader(null);
            p.setStyle(Paint.Style.FILL);
            p.setColor(col);
        }

        void fr(Canvas c, float x0, float y0, float x1, float y1, int col) {
            fil(col);
            c.drawRect(x0, y0, x1, y1, p);
        }

        void rrect(Canvas c, float x, float y, float w, float h, float r, int col) {
            fil(col);
            rf.set(x, y, x + w, y + h);
            c.drawRoundRect(rf, r, r, p);
        }

        void oval(Canvas c, float cx, float cy, float rx, float ry, int col) {
            fil(col);
            rf.set(cx - rx, cy - ry, cx + rx, cy + ry);
            c.drawOval(rf, p);
        }

        void circ(Canvas c, float cx, float cy, float r, int col) {
            fil(col);
            c.drawCircle(cx, cy, r, p);
        }

        void line(Canvas c, float x0, float y0, float x1, float y1, float w, int col) {
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(w);
            p.setColor(col);
            c.drawLine(x0, y0, x1, y1, p);
            p.setStyle(Paint.Style.FILL);
        }

        void poly(Canvas c, int col, float... pts) {
            fil(col);
            path.reset();
            path.moveTo(pts[0], pts[1]);
            for (int i = 2; i + 1 < pts.length; i += 2) path.lineTo(pts[i], pts[i + 1]);
            path.close();
            c.drawPath(path, p);
        }

        void txt(Canvas c, String s, float x, float y, float size, int col, Paint.Align a) {
            fil(col);
            p.setTextSize(size);
            p.setTextAlign(a);
            c.drawText(s, x, y, p);
        }

        float tw(String s, float size) {
            p.setTextSize(size);
            return p.measureText(s);
        }

        void gradRect(Canvas c, float x, float y, float w, float h, float r, int c0, int c1, boolean vert) {
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(x, y, vert ? x : x + w, vert ? y + h : y, c0, c1, Shader.TileMode.CLAMP));
            rf.set(x, y, x + w, y + h);
            c.drawRoundRect(rf, r, r, p);
            p.setShader(null);
        }

        void btn(Canvas c, String label, int id, float x, float y, float w, float h, int c0, int c1, boolean off) {
            reg(id, x, y, w, h);
            gradRect(c, x, y, w, h, h * 0.3f, off ? 0xFF555560 : c0, off ? 0xFF454550 : c1, true);
            rrect(c, x + h * 0.1f, y + h * 0.08f, w - h * 0.2f, h * 0.3f, h * 0.2f, 0x22FFFFFF);
            float sz = h * 0.42f;
            float wd = tw(label, sz);
            if (wd > w * 0.9f) sz = sz * w * 0.9f / wd;
            txt(c, label, x + w / 2f, y + h / 2f + sz * 0.35f, sz, WHITE, CENTER);
        }

        void arrowBtn(Canvas c, int id, float x, float y, float s, boolean left) {
            reg(id, x, y, s, s);
            gradRect(c, x, y, s, s, s * 0.3f, 0xFF3A3560, 0xFF26223F, true);
            float cx = x + s / 2f, cy = y + s / 2f, a = s * 0.2f;
            if (left) poly(c, WHITE, cx + a * 0.8f, cy - a * 1.3f, cx - a, cy, cx + a * 0.8f, cy + a * 1.3f);
            else poly(c, WHITE, cx - a * 0.8f, cy - a * 1.3f, cx + a, cy, cx - a * 0.8f, cy + a * 1.3f);
        }

        void swatch(Canvas c, int id, float cx, float cy, float r, int col, boolean sel) {
            reg(id, cx - r, cy - r, r * 2f, r * 2f);
            circ(c, cx, cy, r, col);
            if (sel) {
                p.setShader(null);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(r * 0.22f);
                p.setColor(WHITE);
                c.drawCircle(cx, cy, r * 1.25f, p);
                p.setStyle(Paint.Style.FILL);
            }
        }

        void statBar(Canvas c, String label, float f, float x, float y, float w) {
            txt(c, label, x, y + 0.32f * u, 0.42f * u, TXT2, LEFT);
            float bx = x + 3.3f * u, bw = w - 3.3f * u;
            rrect(c, bx, y, bw, 0.38f * u, 0.19f * u, 0x33FFFFFF);
            gradRect(c, bx, y, Math.max(0.2f * u, bw * clamp01(f)), 0.38f * u, 0.19f * u, ORANGE, GOLD, false);
        }

        void coinsTop(Canvas c) {
            String s = num(coins);
            float sz = 0.65f * u;
            float w = tw(s, sz) + 1.8f * u;
            rrect(c, W - 0.5f * u - w, 0.35f * u, w, 1.0f * u, 0.5f * u, 0x88000000);
            circ(c, W - 0.5f * u - w + 0.55f * u, 0.85f * u, 0.3f * u, GOLD);
            circ(c, W - 0.5f * u - w + 0.55f * u, 0.85f * u, 0.18f * u, 0xFFFFE082);
            txt(c, s, W - 0.8f * u, 1.08f * u, sz, WHITE, RIGHT);
        }

        void drawToast(Canvas c) {
            if (toastT <= 0f || phase == PH_INTRO) return;
            float a = clamp01(toastT * 2f);
            float fs = 0.48f * u;
            float w = tw(toast, fs) + 1.4f * u;
            rrect(c, (W - w) / 2f, H - 1.7f * u, w, 1.2f * u, 0.6f * u, al(0xEE000000, a));
            txt(c, toast, W / 2f, H - 0.9f * u, fs, al(WHITE, a), CENTER);
        }

        // ---------- kaktus dan objek pinggir jalan ----------
        void drawCactus(Canvas c, float x, float gy, float h, int var) {
            if (h < 3f) return;
            float w = h * 0.22f;
            int g1 = 0xFF2E7D32, g2 = 0xFF4CAF50;
            oval(c, x, gy, h * 0.3f, h * 0.05f, 0x33000000);
            rrect(c, x - w / 2f, gy - h, w, h, w / 2f, g1);
            rrect(c, x - w * 0.15f, gy - h * 0.97f, w * 0.2f, h * 0.9f, w * 0.1f, g2);
            if (var != 1) {
                rrect(c, x - w * 1.7f, gy - h * 0.55f, w * 1.3f, w * 0.7f, w * 0.35f, g1);
                rrect(c, x - w * 1.7f, gy - h * 0.8f, w * 0.7f, h * 0.32f, w * 0.35f, g1);
            }
            if (var != 2) {
                rrect(c, x + w * 0.4f, gy - h * 0.42f, w * 1.3f, w * 0.7f, w * 0.35f, g1);
                rrect(c, x + w * 1.0f, gy - h * 0.68f, w * 0.7f, h * 0.34f, w * 0.35f, g1);
            }
        }

        void drawRock(Canvas c, float x, float gy, float h) {
            if (h < 2f) return;
            oval(c, x, gy - h * 0.4f, h * 1.1f, h * 0.55f, 0xFF8D6E4A);
            oval(c, x - h * 0.2f, gy - h * 0.55f, h * 0.55f, h * 0.25f, 0xFFB08A5E);
        }

        void drawLamp(Canvas c, float x, float gy, float h, int dir) {
            if (h < 3f) return;
            float pw = Math.max(1f, h * 0.035f);
            fr(c, x - pw, gy - h, x + pw, gy, 0xFF9AA0A6);
            fr(c, x, gy - h, x + dir * h * 0.32f, gy - h + pw * 2f, 0xFF9AA0A6);
            rrect(c, x + dir * h * 0.32f - h * 0.06f, gy - h, h * 0.12f, h * 0.05f, h * 0.02f, 0xFFFFF2B0);
        }

        void drawTree(Canvas c, float x, float gy, float h) {
            if (h < 3f) return;
            fr(c, x - h * 0.05f, gy - h * 0.4f, x + h * 0.05f, gy, 0xFF5D4037);
            circ(c, x, gy - h * 0.65f, h * 0.3f, 0xFF1B5E20);
            circ(c, x - h * 0.2f, gy - h * 0.5f, h * 0.22f, 0xFF2E7D32);
            circ(c, x + h * 0.2f, gy - h * 0.5f, h * 0.22f, 0xFF2E7D32);
        }

        void drawPost(Canvas c, float x, float gy, float half) {
            float h = 0.07f * half;
            if (h < 1.5f) return;
            fr(c, x - h * 0.2f, gy - h, x + h * 0.2f, gy, 0xFF7A8087);
        }

        void drawSign(Canvas c, float x, float gy, float half, int km) {
            float h = 0.6f * half;
            if (h < 6f) return;
            fr(c, x - 0.25f * half, gy - h, x - 0.23f * half, gy, 0xFF8A9096);
            fr(c, x + 0.23f * half, gy - h, x + 0.25f * half, gy, 0xFF8A9096);
            rrect(c, x - 0.3f * half, gy - h - 0.3f * half, 0.6f * half, 0.3f * half, 0.03f * half, 0xFF0B7A3E);
            if (half > 40f) txt(c, "KM " + km, x, gy - h - 0.1f * half, 0.12f * half, WHITE, CENTER);
        }

        void drawCar(Canvas c, float x, float gy, float w, int col, int type) {
            if (w < 3f) {
                fr(c, x - w / 2f, gy - w * 0.7f, x + w / 2f, gy, col);
                return;
            }
            float h = type == 1 ? w * 1.05f : w * 0.78f;
            oval(c, x, gy, w * 0.6f, w * 0.07f, 0x55000000);
            rrect(c, x - w * 0.5f, gy - h * 0.2f, w * 0.15f, h * 0.2f, w * 0.03f, 0xFF101010);
            rrect(c, x + w * 0.35f, gy - h * 0.2f, w * 0.15f, h * 0.2f, w * 0.03f, 0xFF101010);
            if (type == 1) {
                rrect(c, x - w * 0.5f, gy - h, w, h * 0.82f, w * 0.04f, col);
                fr(c, x - w * 0.01f, gy - h, x + w * 0.01f, gy - h * 0.2f, 0x44000000);
                rrect(c, x - w * 0.5f, gy - h * 0.2f, w, h * 0.08f, w * 0.02f, 0xFF2A2A2A);
                rrect(c, x - w * 0.45f, gy - h * 0.36f, w * 0.14f, h * 0.08f, w * 0.02f, 0xFFFF1744);
                rrect(c, x + w * 0.31f, gy - h * 0.36f, w * 0.14f, h * 0.08f, w * 0.02f, 0xFFFF1744);
            } else {
                rrect(c, x - w * 0.5f, gy - h * 0.66f, w, h * 0.5f, w * 0.1f, col);
                poly(c, mix(col, 0xFF000000, 0.25f), x - w * 0.42f, gy - h * 0.64f, x - w * 0.32f, gy - h,
                        x + w * 0.32f, gy - h, x + w * 0.42f, gy - h * 0.64f);
                poly(c, 0xFF1C2833, x - w * 0.34f, gy - h * 0.68f, x - w * 0.27f, gy - h * 0.94f,
                        x + w * 0.27f, gy - h * 0.94f, x + w * 0.34f, gy - h * 0.68f);
                rrect(c, x - w * 0.46f, gy - h * 0.52f, w * 0.2f, h * 0.09f, w * 0.02f, 0xFFFF1744);
                rrect(c, x + w * 0.26f, gy - h * 0.52f, w * 0.2f, h * 0.09f, w * 0.02f, 0xFFFF1744);
                rrect(c, x - w * 0.1f, gy - h * 0.4f, w * 0.2f, h * 0.1f, w * 0.01f, 0xFFF4F4F4);
            }
        }

        void drawBird(Canvas c, float x, float y, float sz, float ph) {
            if (sz < 2f) return;
            float fl = (float) Math.sin(ph);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeWidth(Math.max(1.5f, sz * 0.13f));
            p.setColor(0xFF2B2B2B);
            path.reset();
            path.moveTo(x - sz, y + sz * (0.05f - 0.25f * fl));
            path.lineTo(x - sz * 0.5f, y - sz * (0.2f + 0.3f * fl));
            path.lineTo(x, y);
            path.lineTo(x + sz * 0.5f, y - sz * (0.2f + 0.3f * fl));
            path.lineTo(x + sz, y + sz * (0.05f - 0.25f * fl));
            c.drawPath(path, p);
            p.setStyle(Paint.Style.FILL);
            oval(c, x, y + sz * 0.05f, sz * 0.18f, sz * 0.12f, 0xFF2B2B2B);
        }

        // ---------- motor dan pembalap (tampak belakang) ----------
        void flameAt(Canvas c, float x, float y, float tt) {
            float f = 1f + 0.35f * (float) Math.sin(tt * 45f);
            circ(c, x, y, 0.13f * f, 0x55FF8A00);
            circ(c, x, y, 0.085f * f, 0xCCFFB300);
            circ(c, x, y, 0.045f * f, 0xFFFFFFFF);
        }

        void drawBike(Canvas c, float ax, float ay, float s, int mi, int jkI, int hmI, boolean fem,
                      float lean, float wph, boolean flame, float tt) {
            boolean sport = M_TYPE[mi] == 0;
            int c1 = M_C1[mi], c2 = M_C2[mi];
            int suit = COL[jkI], suitD = mix(suit, 0xFF000000, 0.3f), helm = COL[hmI];
            c.save();
            c.translate(ax, ay);
            c.scale(s, s);
            oval(c, 0f, 0.01f, 0.42f, 0.07f, 0x55000000);
            c.rotate(lean * 9f);
            float tireW = mi == 0 ? 0.15f : (mi == 5 ? 0.14f : (mi == 1 ? 0.12f : 0.10f));
            float tireH = sport ? 0.62f : 0.5f;
            rrect(c, -tireW, -tireH, tireW * 2f, tireH, 0.05f, 0xFF151515);
            for (int k = 0; k < 4; k++) {
                float yy = -tireH + (((k + wph) % 4f) / 4f) * tireH;
                line(c, -tireW + 0.025f, yy, tireW - 0.025f, yy, 0.014f, 0x55909090);
            }
            float hy;
            if (sport) {
                rrect(c, 0.16f, -0.44f, 0.12f, 0.08f, 0.04f, 0xFFB5BCC4);
                rrect(c, 0.24f, -0.45f, 0.05f, 0.10f, 0.025f, 0xFF3A3F45);
                if (mi == 0) {
                    rrect(c, -0.28f, -0.44f, 0.12f, 0.08f, 0.04f, 0xFFB5BCC4);
                    rrect(c, -0.29f, -0.45f, 0.05f, 0.10f, 0.025f, 0xFF3A3F45);
                }
                rrect(c, -0.2f, -0.6f, 0.4f, 0.16f, 0.06f, 0xFF1E1E22);
                poly(c, c1, -0.19f, -0.6f, 0.19f, -0.6f, 0.11f, -0.93f, -0.11f, -0.93f);
                rrect(c, -0.025f, -0.92f, 0.05f, 0.3f, 0.01f, c2);
                if (mi == 5) {
                    rrect(c, -0.11f, -0.86f, 0.04f, 0.22f, 0.01f, 0xFF1565C0);
                    rrect(c, 0.07f, -0.86f, 0.04f, 0.22f, 0.01f, 0xFF1565C0);
                }
                rrect(c, -0.09f, -0.8f, 0.18f, 0.045f, 0.02f, 0xFFFF1744);
                rrect(c, -0.065f, -0.72f, 0.13f, 0.065f, 0.01f, 0xFFF4F4F4);
                oval(c, 0f, -0.93f, 0.15f, 0.05f, 0xFF1B1B1B);
                rrect(c, -0.22f, -1.04f, 0.44f, 0.2f, 0.08f, suitD);
                poly(c, suit, -0.2f, -1.0f, 0.2f, -1.0f, 0.23f, -1.3f, -0.23f, -1.3f);
                rrect(c, -0.025f, -1.28f, 0.05f, 0.27f, 0.01f, mix(suit, 0xFFFFFFFF, 0.35f));
                oval(c, 0f, -1.3f, 0.26f, 0.09f, suit);
                line(c, -0.23f, -1.27f, -0.35f, -1.12f, 0.1f, suit);
                line(c, 0.23f, -1.27f, 0.35f, -1.12f, 0.1f, suit);
                circ(c, -0.36f, -1.1f, 0.055f, 0xFF111111);
                circ(c, 0.36f, -1.1f, 0.055f, 0xFF111111);
                hy = -1.43f;
                if (flame) {
                    flameAt(c, 0.25f, -0.4f, tt);
                    if (mi == 0) flameAt(c, -0.25f, -0.4f, tt);
                }
            } else {
                float bw = mi == 2 ? 0.22f : (mi == 3 ? 0.24f : 0.27f);
                rrect(c, -bw, -0.88f, bw * 2f, 0.46f, 0.1f, c1);
                rrect(c, -bw, -0.88f, bw * 2f, 0.06f, 0.03f, c2);
                if (mi == 2) {
                    rrect(c, -0.17f, -0.72f, 0.11f, 0.06f, 0.02f, 0xFFFF1744);
                    rrect(c, 0.06f, -0.72f, 0.11f, 0.06f, 0.02f, 0xFFFF1744);
                } else if (mi == 3) {
                    line(c, -0.15f, -0.8f, -0.09f, -0.6f, 0.045f, 0xFFFF1744);
                    line(c, 0.15f, -0.8f, 0.09f, -0.6f, 0.045f, 0xFFFF1744);
                    rrect(c, -bw, -0.5f, bw * 2f, 0.05f, 0.02f, c2);
                } else {
                    rrect(c, -0.21f, -0.74f, 0.42f, 0.05f, 0.02f, 0xFFFF1744);
                }
                rrect(c, -0.065f, -0.58f, 0.13f, 0.065f, 0.01f, 0xFFF4F4F4);
                rrect(c, -0.17f, -0.96f, 0.34f, 0.05f, 0.025f, 0xFF2A2A2A);
                rrect(c, bw - 0.02f, -0.36f, 0.13f, 0.07f, 0.03f, 0xFFB5BCC4);
                rrect(c, -0.4f, -0.96f, 0.15f, 0.56f, 0.06f, suit);
                rrect(c, 0.25f, -0.96f, 0.15f, 0.56f, 0.06f, suit);
                rrect(c, -0.42f, -0.43f, 0.19f, 0.1f, 0.04f, 0xFF222222);
                rrect(c, 0.23f, -0.43f, 0.19f, 0.1f, 0.04f, 0xFF222222);
                rrect(c, -0.21f, -1.17f, 0.42f, 0.3f, 0.08f, suitD);
                poly(c, suit, -0.2f, -1.15f, 0.2f, -1.15f, 0.22f, -1.52f, -0.22f, -1.52f);
                rrect(c, -0.025f, -1.5f, 0.05f, 0.33f, 0.01f, mix(suit, 0xFFFFFFFF, 0.35f));
                oval(c, 0f, -1.52f, 0.25f, 0.09f, suit);
                line(c, -0.23f, -1.47f, -0.37f, -1.3f, 0.1f, suit);
                line(c, 0.23f, -1.47f, 0.37f, -1.3f, 0.1f, suit);
                circ(c, -0.38f, -1.28f, 0.055f, 0xFF111111);
                circ(c, 0.38f, -1.28f, 0.055f, 0xFF111111);
                hy = -1.66f;
                if (flame) flameAt(c, bw + 0.1f, -0.33f, tt);
            }
            circ(c, 0f, hy, 0.15f, helm);
            rrect(c, -0.02f, hy - 0.14f, 0.04f, 0.2f, 0.01f, 0xFFFFFFFF);
            rrect(c, -0.06f, hy + 0.04f, 0.12f, 0.03f, 0.015f, 0x55000000);
            if (fem) oval(c, (float) Math.sin(tt * 9f) * 0.03f, hy + 0.2f, 0.05f, 0.13f, 0xFF3B2A20);
            c.restore();
        }

        // ---------- dunia 3D semu ----------
        void calcCurve() {
            float xw = 0f, dxw = 0f, zPrev = 0f;
            for (int k = rows - 1; k >= 0; k--) {
                float yc = hz + k * step + step * 0.5f;
                float tt = Math.max((yc - hz) / span, 0.003f);
                float z = CB * (1f / tt - 1f);
                if (k < rows - 1) {
                    float dz = Math.min(40f, z - zPrev);
                    if (z < 300f) dxw += curveAt(dist + z) * CURVE_K * dz;
                    xw += dxw * dz;
                }
                xwT[k] = xw;
                zPrev = z;
            }
            xwP = xwT[Math.min(rows - 1, kp)];
        }

        float xwAt(float z) {
            float tt = CB / (z + CB);
            int k = (int) (tt * span / step);
            k = Math.max(0, Math.min(rows - 1, k));
            return xwT[k] - xwP;
        }

        void ridge(Canvas c, float off, float amp, float freq, int col) {
            path.reset();
            path.moveTo(0f, hz + 2f);
            for (float x = 0f; x <= W + 20f; x += 20f) {
                float wx = x + off;
                float y = hz - H * amp * (0.55f + 0.30f * (float) Math.sin(wx / (H * freq))
                        + 0.15f * (float) Math.sin(wx / (H * freq * 0.37f) + 1f));
                path.lineTo(x, y);
            }
            path.lineTo(W + 20f, hz + 2f);
            path.close();
            fil(col);
            c.drawPath(path, p);
        }

        void drawSky(Canvas c) {
            p.setStyle(Paint.Style.FILL);
            p.setShader(skySh[selMap]);
            c.drawRect(0f, 0f, W, hz + 2f, p);
            p.setShader(null);
            if (selMap == 1) {
                circ(c, W * 0.68f, hz - H * 0.1f, H * 0.2f, 0x33FFF3C4);
                circ(c, W * 0.68f, hz - H * 0.1f, H * 0.13f, 0xFFFFF3C4);
                ridge(c, bgOff * 0.3f, 0.07f, 3.0f, 0xFFE3A650);
                ridge(c, bgOff * 0.6f + 400f, 0.045f, 1.8f, 0xFFD38E3A);
            } else {
                circ(c, W * 0.8f, hz - H * 0.2f, H * 0.07f, 0xFFFFF8D0);
                for (int i = 0; i < 4; i++) {
                    float cx = ((i * W * 0.31f + t * u * 0.5f) % (W + 8f * u)) - 4f * u;
                    float cy = hz * (0.2f + 0.15f * (i % 3));
                    oval(c, cx, cy, 1.8f * u, 0.5f * u, 0xCCFFFFFF);
                    oval(c, cx + 1.1f * u, cy - 0.2f * u, 1.2f * u, 0.45f * u, 0xCCFFFFFF);
                }
                ridge(c, bgOff * 0.3f, 0.09f, 3.2f, 0xFF8DBF9A);
                ridge(c, bgOff * 0.6f + 400f, 0.05f, 1.9f, 0xFF5E9F6B);
            }
        }

        void drawRows(Canvas c) {
            boolean race = phase == PH_PLAY && !freeMode;
            int gA = selMap == 1 ? 0xFFE4B665 : 0xFF2E7D32;
            int gB = selMap == 1 ? 0xFFDDAD58 : 0xFF338A37;
            for (int k = 0; k < rows; k++) {
                float y0 = hz + k * step, y1 = y0 + step + 1f;
                float tt = (y0 + step * 0.5f - hz) / span;
                float z = CB * (1f / tt - 1f);
                float wz = dist + z;
                boolean s = (((long) Math.floor(wz / 5f)) & 1L) == 0L;
                fr(c, 0f, y0, W, y1, s ? gA : gB);
                if (tt < 0.02f) continue;
                float half = tt * RH;
                float cx = W / 2f + (xwT[k] - xwP - px) * half;
                float lw = Math.max(1f, half * 0.02f);
                boolean dash = (((long) Math.floor(wz / 7f)) & 1L) == 0L;
                if (selMap == 0) {
                    fr(c, cx - half * 1.13f, y0, cx - half * 1.04f, y1, 0xFFAEB4BA);
                    fr(c, cx + half * 1.04f, y0, cx + half * 1.13f, y1, 0xFFAEB4BA);
                    fr(c, cx - half * 1.04f, y0, cx - half, y1, 0xFF70757B);
                    fr(c, cx + half, y0, cx + half * 1.04f, y1, 0xFF70757B);
                    fr(c, cx - half, y0, cx + half, y1, s ? 0xFF4B4B52 : 0xFF47474E);
                    fr(c, cx - half + lw, y0, cx - half + lw * 3f, y1, WHITE);
                    fr(c, cx + half - lw * 3f, y0, cx + half - lw, y1, WHITE);
                } else {
                    fr(c, cx - half * 1.09f, y0, cx + half * 1.09f, y1, 0xFFA9783A);
                    fr(c, cx - half, y0, cx + half, y1, s ? 0xFF3F3F45 : 0xFF3A3A40);
                    fr(c, cx - half + lw, y0, cx - half + lw * 3f, y1, 0xFFF2C94C);
                    fr(c, cx + half - lw * 3f, y0, cx + half - lw, y1, 0xFFF2C94C);
                }
                if (dash) {
                    for (int i = -1; i <= 1; i++) {
                        float lx = cx + i * 0.5f * half;
                        fr(c, lx - lw, y0, lx + lw, y1, 0xFFF1F1F1);
                    }
                }
                if (race) {
                    float base = -1f;
                    if (wz >= LEN && wz < LEN + 2.4f) base = LEN;
                    else if (wz >= 0f && wz < 1.8f) base = 0f;
                    if (base >= 0f) {
                        int row = (int) Math.floor((wz - base) / 1.2f);
                        for (int i = 0; i < 10; i++) {
                            float l0 = -1f + i * 0.2f;
                            boolean bk = ((i + row) & 1) == 0;
                            fr(c, cx + l0 * half, y0, cx + (l0 + 0.2f) * half, y1, bk ? WHITE : 0xFF111111);
                        }
                    }
                }
            }
        }

        void drawScenery(Canvas c) {
            long n0 = (long) Math.floor(dist / 14f);
            for (int i = 19; i >= 0; i--) {
                long n = n0 + i;
                float z = n * 14f - dist;
                if (z < -3f) continue;
                float tt = CB / (z + CB);
                float gy = hz + tt * span;
                float half = tt * RH;
                float bx = W / 2f + (xwAt(z) - px) * half;
                int h = hash(n);
                if (selMap == 1) {
                    if ((h & 3) != 0) {
                        float lat = -(1.25f + ((h >> 3) & 15) / 15f * 2.2f);
                        drawCactus(c, bx + lat * half, gy, 0.55f * half, (h >> 8) & 3);
                    }
                    int h2 = hash(n + 7777L);
                    if ((h2 & 3) != 0) {
                        float lat2 = 1.25f + ((h2 >> 3) & 15) / 15f * 2.2f;
                        drawCactus(c, bx + lat2 * half, gy, 0.55f * half, (h2 >> 8) & 3);
                    }
                    if (((h >> 12) & 7) == 0) {
                        float lat3 = (((h >> 15) & 1) == 0 ? -1f : 1f) * (1.4f + ((h >> 16) & 7) * 0.2f);
                        drawRock(c, bx + lat3 * half, gy, 0.2f * half);
                    }
                } else {
                    drawPost(c, bx - 1.08f * half, gy, half);
                    drawPost(c, bx + 1.08f * half, gy, half);
                    if ((n & 1L) == 0L) {
                        drawLamp(c, bx - 1.22f * half, gy, 0.95f * half, 1);
                        drawLamp(c, bx + 1.22f * half, gy, 0.95f * half, -1);
                    }
                    if (((h >> 3) & 3) == 0) {
                        float lt = (((h >> 5) & 1) == 0 ? -1f : 1f) * (1.7f + ((h >> 6) & 7) * 0.15f);
                        drawTree(c, bx + lt * half, gy, 0.8f * half);
                    }
                    if (n % 40L == 0L) drawSign(c, bx + 1.5f * half, gy, half, (int) (n / 40L * 5L));
                }
            }
        }

        void drawEntities(Canvas c) {
            draws.clear();
            for (int i = 0; i < traffic.size(); i++) draws.add(new float[]{traffic.get(i)[0] - dist, 0f, i});
            if (aiOn) draws.add(new float[]{aiZ - dist, 1f, 0f});
            for (int i = 0; i < birds.size(); i++) draws.add(new float[]{birds.get(i)[0] - dist, 2f, i});
            Collections.sort(draws, (m, n) -> Float.compare(n[0], m[0]));
            for (int i = 0; i < draws.size(); i++) {
                float[] d = draws.get(i);
                float rel = d[0];
                if (rel > 280f || rel < -4f) continue;
                int kind = (int) d[1], idx = (int) d[2];
                float tt = CB / (rel + CB);
                float gy = hz + tt * span;
                float half = tt * RH;
                float cxr = W / 2f + (xwAt(rel) - px) * half;
                if (kind == 0) {
                    float[] k = traffic.get(idx);
                    drawCar(c, cxr + k[1] * half, gy, (k[3] == 1f ? 0.44f : 0.38f) * half, CAR_COL[(int) k[4]], (int) k[3]);
                } else if (kind == 1) {
                    drawBike(c, cxr + aiLat * half, gy, bs * tt, aiBike, aiJ, aiH, aiFem, aiLean,
                            aiZ * 1.5f, aiNitT > 0f, t);
                } else {
                    float[] b = birds.get(idx);
                    drawBird(c, cxr + b[1] * half, gy - b[3] * half, 0.09f * half, b[4] + t * 16f);
                }
            }
        }

        void drawPlayer(Canvas c, boolean live) {
            float lv = live ? lean : 0f;
            if (live && crashT > 0f) lv += (float) Math.sin(t * 45f) * crashT * 0.8f;
            drawBike(c, W / 2f, yb, bs, bike, jk, hm, CH_FEM[ch], lv, dist * 1.5f, live && nitroOn, t);
        }

        void renderWorld(Canvas c, boolean live) {
            calcCurve();
            drawSky(c);
            drawRows(c);
            p.setStyle(Paint.Style.FILL);
            p.setShader(hazeSh[selMap]);
            c.drawRect(0f, hz - 0.04f * H, W, hz + 0.14f * H, p);
            p.setShader(null);
            drawScenery(c);
            if (live) drawEntities(c);
            drawPlayer(c, live);
            if (live) {
                for (int i = 0; i < dust.size(); i++) {
                    float[] d = dust.get(i);
                    float f = d[4] / d[5];
                    circ(c, d[0], d[1], d[6] * (1.6f - f * 0.7f), al(0xFFE3B665, f * 0.55f));
                }
            }
        }

        void drawSpeedLines(Canvas c) {
            float cx = W / 2f, cy = H * 0.5f;
            for (int i = 0; i < 18; i++) {
                float ang = i * 0.349f + (float) Math.sin(i * 7.3) * 0.1f;
                float ph = (t * 2.2f + i * 0.37f) % 1f;
                float r0 = H * (0.45f + ph * 0.5f), r1 = r0 + H * 0.18f;
                float co = (float) Math.cos(ang), si = (float) Math.sin(ang);
                line(c, cx + co * r0 * 1.5f, cy + si * r0, cx + co * r1 * 1.5f, cy + si * r1,
                        u * 0.05f, al(0xFF9BD8FF, 0.35f * (1f - ph)));
            }
        }

        // ---------- layar ----------
        @Override
        protected void onDraw(Canvas c) {
            long now = System.nanoTime();
            float dt = last == 0 ? 0.016f : Math.min(0.033f, (now - last) / 1e9f);
            last = now;
            t += dt;
            nb = 0;
            if (toastT > 0f) toastT -= dt;
            switch (phase) {
                case PH_INTRO: drawIntro(c, dt); break;
                case PH_MENU: drawMenu(c, dt); break;
                case PH_GARAGE: drawGarage(c); break;
                case PH_CHAR: drawChar(c); break;
                case PH_MISS: drawMiss(c); break;
                case PH_SEL: drawSel(c); break;
                default: drawPlay(c, dt); break;
            }
            drawToast(c);
            postInvalidateOnAnimation();
        }

        void drawIntro(Canvas c, float dt) {
            if (intro == 0f) sRev.play();
            intro += dt;
            float total = 4.2f;
            if (intro >= total) { phase = PH_MENU; return; }
            float fade = intro < 0.5f ? intro / 0.5f : (intro > total - 0.6f ? (total - intro) / 0.6f : 1f);
            fade = clamp01(fade);
            fr(c, 0f, 0f, W, H, 0xFF07070C);
            float cx = W / 2f, cy = H * 0.45f;
            for (int i = 0; i < 36; i++) {
                float ang = i * 0.1745f + 0.1f * i;
                float ph = (intro * 1.6f + i * 0.137f) % 1f;
                float r0 = u * (1.5f + ph * 14f), r1 = r0 + u * (1f + ph * 5f);
                float co = (float) Math.cos(ang), si = (float) Math.sin(ang);
                line(c, cx + co * r0, cy + si * r0, cx + co * r1, cy + si * r1,
                        u * 0.06f * (0.5f + ph), al(ORANGE, (1f - ph) * 0.6f * fade));
            }
            float a1 = clamp01((intro - 0.8f) / 0.6f) * fade;
            float sz = 1.9f * u;
            String s1 = "KAZZ ", s2 = "PROJECT";
            float w1 = tw(s1, sz), w2 = tw(s2, sz);
            float x0 = cx - (w1 + w2) / 2f;
            txt(c, s1, x0, cy, sz, al(ORANGE, a1), LEFT);
            txt(c, s2, x0 + w1, cy, sz, al(WHITE, a1), LEFT);
            float a2 = clamp01((intro - 2.0f) / 0.6f) * fade;
            txt(c, "presents  -  MOTO DRAG", cx, cy + 1.3f * u, 0.6f * u, al(TXT2, a2), CENTER);
        }

        void drawMenu(Canvas c, float dt) {
            dist += 28f * dt;
            v = 28f;
            px = 0f;
            bgOff += dt * 30f;
            renderWorld(c, false);
            p.setStyle(Paint.Style.FILL);
            p.setShader(shadeSh);
            c.drawRect(0f, 0f, W * 0.5f, H, p);
            p.setShader(null);
            txt(c, "MOTO", 1.0f * u, 3.4f * u, 2.3f * u, WHITE, LEFT);
            txt(c, "DRAG", 1.0f * u, 5.6f * u, 2.3f * u, ORANGE, LEFT);
            txt(c, "by KAZZ PROJECT", 1.1f * u, 6.5f * u, 0.5f * u, TXT2, LEFT);
            float bw = 6.4f * u, bh = 1.5f * u, x = W - 0.9f * u - bw, y = 2.2f * u, g = 0.3f * u;
            btn(c, "MAIN", 1, x, y, bw, bh, 0xFFFF8A00, 0xFFE53935, false); y += bh + g;
            btn(c, "GARASI", 2, x, y, bw, bh, 0xFF3F51B5, 0xFF283593, false); y += bh + g;
            btn(c, "KARAKTER", 3, x, y, bw, bh, 0xFF8E24AA, 0xFF6A1B9A, false); y += bh + g;
            btn(c, "MISI", 4, x, y, bw, bh, 0xFF00897B, 0xFF00695C, false);
            coinsTop(c);
        }

        void bgDark(Canvas c) {
            gradRect(c, 0f, 0f, W, H, 0f, 0xFF1A1633, 0xFF08080F, true);
        }

        void backBtn(Canvas c) {
            btn(c, "< KEMBALI", 5, 0.5f * u, 0.4f * u, 3.8f * u, 1.1f * u, 0xFF37474F, 0xFF263238, false);
        }

        void drawGarage(Canvas c) {
            bgDark(c);
            float bx = W * 0.28f;
            poly(c, 0x10FFFFFF, bx - 0.8f * u, 0f, bx + 0.8f * u, 0f, bx + 4.2f * u, H * 0.83f, bx - 4.2f * u, H * 0.83f);
            oval(c, bx, H * 0.83f, 5.2f * u, 0.9f * u, 0x2AFFFFFF);
            oval(c, bx, H * 0.83f, 3.6f * u, 0.55f * u, 0x2AFFFFFF);
            drawBike(c, bx, H * 0.82f, H * 0.36f, gview, jk, hm, CH_FEM[ch], (float) Math.sin(t * 0.9f) * 0.35f, t * 3f, false, t);
            backBtn(c);
            coinsTop(c);
            arrowBtn(c, 10, bx - 5.0f * u, H * 0.45f, 1.6f * u, true);
            arrowBtn(c, 11, bx + 3.4f * u, H * 0.45f, 1.6f * u, false);
            float x0 = W * 0.55f, y0 = 1.7f * u, pw = W - x0 - 0.7f * u, ph = H - y0 - 0.7f * u;
            rrect(c, x0, y0, pw, ph, 0.7f * u, 0x33FFFFFF);
            int i = gview;
            boolean own = (owned & (1 << i)) != 0;
            txt(c, M_NAME[i], x0 + 0.8f * u, y0 + 1.7f * u, 1.3f * u, WHITE, LEFT);
            txt(c, M_TYPE[i] == 0 ? "Motor Sport" : "Motor Matic", x0 + 0.8f * u, y0 + 2.4f * u, 0.45f * u, TXT2, LEFT);
            if (bike == i) txt(c, "DIPAKAI", x0 + pw - 0.8f * u, y0 + 1.5f * u, 0.5f * u, 0xFF7CFFB2, RIGHT);
            else if (own) txt(c, "DIMILIKI", x0 + pw - 0.8f * u, y0 + 1.5f * u, 0.5f * u, 0xFF7CFFB2, RIGHT);
            statBar(c, "Kecepatan", M_TOP[i] / 320f, x0 + 0.8f * u, y0 + 3.2f * u, pw - 1.6f * u);
            statBar(c, "Akselerasi", M_ACC[i] / 18f, x0 + 0.8f * u, y0 + 4.1f * u, pw - 1.6f * u);
            statBar(c, "Kelincahan", M_HND[i] / 1.6f, x0 + 0.8f * u, y0 + 5.0f * u, pw - 1.6f * u);
            statBar(c, "Nitro", M_NIT[i] / 4.5f, x0 + 0.8f * u, y0 + 5.9f * u, pw - 1.6f * u);
            txt(c, M_DESC[i], x0 + 0.8f * u, y0 + 7.0f * u, 0.4f * u, TXT2, LEFT);
            String lb;
            boolean off = false;
            if (bike == i) { lb = "SEDANG DIPAKAI"; off = true; }
            else if (own) lb = "PAKAI";
            else if (coins >= M_PRICE[i]) lb = "BELI  " + num(M_PRICE[i]) + " KOIN";
            else { lb = num(M_PRICE[i]) + " KOIN"; off = true; }
            btn(c, lb, 12, x0 + 0.8f * u, y0 + ph - 1.9f * u, pw - 1.6f * u, 1.3f * u, 0xFFFF8A00, 0xFFE53935, off);
        }

        void drawChar(Canvas c) {
            bgDark(c);
            float bx = W * 0.28f;
            poly(c, 0x10FFFFFF, bx - 0.8f * u, 0f, bx + 0.8f * u, 0f, bx + 4.2f * u, H * 0.83f, bx - 4.2f * u, H * 0.83f);
            oval(c, bx, H * 0.83f, 5.2f * u, 0.9f * u, 0x2AFFFFFF);
            drawBike(c, bx, H * 0.82f, H * 0.36f, bike, jk, hm, CH_FEM[ch], (float) Math.sin(t * 0.9f) * 0.35f, t * 3f, false, t);
            backBtn(c);
            coinsTop(c);
            float x0 = W * 0.55f, y0 = 1.7f * u, pw = W - x0 - 0.7f * u, ph = H - y0 - 0.7f * u;
            rrect(c, x0, y0, pw, ph, 0.7f * u, 0x33FFFFFF);
            arrowBtn(c, 10, x0 + 0.6f * u, y0 + 0.7f * u, 1.4f * u, true);
            arrowBtn(c, 11, x0 + pw - 2.0f * u, y0 + 0.7f * u, 1.4f * u, false);
            txt(c, CH_NAME[ch], x0 + pw / 2f, y0 + 1.7f * u, 1.1f * u, WHITE, CENTER);
            txt(c, CH_FEM[ch] ? "Pembalap putri" : "Pembalap putra", x0 + pw / 2f, y0 + 2.5f * u, 0.45f * u, TXT2, CENTER);
            txt(c, "JAKET", x0 + 0.8f * u, y0 + 3.9f * u, 0.5f * u, WHITE, LEFT);
            for (int i = 0; i < 6; i++) swatch(c, 30 + i, x0 + 1.3f * u + i * 1.5f * u, y0 + 4.9f * u, 0.5f * u, COL[i], jk == i);
            txt(c, "HELM", x0 + 0.8f * u, y0 + 6.5f * u, 0.5f * u, WHITE, LEFT);
            for (int i = 0; i < 6; i++) swatch(c, 40 + i, x0 + 1.3f * u + i * 1.5f * u, y0 + 7.5f * u, 0.5f * u, COL[i], hm == i);
        }

        void drawMiss(Canvas c) {
            bgDark(c);
            txt(c, "MISI", W / 2f, 1.5f * u, 1.1f * u, WHITE, CENTER);
            coinsTop(c);
            float top = 2.3f * u, bot = H - 0.3f * u;
            float gap = 0.6f * u, cw = (W - 3f * gap) / 2f, ch2 = 2.3f * u, rowH = ch2 + 0.3f * u;
            int rws = (MS_NAME.length + 1) / 2;
            msMax = Math.max(0f, rws * rowH + 0.3f * u - (bot - top));
            msScroll = Math.max(0f, Math.min(msMax, msScroll));
            c.save();
            c.clipRect(0f, top, W, bot);
            for (int i = 0; i < MS_NAME.length; i++) {
                float x = gap + (i % 2) * (cw + gap), y = top - msScroll + (i / 2) * rowH;
                if (y + ch2 < top || y > bot) continue;
                int pg = Math.min(progress(i), MS_TARGET[i]);
                boolean done = progress(i) >= MS_TARGET[i];
                boolean cl = (claimed & (1 << i)) != 0;
                rrect(c, x, y, cw, ch2, 0.5f * u, 0xFF221E3F);
                if (done && !cl) {
                    p.setShader(null);
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(0.08f * u);
                    p.setColor(0xFF43A047);
                    rf.set(x, y, x + cw, y + ch2);
                    c.drawRoundRect(rf, 0.5f * u, 0.5f * u, p);
                    p.setStyle(Paint.Style.FILL);
                }
                txt(c, MS_NAME[i], x + 0.5f * u, y + 0.85f * u, 0.5f * u, WHITE, LEFT);
                float bw = cw - 5.2f * u;
                rrect(c, x + 0.5f * u, y + 1.2f * u, bw, 0.3f * u, 0.15f * u, 0x33FFFFFF);
                float f = pg / (float) MS_TARGET[i];
                if (f > 0.02f) rrect(c, x + 0.5f * u, y + 1.2f * u, bw * f, 0.3f * u, 0.15f * u, done ? 0xFF43A047 : GOLD);
                txt(c, pg + " / " + MS_TARGET[i], x + 0.5f * u, y + 1.95f * u, 0.4f * u, TXT2, LEFT);
                txt(c, "+" + num(MS_REWARD[i]) + " koin", x + 0.5f * u + bw, y + 1.95f * u, 0.42f * u, GOLD, RIGHT);
                String st = cl ? "SELESAI" : (done ? "KLAIM!" : "BELUM");
                int sc = cl ? 0xFF9E9E9E : (done ? 0xFF66BB6A : 0xFF78909C);
                txt(c, st, x + cw - 0.5f * u, y + 1.4f * u, 0.6f * u, sc, RIGHT);
                regClip(50 + i, x, y, cw, ch2, top, bot);
            }
            c.restore();
            btn(c, "< KEMBALI", 5, 0.5f * u, 0.4f * u, 3.8f * u, 1.1f * u, 0xFF37474F, 0xFF263238, false);
        }

        void miniMap(Canvas c, float x, float y, float w, float h, int map) {
            c.save();
            path.reset();
            rf.set(x, y, x + w, y + h);
            path.addRoundRect(rf, 0.5f * u, 0.5f * u, Path.Direction.CW);
            c.clipPath(path);
            float hzz = y + h * 0.45f;
            fr(c, x, y, x + w, hzz, map == 0 ? 0xFF7FC4FF : 0xFFF5A24B);
            fr(c, x, y + h * 0.25f, x + w, hzz, map == 0 ? 0xFFBFE6FF : 0xFFFFD98A);
            fr(c, x, hzz, x + w, y + h, map == 0 ? 0xFF338A37 : 0xFFE0B05E);
            poly(c, map == 0 ? 0xFF4A4A52 : 0xFF3C3C42, x + w * 0.46f, hzz, x + w * 0.54f, hzz, x + w * 0.9f, y + h, x + w * 0.1f, y + h);
            for (int i = 0; i < 4; i++) {
                float f0 = 0.15f + i * 0.22f, f1 = f0 + 0.1f;
                float y0 = hzz + (y + h - hzz) * f0, y1 = hzz + (y + h - hzz) * f1;
                line(c, x + w * 0.5f, y0, x + w * 0.5f, y1, 0.04f * u * (1f + f0 * 3f), WHITE);
            }
            if (map == 1) {
                circ(c, x + w * 0.75f, hzz - h * 0.12f, h * 0.1f, 0xFFFFF3C4);
                drawCactus(c, x + w * 0.2f, hzz + h * 0.4f, h * 0.3f, 0);
                drawCactus(c, x + w * 0.83f, hzz + h * 0.28f, h * 0.22f, 3);
                drawCactus(c, x + w * 0.35f, hzz + h * 0.15f, h * 0.12f, 1);
            } else {
                drawCar(c, x + w * 0.43f, hzz + h * 0.3f, w * 0.09f, 0xFFE53935, 0);
                drawCar(c, x + w * 0.58f, hzz + h * 0.2f, w * 0.07f, 0xFF1E88E5, 1);
                drawBird(c, x + w * 0.3f, y + h * 0.2f, w * 0.03f, t * 10f);
                drawBird(c, x + w * 0.4f, y + h * 0.28f, w * 0.025f, t * 10f + 1f);
            }
            c.restore();
        }

        void drawSel(Canvas c) {
            bgDark(c);
            txt(c, "PILIH MAP", W / 2f, 1.6f * u, 1.1f * u, WHITE, CENTER);
            coinsTop(c);
            float cw = 7.4f * u, chh = 4.6f * u, y = 2.1f * u;
            for (int m = 0; m < 2; m++) {
                float x = m == 0 ? W / 2f - cw - 0.4f * u : W / 2f + 0.4f * u;
                reg(20 + m, x, y, cw, chh);
                miniMap(c, x, y, cw, chh, m);
                p.setShader(null);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(selMap == m ? 0.18f * u : 0.05f * u);
                p.setColor(selMap == m ? ORANGE : 0x55FFFFFF);
                rf.set(x, y, x + cw, y + chh);
                c.drawRoundRect(rf, 0.5f * u, 0.5f * u, p);
                p.setStyle(Paint.Style.FILL);
                rrect(c, x, y + chh - 1.4f * u, cw, 1.4f * u, 0f, 0xAA000000);
                txt(c, m == 0 ? "JALAN TOL" : "GURUN", x + 0.5f * u, y + chh - 0.65f * u, 0.7f * u, WHITE, LEFT);
                txt(c, m == 0 ? "Lalu lintas dan burung" : "Pasir, debu dan kaktus", x + 0.5f * u, y + chh - 0.15f * u, 0.38f * u, TXT2, LEFT);
            }
            float mw = 6.4f * u, my = 7.0f * u;
            btn(c, "BALAP VS ROBOT", 22, W / 2f - mw - 0.2f * u, my, mw, 1.1f * u,
                    !freeMode ? 0xFFFF8A00 : 0xFF3A3560, !freeMode ? 0xFFE53935 : 0xFF26223F, false);
            btn(c, "JALAN BEBAS", 23, W / 2f + 0.2f * u, my, mw, 1.1f * u,
                    freeMode ? 0xFFFF8A00 : 0xFF3A3560, freeMode ? 0xFFE53935 : 0xFF26223F, false);
            txt(c, "Motor: " + M_NAME[bike] + "   |   Pembalap: " + CH_NAME[ch], W / 2f, 8.5f * u, 0.45f * u, TXT2, CENTER);
            btn(c, "< KEMBALI", 5, 0.5f * u, H - 1.7f * u, 3.8f * u, 1.2f * u, 0xFF37474F, 0xFF263238, false);
            btn(c, "MULAI", 24, W - 0.5f * u - 6f * u, H - 1.8f * u, 6f * u, 1.4f * u, 0xFF22C55E, 0xFF15803D, false);
        }

        void drawControls(Canvas c) {
            String[] lb = {"", "", "GAS", "NITRO", "REM"};
            boolean[] pr = {bL, bR, bGas, bNit, bBrk};
            for (int k = 0; k < 5; k++) {
                float[] r = ctl[k];
                int base = k == 2 ? 0xFF22C55E : k == 3 ? 0xFF3B82F6 : k == 4 ? 0xFFEF4444 : WHITE;
                rrect(c, r[0], r[1], r[2], r[3], r[2] * 0.3f, al(base, pr[k] ? 0.75f : 0.35f));
                float cx = r[0] + r[2] / 2f, cy = r[1] + r[3] / 2f, a = r[2] * 0.22f;
                if (k == 0) poly(c, 0xDDFFFFFF, cx + a * 0.8f, cy - a * 1.3f, cx - a, cy, cx + a * 0.8f, cy + a * 1.3f);
                else if (k == 1) poly(c, 0xDDFFFFFF, cx - a * 0.8f, cy - a * 1.3f, cx + a, cy, cx - a * 0.8f, cy + a * 1.3f);
                else txt(c, lb[k], cx, cy + r[3] * 0.1f, r[3] * 0.27f, WHITE, CENTER);
            }
        }

        void drawHud(Canvas c) {
            int kmh = (int) (v * 3.6f);
            rrect(c, 0.5f * u, 0.4f * u, 6.4f * u, 3.0f * u, 0.5f * u, 0x66000000);
            String ks = Integer.toString(kmh);
            float kw = tw(ks, 1.7f * u);
            txt(c, ks, 0.9f * u, 2.1f * u, 1.7f * u, WHITE, LEFT);
            txt(c, "km/j", 1.1f * u + kw, 2.1f * u, 0.5f * u, TXT2, LEFT);
            rrect(c, 0.9f * u, 2.45f * u, 5.6f * u, 0.4f * u, 0.2f * u, 0x44FFFFFF);
            float nf = clamp01(nitro / M_NIT[bike]);
            if (nf > 0.01f) gradRect(c, 0.9f * u, 2.45f * u, 5.6f * u * nf, 0.4f * u, 0.2f * u,
                    nitroOn ? 0xFF7DD3FF : 0xFF39A9FF, 0xFF2D6BFF, false);
            txt(c, "NITRO", 0.9f * u, 3.2f * u, 0.38f * u, TXT2, LEFT);
            if (!freeMode) {
                float bx = W * 0.3f, bw = W * 0.4f, by = 0.8f * u;
                rrect(c, bx, by, bw, 0.4f * u, 0.2f * u, 0x55000000);
                circ(c, bx + bw * clamp01(aiZ / LEN), by + 0.2f * u, 0.3f * u, 0xFF4FC3F7);
                circ(c, bx + bw * clamp01(dist / LEN), by + 0.2f * u, 0.34f * u, ORANGE);
                txt(c, "FINISH", bx + bw, by + 1.3f * u, 0.38f * u, TXT2, RIGHT);
                float diff = dist - aiZ;
                String m = diff >= 0f ? "Kamu unggul " + (int) diff + " m" : "Lawan unggul " + (int) (-diff) + " m";
                txt(c, m, W / 2f, by + 1.3f * u, 0.45f * u, diff >= 0f ? 0xFF7CFFB2 : 0xFFFF8A80, CENTER);
            } else {
                txt(c, "Jarak " + num((int) dist) + " m", W / 2f, 1.2f * u, 0.6f * u, WHITE, CENTER);
                txt(c, "+" + (int) (dist / 10f) + " koin", W / 2f, 1.9f * u, 0.45f * u, GOLD, CENTER);
            }
            if (playState != PS_DONE && !paused) {
                float px0 = W - 1.9f * u, py0 = 0.4f * u;
                reg(60, px0, py0, 1.4f * u, 1.4f * u);
                rrect(c, px0, py0, 1.4f * u, 1.4f * u, 0.4f * u, 0x66000000);
                fr(c, px0 + 0.45f * u, py0 + 0.4f * u, px0 + 0.62f * u, py0 + 1.0f * u, WHITE);
                fr(c, px0 + 0.78f * u, py0 + 0.4f * u, px0 + 0.95f * u, py0 + 1.0f * u, WHITE);
            }
            if (playState == PS_COUNT) {
                txt(c, Integer.toString(Math.max(1, (int) Math.ceil(countT))), W / 2f, H * 0.5f, 4f * u, WHITE, CENTER);
            } else if (goT > 0f) {
                txt(c, "GO!", W / 2f, H * 0.5f, 3.5f * u, 0xFF7CFFB2, CENTER);
            }
        }

        void drawPlay(Canvas c, float dt) {
            if (!paused) updatePlay(dt);
            float sx = 0f, sy = 0f;
            if (shakeT > 0f) {
                float m = Math.min(1f, shakeT * 2f);
                sx = (rnd.nextFloat() - 0.5f) * u * 0.35f * m;
                sy = (rnd.nextFloat() - 0.5f) * u * 0.35f * m;
            }
            c.save();
            c.translate(sx, sy);
            renderWorld(c, true);
            c.restore();
            if (nitroOn) drawSpeedLines(c);
            drawHud(c);
            if (playState != PS_DONE && !paused) drawControls(c);
            if (paused) {
                fr(c, 0f, 0f, W, H, 0xAA000000);
                txt(c, "PAUSE", W / 2f, H * 0.35f, 1.6f * u, WHITE, CENTER);
                btn(c, "LANJUT", 61, W / 2f - 3.5f * u, H * 0.45f, 7f * u, 1.4f * u, 0xFF22C55E, 0xFF15803D, false);
                btn(c, "KELUAR", 62, W / 2f - 3.5f * u, H * 0.45f + 1.7f * u, 7f * u, 1.4f * u, 0xFFEF4444, 0xFFB91C1C, false);
            }
            if (playState == PS_DONE) {
                fr(c, 0f, 0f, W, H, 0x99000000);
                float cw = 11f * u, chh = 7f * u, x = (W - cw) / 2f, y = (H - chh) / 2f;
                rrect(c, x, y, cw, chh, 0.8f * u, 0xF01A1830);
                txt(c, won ? "KAMU MENANG!" : "KAMU KALAH", W / 2f, y + 1.7f * u, 1.3f * u, won ? GOLD : 0xFFFF5252, CENTER);
                if (won) {
                    int ds = (int) (raceT * 10f);
                    txt(c, "Waktu: " + (ds / 10) + "." + (ds % 10) + " detik", W / 2f, y + 2.7f * u, 0.55f * u, WHITE, CENTER);
                } else {
                    txt(c, "Lawan lebih cepat. Coba lagi!", W / 2f, y + 2.7f * u, 0.55f * u, WHITE, CENTER);
                }
                txt(c, "Hadiah: +" + reward + " koin", W / 2f, y + 3.5f * u, 0.6f * u, GOLD, CENTER);
                txt(c, "Total koin: " + num(coins), W / 2f, y + 4.2f * u, 0.45f * u, TXT2, CENTER);
                btn(c, "ULANG", 63, x + 0.8f * u, y + chh - 1.9f * u, cw / 2f - 1.2f * u, 1.3f * u, 0xFFFF8A00, 0xFFE53935, false);
                btn(c, "MENU", 64, x + cw / 2f + 0.4f * u, y + chh - 1.9f * u, cw / 2f - 1.2f * u, 1.3f * u, 0xFF546E7A, 0xFF37474F, false);
            }
        }
    }
}
