package com.majid.cachepilot;

import android.app.Activity;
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
import android.widget.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class MainActivity extends Activity {
    private LinearLayout content, appList;
    private TextView totalValue, appCount, hint, grantAccess;
    private CacheChart chart;
    private Typeface vazir;
    private final List<AppCache> apps = new ArrayList<>();
    private static final String PREFS = "cache_history";
    private static final DateTimeFormatter KEY = DateTimeFormatter.ISO_LOCAL_DATE;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private volatile boolean loading = false;

    private static class AppCache {
        String label, pkg; long cache; Drawable icon;
        AppCache(String l, String p, long c, Drawable i) { label=l; pkg=p; cache=c; icon=i; }
    }

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        try { vazir = Typeface.createFromAsset(getAssets(), "fonts/Vazirmatn-Regular.ttf"); }
        catch (Exception ignored) { vazir = Typeface.create("sans-serif", Typeface.NORMAL); }
        getWindow().setStatusBarColor(Color.rgb(238,242,250));
        getWindow().setNavigationBarColor(Color.rgb(238,242,250));
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        buildUi();
    }

    @Override protected void onResume() { super.onResume(); if (content != null) loadApps(); }
    @Override protected void onDestroy() { worker.shutdownNow(); super.onDestroy(); }

    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + .5f); }
    private TextView label(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        t.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL); t.setTypeface(vazir, bold ? Typeface.BOLD : Typeface.NORMAL);
        t.setIncludeFontPadding(true); t.setTextDirection(View.TEXT_DIRECTION_RTL); return t;
    }
    private GradientDrawable glass(int c1, int c2, int stroke) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{c1,c2});
        d.setCornerRadius(dp(24)); d.setStroke(dp(1), stroke); return d;
    }
    private TextView action(String title, int bg, int fg, Runnable click) {
        TextView v=label(title,13,fg,true); v.setGravity(Gravity.CENTER); v.setPadding(dp(14),dp(11),dp(14),dp(11));
        v.setBackground(glass(bg,bg,0x55FFFFFF)); v.setClickable(true); v.setOnClickListener(w->click.run()); return v;
    }

    private void buildUi() {
        FrameLayout backdrop = new FrameLayout(this);
        backdrop.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFFEAF0FC,0xFFF4EFFB,0xFFE9F7F5}));
        MosaicView mosaic = new MosaicView(this); backdrop.addView(mosaic, new FrameLayout.LayoutParams(-1,-1));
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true); scroll.setClipToPadding(false);
        content = new LinearLayout(this); content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(18),dp(42),dp(18),dp(28)); content.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        scroll.addView(content); backdrop.addView(scroll); setContentView(backdrop);

        LinearLayout header=new LinearLayout(this); header.setGravity(Gravity.CENTER_VERTICAL); header.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout heading=new LinearLayout(this); heading.setOrientation(LinearLayout.VERTICAL); heading.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        heading.addView(label("CachePilot",27,0xFF20263A,true));
        heading.addView(label("مدیریت هوشمند حافظهٔ کش",13,0xFF69748C,false));
        ImageView logo=new ImageView(this); logo.setImageResource(R.drawable.cachepilot_logo); logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        logo.setBackground(glass(0xFF667EEA,0xFF62C6B8,0x88FFFFFF)); logo.setPadding(dp(2),dp(2),dp(2),dp(2));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(66),dp(66)); lp.setMargins(dp(12),0,0,0); header.addView(logo,lp);
        header.addView(heading); content.addView(header);

        LinearLayout hero=verticalCard(); LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(-1,-2); hp.setMargins(0,dp(22),0,dp(14)); content.addView(hero,hp);
        hero.addView(label("مجموع حافظهٔ کش",14,0xFF65708A,false));
        totalValue=label("در حال محاسبه…",30,0xFF26314B,true); totalValue.setPadding(0,dp(3),0,0); hero.addView(totalValue);
        LinearLayout stats=new LinearLayout(this); stats.setOrientation(LinearLayout.HORIZONTAL); stats.setGravity(Gravity.CENTER_VERTICAL);
        appCount=label("— برنامه شناسایی‌شده",12,0xFF63718A,false); stats.addView(appCount,new LinearLayout.LayoutParams(0,-2,1));
        TextView live=label("● زنده",11,0xFF168B78,true); live.setGravity(Gravity.CENTER); live.setPadding(dp(10),dp(5),dp(10),dp(5)); live.setBackground(glass(0x2228B99B,0x2228B99B,0x5528B99B)); stats.addView(live);
        LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,-2); sp.topMargin=dp(12); hero.addView(stats,sp);

        LinearLayout chartCard=verticalCard(); LinearLayout.LayoutParams chp=new LinearLayout.LayoutParams(-1,-2); chp.setMargins(0,0,0,dp(14)); content.addView(chartCard,chp);
        LinearLayout chartHead=new LinearLayout(this); chartHead.setGravity(Gravity.CENTER_VERTICAL);
        TextView chartTitle=label("روند ۳۰ روز اخیر",16,0xFF29334B,true); chartHead.addView(chartTitle,new LinearLayout.LayoutParams(0,-2,1));
        TextView daily=label("ثبت روزانه",11,0xFF6D7890,false); daily.setGravity(Gravity.CENTER); daily.setPadding(dp(9),dp(4),dp(9),dp(4)); daily.setBackground(glass(0xFFF0F2FA,0xFFF0F2FA,0x66FFFFFF)); chartHead.addView(daily);
        chartCard.addView(chartHead);
        chartCard.addView(label("مجموع کش برنامه‌ها در هر روز · از زمان فعال‌سازی",11,0xFF8992A6,false));
        chart=new CacheChart(this); LinearLayout.LayoutParams chartLp=new LinearLayout.LayoutParams(-1,dp(154)); chartLp.topMargin=dp(12); chartCard.addView(chart,chartLp);
        TextView chartFoot=label("سوابق از این روز به بعد، با بازکردن برنامه ذخیره می‌شوند.",10,0xFF8791A5,false); chartFoot.setPadding(0,dp(5),0,0); chartCard.addView(chartFoot);

        LinearLayout tools=new LinearLayout(this); tools.setGravity(Gravity.CENTER_VERTICAL); tools.setOrientation(LinearLayout.HORIZONTAL);
        TextView section=label("برنامه‌های نصب‌شده",18,0xFF29334B,true); tools.addView(section,new LinearLayout.LayoutParams(0,-2,1));
        TextView refresh=action("↻  تازه‌سازی",0xFF657CEB,Color.WHITE,()->loadApps()); tools.addView(refresh);
        LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(-1,-2); tp.setMargins(0,dp(5),0,dp(8)); content.addView(tools,tp);

        hint=label("",11,0xFF65718A,false); hint.setPadding(dp(4),0,dp(4),dp(8)); content.addView(hint);
        grantAccess=action("فعال‌سازی دسترسی آمار مصرف",0xFF273653,Color.WHITE,()->startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));
        LinearLayout.LayoutParams gp=new LinearLayout.LayoutParams(-1,-2); gp.bottomMargin=dp(12); content.addView(grantAccess,gp);

        appList=new LinearLayout(this); appList.setOrientation(LinearLayout.VERTICAL); content.addView(appList);
    }

    private LinearLayout verticalCard() {
        LinearLayout c=new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL); c.setPadding(dp(17),dp(16),dp(17),dp(16));
        c.setBackground(glass(0xEFFFFFFF,0xCFEFF4FC,0xBFFFFFFF)); c.setElevation(dp(5)); return c;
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
            totalValue.setText("نیازمند دسترسی"); appCount.setText("برای نمایش آمار، دسترسی لازم است");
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
                appCount.setText(apps.size()+" برنامه قابل‌مدیریت");
                saveToday(totalBytes); chart.setHistory(readHistory());
                for(AppCache a:apps) addAppCard(a);
            });
        });
    }

    private void addAppCard(AppCache a) {
        LinearLayout card=new LinearLayout(this); card.setGravity(Gravity.CENTER_VERTICAL); card.setOrientation(LinearLayout.HORIZONTAL);
        card.setPadding(dp(13),dp(12),dp(13),dp(12)); card.setBackground(glass(0xEFFFFFFF,0xDDF3F5FB,0xBFFFFFFF)); card.setElevation(dp(2));
        LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2); cp.setMargins(0,0,0,dp(9)); appList.addView(card,cp);
        ImageView icon=new ImageView(this); icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setImageDrawable(a.icon != null ? a.icon : getDrawable(android.R.drawable.sym_def_app_icon));
        icon.setBackground(glass(0xFFE8ECFF,0xFFDCEBFA,0x99FFFFFF)); icon.setPadding(dp(3),dp(3),dp(3),dp(3));
        LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(dp(44),dp(44)); card.addView(icon,ip);
        LinearLayout texts=new LinearLayout(this); texts.setOrientation(LinearLayout.VERTICAL); texts.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams txp=new LinearLayout.LayoutParams(0,-2,1); txp.setMargins(dp(10),0,0,0); card.addView(texts,txp);
        TextView name=label(a.label,14,0xFF28334A,true); name.setMaxLines(1); name.setEllipsize(android.text.TextUtils.TruncateAt.END); texts.addView(name);
        TextView info=label(fmt(a.cache)+" کش",12,0xFF758098,false); info.setPadding(0,dp(3),0,0); texts.addView(info);
        Runnable manage=()->{
            try { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+a.pkg))); }
            catch(Exception e){ Toast.makeText(this,"بازکردن تنظیمات ممکن نیست",Toast.LENGTH_SHORT).show(); }
        };
        card.setClickable(true); card.setFocusable(true);
        card.setForeground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x22705CE8), null, null));
        card.setOnClickListener(v->manage.run());
        TextView open=action("مدیریت",0xFFE8EDFC,0xFF4058B2,manage);
        LinearLayout.LayoutParams op=new LinearLayout.LayoutParams(-2,-2); op.setMargins(dp(8),0,0,0); card.addView(open,op);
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
            canvas.drawText("۳۰ روز قبل",left,bottom+dp(18),p);p.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("۱۵",w/2,bottom+dp(18),p);p.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText("امروز",right,bottom+dp(18),p);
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
