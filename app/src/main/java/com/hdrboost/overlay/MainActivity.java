package com.hdrboost.overlay;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {

    private TextView status;
    private Button button;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        int pad = (int) (24 * getResources().getDisplayMetrics().density);

        status = new TextView(this);
        status.setTextSize(16);
        status.setGravity(Gravity.CENTER);

        button = new Button(this);
        button.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { onButtonClick(); }
        });

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(pad, pad, pad, pad);
        root.addView(status);
        root.addView(button);
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        boolean ok = Settings.canDrawOverlays(this);
        status.setText(ok
            ? "جاهز. ستظهر نافذة HDR Boost فوق التطبيقات الأخرى.\n(محاكاة فقط)"
            : "يلزم السماح لـ HDR Boost بالعرض فوق التطبيقات الأخرى أولًا.");
        button.setText(ok ? "تشغيل النافذة العائمة" : "فتح إعداد السماح");
    }

    private void onButtonClick() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())));
            return;
        }
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        }
        startForegroundService(new Intent(this, OverlayService.class));
        moveTaskToBack(true);
    }
}
