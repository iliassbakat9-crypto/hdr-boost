package com.hdrboost.overlay;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.widget.LinearLayout;
import android.widget.TextView;

public class OverlayService extends Service {

    static final String ACTION_STOP = "com.hdrboost.overlay.STOP";
    private static final String CHANNEL_ID = "hdr_overlay";
    private static final int NOTIF_ID = 1;
    private static final int FGS_SPECIAL_USE = 0x40000000; // FOREGROUND_SERVICE_TYPE_SPECIAL_USE

    private final Handler main = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private WebView webView;
    private LinearLayout panel;
    private TextView bubble;
    private WindowManager.LayoutParams params;
    private WindowManager.LayoutParams bubbleParams;
    private boolean panelShown = false;
    private boolean bubbleShown = false;
    private int panelW, panelH, screenW, screenH;

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onCreate() {
        super.onCreate();
        createChannel();
        startForegroundCompat();
        if (!Settings.canDrawOverlays(this)) {
            stopSelf();
            return;
        }
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        float d = getResources().getDisplayMetrics().density;
        screenW = getResources().getDisplayMetrics().widthPixels;
        screenH = getResources().getDisplayMetrics().heightPixels;
        panelW = Math.min((int) (340 * d), screenW - (int) (16 * d));
        panelH = (int) (520 * d);
        buildViews(d);
        showPanel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) stopSelf();
        return START_STICKY;
    }

    private void buildViews(float d) {
        webView = new WebView(this);
        webView.setBackgroundColor(Color.TRANSPARENT);
        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setDomStorageEnabled(true);
        webView.getSettings().setUseWideViewPort(true);
        webView.getSettings().setLoadWithOverviewMode(true);
        webView.addJavascriptInterface(new Bridge(), "hdrApp");
        webView.loadUrl("file:///android_asset/index.html");

        int gripH = (int) (18 * d);
        View grip = new View(this);
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.argb(200, 111, 211, 230));
        gd.setCornerRadii(new float[]{14 * d, 14 * d, 14 * d, 14 * d, 0, 0, 0, 0});
        grip.setBackground(gd);
        grip.setOnTouchListener(dragListener());

        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.addView(grip, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, gripH));
        panel.addView(webView, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, panelH - gripH));

        params = new WindowManager.LayoutParams(panelW, panelH,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        params.x = screenW - panelW - (int) (12 * d);
        params.y = (int) (80 * d);

        int bs = (int) (52 * d);
        bubble = new TextView(this);
        bubble.setText("H");
        bubble.setGravity(Gravity.CENTER);
        bubble.setTextSize(18);
        bubble.setTypeface(Typeface.DEFAULT_BOLD);
        bubble.setTextColor(Color.parseColor("#06202A"));
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(Color.parseColor("#6FD3E6"));
        bubble.setBackground(bg);
        bubble.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showPanel(); }
        });
        bubbleParams = new WindowManager.LayoutParams(bs, bs,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        bubbleParams.gravity = Gravity.TOP | Gravity.START;
    }

    private View.OnTouchListener dragListener() {
        return new View.OnTouchListener() {
            private float downX, downY;
            private int startX, startY;

            @Override
            public boolean onTouch(View v, MotionEvent ev) {
                switch (ev.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = ev.getRawX();
                        downY = ev.getRawY();
                        startX = params.x;
                        startY = params.y;
                        break;
                    case MotionEvent.ACTION_MOVE:
                        params.x = clamp((int) (startX + (ev.getRawX() - downX)), 0, screenW - panelW);
                        params.y = clamp((int) (startY + (ev.getRawY() - downY)), 0, screenH - panelH);
                        wm.updateViewLayout(panel, params);
                        break;
                }
                return true;
            }
        };
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private void showPanel() {
        if (panelShown) return;
        if (bubbleShown) {
            wm.removeView(bubble);
            bubbleShown = false;
        }
        wm.addView(panel, params);
        panelShown = true;
    }

    private void hidePanel() {
        if (!panelShown) return;
        wm.removeView(panel);
        panelShown = false;
        bubbleParams.x = params.x;
        bubbleParams.y = params.y;
        wm.addView(bubble, bubbleParams);
        bubbleShown = true;
    }

    public class Bridge {
        @JavascriptInterface
        public void hide() {
            main.post(new Runnable() { @Override public void run() { hidePanel(); } });
        }

        @JavascriptInterface
        public void minimize() {
            main.post(new Runnable() { @Override public void run() { hidePanel(); } });
        }

        @JavascriptInterface
        public void quit() {
            main.post(new Runnable() { @Override public void run() { stopSelf(); } });
        }
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "HDR Boost", NotificationManager.IMPORTANCE_LOW);
            getSystemService(NotificationManager.class).createNotificationChannel(ch);
        }
    }

    private void startForegroundCompat() {
        PendingIntent stopPi = PendingIntent.getService(this, 0,
                new Intent(this, OverlayService.class).setAction(ACTION_STOP),
                PendingIntent.FLAG_IMMUTABLE);
        Notification notif = new Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("HDR Boost")
                .setContentText("النافذة العائمة تعمل (محاكاة)")
                .setSmallIcon(android.R.drawable.ic_menu_view)
                .setOngoing(true)
                .addAction(new Notification.Action.Builder(
                        android.R.drawable.ic_menu_close_clear_cancel, "إنهاء", stopPi).build())
                .build();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, notif, FGS_SPECIAL_USE);
        } else {
            startForeground(NOTIF_ID, notif);
        }
    }

    @Override
    public void onDestroy() {
        if (panelShown) wm.removeView(panel);
        if (bubbleShown) wm.removeView(bubble);
        if (webView != null) webView.destroy();
        super.onDestroy();
    }
      }
