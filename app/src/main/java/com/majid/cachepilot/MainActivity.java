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
    private boolean drawerOnRight() { return !isFa(); }
    private String tr(String s) {
        if (isFa()) return s;
        String[][] m={{"مدیریت هوشمند حافظهٔ کش","Smart cache manager"},{"مجموع حافظهٔ کش","Total cache size"},{"در حال محاسبه…","Calculating…"},{"برنامه‌های نصب‌شده","Installed apps"},{"تازه‌سازی","Refresh"},{"فعال‌سازی دسترسی آمار مصرف","Enable Usage Access"},{"برای نمایش آمار، دسترسی Usage access را فعال کن.","Enable Usage Access to view statistics."},{"روند ۳۰ روز اخیر","Last 30 days"},{"ثبت روزانه","Daily log"},{"مجموع کش برنامه‌ها در هر روز · از زمان فعال‌سازی","Daily app cache total · since activation"},{"سوابق از این روز به بعد، با بازکردن برنامه ذخیره می‌شوند.","History is saved each time you open the app."},{"مدیریت","Clean"},{"پاکسازی","Clean"},{" کش"," cache"},{"برنامه قابل‌مدیریت","manageable apps"},{"نیازمند دسترسی","Permission required"},{"برای نمایش آمار، دسترسی لازم است","Usage access is required"},{"۳۰ روز قبل","30 days ago"},{"امروز","Today"},{"زنده","LIVE"},{"پاک‌سازی همه کش‌ها","Clear all app caches"},{"تنظیمات","Settings"},{"دسترسی‌ها","Permissions"},{"قالب برنامه","App theme"},{"زبان برنامه","App language"},{"روشن","Light"},{"تیره","Dark"},{"مطابق دستگاه","System default"},{"فارسی","Persian"},{"انگلیسی","English"},{"برای تغییر وضعیت، صفحه دسترسی آمار مصرف باز می‌شود. خاموش‌کردن دسترسی باید از همان صفحه انجام شود.","Usage Access settings will open. Revoke access there to turn it off."},{"برای پاک‌سازی کش برنامه‌ها، پنجره مدیریت حافظه اندروید باز می‌شود. نتیجه به نسخه اندروید و مجوزهای سیستم بستگی دارد.","Android storage management will open. Available cache cleanup depends on Android and system permissions."},{"امکان بازکردن مدیریت حافظه وجود ندارد.","Could not open storage management."},{"دسترسی آمار مصرف","Usage access"},{"دسترسی‌ها","Permissions"},{"قالب برنامه","App theme"},{"زبان برنامه","App language"},{"تنظیمات","Settings"},{"مدیریت و شخصی‌سازی برنامه","Manage and personalize your app"},{"حالت نمایش","Appearance"},{"زبان نمایش","App language"}};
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
        getWindow().getDecorView().setSystemUiVisibility(isDark()?0:(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR));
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
        if(isDark()){ bg=0xFF303A4B; fg=0xFFEAF0FF; }
        TextView v=label(title,13,fg,true); v.setGravity(Gravity.CENTER); v.setPadding(dp(14),dp(11),dp(14),dp(11));
        v.setBackground(glass(bg,bg,0x55FFFFFF)); v.setClickable(true); v.setOnClickListener(w->click.run()); return v;
    }

    private void buildUi() {
        FrameLayout backdrop = new FrameLayout(this); rootLayout=backdrop;
        backdrop.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                isDark()?new int[]{0xFF101218,0xFF171B24,0xFF171B24}:new int[]{0xFFF4F5F9,0xFFF1F3F8,0xFFF4F5F9}));
        MosaicView mosaic = new MosaicView(this); backdrop.addView(mosaic, new FrameLayout.LayoutParams(-1,-1));
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true); scroll.setClipToPadding(false);
        content = new LinearLayout(this); content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20),dp(36),dp(20),dp(30)); content.setLayoutDirection(isFa()?View.LAYOUT_DIRECTION_RTL:View.LAYOUT_DIRECTION_LTR);
        scroll.addView(content); backdrop.addView(scroll); setContentView(backdrop);

        LinearLayout header=new LinearLayout(this); header.setGravity(Gravity.CENTER_VERTICAL); header.setOrientation(LinearLayout.HORIZONTAL); header.setLayoutDirection(isFa()?View.LAYOUT_DIRECTION_RTL:View.LAYOUT_DIRECTION_LTR);
        LinearLayout heading=new LinearLayout(this); heading.setOrientation(LinearLayout.VERTICAL); heading.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        heading.addView(label("CachePilot",30,0xFF20263A,true));
        heading.addView(label("مدیریت هوشمند حافظهٔ کش",13,isDark()?0xFFBCC5D8:0xFF69748C,false));
        ImageView logo=new ImageView(this); logo.setImageResource(R.drawable.cachepilot_logo); logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        logo.setBackground(glass(isDark()?0xFF293B68:0xFFE4EAFE,isDark()?0xFF263B53:0xFFE4EAFE,isDark()?0xFF42547A:0xFFDCE3F4)); logo.setPadding(dp(2),dp(2),dp(2),dp(2));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(66),dp(66)); lp.setMargins(dp(12),0,0,0); header.addView(logo,lp);
        header.addView(heading); TextView menu=label("☰",27,isDark()?0xFFE7ECF5:0xFF34415D,true); menu.setGravity(Gravity.CENTER); menu.setPadding(dp(8),dp(5),dp(8),dp(5)); menu.setBackgroundColor(Color.TRANSPARENT); menu.setOnClickListener(v->openDrawer()); LinearLayout.LayoutParams mp=new LinearLayout.LayoutParams(dp(46),dp(46)); mp.setMargins(dp(8),0,0,0); header.addView(menu,mp); content.addView(header);

        LinearLayout hero=verticalCard(); LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(-1,-2); hp.setMargins(0,dp(22),0,dp(14)); content.addView(hero,hp);
        hero.addView(label("مجموع حافظهٔ کش",14,0xFF65708A,false));
        totalValue=label("در حال محاسبه…",30,0xFF26314B,true); totalValue.setPadding(0,dp(3),0,0); hero.addView(totalValue);
        LinearLayout stats=new LinearLayout(this); stats.setOrientation(LinearLayout.HORIZONTAL); stats.setGravity(Gravity.CENTER_VERTICAL);
        appCount=label("— برنامه شناسایی‌شده",12,0xFF63718A,false); stats.addView(appCount,new LinearLayout.LayoutParams(0,-2,1));
        TextView live=label("● زنده",11,0xFF168B78,true); live.setGravity(Gravity.CENTER); live.setPadding(dp(10),dp(5),dp(10),dp(5)); live.setBackground(glass(isDark()?0xFF203D39:0xFFE5F5F0,isDark()?0xFF203D39:0xFFE5F5F0,isDark()?0xFF315C54:0xFFBCE3D7)); stats.addView(live);
        LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,-2); sp.topMargin=dp(12); hero.addView(stats,sp);

        LinearLayout chartCard=verticalCard(); LinearLayout.LayoutParams chp=new LinearLayout.LayoutParams(-1,-2); chp.setMargins(0,0,0,dp(14)); content.addView(chartCard,chp);
        LinearLayout chartHead=new LinearLayout(this); chartHead.setGravity(Gravity.CENTER_VERTICAL);
        TextView chartTitle=label("روند ۳۰ روز اخیر",16,0xFF29334B,true); chartHead.addView(chartTitle,new LinearLayout.LayoutParams(0,-2,1));
        TextView daily=label("ثبت روزانه",11,0xFF6D7890,false); daily.setGravity(Gravity.CENTER); daily.setPadding(dp(9),dp(4),dp(9),dp(4)); daily.setTextColor(isDark()?0xFFE0E7F5:0xFF6D7890); daily.setBackground(isDark()?glass(0xFF303A4B,0xFF303A4B,0xFF46536A):glass(0xFFF0F2FA,0xFFF0F2FA,0x66FFFFFF)); chartHead.addView(daily);
        chartCard.addView(chartHead);
        chartCard.addView(label("مجموع کش برنامه‌ها در هر روز · از زمان فعال‌سازی",11,0xFF8992A6,false));
        chart=new CacheChart(this); LinearLayout.LayoutParams chartLp=new LinearLayout.LayoutParams(-1,dp(154)); chartLp.topMargin=dp(12); chartCard.addView(chart,chartLp);
        TextView chartFoot=label("سوابق از این روز به بعد، با بازکردن برنامه ذخیره می‌شوند.",10,0xFF8791A5,false); chartFoot.setPadding(0,dp(5),0,0); chartCard.addView(chartFoot);

        LinearLayout tools=new LinearLayout(this); tools.setGravity(Gravity.CENTER_VERTICAL); tools.setOrientation(LinearLayout.HORIZONTAL);
        TextView section=label("برنامه‌های نصب‌شده",20,0xFF29334B,true); tools.addView(section,new LinearLayout.LayoutParams(0,-2,1));
        refreshView=label("↻",27,0xFF657CEB,true); refreshView.setGravity(Gravity.CENTER); refreshView.setBackgroundColor(Color.TRANSPARENT); refreshView.setPadding(dp(10),dp(4),dp(10),dp(4)); refreshView.setContentDescription(isFa()?"تازه‌سازی":"Refresh"); refreshView.setOnClickListener(v->{ if(refreshView!=null) ObjectAnimator.ofFloat(refreshView,"rotation",0f,360f).setDuration(650).start(); loadApps(); }); tools.addView(refreshView);
        LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(-1,-2); tp.setMargins(0,dp(5),0,dp(8)); content.addView(tools,tp);

        hint=label("",11,0xFF65718A,false); hint.setPadding(dp(4),0,dp(4),dp(8)); content.addView(hint);
        grantAccess=action("فعال‌سازی دسترسی آمار مصرف",0xFF273653,Color.WHITE,()->startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));
        LinearLayout.LayoutParams gp=new LinearLayout.LayoutParams(-1,-2); gp.bottomMargin=dp(12); content.addView(grantAccess,gp);

        appList=new LinearLayout(this); appList.setOrientation(LinearLayout.VERTICAL); appList.setLayoutDirection(isFa()?View.LAYOUT_DIRECTION_RTL:View.LAYOUT_DIRECTION_LTR); content.addView(appList);
    }

    private LinearLayout verticalCard() {
        LinearLayout c=new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL); c.setPadding(dp(17),dp(16),dp(17),dp(16));
        c.setBackground(isDark()?glass(0xFF202631,0xFF1D232D,0xFF303A49):glass(0xFFFFFFFF,0xFFFDFDFF,0xFFE8EAF0)); c.setElevation(dp(1)); return c;
    }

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
        LinearLayout card=new LinearLayout(this); card.setGravity(Gravity.CENTER_VERTICAL); card.setOrientation(LinearLayout.HORIZONTAL);
        card.setPadding(dp(13),dp(12),dp(13),dp(12)); card.setBackground(isDark()?glass(0xFF252C38,0xFF202630,0xFF394456):glass(0xFFFFFFFF,0xFFFDFDFF,0xFFE8EAF0)); card.setElevation(dp(1));
        LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2); cp.setMargins(0,0,0,dp(9)); appList.addView(card,cp); card.setAlpha(0f); card.setTranslationY(dp(14)); card.animate().alpha(1f).translationY(0f).setDuration(280).setStartDelay(Math.min(appList.getChildCount()*28,420)).start();
        ImageView icon=new ImageView(this); icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setImageDrawable(a.icon != null ? a.icon : getDrawable(android.R.drawable.sym_def_app_icon));
        icon.setBackground(isDark()?glass(0xFF303D59,0xFF29354B,0xFF465A7C):glass(0xFFE8ECFF,0xFFDCEBFA,0x99FFFFFF)); icon.setPadding(dp(3),dp(3),dp(3),dp(3));
        LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(dp(44),dp(44)); card.addView(icon,ip);
        LinearLayout texts=new LinearLayout(this); texts.setOrientation(LinearLayout.VERTICAL); texts.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams txp=new LinearLayout.LayoutParams(0,-2,1); txp.setMargins(dp(10),0,0,0); card.addView(texts,txp);
        TextView name=label(a.label,14,0xFF28334A,true); name.setMaxLines(1); name.setEllipsize(android.text.TextUtils.TruncateAt.END); texts.addView(name);
        TextView info=label(fmt(a.cache)+(isFa()?" کش":" cache"),12,0xFF758098,false); info.setPadding(0,dp(3),0,0); texts.addView(info);
        Runnable manage=()->{
            try { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+a.pkg))); }
            catch(Exception e){ Toast.makeText(this,"بازکردن تنظیمات ممکن نیست",Toast.LENGTH_SHORT).show(); }
        };
        card.setClickable(true); card.setFocusable(true);
        card.setForeground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x22705CE8), null, null));
        card.setOnClickListener(v->manage.run());
        TextView open=action("پاکسازی",isDark()?0xFF303A4B:0xFFE8EDFC,isDark()?0xFFEAF0FF:0xFF4058B2,manage);
        LinearLayout.LayoutParams op=new LinearLayout.LayoutParams(-2,-2); op.setMargins(dp(8),0,0,0); card.addView(open,op);
    }

    private void showSettings() { openDrawer(); }

    private void openDrawer() {
        if (drawerOpen || rootLayout==null) return;
        drawerOpen=true;
        final boolean fromRight=drawerOnRight();
        drawerLayer=new FrameLayout(this);
        drawerLayer.setBackgroundColor(isDark()?0xFF101218:0xFFF2F3F7);
        drawerPanel=new FrameLayout(this);
        drawerPanel.setBackgroundColor(isDark()?0xFF101218:0xFFF2F3F7);
        drawerPanel.setElevation(dp(18));
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true); scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout page=new LinearLayout(this); page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20),dp(104),dp(20),dp(34));
        page.setLayoutDirection(isFa()?View.LAYOUT_DIRECTION_RTL:View.LAYOUT_DIRECTION_LTR);
        scroll.addView(page); drawerPanel.addView(scroll);

        TextView title=label("تنظیمات",34,0xFF08090C,true);
        title.setGravity((isFa()?Gravity.RIGHT:Gravity.LEFT)|Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams titleP=new LinearLayout.LayoutParams(-1,dp(72));
        titleP.setMargins(dp(10),0,dp(10),dp(110)); page.addView(title,titleP);

        LinearLayout account=oneUiCard(page);
        account.setGravity(Gravity.CENTER_VERTICAL); account.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout accountText=new LinearLayout(this); accountText.setOrientation(LinearLayout.VERTICAL);
        TextView brand=label("CachePilot",19,isDark()?0xFFF5F6FA:0xFF08090C,true);
        TextView subtitle=label("مدیریت هوشمند حافظهٔ کش",13,isDark()?0xFF9CA5B5:0xFF85868D,false);
        accountText.addView(brand); LinearLayout.LayoutParams subp=new LinearLayout.LayoutParams(-1,-2); subp.topMargin=dp(7); accountText.addView(subtitle,subp);
        account.addView(accountText,new LinearLayout.LayoutParams(0,-2,1));
        ImageView appIcon=new ImageView(this); appIcon.setImageResource(R.drawable.cachepilot_logo); appIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams aip=new LinearLayout.LayoutParams(dp(66),dp(66)); account.addView(appIcon,aip);
        LinearLayout.LayoutParams acp=new LinearLayout.LayoutParams(-1,dp(90)); acp.bottomMargin=dp(22); page.addView(account,acp);

        LinearLayout permissionCard=oneUiCard(page);
        addOneUiRow(permissionCard,"●","دسترسی آمار مصرف",0xFF4387F5,null);
        Switch access=new Switch(this); access.setChecked(hasUsageAccess());
        access.setOnCheckedChangeListener((button,checked)->{
            try{startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));}
            catch(Exception ignored){}
            Toast.makeText(this,tr("برای تغییر وضعیت، صفحه دسترسی آمار مصرف باز می‌شود. خاموش‌کردن دسترسی باید از همان صفحه انجام شود."),Toast.LENGTH_LONG).show();
        });
        addControlToLastRow(permissionCard,access);
        LinearLayout.LayoutParams p1=new LinearLayout.LayoutParams(-1,-2); p1.bottomMargin=dp(20); page.addView(permissionCard,p1);

        LinearLayout appearanceCard=oneUiCard(page);
        addOneUiRow(appearanceCard,"◐","قالب برنامه",0xFF7956E8,null);
        RadioGroup themes=new RadioGroup(this); themes.setOrientation(RadioGroup.VERTICAL);
        addChoice(themes,"مطابق دستگاه","system"); addChoice(themes,"روشن","light"); addChoice(themes,"تیره","dark");
        appearanceCard.addView(themes);
        LinearLayout.LayoutParams p2=new LinearLayout.LayoutParams(-1,-2); p2.bottomMargin=dp(20); page.addView(appearanceCard,p2);

        LinearLayout languageCard=oneUiCard(page);
        addOneUiRow(languageCard,"文","زبان برنامه",0xFF2688D8,null);
        RadioGroup langs=new RadioGroup(this); langs.setOrientation(RadioGroup.VERTICAL);
        addChoice(langs,"English","en"); addChoice(langs,"فارسی","fa");
        languageCard.addView(langs);
        page.addView(languageCard);

        FrameLayout.LayoutParams panelParams=new FrameLayout.LayoutParams(-1,-1,fromRight?Gravity.RIGHT:Gravity.LEFT);
        drawerLayer.addView(drawerPanel,panelParams);
        rootLayout.addView(drawerLayer,new FrameLayout.LayoutParams(-1,-1));
        drawerPanel.setTranslationX(fromRight?getResources().getDisplayMetrics().widthPixels:-getResources().getDisplayMetrics().widthPixels);
        drawerPanel.animate().translationX(0).setDuration(300).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();

        for(int i=0;i<themes.getChildCount();i++){RadioButton r=(RadioButton)themes.getChildAt(i);r.setChecked(r.getTag().equals(prefs().getString("theme","system")));r.setOnClickListener(v->{prefs().edit().putString("theme",(String)r.getTag()).apply();closeDrawer();new android.os.Handler().postDelayed(this::recreate,220);});}
        for(int i=0;i<langs.getChildCount();i++){RadioButton r=(RadioButton)langs.getChildAt(i);r.setChecked(r.getTag().equals(prefs().getString("language","en")));r.setOnClickListener(v->{prefs().edit().putString("language",(String)r.getTag()).apply();closeDrawer();new android.os.Handler().postDelayed(this::recreate,220);});}
    }

    private LinearLayout oneUiCard(LinearLayout parent) {
        LinearLayout card=new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18),dp(8),dp(18),dp(8));
        card.setBackground(glass(isDark()?0xFF202127:0xFFFEFDFF,isDark()?0xFF202127:0xFFFEFDFF,isDark()?0xFF30333C:0x00FFFFFF));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2); parent.addView(card,p); return card;
    }

    private void addOneUiRow(LinearLayout parent,String symbol,String title,int iconColor,View trailing) {
        LinearLayout row=new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(68));
        TextView icon=label(symbol,19,Color.WHITE,true); icon.setGravity(Gravity.CENTER);
        GradientDrawable circle=new GradientDrawable(); circle.setShape(GradientDrawable.OVAL); circle.setColor(iconColor); icon.setBackground(circle);
        row.addView(icon,new LinearLayout.LayoutParams(dp(34),dp(34)));
        TextView name=label(title,17,isDark()?0xFFF1F2F6:0xFF08090C,false);
        LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(0,-2,1); np.setMargins(dp(14),0,dp(8),0); row.addView(name,np);
        if(trailing!=null) row.addView(trailing);
        parent.addView(row);
    }

    private void addControlToLastRow(LinearLayout parent,View control) {
        View row=parent.getChildAt(parent.getChildCount()-1);
        if(row instanceof LinearLayout) ((LinearLayout)row).addView(control);
    }

    @Override public void onBackPressed() { if(drawerOpen) closeDrawer(); else super.onBackPressed(); }

    private void closeDrawer() {
        if(!drawerOpen || drawerLayer==null) return;
        drawerOpen=false; final FrameLayout layer=drawerLayer; final FrameLayout panel=drawerPanel;
        int width=getResources().getDisplayMetrics().widthPixels;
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

    private void addChoice(RadioGroup group,String title,String value){ RadioButton r=new RadioButton(this); r.setText(tr(title)); r.setTextSize(15); r.setTextColor(isDark()?0xFFE9ECF3:0xFF17191F); r.setButtonTintList(android.content.res.ColorStateList.valueOf(isDark()?0xFF9DB5FF:0xFF477BE8)); r.setPadding(dp(10),dp(8),dp(10),dp(8)); r.setTag(value); group.addView(r); }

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
            p.setColor(0x22717FA4);p.setStrokeWidth(dp(1));
            for(int i=0;i<3;i++){float y=top+(bottom-top)*i/2f;canvas.drawLine(left,y,right,y,p);}
            float gap=dp(3),barW=(right-left-gap*29)/30f;
            for(int i=0;i<30;i++){
                float x=left+i*(barW+gap); long val=data[i]; float bh=val<0?dp(2):Math.max(dp(3),(bottom-top)*(float)val/(float)max);
                p.setShader(null); p.setColor(val<0?0x337F8BA6:0xFF7589E8);
                if(val>=0) p.setShader(new LinearGradient(x,bottom-bh,x,bottom,new int[]{0xFF68C9B6,0xFF7385E8},null,Shader.TileMode.CLAMP));
                canvas.drawRoundRect(x,bottom-bh,x+barW,bottom,barW/2,barW/2,p); p.setShader(null);
            }
            p.setTypeface(typeface);p.setTextSize(dp(9));p.setColor(0xFF8992A6);p.setTextAlign(Paint.Align.LEFT);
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
            p.setColor(0x08000000); c.drawRect(0,0,w,getHeight(),p);
        }
    }
}
