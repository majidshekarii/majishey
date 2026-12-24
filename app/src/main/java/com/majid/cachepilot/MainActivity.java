package com.majid.cachepilot;

import android.app.Activity;
import android.app.AlertDialog;
import android.animation.ObjectAnimator;
import android.content.res.Configuration;
import android.app.AppOpsManager;
import android.app.usage.StorageStats;
import android.app.usage.StorageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Drawable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import android.net.Uri;
import android.os.Bundle;
import android.os.Process;
import android.os.storage.StorageManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.MotionEvent;
import android.widget.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class MainActivity extends Activity {
    private LinearLayout content, appList;
    private FrameLayout rootLayout, drawerLayer, drawerPanel;
    private float touchStartX, touchStartY;
    private boolean drawerOpen=false;
    private TextView totalValue, appCount, hint, grantAccess;
    private CacheChart chart;
    private Typeface vazir;
    private final List<AppCache> apps = new ArrayList<>();
    private static final String PREFS = "cache_history";
    private static final DateTimeFormatter KEY = DateTimeFormatter.ISO_LOCAL_DATE;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private volatile boolean loading = false;
    private TextView refreshView;
    private static final int REQ_CLEAR_CACHE = 701;
    private boolean isFa() { return prefs().getString("language", "en").equals("fa"); }
    private boolean isDark() { String v=prefs().getString("theme","system"); return v.equals("dark") || (v.equals("system") && (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES); }
    private boolean drawerOnRight() { return isFa(); }
    private String tr(String s) {
        if (isFa()) return s;
        String[][] m={{"مدیریت هوشمند حافظهٔ کش","Smart cache manager"},{"مدیریت و شخصی‌سازی برنامه","Manage and personalise the app"},{"برنامه شناسایی‌شده","Identified app"},{"برنامه شناسایی‌نشده","Unidentified app"},{"برنامه‌ی شناسایی نشده","Unidentified app"},{"مجموع حافظهٔ کش","Total cache size"},{"در حال محاسبه…","Calculating…"},{"برنامه‌های نصب‌شده","Installed apps"},{"تازه‌سازی","Refresh"},{"فعال‌سازی دسترسی آمار مصرف","Enable Usage Access"},{"برای نمایش آمار، دسترسی Usage access را فعال کن.","Enable Usage Access to view statistics."},{"روند ۳۰ روز اخیر","Last 30 days"},{"ثبت روزانه","Daily log"},{"مجموع کش برنامه‌ها در هر روز · از زمان فعال‌سازی","Daily app cache total · since activation"},{"سوابق از این روز به بعد، با بازکردن برنامه ذخیره می‌شوند.","History is saved each time you open the app."},{"مدیریت","Clean"},{"پاکسازی","Clean"},{" کش"," cache"},{"برنامه قابل‌مدیریت","manageable apps"},{"نیازمند دسترسی","Permission required"},{"برای نمایش آمار، دسترسی لازم است","Usage access is required"},{"۳۰ روز قبل","30 days ago"},{"امروز","Today"},{"زنده","LIVE"},{"پاک‌سازی همه کش‌ها","Clear all app caches"},{"تنظیمات","Settings"},{"دسترسی‌ها","Permissions"},{"قالب برنامه","App theme"},{"زبان برنامه","App language"},{"روشن","Light"},{"تیره","Dark"},{"مطابق دستگاه","System default"},{"فارسی","Persian"},{"انگلیسی","English"},{"برای تغییر وضعیت، صفحه دسترسی آمار مصرف باز می‌شود. خاموش‌کردن دسترسی باید از همان صفحه انجام شود.","Usage Access settings will open. Revoke access there to turn it off."},{"برای پاک‌سازی کش برنامه‌ها، پنجره مدیریت حافظه اندروید باز می‌شود. نتیجه به نسخه اندروید و مجوزهای سیستم بستگی دارد.","Android storage management will open. Available cache cleanup depends on Android and system permissions."},{"امکان بازکردن مدیریت حافظه وجود ندارد.","Could not open storage management."},{"دسترسی آمار مصرف","Usage access"},{"دسترسی‌ها","Permissions"},{"قالب برنامه","App theme"},{"زبان برنامه","App language"},{"تنظیمات","Settings"},{"وضعیت حافظه","Storage status"},{"گزارش مصرف","Usage report"},{"سوابق از زمان فعال‌سازی دسترسی ذخیره می‌شوند.","History is saved after enabling Usage Access."}};
        for(String[] p:m) if(s.equals(p[0])) return p[1];
        return s;
    }

    private static class AppCache {
        String label, pkg; long cache; Drawable icon;
        AppCache(String l, String p, long c, Drawable i) { label=l; pkg=p; cache=c; icon=i; }
    }

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        try { vazir = Typeface.createFromAsset(getAssets(), "fonts/Vazirmatn-Regular.ttf"); }
        catch (Exception ignored) { vazir = Typeface.create("sans-serif", Typeface.NORMAL); }
        int bar=isDark()?0xFF101218:0xFFF4F5F9; getWindow().setStatusBarColor(bar); getWindow().setNavigationBarColor(bar);
        getWindow().getDecorView().setSystemUiVisibility(isDark()?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        buildUi();
    }

    @Override protected void onResume() { super.onResume(); if (content != null) loadApps(); }
    @Override protected void onDestroy() { worker.shutdownNow(); super.onDestroy(); }

    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + .5f); }
    private TextView label(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(tr(s)); t.setTextSize(size); if (isDark() && (Color.red(color)*299+Color.green(color)*587+Color.blue(color)*114)/1000 < 145) color=0xFFE7ECF5; t.setTextColor(color);
        t.setGravity((isFa()?Gravity.RIGHT:Gravity.LEFT) | Gravity.CENTER_VERTICAL); t.setTypeface(vazir, bold ? Typeface.BOLD : Typeface.NORMAL);
        t.setIncludeFontPadding(true); t.setTextDirection(isFa()?View.TEXT_DIRECTION_RTL:View.TEXT_DIRECTION_LTR); return t;
    }
    private GradientDrawable glass(int c1, int c2, int stroke) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{c1,c2});
        d.setCornerRadius(dp(26)); d.setStroke(dp(1), stroke); return d;
    }
    private TextView action(String title, int bg, int fg, Runnable click) {
        TextView v=label(title,13,fg,true); v.setGravity(Gravity.CENTER); v.setPadding(dp(14),dp(11),dp(14),dp(11));
        v.setBackground(glass(bg,bg,0x55FFFFFF)); v.setClickable(true); v.setOnClickListener(w->click.run()); return v;
    }

    private void buildUi() {
        final int bg=isDark()?0xFF101114:0xFFF2F2F5;
        final int surface=isDark()?0xFF202127:0xFFFFFFFF;
        final int primary=isDark()?0xFFF4F4F6:0xFF090A0C;
        final int secondary=isDark()?0xFFA6A7AE:0xFF85868D;
        FrameLayout root=new FrameLayout(this); rootLayout=root; root.setBackgroundColor(bg);
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true); scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        content=new LinearLayout(this); content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20),dp(48),dp(20),dp(28));
        content.setLayoutDirection(isFa()?View.LAYOUT_DIRECTION_RTL:View.LAYOUT_DIRECTION_LTR);
        scroll.addView(content); root.addView(scroll); setContentView(root);

        LinearLayout top=new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL);
        top.setLayoutDirection(isFa()?View.LAYOUT_DIRECTION_RTL:View.LAYOUT_DIRECTION_LTR);
        View menu=new View(this) {
            private final Paint stroke=new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                stroke.setColor(primary); stroke.setStrokeWidth(dp(1.55f));
                stroke.setStrokeCap(Paint.Cap.ROUND);
                float cx=getWidth()/2f, cy=getHeight()/2f;
                canvas.drawLine(cx-dp(9),cy-dp(6),cx+dp(9),cy-dp(6),stroke);
                canvas.drawLine(cx-dp(9),cy,cx+dp(5),cy,stroke);
                canvas.drawLine(cx-dp(9),cy+dp(6),cx+dp(1),cy+dp(6),stroke);
            }
        };
        menu.setBackgroundColor(Color.TRANSPARENT); menu.setContentDescription(tr("تنظیمات"));
        menu.setOnClickListener(v->openDrawer());
        top.addView(menu,new LinearLayout.LayoutParams(dp(42),dp(48)));
        TextView pageTitle=label("CachePilot",27,primary,true);
        pageTitle.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams titleP=new LinearLayout.LayoutParams(-2,-2);
        if(isFa()) titleP.rightMargin=dp(3); else titleP.leftMargin=dp(3);
        top.addView(pageTitle,titleP);
        content.addView(top);
        View topSpace=new View(this); content.addView(topSpace,new LinearLayout.LayoutParams(1,dp(14)));

        addSectionTitle("وضعیت حافظه");
        LinearLayout summary=oneUiGroup();
        LinearLayout summaryRow=new LinearLayout(this); summaryRow.setOrientation(LinearLayout.VERTICAL);
        summaryRow.setPadding(dp(20),dp(19),dp(20),dp(18));
        summaryRow.addView(label("مجموع حافظهٔ کش",15,secondary,false));
        totalValue=label("در حال محاسبه…",34,primary,true); totalValue.setPadding(0,dp(8),0,dp(5)); summaryRow.addView(totalValue);
        LinearLayout stats=new LinearLayout(this); stats.setGravity(Gravity.CENTER_VERTICAL);
        appCount=label("— برنامه شناسایی‌شده",13,secondary,false); stats.addView(appCount,new LinearLayout.LayoutParams(0,-2,1));
        summaryRow.addView(stats); summary.addView(summaryRow);
        LinearLayout.LayoutParams sumP=new LinearLayout.LayoutParams(-1,-2); sumP.bottomMargin=dp(20); content.addView(summary,sumP);

        addSectionTitle("گزارش مصرف");
        LinearLayout history=oneUiGroup();
        LinearLayout historyInner=new LinearLayout(this); historyInner.setOrientation(LinearLayout.VERTICAL);
        historyInner.setPadding(dp(18),dp(16),dp(18),dp(14));
        LinearLayout chartHead=new LinearLayout(this); chartHead.setGravity(Gravity.CENTER_VERTICAL);
        chartHead.addView(label("روند ۳۰ روز اخیر",16,primary,true),new LinearLayout.LayoutParams(0,-2,1));
        TextView daily=label("ثبت روزانه",12,secondary,false); chartHead.addView(daily); historyInner.addView(chartHead);
        chart= new CacheChart(this);
        LinearLayout.LayoutParams chartP=new LinearLayout.LayoutParams(-1,dp(150)); chartP.topMargin=dp(12); historyInner.addView(chart,chartP);
        TextView foot=label("سوابق از زمان فعال‌سازی دسترسی ذخیره می‌شوند.",11,secondary,false);
        foot.setPadding(0,dp(6),0,0); historyInner.addView(foot);
        history.addView(historyInner); LinearLayout.LayoutParams histP=new LinearLayout.LayoutParams(-1,-2); histP.bottomMargin=dp(20); content.addView(history,histP);

        LinearLayout appsHeader=new LinearLayout(this);
        appsHeader.setGravity(Gravity.CENTER_VERTICAL);
        appsHeader.setLayoutDirection(isFa()?View.LAYOUT_DIRECTION_RTL:View.LAYOUT_DIRECTION_LTR);
        TextView installed=label("برنامه‌های نصب‌شده",14,secondary,true);
        installed.setPadding(dp(8),0,dp(8),dp(9));
        appsHeader.addView(installed,new LinearLayout.LayoutParams(0,-2,1));
        TextView refresh=label("⟳",26,primary,false);
        refresh.setGravity(Gravity.CENTER);
        refresh.setBackgroundColor(Color.TRANSPARENT);
        refresh.setContentDescription(tr("تازه‌سازی"));
        refresh.setOnClickListener(v->{
            ObjectAnimator.ofFloat(refresh,"rotation",0f,360f).setDuration(520).start();
            loadApps();
        });
        appsHeader.addView(refresh,new LinearLayout.LayoutParams(dp(44),dp(42)));
        LinearLayout.LayoutParams appsHeaderP=new LinearLayout.LayoutParams(-1,-2);
        appsHeaderP.bottomMargin=dp(2);
        content.addView(appsHeader,appsHeaderP);
        hint=label("",12,secondary,false); hint.setPadding(dp(4),0,dp(4),dp(10)); content.addView(hint);
        grantAccess=action("فعال‌سازی دسترسی آمار مصرف",isDark()?0xFF344A70:0xFFE5EDFF,isDark()?0xFFEAF1FF:0xFF2458B8,()->startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));
        LinearLayout.LayoutParams gp=new LinearLayout.LayoutParams(-1,-2); gp.bottomMargin=dp(12); content.addView(grantAccess,gp);
        appList=oneUiGroup(); appList.setOrientation(LinearLayout.VERTICAL);
        appList.setLayoutDirection(isFa()?View.LAYOUT_DIRECTION_RTL:View.LAYOUT_DIRECTION_LTR);
        content.addView(appList);
    }

    private void addSectionTitle(String title) {
        TextView t=label(title,14,isDark()?0xFFB7B8C0:0xFF777880,true);
        t.setPadding(dp(8),0,dp(8),dp(9));
        content.addView(t);
    }

    private LinearLayout oneUiGroup() {
        LinearLayout group=new LinearLayout(this); group.setOrientation(LinearLayout.VERTICAL);
        group.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{isDark()?0xFF202127:0xFFFFFFFF,isDark()?0xFF202127:0xFFFFFFFF}));
        ((GradientDrawable)group.getBackground()).setCornerRadius(dp(28));
        group.setClipToOutline(true);
        return group;
    }

    private LinearLayout verticalCard() { return oneUiGroup(); }

    private boolean hasUsageAccess() {
        try {
            AppOpsManager a=(AppOpsManager)getSystemService(Context.APP_OPS_SERVICE);
            return a.checkOpNoThrow("android:get_usage_stats",Process.myUid(),getPackageName())==AppOpsManager.MODE_ALLOWED;
        } catch(Exception e) { return false; }
    }

    private void updatePermissionUi() {
        boolean allowed = hasUsageAccess();
        if (hint != null) hint.setVisibility(allowed ? View.GONE : View.VISIBLE);
        if (grantAccess != null) grantAccess.setVisibility(allowed ? View.GONE : View.VISIBLE);
        if (!allowed && hint != null) hint.setText("برای نمایش آمار، دسترسی Usage access را فعال کن.");
    }

    private void loadApps() {
        if (appList==null || loading) return;
        updatePermissionUi();
        if (!hasUsageAccess()) {
            totalValue.setText(tr("نیازمند دسترسی")); appCount.setText(tr("برای نمایش آمار، دسترسی لازم است"));
            chart.setHistory(readHistory()); return;
        }
        loading = true;
        worker.execute(() -> {
            List<AppCache> found = new ArrayList<>();
            long total = 0;
            try {
                PackageManager pm=getPackageManager();
                StorageStatsManager sm=(StorageStatsManager)getSystemService(Context.STORAGE_STATS_SERVICE);
                UUID uuid=StorageManager.UUID_DEFAULT;
                Intent launchIntent = new Intent(Intent.ACTION_MAIN, null);
                launchIntent.addCategory(Intent.CATEGORY_LAUNCHER);
                List<android.content.pm.ResolveInfo> launchers = pm.queryIntentActivities(launchIntent, 0);
                Set<String> seen = new HashSet<>();
                for (android.content.pm.ResolveInfo ri : launchers) {
                    String pkg = ri.activityInfo.packageName;
                    if (pkg.equals(getPackageName()) || !seen.add(pkg)) continue;
                    try {
                        ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                        StorageStats st=sm.queryStatsForPackage(uuid,pkg,Process.myUserHandle());
                        long c=st.getCacheBytes();
                        Drawable icon;
                        try { icon=pm.getApplicationIcon(ai); }
                        catch(Exception ignored) { icon=getDrawable(android.R.drawable.sym_def_app_icon); }
                        found.add(new AppCache(pm.getApplicationLabel(ai).toString(),pkg,c,icon));
                        total+=c;
                    } catch(Exception ignored) {}
                }
                Collections.sort(found,(a,b)->Long.compare(b.cache,a.cache));
            } catch(Exception ignored) {}
            final long totalBytes=total;
            runOnUiThread(() -> {
                loading = false;
                if (isFinishing() || isDestroyed()) return;
                updatePermissionUi();
                apps.clear(); apps.addAll(found); appList.removeAllViews();
                totalValue.setText(fmt(totalBytes));
                appCount.setText(apps.size()+(isFa()?" برنامه قابل‌مدیریت":" manageable apps"));
                saveToday(totalBytes); chart.setHistory(readHistory());
                for(AppCache a:apps) addAppCard(a);
            });
        });
    }

    private void addAppCard(AppCache a) {
        final boolean rtl=isFa();
        LinearLayout row=new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL);
        row.setOrientation(LinearLayout.HORIZONTAL); row.setPadding(dp(16),dp(13),dp(16),dp(13));
        row.setLayoutDirection(rtl?View.LAYOUT_DIRECTION_RTL:View.LAYOUT_DIRECTION_LTR);
        LinearLayout.LayoutParams rowP=new LinearLayout.LayoutParams(-1,-2); appList.addView(row,rowP);
        row.setAlpha(0f); row.setTranslationY(dp(8));
        row.animate().alpha(1f).translationY(0f).setDuration(240).setStartDelay(Math.min(appList.getChildCount()*22,300)).start();
        ImageView icon=new ImageView(this); icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setImageDrawable(a.icon!=null?a.icon:getDrawable(android.R.drawable.sym_def_app_icon));
        LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(dp(48),dp(48));
        if(rtl) ip.setMargins(dp(12),0,0,0); else ip.setMargins(0,0,dp(12),0);
        row.addView(icon,ip);
        LinearLayout texts=new LinearLayout(this); texts.setOrientation(LinearLayout.VERTICAL);
        texts.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams txp=new LinearLayout.LayoutParams(0,-2,1); row.addView(texts,txp);
        TextView name=label(a.label,16,isDark()?0xFFF2F2F5:0xFF111216,true);
        name.setMaxLines(1); name.setEllipsize(android.text.TextUtils.TruncateAt.END); texts.addView(name);
        TextView info=label(fmt(a.cache)+(isFa()?" کش":" cache"),13,isDark()?0xFFA7A8B0:0xFF85868D,false);
        info.setPadding(0,dp(4),0,0); texts.addView(info);
        Runnable manage=()->{
            try{startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+a.pkg)));}
            catch(Exception e){Toast.makeText(this,tr("بازکردن تنظیمات ممکن نیست"),Toast.LENGTH_SHORT).show();}
        };
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v->manage.run());
        TextView clean=action(isFa()?"پاکسازی":"Clean",isDark()?0xFF303A4B:0xFFF0F2F7,isDark()?0xFFEAF0FF:0xFF303A50,manage);
        row.addView(clean);
        if(appList.getChildCount()>1){
            View divider=new View(this); divider.setBackgroundColor(isDark()?0xFF34353B:0xFFE4E4E8);
            LinearLayout.LayoutParams dpv=new LinearLayout.LayoutParams(-1,dp(1));
            dpv.setMargins(dp(76),0,dp(18),0);
            appList.addView(divider,appList.getChildCount()-1,dpv);
        }
    }

    private void showSettings() { openDrawer(); }

    private void openDrawer() {
        if (drawerOpen || rootLayout==null) return;
        drawerOpen=true;
        final boolean fromRight=drawerOnRight();
        drawerLayer=new FrameLayout(this);
        drawerLayer.setBackgroundColor(0x66000000);
        drawerLayer.setAlpha(0f);
        drawerLayer.setOnClickListener(v->closeDrawer());
        int width=(int)(getResources().getDisplayMetrics().widthPixels*.88f);
        drawerPanel=new FrameLayout(this);
        drawerPanel.setBackgroundColor(isDark()?0xFF101116:0xFFFFFFFF);
        drawerPanel.setElevation(dp(20));
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true); scroll.setClipToPadding(false);
        LinearLayout box=new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(24),dp(38),dp(24),dp(34));
        box.setLayoutDirection(isFa()?View.LAYOUT_DIRECTION_RTL:View.LAYOUT_DIRECTION_LTR);
        scroll.addView(box); drawerPanel.addView(scroll);
        LinearLayout titleRow=new LinearLayout(this); titleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView title=label("تنظیمات",30,isDark()?0xFFF4F4F6:0xFF08090B,true);
        titleRow.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        TextView close=label("×",30,isDark()?0xFFE7E8EC:0xFF202124,true); close.setGravity(Gravity.CENTER);
        close.setOnClickListener(v->closeDrawer()); titleRow.addView(close,new LinearLayout.LayoutParams(dp(44),dp(44)));
        box.addView(titleRow);
        TextView sub=label("مدیریت و شخصی‌سازی برنامه",13,isDark()?0xFFA6A7AE:0xFF77787F,false);
        LinearLayout.LayoutParams subp=new LinearLayout.LayoutParams(-1,-2); subp.topMargin=dp(3); subp.bottomMargin=dp(26); box.addView(sub,subp);

        addSettingsHeading(box,"دسترسی‌ها");
        LinearLayout accessCard=settingsCard(box);
        addSettingsIconRow(accessCard,"◉","دسترسی آمار مصرف",null);
        Switch access=new Switch(this); access.setChecked(hasUsageAccess());
        access.setThumbTintList(android.content.res.ColorStateList.valueOf(isDark()?0xFFF0F0F0:0xFF111111));
        access.setTrackTintList(android.content.res.ColorStateList.valueOf(isDark()?0xFF68686F:0xFFBDBDC2));
        access.setOnClickListener(v->{try{startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));}catch(Exception ignored){} Toast.makeText(this,tr("برای تغییر وضعیت، صفحه دسترسی آمار مصرف باز می‌شود. خاموش‌کردن دسترسی باید از همان صفحه انجام شود."),Toast.LENGTH_LONG).show();});
        addTrailingControl(accessCard,access);

        addSettingsHeading(box,"قالب برنامه");
        LinearLayout themeCard=settingsCard(box);
        
        RadioGroup themes=new RadioGroup(this); themes.setOrientation(RadioGroup.VERTICAL);
        addChoice(themes,"مطابق دستگاه","system"); addChoice(themes,"روشن","light"); addChoice(themes,"تیره","dark");
        themeCard.addView(themes);
        addSettingsHeading(box,"زبان برنامه");
        LinearLayout langCard=settingsCard(box);
        
        RadioGroup langs=new RadioGroup(this); langs.setOrientation(RadioGroup.VERTICAL);
        addChoice(langs,"English","en"); addChoice(langs,"فارسی","fa");
        langCard.addView(langs);
        FrameLayout.LayoutParams panelParams=new FrameLayout.LayoutParams(width,-1,fromRight?Gravity.RIGHT:Gravity.LEFT);
        drawerLayer.addView(drawerPanel,panelParams);
        rootLayout.addView(drawerLayer,new FrameLayout.LayoutParams(-1,-1));
        drawerPanel.setTranslationX(fromRight?width:-width);
        drawerLayer.animate().alpha(1f).setDuration(180).start();
        drawerPanel.animate().translationX(0).setDuration(320).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        for(int i=0;i<themes.getChildCount();i++){RadioButton r=(RadioButton)themes.getChildAt(i);r.setChecked(r.getTag().equals(prefs().getString("theme","system")));r.setOnClickListener(v->{prefs().edit().putString("theme",(String)r.getTag()).apply();closeDrawer();new android.os.Handler().postDelayed(this::recreate,220);});}
        for(int i=0;i<langs.getChildCount();i++){RadioButton r=(RadioButton)langs.getChildAt(i);r.setChecked(r.getTag().equals(prefs().getString("language","en")));r.setOnClickListener(v->{prefs().edit().putString("language",(String)r.getTag()).apply();closeDrawer();new android.os.Handler().postDelayed(this::recreate,220);});}
    }

    private void addSettingsHeading(LinearLayout parent,String text) {
        TextView heading=label(text,14,isDark()?0xFFB8BAC2:0xFF5F6067,true);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2); p.topMargin=dp(23); p.bottomMargin=dp(9); parent.addView(heading,p);
    }

    private LinearLayout settingsCard(LinearLayout parent) {
        LinearLayout card=new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16),dp(12),dp(16),dp(12));
        card.setBackground(glass(isDark()?0xFF202127:0xFFFFFFFF,isDark()?0xFF202127:0xFFFFFFFF,isDark()?0xFF34353B:0x00FFFFFF));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2); parent.addView(card,p); return card;
    }

    private void addSettingsIconRow(LinearLayout parent,String symbol,String title,View trailing) {
        LinearLayout row=new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL);
        TextView icon=label(symbol,20,isDark()?0xFFF2F2F4:0xFF08090B,true); icon.setGravity(Gravity.CENTER);
        icon.setBackgroundColor(Color.TRANSPARENT);
        LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(dp(30),dp(42)); row.addView(icon,ip);
        TextView name=label(title,15,isDark()?0xFFF0F0F2:0xFF111216,true);
        LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(0,-2,1); np.setMargins(dp(13),0,dp(8),0); row.addView(name,np);
        if(trailing!=null) row.addView(trailing);
        parent.addView(row);
    }

    private void addTrailingControl(LinearLayout parent,View control) {
        View row=parent.getChildAt(0);
        if(row instanceof LinearLayout) ((LinearLayout)row).addView(control);
    }

    private void closeDrawer() {
        if(!drawerOpen || drawerLayer==null) return;
        drawerOpen=false; final FrameLayout layer=drawerLayer; final FrameLayout panel=drawerPanel;
        int width=(int)(getResources().getDisplayMetrics().widthPixels*.88f);
        boolean fromRight=drawerOnRight();
        panel.animate().translationX(fromRight?width:-width).setDuration(240).withEndAction(()->{if(rootLayout!=null)rootLayout.removeView(layer);drawerLayer=null;drawerPanel=null;}).start();
        layer.animate().alpha(0f).setDuration(200).start();
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        if(event.getAction()==MotionEvent.ACTION_DOWN){touchStartX=event.getX();touchStartY=event.getY();}
        else if(event.getAction()==MotionEvent.ACTION_UP){
            float dx=event.getX()-touchStartX,dy=event.getY()-touchStartY;
            float edge=dp(28); boolean fromRight=drawerOnRight();
            if(drawerOpen && Math.abs(dx)>dp(70) && Math.abs(dx)>Math.abs(dy)*1.25f && (fromRight?dx>0:dx<0)){closeDrawer();return true;}
            if(!drawerOpen && Math.abs(dx)>dp(75) && Math.abs(dx)>Math.abs(dy)*1.35f && (fromRight?(touchStartX>getResources().getDisplayMetrics().widthPixels-edge&&dx<0):(touchStartX<edge&&dx>0))){openDrawer();return true;}
        }
        return super.dispatchTouchEvent(event);
    }

    private void addChoice(RadioGroup group,String title,String value){
        RadioButton r=new RadioButton(this); r.setText(tr(title)); r.setTextSize(14);
        r.setTextColor(isDark()?0xFFE7E7EA:0xFF171719);
        r.setPadding(dp(8),dp(7),dp(8),dp(7)); r.setTag(value);
        int[][] states=new int[][]{new int[]{android.R.attr.state_checked},new int[]{}};
        int checked=isDark()?0xFFF2F2F2:0xFF111111;
        int unchecked=isDark()?0xFF85858B:0xFF77777D;
        r.setButtonTintList(new android.content.res.ColorStateList(states,new int[]{checked,unchecked}));
        group.addView(r);
    }

    private SharedPreferences prefs(){return getSharedPreferences(PREFS,MODE_PRIVATE);}
    private void saveToday(long total) {
        SharedPreferences p=prefs(); String today=LocalDate.now().format(KEY);
        p.edit().putLong(today,total).apply();
        LocalDate cutoff=LocalDate.now().minusDays(29); Map<String,?> all=p.getAll(); SharedPreferences.Editor e=p.edit();
        for(String k:all.keySet()) { try { if(LocalDate.parse(k,KEY).isBefore(cutoff)) e.remove(k); } catch(Exception ignored){} }
        e.apply();
    }
    private long[] readHistory() {
        long[] values=new long[30]; LocalDate start=LocalDate.now().minusDays(29); SharedPreferences p=prefs();
        for(int i=0;i<30;i++) values[i]=p.getLong(start.plusDays(i).format(KEY),-1);
        return values;
    }
    private String fmt(long b) {
        if(b<1024)return b+" B"; if(b<1024L*1024)return String.format(Locale.US,"%.0f KB",b/1024.0);
        if(b<1024L*1024*1024)return String.format(Locale.US,"%.1f MB",b/(1024.0*1024));
        return String.format(Locale.US,"%.2f GB",b/(1024.0*1024*1024));
    }

    private class CacheChart extends View {
        private Paint p=new Paint(3); private long[] data=new long[30]; private Typeface typeface;
        CacheChart(Context c){super(c);typeface=vazir; Arrays.fill(data,-1);}
        void setHistory(long[] d){data=d==null?new long[30]:d;invalidate();}
        @Override protected void onDraw(Canvas canvas){
            super.onDraw(canvas); float w=getWidth(),h=getHeight(),left=dp(8),right=w-dp(8),top=dp(10),bottom=h-dp(25);
            long max=0; for(long v:data)if(v>max)max=v; if(max<=0)max=1;
            p.setColor(isDark()?0x446F788A:0x22717FA4);p.setStrokeWidth(dp(1));
            for(int i=0;i<3;i++){float y=top+(bottom-top)*i/2f;canvas.drawLine(left,y,right,y,p);}
            float gap=dp(3),barW=(right-left-gap*29)/30f;
            for(int i=0;i<30;i++){
                float x=left+i*(barW+gap); long val=data[i]; float bh=val<0?dp(2):Math.max(dp(3),(bottom-top)*(float)val/(float)max);
                p.setShader(null); p.setColor(val<0?(isDark()?0x556F788A:0x337F8BA6):(isDark()?0xFF91A9FF:0xFF7589E8));
                if(val>=0) p.setShader(new LinearGradient(x,bottom-bh,x,bottom,isDark()?new int[]{0xFF80D7C2,0xFF91A9FF}:new int[]{0xFF68C9B6,0xFF7385E8},null,Shader.TileMode.CLAMP));
                canvas.drawRoundRect(x,bottom-bh,x+barW,bottom,barW/2,barW/2,p); p.setShader(null);
            }
            p.setTypeface(typeface);p.setTextSize(dp(9));p.setColor(isDark()?0xFFB2B5BE:0xFF8992A6);p.setTextAlign(Paint.Align.LEFT);
            canvas.drawText(isFa()?"۳۰ روز قبل":"30 days ago",left,bottom+dp(18),p);p.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("15",w/2,bottom+dp(18),p);p.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText(isFa()?"امروز":"Today",right,bottom+dp(18),p);
        }
    }

    private class MosaicView extends View {
        private Paint p=new Paint(3);
        MosaicView(Context c){super(c);setWillNotDraw(false);}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c); float w=getWidth();
            p.setShader(new LinearGradient(0,0,w, getHeight(),0x226A84E8,0x00000000,Shader.TileMode.CLAMP));
            c.drawRect(0,0,w,getHeight(),p);p.setShader(null);
            p.setColor(0x18FFFFFF);
            c.drawCircle(w*.94f,dp(140),dp(90),p);c.drawCircle(w*.03f,dp(390),dp(105),p);
            c.drawCircle(w*.88f,dp(720),dp(120),p);
        }
    }
}
