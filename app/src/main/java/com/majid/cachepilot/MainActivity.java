package com.majid.cachepilot;

import android.app.Activity;
import android.app.usage.StorageStats;
import android.app.usage.StorageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Process;
import android.os.storage.StorageManager;
import android.provider.Settings;
import android.net.Uri;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class MainActivity extends Activity {
    private LinearLayout root, list;
    private TextView summary, permissionHint;
    private final List<AppCache> apps = new ArrayList<>();
    private static class AppCache {
        String label, pkg; long cache;
        AppCache(String l, String p, long c) { label=l; pkg=p; cache=c; }
    }
    @Override public void onCreate(Bundle b) { super.onCreate(b); buildUi(); loadApps(); }
    @Override protected void onResume() { super.onResume(); if (root != null) loadApps(); }
    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + .5f); }
    private TextView text(String s, int size, boolean bold) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(0xFF211F26);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD); return t;
    }
    private void buildUi() {
        root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setPadding(dp(18),dp(24),dp(18),dp(12)); root.setBackgroundColor(0xFFF7F5FC);
        TextView title = text("CachePilot", 28, true); root.addView(title);
        TextView sub = text("مدیریت حافظهٔ کش برنامه‌ها", 14, false); sub.setTextColor(0xFF625D6B); root.addView(sub);
        summary = text("در حال بررسی حافظه…", 16, true); summary.setPadding(0,dp(20),0,dp(12)); root.addView(summary);
        permissionHint = text("", 13, false); permissionHint.setTextColor(0xFF625D6B); root.addView(permissionHint);
        Button grant = new Button(this); grant.setText("فعال‌سازی دسترسی آمار مصرف"); grant.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))); root.addView(grant);
        Button refresh = new Button(this); refresh.setText("به‌روزرسانی فهرست"); refresh.setOnClickListener(v -> loadApps()); root.addView(refresh);
        ScrollView scroll = new ScrollView(this); list = new LinearLayout(this); list.setOrientation(LinearLayout.VERTICAL); list.setPadding(0,dp(10),0,dp(30)); scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(-1,0,1)); setContentView(root);
    }
    private boolean hasUsageAccess() {
        try {
            android.app.AppOpsManager a=(android.app.AppOpsManager)getSystemService(Context.APP_OPS_SERVICE);
            int mode=a.checkOpNoThrow("android:get_usage_stats", Process.myUid(), getPackageName());
            return mode==android.app.AppOpsManager.MODE_ALLOWED;
        } catch(Exception e) { return false; }
    }
    private void loadApps() {
        if (list == null) return;
        list.removeAllViews(); apps.clear();
        if (!hasUsageAccess()) {
            summary.setText("برای خواندن حجم کش، ابتدا دسترسی لازم را فعال کنید.");
            permissionHint.setText("در صفحهٔ بازشده، CachePilot را پیدا کنید و دسترسی Usage access را روشن کنید؛ سپس به برنامه برگردید.");
            return;
        }
        permissionHint.setText("فهرست بر اساس حجم کش مرتب شده است. پاک‌سازی نهایی در تنظیمات خود اندروید انجام می‌شود.");
        PackageManager pm=getPackageManager(); StorageStatsManager sm=(StorageStatsManager)getSystemService(Context.STORAGE_STATS_SERVICE);
        UUID uuid=StorageManager.UUID_DEFAULT; long total=0;
        for (ApplicationInfo ai : pm.getInstalledApplications(PackageManager.GET_META_DATA)) {
            try {
                StorageStats st=sm.queryStatsForPackage(uuid, ai.packageName, android.os.Process.myUserHandle());
                long c=st.getCacheBytes(); apps.add(new AppCache(pm.getApplicationLabel(ai).toString(), ai.packageName, c)); total+=c;
            } catch (Exception ignored) { }
        }
        Collections.sort(apps, (a,b)->Long.compare(b.cache,a.cache));
        summary.setText(String.format(Locale.getDefault(), "%d برنامه  •  مجموع کش قابل‌خواندن: %s", apps.size(), fmt(total)));
        for (AppCache a: apps) addRow(a);
    }
    private void addRow(AppCache a) {
        LinearLayout card=new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL); card.setPadding(dp(14),dp(12),dp(14),dp(8));
        card.setBackgroundColor(0xFFFFFFFF); LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2); cp.setMargins(0,0,0,dp(9)); list.addView(card,cp);
        TextView name=text(a.label,16,true); card.addView(name);
        TextView info=text(fmt(a.cache)+" کش  •  "+a.pkg,12,false); info.setTextColor(0xFF625D6B); info.setPadding(0,dp(4),0,dp(4)); card.addView(info);
        Button open=new Button(this); open.setText("بازکردن تنظیمات حافظه و پاک‌کردن کش"); open.setOnClickListener(v->{
            try { Intent i=new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:"+a.pkg)); startActivity(i); }
            catch(Exception e){ Toast.makeText(this,"امکان بازکردن تنظیمات این برنامه وجود ندارد",Toast.LENGTH_SHORT).show(); }
        }); card.addView(open);
    }
    private String fmt(long b) {
        if (b<1024) return b+" B"; if (b<1024*1024) return String.format(Locale.getDefault(),"%.1f KB",b/1024.0);
        if (b<1024L*1024*1024) return String.format(Locale.getDefault(),"%.1f MB",b/(1024.0*1024));
        return String.format(Locale.getDefault(),"%.2f GB",b/(1024.0*1024*1024));
    }
}
