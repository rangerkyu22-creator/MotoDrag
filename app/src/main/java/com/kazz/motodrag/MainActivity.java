package com.kazz.motodrag;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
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
import java.util.Arrays;
import java.util.Comparator;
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
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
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
                t = new AudioTrack(AudioManager.STREAM_MUSIC, RATE, AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT, n * 2, AudioTrack.MODE_STATIC);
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
                    double s = Math.sin(ph) * 0.5 + Math.sin(2 * ph) * 0.3 + Math.sin(3 * ph + 0.6) * 0.2 + Math.sin(5 * ph) * 0.1;
                    double am = 0.78 + 0.22 * Math.sin(2.0 * Math.PI * 3.0 * i / n);
                    d[i] = (short) (s * am * 0.35 * 32000 / 1.1);
                }
                t = new AudioTrack(AudioManager.STREAM_MUSIC, RATE, AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT, n * 2, AudioTrack.MODE_STATIC);
                t.write(d, 0, n);
                t.setLoopPoints(0, n, -1);
            } catch (Exception e) { t = null; }
        }

        void start() { try { if (t != null && !on) { t.play(); on = true; } } catch (Exception e) { } }
        void stop() { try { if (t != null && on) { t.pause(); on = false; } } catch (Exception e) { } }
        void rate(float f) { try { if (t != null) t.setPlaybackRate((int) (RATE * f)); } catch (Exception e) { } }
        void release() { try { if (t != null) t.release(); } catch (Exception e) { } }
    }

    static class RainLoop {
        static final int RATE = 22050;
        AudioTrack t;
        boolean on;

        RainLoop() {
            try {
                int n = RATE * 2;
                short[] d = new short[n];
                Random r = new Random(5);
                float lp = 0f;
                for (int i = 0; i < n; i++) {
                    float w = r.nextFloat() * 2f - 1f;
                    lp += (w - lp) * 0.3f;
                    d[i] = (short) (lp * 0.3f * 32000f);
                }
                t = new AudioTrack(AudioManager.STREAM_MUSIC, RATE, AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT, n * 2, AudioTrack.MODE_STATIC);
                t.write(d, 0, n);
                t.setLoopPoints(0, n, -1);
            } catch (Exception e) { t = null; }
        }

        void start() { try { if (t != null && !on) { t.play(); on = true; } } catch (Exception e) { } }
        void stop() { try { if (t != null && on) { t.pause(); on = false; } } catch (Exception e) { } }
        void release() { try { if (t != null) t.release(); } catch (Exception e) { } }
    }

    static class Btn {
        float x, y, w, h;
        int id;
    }

    static class Pr {
        int type, col, k, n;
        float d, x0, y0, z0, x1, y1, z1, r, s;
        float[] pt = new float[48];
    }

    static final Comparator<Pr> CMP = new Comparator<Pr>() {
        public int compare(Pr a, Pr b) { return Float.compare(b.d, a.d); }
    };

    // =====================================================================
    static class GameView extends View {
        static final int PH_INTRO = 0, PH_MENU = 1, PH_GARAGE = 2, PH_CHAR = 3, PH_MISS = 4, PH_SEL = 5,
                PH_PLAY = 6, PH_MOD = 7, PH_SET = 8;
        static final int PS_COUNT = 0, PS_RUN = 1, PS_DONE = 2;
        static final float LEN = 1200f, HW = 5f, NEAR = 0.12f, STZ = 0.5f;
        static final float[] LANES = {-0.75f, -0.25f, 0.25f, 0.75f};
        static final int WHITE = 0xFFFFFFFF, TXT2 = 0xFFB8BCC8, ORANGE = 0xFFFF6D00, GOLD = 0xFFFFC107;
        static final int METAL = 0xFFB5BCC4, DARK = 0xFF1E1E22, BLK = 0xFF111114, ENG = 0xFF40454C;
        static final Paint.Align LEFT = Paint.Align.LEFT, CENTER = Paint.Align.CENTER, RIGHT = Paint.Align.RIGHT;

        static final String[] M_NAME = {"DRAG", "NINJA", "BEAT", "AEROX", "VARIO", "MOTOGP"};
        static final String[] M_DESC = {
                "Motor drag ramping dengan ban belakang lebar.",
                "Motor sport berfairing, lincah dan kencang.",
                "Matic gesit, akselerasi cepat dan stabil.",
                "Matic sporty dengan lampu ganda yang tajam.",
                "Matic bongsor, bertenaga dan nitro awet.",
                "Motor balap sirkuit tercepat. Raja lintasan!"};
        static final int[] M_PRICE = {0, 1000, 5000, 10000, 15000, 25000};
        static final int[] M_TYPE = {0, 0, 1, 1, 1, 0};
        static final float[] M_TOP = {170f, 200f, 215f, 235f, 255f, 320f};
        static final float[] M_ACC = {11f, 12f, 12.5f, 13.5f, 14.5f, 18f};
        static final float[] M_HND = {1.2f, 1.35f, 1.6f, 1.5f, 1.45f, 1.4f};
        static final float[] M_NIT = {2.5f, 3f, 3.5f, 3.5f, 4f, 4.5f};
        static final int[] M_C1 = {0xFFFF6D00, 0xFF39C934, 0xFFE53935, 0xFF1E88E5, 0xFFCFD8DC, 0xFFF5F5F5};
        static final int[] M_C2 = {0xFF212121, 0xFF111111, 0xFFFFFFFF, 0xFFFFD600, 0xFFD32F2F, 0xFFD32F2F};

        static final String[] MC_NAME = {"WARNA", "KNALPOT", "SPION", "BAN", "VELG", "LAMPU"};
        static final String[][] MO_NAME = {
                {"Standar", "Merah", "Biru", "Hitam", "Putih", "Hijau", "Kuning", "Ungu"},
                {"Standar", "Racing", "Karbon", "Dobel"},
                {"Standar", "Sport", "Bar-end", "Tanpa"},
                {"Standar", "Racing", "Trail", "Hujan"},
                {"Standar", "Emas", "Merah", "Biru", "Hitam", "Putih"},
                {"Halogen", "Bi-LED Putih", "Bi-LED Biru", "Bi-LED Kuning"}};
        static final int[][] MO_PRICE = {
                {0, 300, 300, 300, 300, 300, 300, 300}, {0, 600, 1200, 2000}, {0, 250, 400, 0},
                {0, 800, 700, 700}, {0, 400, 300, 300, 300, 300}, {0, 500, 600, 600}};
        static final String[][] MO_INFO = {
                {"Warna bodi", "", "", "", "", "", "", ""},
                {"", "Akselerasi +0.4, Top +4", "Akselerasi +0.8, Top +6", "Akselerasi +1.2, Top +9"},
                {"", "Gaya sport", "Gaya bar-end", "Tanpa spion"},
                {"", "Grip kering +, Top +3", "Terbaik di pasir", "Terbaik di hujan"},
                {"", "", "", "", "", ""}, {"", "Terang putih", "Terang biru", "Terang kuning"}};
        static final int[] BODY_COL = {0, 0xFFE53935, 0xFF1E88E5, 0xFF212121, 0xFFF5F5F5, 0xFF43A047, 0xFFFFB300, 0xFF8E24AA};
        static final int[] RIM_COL = {0xFFB0B8C0, 0xFFFFC107, 0xFFE53935, 0xFF1E88E5, 0xFF222222, 0xFFF5F5F5};
        static final int[] LIGHT_COL = {0xFFFFF4C2, 0xFFFFFFFF, 0xFF9AD4FF, 0xFFFFE066};
        static final float[] EX_ACC = {0f, 0.4f, 0.8f, 1.2f};
        static final float[] EX_TOP = {0f, 4f, 6f, 9f};
        static final float[] TR_TOP = {0f, 3f, 0f, 0f};
        static final float[] TR_GRIP = {1f, 1.15f, 1f, 1f};
        static final float[] TR_WET = {0.45f, 0.5f, 0.5f, 0.85f};
        static final float[] TR_SAND = {0.5f, 0.45f, 0.75f, 0.5f};

        static final String[] CH_NAME = {"Rian", "Dewi", "Bayu", "Sari"};
        static final boolean[] CH_FEM = {false, true, false, true};
        static final int[] CH_SKIN = {0xFFE0AC69, 0xFFF1C27D, 0xFFC68642, 0xFFFFDBB4};
        static final int[] CH_HAIR = {0xFF1B1210, 0xFF2B1A12, 0xFF3B2A20, 0xFF4A2A18};
        static final int[] COL = {0xFFE53935, 0xFF1E88E5, 0xFF43A047, 0xFFFFB300, 0xFF8E24AA, 0xFF212121};

        static final String[] MS_NAME = {
                "Menang lawan robot 1x", "Tempuh jarak total 10 km", "Capai kecepatan 200 km/j",
                "Menang lawan robot 5x", "Balapan di Gurun 3x", "Balapan di Tol 3x",
                "Balapan di Hujan 3x", "Tempuh jarak total 50 km", "Capai kecepatan 300 km/j",
                "Menang lawan robot 10x", "Lewati 20 genangan air", "Beli 3 modifikasi"};
        static final int[] MS_TARGET = {1, 10, 200, 5, 3, 3, 3, 50, 300, 10, 20, 3};
        static final int[] MS_REWARD = {500, 1000, 800, 1500, 700, 700, 900, 4000, 5000, 3000, 1200, 1500};
        static final int[] CAR_COL = {0xFFE53935, 0xFF1E88E5, 0xFFFDD835, 0xFFECEFF1, 0xFF455A64, 0xFF43A047, 0xFFFF7043};

        static final String[] MAP_NAME = {"JALAN TOL", "GURUN", "HUJAN"};
        static final String[] MAP_DESC = {"Lalu lintas dan burung", "Pasir, debu dan kaktus", "Genangan dan lubang"};
        static final String[] CAM_NAME = {"BELAKANG", "DEPAN", "SAMPING", "ATAS", "BEBAS", "HELM", "SINEMATIK"};
        static final String[] GFX_NAME = {"SEDANG", "TINGGI", "ULTRA"};
        static final String[] GFX_DESC = {
                "Hemat baterai. Jarak 150 m, tanpa antialiasing, tanpa bayangan, ban dan partikel sedikit.",
                "Seimbang. Jarak 220 m, antialiasing, bayangan, pantulan genangan, riak air, jari-jari velg.",
                "Terbaik. Jarak 300 m, cahaya lampu, blur kecepatan, vignette, jalan basah mengkilap."};
        static final float[] G_DIST = {150f, 220f, 300f};
        static final int[] G_GRID = {8, 6, 4};
        static final int[] G_PART = {70, 170, 340};
        static final int[] G_RAIN = {60, 140, 260};
        static final int[] G_TIRE = {12, 16, 22};
        static final int[] G_POLY = {10, 18, 28};
        static final int[] G_SCN = {14, 20, 26};

        static final int[] SKY_T = {0xFF3C8DE8, 0xFFE8742C, 0xFF4A5663};
        static final int[] SKY_B = {0xFFBFE6FF, 0xFFFFD98A, 0xFF9AA6B2};
        static final int[] GRD_A = {0xFF2E7D32, 0xFFE4B665, 0xFF2A4A30};
        static final int[] GRD_B = {0xFF338A37, 0xFFDDAD58, 0xFF2F5236};
        static final int[] RD_A = {0xFF4B4B52, 0xFF3F3F45, 0xFF2F3238};
        static final int[] RD_B = {0xFF47474E, 0xFF3A3A40, 0xFF2B2E34};
        static final int[] FOGC = {0xFFCFE9FF, 0xFFFFE0A8, 0xFF8E9AA8};
        static final int[] SHLD = {0xFF6F747A, 0xFFA9783A, 0xFF4C5158};

        Activity act;
        SharedPreferences sp;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Path path = new Path();
        RectF rf = new RectF();
        Random rnd = new Random();
        Btn[] bt = new Btn[64];
        int nb;
        Snd sClick, sBeep, sGo, sNitro, sCrash, sWin, sLose, sRev, sSplash, sHole;
        Engine eng;
        RainLoop rainS;

        // data tersimpan
        int coins, owned, bike, ch, jk, hm, wins, maxKmh, dRaces, tRaces, rRaces, puddleCnt, modCnt, claimed;
        int gfx, camMode, selMap;
        long totDist;
        boolean freeMode, showFps, snd;
        int[][] modSel = new int[6][6];
        int[] modOwn = new int[6];
        static final int[] NOMOD = new int[6];

        // layar
        int phase, playState, gview, modCat, lastSec;
        boolean paused, won, nitroOn, aiOn, autoRide, resetArm;
        float W, H, u, pcx, pcy, fl;
        float t, intro, toastT, countT, goT, shakeT, crashT, invT, raceT, doneT, flashT, fps = 60f, resetT;
        String toast = "";
        long last;
        float[][] ctl = new float[5][];
        Shader vigSh;

        // kamera
        float camX, camY, camZ, camYaw, camPit, ccY = 1f, csY, ccP = 1f, csP;
        float orbYaw, orbPit = 0.25f, shYaw = 0.6f, shPit = 0.18f, orbIdle, cineT, orbLX, orbLY;
        boolean orbDrag;
        int orbId;
        float psx, psy, psz;

        // pose motor
        float bwx, bwy, bwz, cYw = 1f, sYw, cRl = 1f, sRl, cPt = 1f, sPt, cSt = 1f, sSt, tx, ty, tz;
        float bYaw, bRoll, bPit, steerA, wspin, mountT, mountTarget, rsx, rsz;

        // balapan
        float dist, v, px, pxv, lean, nitro, maxKmhRun, spawnT, birdT, laneT, jy, jv, jp, jpv, rb, rsT;
        int reward, potF = -999, potR = -999, pudN = -999, aiPot = -999;
        boolean bL, bR, bGas, bNit, bBrk;
        ArrayList<float[]> traffic = new ArrayList<>();
        ArrayList<float[]> birds = new ArrayList<>();
        ArrayList<float[]> parts = new ArrayList<>();
        float aiZ, aiV, aiLat, aiTgt, aiTop, aiAcc, aiLean, aiNitT, aiNextNit, aiMist, gapSpd;
        int aiBike, aiJ, aiH, aiCh;
        float[] hz = new float[5];
        float[] rdx = new float[260], rdy = new float[260];

        // proyeksi dan primitif
        Pr[] pool = new Pr[1200];
        int np;
        float[] ax_ = new float[72], ay_ = new float[72], az_ = new float[72];
        float[] bx_ = new float[96], by_ = new float[96], bz_ = new float[96];
        float[] qw = new float[12], hzp = new float[96];

        float msScroll, msMax, downY, lastY;
        boolean msDown, dragged;

        GameView(Context c) {
            super(c);
            act = (Activity) c;
            sp = c.getSharedPreferences("motodrag", Context.MODE_PRIVATE);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            load();
            p.setAntiAlias(gfx >= 1);
            sClick = new Snd(520, 560, 0.05f, 0.3f, 0f);
            sBeep = new Snd(660, 660, 0.14f, 0.4f, 0f);
            sGo = new Snd(990, 990, 0.35f, 0.45f, 0f);
            sNitro = new Snd(300, 900, 0.5f, 0.35f, 0.5f);
            sCrash = new Snd(200, 50, 0.35f, 0.6f, 0.7f);
            sWin = new Snd(520, 1300, 0.5f, 0.4f, 0f);
            sLose = new Snd(400, 120, 0.6f, 0.4f, 0.1f);
            sRev = new Snd(100, 600, 1.3f, 0.35f, 0.35f);
            sSplash = new Snd(500, 250, 0.3f, 0.4f, 0.9f);
            sHole = new Snd(140, 45, 0.3f, 0.6f, 0.5f);
            eng = new Engine();
            rainS = new RainLoop();
            for (int i = 0; i < rdx.length; i++) { rdx[i] = rnd.nextFloat(); rdy[i] = rnd.nextFloat(); }
            phase = PH_INTRO;
        }

        void release() {
            sClick.release(); sBeep.release(); sGo.release(); sNitro.release(); sCrash.release();
            sWin.release(); sLose.release(); sRev.release(); sSplash.release(); sHole.release();
            eng.release(); rainS.release();
        }

        void play(Snd s) { if (snd) s.play(); }

        void engOn() { if (snd) eng.start(); }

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
            rRaces = sp.getInt("rr", 0);
            puddleCnt = sp.getInt("pud", 0);
            modCnt = sp.getInt("modc", 0);
            claimed = sp.getInt("claim2", 0);
            totDist = sp.getLong("dist", 0L);
            selMap = sp.getInt("map", 0);
            if (selMap < 0 || selMap > 2) selMap = 0;
            freeMode = sp.getBoolean("free", false);
            gfx = Math.max(0, Math.min(2, sp.getInt("gfx", 1)));
            camMode = Math.max(0, Math.min(6, sp.getInt("cam", 0)));
            showFps = sp.getBoolean("fps", false);
            snd = sp.getBoolean("snd", true);
            try {
                String[] a = sp.getString("modsel", "").split(",");
                if (a.length == 36) for (int i = 0; i < 36; i++) modSel[i / 6][i % 6] = Integer.parseInt(a[i]);
                String[] o = sp.getString("modown", "").split(",");
                if (o.length == 6) for (int i = 0; i < 6; i++) modOwn[i] = Integer.parseInt(o[i]);
            } catch (Exception e) { }
        }

        void save() {
            StringBuilder ms = new StringBuilder(), mo = new StringBuilder();
            for (int i = 0; i < 36; i++) { if (i > 0) ms.append(','); ms.append(modSel[i / 6][i % 6]); }
            for (int i = 0; i < 6; i++) { if (i > 0) mo.append(','); mo.append(modOwn[i]); }
            sp.edit().putInt("coins", coins).putInt("owned", owned).putInt("bike", bike).putInt("ch", ch)
                    .putInt("jk", jk).putInt("hm", hm).putInt("wins", wins).putInt("maxk", maxKmh)
                    .putInt("dr", dRaces).putInt("tr", tRaces).putInt("rr", rRaces).putInt("pud", puddleCnt)
                    .putInt("modc", modCnt).putInt("claim2", claimed).putLong("dist", totDist)
                    .putInt("map", selMap).putBoolean("free", freeMode).putInt("gfx", gfx).putInt("cam", camMode)
                    .putBoolean("fps", showFps).putBoolean("snd", snd)
                    .putString("modsel", ms.toString()).putString("modown", mo.toString()).apply();
        }

        // ---------- util ----------
        static int al(int col, float a) {
            int na = (int) (((col >>> 24) & 255) * Math.max(0f, Math.min(1f, a)));
            return (na << 24) | (col & 0xFFFFFF);
        }

        static int mixc(int a, int b, float f) {
            int r = (int) (((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * f);
            int g = (int) (((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * f);
            int bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * f);
            return 0xFF000000 | (r << 16) | (g << 8) | bl;
        }

        static int shade(int col, float f) {
            int r = Math.min(255, (int) (((col >> 16) & 255) * f));
            int g = Math.min(255, (int) (((col >> 8) & 255) * f));
            int b = Math.min(255, (int) ((col & 255) * f));
            return (col & 0xFF000000) | (r << 16) | (g << 8) | b;
        }

        static float clamp01(float v) { return Math.max(0f, Math.min(1f, v)); }
        static float lf(float a, float b, float k) { return a + (b - a) * k; }

        static float ss(float m, float a, float b) {
            float x = (m - a) / (b - a);
            x = x < 0f ? 0f : (x > 1f ? 1f : x);
            return x * x * (3f - 2f * x);
        }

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

        void toast(String s) { toast = s; toastT = 2.2f; }

        boolean free() { return freeMode || autoRide; }

        boolean owns(int cat, int i) { return MO_PRICE[cat][i] == 0 || (modOwn[cat] & (1 << i)) != 0; }

        int[] ms() { return modSel[bike]; }

        float effTop() { int[] m = ms(); return M_TOP[bike] + EX_TOP[m[1]] + TR_TOP[m[3]]; }
        float effAcc() { return M_ACC[bike] + EX_ACC[ms()[1]]; }

        int progress(int i) {
            switch (i) {
                case 1: case 7: return (int) (totDist / 1000L);
                case 2: case 8: return maxKmh;
                case 4: return dRaces;
                case 5: return tRaces;
                case 6: return rRaces;
                case 10: return puddleCnt;
                case 11: return modCnt;
                default: return wins;
            }
        }

        // ---------- ukuran ----------
        @Override
        protected void onSizeChanged(int w, int h, int ow, int oh) {
            W = w;
            H = h;
            u = H / 10f;
            pcx = W / 2f;
            pcy = H / 2f;
            fl = H * 0.9f;
            float s = 2.2f * u, g = 2.9f * u, n = 2.0f * u;
            ctl[0] = new float[]{0.6f * u, H - 0.5f * u - s, s, s};
            ctl[1] = new float[]{0.6f * u + s + 0.4f * u, H - 0.5f * u - s, s, s};
            ctl[2] = new float[]{W - 0.6f * u - g, H - 0.5f * u - g, g, g};
            ctl[3] = new float[]{ctl[2][0] - 0.4f * u - n, H - 0.5f * u - n, n, n};
            ctl[4] = new float[]{ctl[3][0] - 0.4f * u - n, H - 0.5f * u - n, n, n};
            vigSh = new RadialGradient(W / 2f, H / 2f, H * 1.15f, new int[]{0x00000000, 0x00000000, 0x99000000},
                    new float[]{0f, 0.58f, 1f}, Shader.TileMode.CLAMP);
        }

        // ---------- sentuhan ----------
        boolean inCtl(float x, float y) {
            float m = 0.3f * u;
            for (int k = 0; k < 5; k++) {
                float[] r = ctl[k];
                if (r != null && x >= r[0] - m && x <= r[0] + r[2] + m && y >= r[1] - m && y <= r[1] + r[3] + m) return true;
            }
            return false;
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            int a = e.getActionMasked();
            if (phase == PH_PLAY) {
                boolean live = playState != PS_DONE && !paused && !autoRide;
                boolean[] st = new boolean[5];
                if (live && a != MotionEvent.ACTION_UP && a != MotionEvent.ACTION_CANCEL) {
                    for (int i = 0; i < e.getPointerCount(); i++) {
                        if (a == MotionEvent.ACTION_POINTER_UP && i == e.getActionIndex()) continue;
                        if (orbDrag && e.getPointerId(i) == orbId) continue;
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
                    if (intro > 1f) toMenu();
                    return true;
                }
                if (phase == PH_MISS) {
                    downY = y; lastY = y; dragged = false; msDown = true;
                    if (y < 2.3f * u) hit(x, y);
                    return true;
                }
                boolean h = hit(x, y);
                if (!h && !orbDrag) {
                    boolean okPlay = phase == PH_PLAY && camMode == 4 && !inCtl(x, y);
                    boolean okShow = (phase == PH_GARAGE || phase == PH_MOD || phase == PH_CHAR) && x < W * 0.58f;
                    if (okPlay || okShow) {
                        orbDrag = true;
                        orbId = e.getPointerId(i);
                        orbLX = x; orbLY = y;
                        orbIdle = 3f;
                    }
                }
            } else if (a == MotionEvent.ACTION_MOVE) {
                if (orbDrag) {
                    int idx = e.findPointerIndex(orbId);
                    if (idx >= 0) {
                        float x = e.getX(idx), y = e.getY(idx);
                        if (phase == PH_PLAY) {
                            orbYaw -= (x - orbLX) * 0.008f;
                            orbPit = Math.max(-0.1f, Math.min(1.2f, orbPit + (y - orbLY) * 0.006f));
                        } else {
                            shYaw -= (x - orbLX) * 0.01f;
                            shPit = Math.max(-0.05f, Math.min(1.2f, shPit + (y - orbLY) * 0.006f));
                        }
                        orbLX = x; orbLY = y;
                        orbIdle = 3f;
                    }
                }
                if (phase == PH_MISS && msDown) {
                    float y = e.getY();
                    if (Math.abs(y - downY) > 0.25f * u) dragged = true;
                    if (dragged) msScroll -= (y - lastY);
                    lastY = y;
                }
            } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                orbDrag = false;
                if (phase == PH_MISS && msDown) {
                    msDown = false;
                    if (!dragged && a == MotionEvent.ACTION_UP) hit(e.getX(), e.getY());
                }
            } else if (a == MotionEvent.ACTION_POINTER_UP) {
                if (orbDrag && e.getPointerId(e.getActionIndex()) == orbId) orbDrag = false;
            }
            return true;
        }

        void reg(int id, float x, float y, float w, float h) {
            Btn b = bt[nb];
            if (b == null) { b = new Btn(); bt[nb] = b; }
            nb++;
            b.x = x; b.y = y; b.w = w; b.h = h; b.id = id;
        }

        void regClip(int id, float x, float y, float w, float h, float top, float bot) {
            float y0 = Math.max(y, top), y1 = Math.min(y + h, bot);
            if (y1 > y0) reg(id, x, y0, w, y1 - y0);
        }

        boolean hit(float x, float y) {
            for (int i = nb - 1; i >= 0; i--) {
                Btn b = bt[i];
                if (x >= b.x && x <= b.x + b.w && y >= b.y && y <= b.y + b.h) {
                    play(sClick);
                    onButton(b.id);
                    return true;
                }
            }
            return false;
        }

        void toMenu() {
            phase = PH_MENU; aiOn = false; autoRide = false; paused = false;
            traffic.clear(); birds.clear(); parts.clear();
            mountT = 1f; mountTarget = 1f; dist = 300f; v = 26f; px = 0.25f; pxv = 0f; lean = 0f;
            jy = 0f; jv = 0f; jp = 0f; jpv = 0f; shakeT = 0f; crashT = 0f;
            eng.stop(); rainS.stop();
        }

        void onButton(int id) {
            if (id >= 100 && id < 108) { modOption(id - 100); return; }
            if (id >= 90 && id < 96) { modCat = id - 90; return; }
            if (id >= 50 && id < 62) { claim(id - 50); return; }
            if (id >= 30 && id < 36) { jk = id - 30; save(); return; }
            if (id >= 40 && id < 46) { hm = id - 40; save(); return; }
            switch (id) {
                case 1: phase = PH_SEL; break;
                case 2: phase = PH_GARAGE; gview = bike; mountT = 0f; mountTarget = 0f; break;
                case 3: phase = PH_MOD; modCat = 0; break;
                case 4: phase = PH_CHAR; mountT = 0f; mountTarget = 1f; break;
                case 5: phase = PH_MISS; msScroll = 0f; break;
                case 6: startCine(); break;
                case 7: phase = PH_SET; resetArm = false; break;
                case 8: act.finish(); break;
                case 9: toMenu(); break;
                case 10:
                    if (phase == PH_GARAGE) gview = (gview + 5) % 6;
                    else { ch = (ch + 3) % 4; save(); }
                    break;
                case 11:
                    if (phase == PH_GARAGE) gview = (gview + 1) % 6;
                    else { ch = (ch + 1) % 4; save(); }
                    break;
                case 12: garageAction(); break;
                case 13: mountTarget = mountTarget > 0.5f ? 0f : 1f; break;
                case 20: selMap = 0; break;
                case 21: selMap = 1; break;
                case 22: selMap = 2; break;
                case 23: freeMode = false; break;
                case 24: freeMode = true; break;
                case 25: autoRide = false; startRun(); break;
                case 70:
                    paused = true;
                    bL = false; bR = false; bGas = false; bNit = false; bBrk = false;
                    eng.stop(); rainS.stop();
                    break;
                case 71: paused = false; engOn(); if (selMap == 2 && snd) rainS.start(); break;
                case 72: exitRun(); break;
                case 73: autoRide = false; startRun(); break;
                case 74: exitRun(); break;
                case 75: camMode = (camMode + 1) % 7; orbYaw = 0f; save(); break;
                case 80: setGfx(0); break;
                case 81: setGfx(1); break;
                case 82: setGfx(2); break;
                case 83: showFps = !showFps; save(); break;
                case 84:
                    snd = !snd;
                    if (!snd) { eng.stop(); rainS.stop(); }
                    save();
                    break;
                case 85:
                    if (resetArm) {
                        coins = 0; owned = 1; bike = 0; wins = 0; maxKmh = 0; dRaces = 0; tRaces = 0; rRaces = 0;
                        puddleCnt = 0; modCnt = 0; claimed = 0; totDist = 0L;
                        for (int i = 0; i < 6; i++) { modOwn[i] = 0; for (int j = 0; j < 6; j++) modSel[i][j] = 0; }
                        save(); resetArm = false; toast("Data direset");
                    } else { resetArm = true; resetT = 3f; toast("Ketuk sekali lagi untuk reset"); }
                    break;
                default: break;
            }
        }

        void setGfx(int g) {
            gfx = g;
            p.setAntiAlias(g >= 1);
            while (parts.size() > G_PART[g]) parts.remove(parts.size() - 1);
            save();
            toast("Grafik: " + GFX_NAME[g]);
        }

        void claim(int i) {
            boolean done = progress(i) >= MS_TARGET[i];
            if ((claimed & (1 << i)) != 0) toast("Sudah diklaim");
            else if (!done) toast("Misi belum selesai");
            else {
                claimed |= 1 << i;
                coins += MS_REWARD[i];
                save();
                play(sWin);
                toast("+" + num(MS_REWARD[i]) + " koin!");
            }
        }

        void garageAction() {
            int i = gview;
            if ((owned & (1 << i)) != 0) {
                bike = i; save();
                toast("Motor dipakai: " + M_NAME[i]);
            } else if (coins >= M_PRICE[i]) {
                coins -= M_PRICE[i];
                owned |= 1 << i;
                bike = i; save();
                play(sWin);
                toast("Berhasil membeli " + M_NAME[i] + "!");
            } else toast("Koin belum cukup, butuh " + num(M_PRICE[i] - coins) + " lagi");
        }

        void modOption(int i) {
            if (i >= MO_NAME[modCat].length) return;
            if (owns(modCat, i)) {
                modSel[gview][modCat] = i;
                save();
                toast(MC_NAME[modCat] + ": " + MO_NAME[modCat][i]);
            } else if (coins >= MO_PRICE[modCat][i]) {
                coins -= MO_PRICE[modCat][i];
                modOwn[modCat] |= 1 << i;
                modSel[gview][modCat] = i;
                modCnt++;
                save();
                play(sWin);
                toast("Terpasang: " + MO_NAME[modCat][i]);
            } else toast("Koin belum cukup, butuh " + num(MO_PRICE[modCat][i] - coins) + " lagi");
        }

        boolean back() {
            if (phase == PH_INTRO) { toMenu(); return true; }
            if (phase == PH_MENU) return false;
            if (phase == PH_PLAY) {
                if (playState == PS_DONE && doneT > 3f) exitRun();
                else if (paused) onButton(71);
                else onButton(70);
                return true;
            }
            toMenu();
            return true;
        }

        void pauseGame() {
            if (phase == PH_PLAY && playState != PS_DONE) onButton(70);
            else { eng.stop(); rainS.stop(); }
            save();
        }

        // ---------- geometri jalan ----------
        float roadX(float z) {
            float f = z < 0f ? 0f : (z > 150f ? 1f : z / 150f);
            float a = selMap == 1 ? 1.2f : (selMap == 2 ? 1.0f : 0.85f);
            return f * a * (34f * (float) Math.sin(z * 0.0036) + 16f * (float) Math.sin(z * 0.0013 + 1.3));
        }

        float roadYaw(float z) { return (float) Math.atan((roadX(z + 2f) - roadX(z - 2f)) / 4f); }
        float roadK(float z) { return (roadX(z + 4f) - 2f * roadX(z) + roadX(z - 4f)) / 16f; }

        void hazardOf(int n, float[] o) {
            o[0] = 0f;
            if (n < 3) return;
            int h = hash(n * 31L + selMap * 977L);
            int r = h % 100;
            float pp = selMap == 2 ? 36f : 0f, pt = selMap == 2 ? 26f : 12f;
            o[1] = (((h >> 8) & 255) / 255f) * 1.7f - 0.85f;
            o[3] = n * 24f + 3f + (((h >> 4) & 15) / 15f) * 16f;
            if (r < pp) { o[0] = 1f; o[2] = 1.2f + ((h >> 16) & 15) / 15f * 1.5f; }
            else if (r < pp + pt) { o[0] = 2f; o[2] = 0.35f + ((h >> 20) & 7) / 7f * 0.3f; }
        }

        boolean inEll(float lat, float zw, float[] o) {
            float rx = o[0] == 1f ? o[2] * 0.9f : o[2] + 0.08f;
            float rz = o[0] == 1f ? o[2] * 1.5f : o[2] * 1.15f + 0.08f;
            float dx = (lat * HW - o[1] * HW) / rx, dz = (zw - o[3]) / rz;
            return dx * dx + dz * dz < 1f;
        }

        // ---------- logika balapan ----------
        void startCine() {
            autoRide = true;
            startRun();
        }

        void startRun() {
            phase = PH_PLAY; playState = PS_COUNT; paused = false; won = false;
            dist = 3f; v = 0f; px = 0.25f; pxv = 0f; lean = 0f; nitro = M_NIT[bike]; nitroOn = false;
            crashT = 0f; shakeT = 0f; invT = 0f; raceT = 0f; goT = 0f; doneT = 0f; cineT = 0f;
            countT = 3.99f; lastSec = 4; maxKmhRun = 0f; reward = 0; mountT = 0f; mountTarget = 0f;
            jy = 0f; jv = 0f; jp = 0f; jpv = 0f; rb = 0f; potF = -999; potR = -999; pudN = -999; aiPot = -999;
            traffic.clear(); birds.clear(); parts.clear();
            spawnT = 0.6f; birdT = 2f; laneT = 0f; orbYaw = 0f;
            aiOn = !free();
            if (aiOn) initAi();
            if (selMap == 0) for (float z = 45f; z < 250f; z += 32f + rnd.nextFloat() * 18f) spawnCar(z);
            save();
            engOn();
            if (selMap == 2 && snd) rainS.start(); else rainS.stop();
        }

        void initAi() {
            aiTop = (effTop() / 3.6f) * (0.93f + rnd.nextFloat() * 0.11f);
            aiAcc = effAcc() * (0.9f + rnd.nextFloat() * 0.16f);
            aiBike = rnd.nextInt(6); aiJ = rnd.nextInt(6); aiH = rnd.nextInt(6); aiCh = rnd.nextInt(4);
            aiZ = 3f; aiV = 0f; aiLat = -0.25f; aiTgt = -0.25f; aiLean = 0f;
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

        void endRunStats() {
            totDist += (long) dist;
            if ((int) maxKmhRun > maxKmh) maxKmh = (int) maxKmhRun;
        }

        void finish(boolean win) {
            playState = PS_DONE;
            won = win;
            doneT = 0f;
            reward = win ? 600 : 150;
            coins += reward;
            if (win) wins++;
            if (selMap == 1) dRaces++; else if (selMap == 2) rRaces++; else tRaces++;
            endRunStats();
            save();
            play(win ? sWin : sLose);
            bL = false; bR = false; bGas = false; bNit = false; bBrk = false;
        }

        void exitRun() {
            if (playState != PS_DONE) {
                endRunStats();
                if (freeMode && !autoRide) {
                    reward = (int) (dist / 10f);
                    coins += reward;
                    toast("Jalan bebas selesai: +" + reward + " koin");
                }
            }
            save();
            autoRide = false;
            toMenu();
        }

        void part(int kind, float x, float y, float z, float vx, float vy, float vz, float life, float size, int col) {
            if (parts.size() >= G_PART[gfx]) return;
            parts.add(new float[]{x, y, z, vx, vy, vz, life, life, size, kind, col});
        }

        void splash(float wx, float wz, float intensity, boolean rear) {
            int n = (int) intensity + (gfx == 0 ? 1 : gfx == 1 ? 2 : 3);
            for (int i = 0; i < n; i++) {
                float side = rnd.nextBoolean() ? 1f : -1f;
                float out = 2.5f + rnd.nextFloat() * 5.5f + v * 0.1f;
                float vz = rear ? -v * 0.05f + rnd.nextFloat() * 2f : v * (0.35f + rnd.nextFloat() * 0.3f);
                part(0, wx + side * 0.12f, 0.05f, wz, side * out, 1.8f + rnd.nextFloat() * 3.5f + v * 0.04f, vz,
                        0.7f + rnd.nextFloat() * 0.5f, 0.045f, 0xFFD6EBFF);
                if (rnd.nextFloat() < 0.35f) part(1, wx + side * 0.15f, 0.1f, wz, side * 1.6f, 0.9f, vz * 0.5f, 0.8f, 0.35f, 0xFFEAF2F8);
            }
        }

        void hitHole(boolean front, float wx, float wz) {
            v *= 0.9f;
            shakeT = 0.5f;
            if (front) { jv -= 1.8f; jpv += 3.2f; } else { jv -= 1.4f; jpv -= 2.6f; }
            rb -= 0.05f;
            play(sHole);
            for (int i = 0; i < 12; i++) {
                float a = rnd.nextFloat() * 6.28f;
                part(3, wx, 0.05f, wz, (float) Math.cos(a) * (1f + rnd.nextFloat() * 2f), 2f + rnd.nextFloat() * 3f,
                        (float) Math.sin(a) * 2f + v * 0.3f, 0.9f, 0.05f, 0xFF2A2A2E);
            }
            for (int i = 0; i < 3; i++) part(2, wx, 0.1f, wz, rnd.nextFloat() - 0.5f, 0.5f, v * 0.2f, 0.9f, 0.4f, 0xFFB8B0A0);
            if (selMap == 2) splash(wx, wz, 5f, false);
            if (!front && v > 20f) pxv += (rnd.nextFloat() - 0.5f) * 0.8f;
        }

        void updateSuspension(float dt) {
            jv += (-170f * jy - 13f * jv) * dt;
            jy += jv * dt;
            jy = Math.max(-0.14f, Math.min(0.1f, jy));
            jpv += (-150f * jp - 11f * jpv) * dt;
            jp += jpv * dt;
            jp = Math.max(-0.22f, Math.min(0.22f, jp));
            rb += (jy * 1.4f - rb) * Math.min(1f, dt * 9f);
        }

        void updateParts(float dt) {
            for (int i = parts.size() - 1; i >= 0; i--) {
                float[] q = parts.get(i);
                q[6] -= dt;
                if (q[6] <= 0f) { parts.remove(i); continue; }
                int k = (int) q[9];
                if (k == 0 || k == 3) q[4] -= 9.8f * dt;
                else if (k == 1) { q[4] += 0.4f * dt; q[3] *= 1f - dt; }
                else { q[4] += 0.3f * dt; q[3] *= 1f - dt * 1.4f; q[5] *= 1f - dt * 0.6f; }
                q[0] += q[3] * dt; q[1] += q[4] * dt; q[2] += q[5] * dt;
                if ((k == 0 || k == 3) && q[1] < 0f) parts.remove(i);
            }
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
            int n = (int) Math.floor((aiZ + 0.68f) / 24f);
            hazardOf(n, hz);
            if (hz[0] != 0f && inEll(aiLat, aiZ + 0.68f, hz)) {
                if (hz[0] == 1f) { vmax *= 0.8f; if (aiZ - dist < 120f && aiZ > dist - 30f) splash(roadX(aiZ) + aiLat * HW, aiZ + 0.6f, 0f, false); }
                else if (aiPot != n) { aiPot = n; aiV *= 0.9f; }
            }
            float a = aiAcc * (1f - (float) Math.pow(Math.min(1f, aiV / vmax), 1.6f));
            if (aiV > vmax) a = -18f;
            aiV = Math.max(0f, aiV + a * dt);
            float dl = aiTgt - aiLat, mv = 1.1f * dt;
            float stp = Math.max(-mv, Math.min(mv, dl));
            aiLat += stp;
            aiLean += (stp / Math.max(dt, 0.001f) * 0.6f - aiLean) * Math.min(1f, dt * 8f);
            aiZ += aiV * dt;
        }

        void checkHazards(float dt) {
            float zf = dist + 0.68f, zr = dist - 0.68f;
            int n0 = (int) Math.floor((dist - 6f) / 24f), n1 = (int) Math.floor((dist + 6f) / 24f);
            boolean fp = false, rp = false;
            float wx = roadX(dist) + px * HW;
            for (int n = n0; n <= n1; n++) {
                hazardOf(n, hz);
                if (hz[0] == 0f) continue;
                boolean inF = inEll(px, zf, hz), inR = inEll(px, zr, hz);
                if (hz[0] == 1f) {
                    if (inF) { fp = true; if (pudN != n) { pudN = n; puddleCnt++; play(sSplash); shakeT = Math.max(shakeT, 0.2f); splash(wx, zf, 8f, false); } }
                    if (inR) rp = true;
                } else {
                    if (inF && potF != n) { potF = n; hitHole(true, wx, zf); }
                    if (inR && potR != n) { potR = n; hitHole(false, wx, zr); }
                }
            }
            if (fp && v > 2f) { splash(wx, zf, v * 0.12f, false); v *= 1f - 0.35f * dt; }
            if (rp && v > 2f) splash(wx, zr, v * 0.08f, true);
            if (selMap == 2 && gfx >= 1 && v > 22f && !fp && !rp && rnd.nextFloat() < 0.5f) {
                part(1, wx, 0.12f, zr, rnd.nextFloat() - 0.5f, 0.7f, -v * 0.1f, 0.6f, 0.3f, 0xFFDDE6EE);
            }
        }

        void updatePlay(float dt) {
            if (shakeT > 0f) shakeT -= dt;
            if (crashT > 0f) crashT -= dt;
            if (invT > 0f) invT -= dt;
            if (goT > 0f) goT -= dt;
            if (flashT > 0f) flashT -= dt;
            if (selMap == 2 && rnd.nextFloat() < dt * 0.06f) flashT = 0.3f;
            cineT += dt;
            float top = effTop() / 3.6f;
            if (playState == PS_COUNT) mountTarget = countT < 3.55f ? 1f : 0f;
            float dm = mountTarget - mountT, mx = dt / 2.4f;
            mountT += Math.max(-mx, Math.min(mx, dm));
            updateSuspension(dt);
            updateParts(dt);

            if (playState == PS_COUNT) {
                countT -= dt;
                int sec = (int) Math.ceil(countT);
                if (sec != lastSec && sec >= 1 && sec <= 3) { lastSec = sec; play(sBeep); }
                if (countT <= 0f && mountT > 0.97f) { playState = PS_RUN; goT = 1f; raceT = 0f; play(sGo); }
                if (countT < 0f) countT = 0f;
                eng.rate(bGas ? 1.5f : 0.75f);
                return;
            }

            boolean ctrl = playState == PS_RUN;
            float steer;
            boolean gas, brk;
            if (autoRide && ctrl) {
                float tgt = 0.3f * (float) Math.sin(raceT * 0.35f);
                steer = Math.max(-1f, Math.min(1f, (tgt - px) * 3f));
                gas = true; brk = false;
                nitroOn = false;
            } else {
                gas = ctrl && bGas; brk = ctrl && bBrk;
                boolean wasN = nitroOn;
                nitroOn = ctrl && bNit && nitro > 0.02f && v > 6f;
                if (nitroOn) { nitro -= dt; if (!wasN) play(sNitro); }
                else if (nitro < M_NIT[bike]) nitro = Math.min(M_NIT[bike], nitro + dt * 0.15f);
                steer = ctrl ? ((bR ? 1f : 0f) - (bL ? 1f : 0f)) : 0f;
            }
            int[] m = ms();
            boolean sand = selMap == 1 && Math.abs(px) > 0.97f;
            float vmax = top * (nitroOn ? 1.22f : 1f);
            if (sand) vmax = Math.min(vmax, top * TR_SAND[m[3]]);
            float a;
            if (gas) a = effAcc() * (1f - (float) Math.pow(Math.min(1f, v / vmax), 1.6f)) + (nitroOn ? effAcc() * 0.7f : 0f);
            else a = playState == PS_DONE ? -10f : -3f;
            if (brk) a -= 28f;
            if (v > vmax) a -= 22f;
            v = Math.max(0f, v + a * dt);
            float spf = Math.min(1f, v / 18f);
            float grip = TR_GRIP[m[3]] * (selMap == 2 ? TR_WET[m[3]] / 0.45f * 0.45f * 1.4f : 1f);
            float tgtV = steer * M_HND[bike] * (0.25f + 0.75f * spf);
            pxv += (tgtV - pxv) * Math.min(1f, dt * 9f * grip);
            pxv -= roadK(dist) * v * v * 0.9f / HW * dt;
            px += pxv * dt;
            lean += (steer - lean) * Math.min(1f, dt * 9f);
            if (selMap != 1) {
                if (px > 1.06f) { px = 1.06f; pxv = 0f; v = Math.max(0f, v - 25f * dt); shakeT = Math.max(shakeT, 0.15f); }
                if (px < -1.06f) { px = -1.06f; pxv = 0f; v = Math.max(0f, v - 25f * dt); shakeT = Math.max(shakeT, 0.15f); }
            } else px = Math.max(-2.4f, Math.min(2.4f, px));
            dist += v * dt;
            wspin += v / 0.3f * dt;
            if (ctrl) raceT += dt;
            float kmhNow = v * 3.6f;
            if (kmhNow > maxKmhRun) maxKmhRun = kmhNow;

            float wx = roadX(dist) + px * HW;
            if (sand && v > 3f) {
                int n = (int) (v / 9f) + 1;
                for (int i = 0; i < n; i++) {
                    float s = rnd.nextFloat() - 0.5f;
                    part(2, wx + s * 0.3f, 0.08f, dist - 0.7f, s * 3f, 0.5f + rnd.nextFloat() * 1.5f, -v * 0.1f, 0.9f, 0.4f, 0xFFE3B665);
                }
            }
            if (ctrl || playState == PS_DONE) checkHazards(dt);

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
                        float cw = (k[3] == 1f ? 0.26f : 0.22f) + 0.08f;
                        if (rz > -1.2f && rz < 2.6f && Math.abs(k[1] - px) < cw) {
                            crashT = 0.9f; invT = 1.0f; shakeT = 0.5f;
                            v = Math.min(v, k[2] * 0.6f);
                            px += (px >= k[1] ? 1f : -1f) * 0.18f;
                            nitroOn = false;
                            play(sCrash);
                        }
                    }
                }
                birdT -= dt;
                if (birdT <= 0f && birds.size() < 5) {
                    float dir = rnd.nextBoolean() ? 1f : -1f;
                    birds.add(new float[]{dist + 70f + rnd.nextFloat() * 140f, -dir * 16f, dir,
                            3f + rnd.nextFloat() * 4f, rnd.nextFloat() * 6f, 4f + rnd.nextFloat() * 3f});
                    birdT = 1.5f + rnd.nextFloat() * 2.5f;
                }
                for (int i = birds.size() - 1; i >= 0; i--) {
                    float[] b = birds.get(i);
                    b[1] += b[2] * b[5] * dt;
                    if (Math.abs(b[1]) > 18f || b[0] < dist - 10f) birds.remove(i);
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
            if (playState == PS_DONE) {
                doneT += dt;
                if (v < 1f) mountTarget = 0f;
            }
            eng.rate(0.7f + 1.9f * Math.min(1f, v / top) + (gas ? 0.12f : 0f) + (nitroOn ? 0.25f : 0f));
            if (playState == PS_DONE && v < 0.5f) eng.stop();
        }

        // ---------- proyeksi dan primitif ----------
        void trig() {
            ccY = (float) Math.cos(camYaw); csY = (float) Math.sin(camYaw);
            ccP = (float) Math.cos(camPit); csP = (float) Math.sin(camPit);
        }

        float dep(float x, float y, float z) {
            float dx = x - camX, dy = y - camY, dz = z - camZ;
            float z0 = dx * csY + dz * ccY;
            return z0 * ccP - dy * csP;
        }

        boolean pj(float x, float y, float z) {
            float dx = x - camX, dy = y - camY, dz = z - camZ;
            float x1 = dx * ccY - dz * csY, z0 = dx * csY + dz * ccY;
            float zz = z0 * ccP - dy * csP, yy = z0 * csP + dy * ccP;
            psz = zz;
            if (zz < NEAR) return false;
            psx = pcx + fl * x1 / zz;
            psy = pcy - fl * yy / zz;
            return true;
        }

        void lookAt(float cx, float cy, float cz, float tx2, float ty2, float tz2, float fovK) {
            camX = cx; camY = cy; camZ = cz;
            float dx = tx2 - cx, dy = ty2 - cy, dz = tz2 - cz;
            float hd = (float) Math.sqrt(dx * dx + dz * dz);
            camYaw = (float) Math.atan2(dx, dz);
            camPit = (float) Math.atan2(-dy, Math.max(hd, 0.0001f));
            fl = H * fovK;
            trig();
        }

        void poly3(Canvas c, int col, float[] w, int n) {
            if (n < 3 || n > 32) return;
            for (int i = 0; i < n; i++) {
                float dx = w[i * 3] - camX, dy = w[i * 3 + 1] - camY, dz = w[i * 3 + 2] - camZ;
                float x1 = dx * ccY - dz * csY, z0 = dx * csY + dz * ccY;
                ax_[i] = x1;
                ay_[i] = z0 * csP + dy * ccP;
                az_[i] = z0 * ccP - dy * csP;
            }
            int m = 0;
            for (int i = 0; i < n; i++) {
                int j = (i + 1 == n) ? 0 : i + 1;
                boolean ia = az_[i] >= NEAR, ja = az_[j] >= NEAR;
                if (ia) { bx_[m] = ax_[i]; by_[m] = ay_[i]; bz_[m] = az_[i]; m++; }
                if (ia != ja) {
                    float f = (NEAR - az_[i]) / (az_[j] - az_[i]);
                    bx_[m] = ax_[i] + (ax_[j] - ax_[i]) * f;
                    by_[m] = ay_[i] + (ay_[j] - ay_[i]) * f;
                    bz_[m] = NEAR;
                    m++;
                }
            }
            if (m < 3) return;
            path.reset();
            for (int i = 0; i < m; i++) {
                float sx = pcx + fl * bx_[i] / bz_[i], sy = pcy - fl * by_[i] / bz_[i];
                if (i == 0) path.moveTo(sx, sy); else path.lineTo(sx, sy);
            }
            path.close();
            fil(col);
            c.drawPath(path, p);
        }

        void q4(Canvas c, int col, float a, float b, float cc, float d, float e, float f, float g, float h, float i, float j, float k, float l) {
            qw[0] = a; qw[1] = b; qw[2] = cc; qw[3] = d; qw[4] = e; qw[5] = f;
            qw[6] = g; qw[7] = h; qw[8] = i; qw[9] = j; qw[10] = k; qw[11] = l;
            poly3(c, col, qw, 4);
        }

        void ellPts(float latM, float cz, float rxm, float rzm, int segs, float y, float zoff, float sc) {
            for (int i = 0; i < segs; i++) {
                float a = i * 6.2832f / segs;
                float pz = cz + (float) Math.sin(a) * rzm * sc + zoff;
                hzp[i * 3] = roadX(pz) + latM + (float) Math.cos(a) * rxm * sc;
                hzp[i * 3 + 1] = y;
                hzp[i * 3 + 2] = pz;
            }
        }

        void ring3(Canvas c, float latM, float cz, float rxm, float rzm, float sc, int col) {
            int segs = 16;
            path.reset();
            for (int i = 0; i < segs; i++) {
                float a = i * 6.2832f / segs;
                float pz = cz + (float) Math.sin(a) * rzm * sc;
                float pxw = roadX(pz) + latM + (float) Math.cos(a) * rxm * sc;
                if (!pj(pxw, 0.016f, pz)) return;
                if (i == 0) path.moveTo(psx, psy); else path.lineTo(psx, psy);
            }
            path.close();
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.5f + fl * 0.002f);
            p.setColor(col);
            c.drawPath(path, p);
            p.setStyle(Paint.Style.FILL);
        }

        // pool primitif
        Pr nw() {
            if (np >= pool.length) return null;
            Pr q = pool[np];
            if (q == null) { q = new Pr(); pool[np] = q; }
            np++;
            return q;
        }

        void aS(float x, float y, float z, float r, int col) {
            Pr q = nw(); if (q == null) return;
            q.type = 0; q.x0 = x; q.y0 = y; q.z0 = z; q.r = r; q.col = col; q.d = dep(x, y, z);
        }

        void aC(float x0, float y0, float z0, float x1, float y1, float z1, float r, int col) {
            Pr q = nw(); if (q == null) return;
            q.type = 1; q.x0 = x0; q.y0 = y0; q.z0 = z0; q.x1 = x1; q.y1 = y1; q.z1 = z1; q.r = r; q.col = col;
            q.d = dep((x0 + x1) * 0.5f, (y0 + y1) * 0.5f, (z0 + z1) * 0.5f);
        }

        void aQ(int col, float a, float b, float cc, float d, float e, float f, float g, float h, float i, float j, float k, float l) {
            Pr q = nw(); if (q == null) return;
            q.type = 2; q.col = col; q.n = 4;
            q.pt[0] = a; q.pt[1] = b; q.pt[2] = cc; q.pt[3] = d; q.pt[4] = e; q.pt[5] = f;
            q.pt[6] = g; q.pt[7] = h; q.pt[8] = i; q.pt[9] = j; q.pt[10] = k; q.pt[11] = l;
            q.d = dep((a + g) * 0.5f, (b + h) * 0.5f, (cc + i) * 0.5f);
        }

        void bb(int kind, float x, float y, float z, float hgt, float a) {
            Pr q = nw(); if (q == null) return;
            q.type = 3; q.k = kind; q.x0 = x; q.y0 = y; q.z0 = z; q.s = hgt; q.r = a; q.d = dep(x, y, z);
        }

        void box(float cx, float cy, float cz, float hx, float hy, float hzz, float yaw, int col) {
            float c = (float) Math.cos(yaw), s = (float) Math.sin(yaw);
            float[] X = new float[8], Y = new float[8], Z = new float[8];
            for (int i = 0; i < 8; i++) {
                float lx = (i & 1) != 0 ? hx : -hx, ly = (i & 2) != 0 ? hy : -hy, lz = (i & 4) != 0 ? hzz : -hzz;
                X[i] = cx + lx * c + lz * s; Y[i] = cy + ly; Z[i] = cz - lx * s + lz * c;
            }
            int[][] F = {{2, 3, 7, 6}, {4, 5, 7, 6}, {0, 1, 3, 2}, {1, 5, 7, 3}, {0, 4, 6, 2}};
            float[][] N = {{0, 1, 0}, {0, 0, 1}, {0, 0, -1}, {1, 0, 0}, {-1, 0, 0}};
            float[] ext = {hy, hzz, hzz, hx, hx};
            for (int f = 0; f < 5; f++) {
                float nx = N[f][0] * c + N[f][2] * s, ny = N[f][1], nz = -N[f][0] * s + N[f][2] * c;
                float fx = cx + nx * ext[f], fy = cy + ny * ext[f], fz = cz + nz * ext[f];
                if ((camX - fx) * nx + (camY - fy) * ny + (camZ - fz) * nz <= 0f) continue;
                float lit = 0.55f + 0.5f * Math.max(0f, nx * -0.35f + ny * 0.8f + nz * -0.45f);
                aQ(shade(col, lit), X[F[f][0]], Y[F[f][0]], Z[F[f][0]], X[F[f][1]], Y[F[f][1]], Z[F[f][1]],
                        X[F[f][2]], Y[F[f][2]], Z[F[f][2]], X[F[f][3]], Y[F[f][3]], Z[F[f][3]]);
            }
        }

        // ---------- model motor ----------
        void setT(float x, float y, float z, float yaw, float roll, float pit, float steer) {
            bwx = x; bwy = y; bwz = z;
            cYw = (float) Math.cos(yaw); sYw = (float) Math.sin(yaw);
            cRl = (float) Math.cos(roll); sRl = (float) Math.sin(roll);
            cPt = (float) Math.cos(pit); sPt = (float) Math.sin(pit);
            cSt = (float) Math.cos(steer); sSt = (float) Math.sin(steer);
        }

        void lw(float x, float y, float z, boolean st) {
            if (st) {
                float dz = z - STZ;
                float nx = x * cSt + dz * sSt;
                z = -x * sSt + dz * cSt + STZ;
                x = nx;
            }
            float y1 = y * cPt - z * sPt, z1 = y * sPt + z * cPt;
            float x2 = x * cRl - y1 * sRl, y2 = x * sRl + y1 * cRl;
            tx = bwx + x2 * cYw + z1 * sYw;
            ty = bwy + y2;
            tz = bwz - x2 * sYw + z1 * cYw;
        }

        void stl(float x, float z) {
            float dz = z - STZ;
            rsx = x * cSt + dz * sSt;
            rsz = -x * sSt + dz * cSt + STZ;
        }

        void LS(float x, float y, float z, float r, int col, boolean st) {
            lw(x, y, z, st);
            aS(tx, ty, tz, r, col);
        }

        void LC(float x0, float y0, float z0, float x1, float y1, float z1, float r, int col, boolean st) {
            lw(x0, y0, z0, st);
            float ax = tx, ay = ty, az = tz;
            lw(x1, y1, z1, st);
            aC(ax, ay, az, tx, ty, tz, r, col);
        }

        void LQ(int col, boolean st, float ax, float ay, float az, float bx, float by, float bz,
                float cx, float cy, float cz, float dx, float dy, float dz) {
            Pr q = nw(); if (q == null) return;
            q.type = 2; q.col = col; q.n = 4;
            lw(ax, ay, az, st); q.pt[0] = tx; q.pt[1] = ty; q.pt[2] = tz;
            lw(bx, by, bz, st); q.pt[3] = tx; q.pt[4] = ty; q.pt[5] = tz;
            lw(cx, cy, cz, st); q.pt[6] = tx; q.pt[7] = ty; q.pt[8] = tz;
            lw(dx, dy, dz, st); q.pt[9] = tx; q.pt[10] = ty; q.pt[11] = tz;
            q.d = dep((q.pt[0] + q.pt[6]) * 0.5f, (q.pt[1] + q.pt[7]) * 0.5f, (q.pt[2] + q.pt[8]) * 0.5f) - 0.03f;
        }

        void LD(float cx, float cy, float cz, float r, int col, int segs, boolean st) {
            Pr q = nw(); if (q == null) return;
            q.type = 2; q.col = col; q.n = segs;
            for (int i = 0; i < segs; i++) {
                float a = i * 6.2832f / segs;
                lw(cx, cy + r * (float) Math.cos(a), cz + r * (float) Math.sin(a), st);
                q.pt[i * 3] = tx; q.pt[i * 3 + 1] = ty; q.pt[i * 3 + 2] = tz;
            }
            lw(cx, cy, cz, st);
            q.d = dep(tx, ty, tz);
        }

        void wheel(float zc, float R, float tw, boolean fr, int tire, int rimC) {
            int n = G_TIRE[gfx];
            float Rr = R - tw * 0.5f;
            for (int i = 0; i < n; i++) {
                float a = i * 6.2832f / n + wspin;
                float yy = R + Rr * (float) Math.cos(a), zz = zc + Rr * (float) Math.sin(a);
                float rr = tw * 0.5f;
                int col = 0xFF151518;
                if (tire == 2 && (i & 1) == 0) rr *= 1.2f;
                if (tire == 1 && i % 5 == 0) col = 0xFF3A1414;
                if (tire == 3 && i % 3 == 0) col = 0xFF182230;
                LS(0f, yy, zz, rr, col, fr);
            }
            if (gfx == 0) {
                LD(-tw * 0.3f, R, zc, Rr * 0.9f, rimC, 12, fr);
                LD(tw * 0.3f, R, zc, Rr * 0.9f, rimC, 12, fr);
            } else {
                int sp2 = gfx == 1 ? 5 : 6;
                for (int i = 0; i < sp2; i++) {
                    float a = wspin + i * 6.2832f / sp2;
                    LC(0f, R, zc, 0f, R + Rr * 0.86f * (float) Math.cos(a), zc + Rr * 0.86f * (float) Math.sin(a), 0.014f, rimC, fr);
                }
                for (int i = 0; i < 12; i++) {
                    float a = i * 0.5236f + wspin;
                    LS(0f, R + Rr * 0.88f * (float) Math.cos(a), zc + Rr * 0.88f * (float) Math.sin(a), 0.014f, rimC, fr);
                }
                LD(tw * 0.42f, R, zc, Rr * 0.5f, 0xFFB0B8C0, 12, fr);
            }
            LS(0f, R, zc, 0.045f, METAL, fr);
        }

        void mirrors(int mir, boolean sport, int bc) {
            if (mir == 3) return;
            for (int s = -1; s <= 1; s += 2) {
                float gx, gy, gz;
                if (mir == 2) {
                    gx = s * 0.42f; gy = sport ? 1.0f : 1.03f; gz = 0.45f;
                    LS(gx, gy, gz, 0.03f, METAL, true);
                    LQ(0xFFAFCDE6, true, gx - 0.03f, gy, gz - 0.03f, gx + 0.03f, gy, gz - 0.03f, gx + 0.03f, gy + 0.035f, gz - 0.03f, gx - 0.03f, gy + 0.035f, gz - 0.03f);
                    LQ(0xFF6F8294, true, gx - 0.03f, gy - 0.035f, gz - 0.03f, gx + 0.03f, gy - 0.035f, gz - 0.03f, gx + 0.03f, gy, gz - 0.03f, gx - 0.03f, gy, gz - 0.03f);
                    continue;
                }
                float bx = sport ? s * 0.19f : s * 0.12f, by = sport ? 1.0f : 1.1f, bz = sport ? 0.43f : 0.5f;
                gx = sport ? s * 0.31f : s * 0.29f; gy = sport ? 1.145f : 1.26f; gz = sport ? 0.35f : 0.41f;
                LC(bx, by, bz, gx, gy - 0.03f, gz + 0.02f, 0.011f, BLK, true);
                float hw2 = mir == 1 ? 0.065f : 0.05f, hh = mir == 1 ? 0.045f : 0.04f;
                if (mir == 1) LQ(DARK, true, gx - hw2 - 0.01f, gy - hh - 0.01f, gz + 0.012f, gx + hw2 + 0.01f, gy - hh - 0.01f, gz + 0.012f, gx + hw2 + 0.01f, gy + hh + 0.01f, gz + 0.012f, gx - hw2 - 0.01f, gy + hh + 0.01f, gz + 0.012f);
                else LS(gx, gy, gz + 0.035f, 0.055f, bc, true);
                int top = mixc(0xFFB9D8F0, FOGC[selMap], 0.35f), bot = mixc(0xFF55606B, GRD_A[selMap], 0.4f);
                LQ(top, true, gx - hw2, gy, gz, gx + hw2, gy, gz, gx + hw2, gy + hh, gz, gx - hw2, gy + hh, gz);
                LQ(bot, true, gx - hw2, gy - hh, gz, gx + hw2, gy - hh, gz, gx + hw2, gy, gz, gx - hw2, gy, gz);
            }
        }

        void addBike(int mi, int[] m, boolean flame) {
            boolean sport = M_TYPE[mi] == 0;
            int bc = m[0] == 0 ? M_C1[mi] : BODY_COL[m[0]], ac = M_C2[mi], rim = RIM_COL[m[4]], lc = LIGHT_COL[m[5]];
            int ex = m[1], mir = m[2], tire = m[3];
            float R = sport ? 0.31f : 0.27f;
            float zr = sport ? (mi == 0 ? -0.74f : -0.68f) : -0.62f, zf = sport ? 0.68f : 0.62f;
            float twF = sport ? 0.11f : 0.09f;
            float twR = mi == 0 ? 0.21f : (mi == 5 ? 0.17f : (mi == 1 ? 0.16f : (mi == 4 ? 0.11f : 0.10f)));
            if (tire == 1) { twF += 0.02f; twR += 0.025f; }
            wheel(zf, R, twF, true, tire, rim);
            wheel(zr, R, twR, false, tire, rim);
            LC(-0.1f, R, zf, -0.09f, 1.0f, STZ - 0.04f, 0.022f, METAL, true);
            LC(0.1f, R, zf, 0.09f, 1.0f, STZ - 0.04f, 0.022f, METAL, true);
            LC(-0.12f, 0.4f, -0.3f, -0.12f, R, zr, 0.028f, METAL, false);
            LC(0.12f, 0.4f, -0.3f, 0.12f, R, zr, 0.028f, METAL, false);
            LS(0f, 0.9f, 0.62f + (sport ? 0f : -0.1f), 0.0f, bc, true);
            float ex0 = 0.18f, ey0 = 0.45f, ez0 = -0.82f;
            if (sport) {
                LC(0f, 0.42f, 0.2f, 0f, 0.42f, -0.12f, 0.17f, ENG, false);
                LC(0f, 0.95f, 0.3f, 0f, 0.97f, 0.0f, mi == 0 ? 0.12f : 0.16f, bc, false);
                LC(0f, 0.85f, -0.1f, 0f, 0.87f, -0.45f, 0.12f, DARK, false);
                LC(0f, 0.9f, -0.42f, 0f, 0.98f, -0.78f, mi == 0 ? 0.06f : 0.09f, bc, false);
                if (mi == 0) {
                    LC(-0.05f, 0.5f, -0.2f, -0.05f, 0.88f, 0.4f, 0.03f, ac, false);
                    LC(0.05f, 0.5f, -0.2f, 0.05f, 0.88f, 0.4f, 0.03f, ac, false);
                    LC(-0.36f, 1.0f, 0.5f, 0.36f, 1.0f, 0.5f, 0.014f, METAL, true);
                    LS(-0.36f, 1.0f, 0.5f, 0.028f, BLK, true);
                    LS(0.36f, 1.0f, 0.5f, 0.028f, BLK, true);
                    LS(0f, 0.93f, 0.62f, 0.085f, lc, true);
                    LC(0f, 0.93f, 0.58f, 0f, 0.93f, 0.6f, 0.095f, METAL, true);
                } else {
                    LC(-0.15f, 0.7f, 0.05f, -0.12f, 0.9f, 0.5f, 0.1f, bc, false);
                    LC(0.15f, 0.7f, 0.05f, 0.12f, 0.9f, 0.5f, 0.1f, bc, false);
                    LC(0f, 0.38f, 0.25f, 0f, 0.4f, -0.1f, 0.09f, ac, false);
                    LC(0f, 0.9f, 0.5f, 0f, 0.86f, 0.66f, 0.14f, bc, true);
                    LQ(0x88CFE8FF, true, -0.13f, 1.0f, 0.46f, 0.13f, 1.0f, 0.46f, 0.09f, 1.2f, 0.34f, -0.09f, 1.2f, 0.34f);
                    LC(-0.1f, 0.99f, 0.52f, -0.33f, 1.0f, 0.46f, 0.014f, METAL, true);
                    LC(0.1f, 0.99f, 0.52f, 0.33f, 1.0f, 0.46f, 0.014f, METAL, true);
                    LS(-0.34f, 1.0f, 0.46f, 0.028f, BLK, true);
                    LS(0.34f, 1.0f, 0.46f, 0.028f, BLK, true);
                    if (mi == 1) { LS(-0.07f, 0.9f, 0.68f, 0.045f, lc, true); LS(0.07f, 0.9f, 0.68f, 0.045f, lc, true); }
                    else {
                        LS(0f, 0.9f, 0.7f, 0.05f, lc, true);
                        LS(0f, 1.0f, -0.55f, 0.13f, bc, false);
                        LQ(ac, false, 0.16f, 0.86f, 0.5f, 0.34f, 0.88f, 0.46f, 0.34f, 0.9f, 0.4f, 0.16f, 0.9f, 0.44f);
                        LQ(ac, false, -0.16f, 0.86f, 0.5f, -0.34f, 0.88f, 0.46f, -0.34f, 0.9f, 0.4f, -0.16f, 0.9f, 0.44f);
                    }
                }
                if (mi != 0) LC(0f, 2 * R + 0.04f, zf + 0.12f, 0f, 2 * R + 0.06f, zf - 0.14f, 0.04f, bc, true);
            } else {
                float sc = mi == 2 ? 0.92f : (mi == 4 ? 1.1f : 1f);
                LQ(0xFF26262B, false, -0.2f, 0.23f, 0.3f, 0.2f, 0.23f, 0.3f, 0.2f, 0.23f, -0.05f, -0.2f, 0.23f, -0.05f);
                LC(-0.19f, 0.2f, 0.3f, -0.19f, 0.2f, -0.05f, 0.03f, DARK, false);
                LC(0.19f, 0.2f, 0.3f, 0.19f, 0.2f, -0.05f, 0.03f, DARK, false);
                LC(0f, 0.42f, 0.52f, 0f, 0.9f, 0.46f, 0.14f * sc, bc, false);
                LC(-0.13f, 0.4f, 0.4f, -0.13f, 0.88f, 0.4f, 0.06f * sc, bc, false);
                LC(0.13f, 0.4f, 0.4f, 0.13f, 0.88f, 0.4f, 0.06f * sc, bc, false);
                LC(-0.15f, 1.03f, 0.48f, 0.15f, 1.03f, 0.48f, 0.085f * sc, bc, true);
                LC(0f, 0.9f, 0.56f, 0f, 1.04f, 0.54f, 0.1f * sc, bc, true);
                LC(0f, 0.66f, -0.15f, 0f, 0.72f, -0.55f, 0.19f * sc, bc, false);
                LC(0f, 0.84f, 0.0f, 0f, 0.86f, -0.5f, 0.12f, DARK, false);
                LC(0f, 0.8f, -0.52f, 0f, 0.84f, -0.74f, 0.095f * sc, bc, false);
                LC(0f, 0.93f, -0.5f, 0f, 0.95f, -0.76f, 0.012f, METAL, false);
                LC(0.13f, 0.3f, -0.2f, 0.11f, R, zr, 0.07f, 0xFF3A3F45, false);
                LC(0f, 2 * R + 0.04f, zf + 0.1f, 0f, 2 * R + 0.06f, zf - 0.12f, 0.04f, bc, true);
                if (mi == 3) {
                    LS(-0.09f, 0.99f, 0.62f, 0.045f, lc, true);
                    LS(0.09f, 0.99f, 0.62f, 0.045f, lc, true);
                    LC(-0.2f, 0.7f, 0.1f, -0.2f, 0.7f, -0.5f, 0.02f, ac, false);
                    LC(0.2f, 0.7f, 0.1f, 0.2f, 0.7f, -0.5f, 0.02f, ac, false);
                    LC(-0.15f, 1.07f, 0.52f, 0.15f, 1.07f, 0.52f, 0.02f, ac, true);
                } else {
                    LS(0f, 1.0f, 0.62f, 0.06f, lc, true);
                    if (mi == 4) LC(-0.15f, 1.07f, 0.52f, 0.15f, 1.07f, 0.52f, 0.02f, ac, true);
                    else LC(-0.12f, 0.8f, -0.2f, -0.12f, 0.8f, -0.55f, 0.02f, ac, false);
                }
                LS(-0.32f, 1.03f, 0.45f, 0.028f, BLK, true);
                LS(0.32f, 1.03f, 0.45f, 0.028f, BLK, true);
                ex0 = 0.18f; ey0 = 0.38f; ez0 = -0.76f;
            }
            // knalpot
            int ti = 0xFFD9C48A;
            if (sport) {
                if (ex == 3) {
                    for (int s = -1; s <= 1; s += 2) {
                        LC(s * 0.14f, 0.28f, 0.2f, s * 0.17f, 0.3f, -0.3f, 0.03f, METAL, false);
                        LC(s * 0.17f, 0.3f, -0.3f, s * 0.19f, 0.46f, -0.8f, 0.045f, ti, false);
                    }
                    ex0 = 0.19f; ey0 = 0.46f; ez0 = -0.82f;
                } else {
                    LC(0.14f, 0.28f, 0.2f, 0.17f, 0.3f, -0.3f, ex == 0 ? 0.04f : 0.035f, METAL, false);
                    if (ex == 0) LC(0.17f, 0.3f, -0.3f, 0.18f, 0.42f, -0.76f, 0.06f, METAL, false);
                    else if (ex == 1) { LC(0.17f, 0.3f, -0.3f, 0.2f, 0.52f, -0.8f, 0.05f, ti, false); ex0 = 0.2f; ey0 = 0.52f; ez0 = -0.84f; }
                    else { LC(0.17f, 0.3f, -0.3f, 0.18f, 0.48f, -0.84f, 0.06f, 0xFF1A1A1E, false); LS(0.18f, 0.48f, -0.86f, 0.055f, METAL, false); ex0 = 0.18f; ey0 = 0.48f; ez0 = -0.88f; }
                }
            } else {
                if (ex == 3) {
                    for (int s = -1; s <= 1; s += 2) LC(s * 0.17f, 0.28f, -0.05f, s * 0.19f, 0.38f, -0.76f, 0.045f, ti, false);
                    ey0 = 0.38f;
                } else if (ex == 0) LC(0.17f, 0.28f, -0.05f, 0.19f, 0.34f, -0.72f, 0.06f, METAL, false);
                else if (ex == 1) LC(0.17f, 0.28f, -0.05f, 0.2f, 0.42f, -0.78f, 0.05f, ti, false);
                else { LC(0.17f, 0.28f, -0.05f, 0.19f, 0.36f, -0.78f, 0.065f, 0xFF1A1A1E, false); LS(0.19f, 0.36f, -0.8f, 0.058f, METAL, false); }
                ez0 = -0.8f;
            }
            mirrors(mir, sport, bc);
            LS(0f, 0.96f, sport ? -0.8f : -0.76f, 0.035f, 0xFFFF1744, false);
            LQ(0xFFF4F4F4, false, -0.1f, 0.78f, sport ? -0.84f : -0.8f, 0.1f, 0.78f, sport ? -0.84f : -0.8f,
                    0.1f, 0.88f, sport ? -0.84f : -0.8f, -0.1f, 0.88f, sport ? -0.84f : -0.8f);
            if (flame) {
                float f = 1f + 0.35f * (float) Math.sin(t * 45f);
                for (int i = 0; i < 3; i++) LS(ex0, ey0, ez0 - 0.08f - i * 0.1f * f, 0.05f - i * 0.013f, i == 0 ? 0xFFFFFFFF : (i == 1 ? 0xFFFFB300 : 0xCCFF6D00), false);
                if (ex == 3) for (int i = 0; i < 3; i++) LS(-ex0, ey0, ez0 - 0.08f - i * 0.1f * f, 0.05f - i * 0.013f, i == 0 ? 0xFFFFFFFF : (i == 1 ? 0xFFFFB300 : 0xCCFF6D00), false);
            }
            if (gfx >= 2) {
                lw(0f, 0.95f, zf + 0.3f, true);
                Pr q = nw();
                if (q != null) { q.type = 5; q.x0 = tx; q.y0 = ty; q.z0 = tz; q.r = 0.5f; q.col = lc; q.d = dep(tx, ty, tz); q.k = 1; }
                lw(0f, 0.96f, zr - 0.25f, false);
                q = nw();
                if (q != null) { q.type = 5; q.x0 = tx; q.y0 = ty; q.z0 = tz; q.r = 0.3f; q.col = 0xFFFF2020; q.d = dep(tx, ty, tz); q.k = 0; }
            }
        }

        void addRider(int chi, int jkc, int hmc, float m, int outcome, int mi, boolean fpv, float bob, float tuck) {
            boolean sport = M_TYPE[mi] == 0, fem = CH_FEM[chi];
            int shirt = COL[jkc], pants = 0xFF263244, glove = 0xFF151515, boot = 0xFF1A1A1A, helm = COL[hmc], skin = CH_SKIN[chi];
            float x0 = -0.95f, z0 = -0.05f;
            float eP = ss(m, 0.35f, 1f), eC = ss(m, 0.3f, 1f), eH = ss(m, 0f, 0.45f), eL = ss(m, 0.3f, 0.9f), eR = ss(m, 0.1f, 0.75f), sit = ss(m, 0.5f, 1f);
            float rPz = sport ? -0.30f : -0.28f;
            float pX = lf(x0, 0f, eP), pY = lf(0.95f, 0.90f, eP) + 0.12f * (float) Math.sin(Math.PI * eP) + bob, pZ = lf(z0, rPz, eP);
            float rSy = sport ? 1.36f - 0.05f * tuck : 1.42f, rSz = sport ? 0.10f + 0.08f * tuck : -0.12f;
            float sX = lf(x0, 0f, eC), sY = lf(1.48f, rSy, eC) + bob * 0.7f, sZ = lf(z0, rSz, eC);
            float hX = sX, hY = sY + 0.22f - 0.02f * eC, hZ = sZ + lf(0.02f, 0.10f, eC);
            if (outcome == 2 && m < 0.3f) hY -= 0.05f;
            if (!fpv) {
                LC(pX, pY, pZ, sX, sY, sZ, 0.15f, shirt, false);
                LS(pX, pY, pZ, 0.14f, pants, false);
                LS(sX, sY - 0.02f, sZ, 0.17f, shirt, false);
                LC(sX, sY, sZ, hX, hY - 0.1f, hZ, 0.05f, skin, false);
            }
            for (int s = -1; s <= 1; s += 2) {
                float e = (s < 0) ? eL : eR;
                float fsx = x0 + s * 0.12f, fsz = z0 + (s > 0 ? 0.06f : -0.06f);
                float frx = s * (sport ? 0.27f : 0.20f), fry = sport ? 0.33f : 0.26f, frz = sport ? -0.12f : 0.20f;
                float fX = lf(fsx, frx, e), fY = lf(0.05f, fry, e), fZ = lf(fsz, frz, e);
                float sw = (float) Math.sin(Math.PI * e);
                fY += s > 0 ? 0.85f * sw : 0.08f * sw;
                float hpX = pX + s * 0.1f, hpY = pY - 0.05f, hpZ = pZ;
                float kX = (hpX + fX) * 0.5f + s * 0.05f, kY = (hpY + fY) * 0.5f + (s > 0 ? 0.12f * sw : 0f);
                float kZ = (hpZ + fZ) * 0.5f + lf(0.05f, sport ? 0.2f : 0.16f, sit);
                        float kZ = (hpZ + fZ) * 0.5f + 1f * 0.05f; 
        } // <-- Tambahan 1: Nutup 'for' (baris 1540)
    } // <-- Tambahan 2: Nutup method 'addRider' (baris 1523)

} // <-- Tambahan 3: Nutup class GameView
} // <-- Tambahan 4: Nutup class MainActivity
