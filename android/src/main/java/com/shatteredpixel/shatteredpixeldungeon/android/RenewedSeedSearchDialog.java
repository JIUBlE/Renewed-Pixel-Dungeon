/* Renewed Pixel Dungeon, GPL-3.0-or-later. */
package com.shatteredpixel.shatteredpixeldungeon.android;

import android.annotation.SuppressLint;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.net.Uri;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.android.AndroidApplication;
import com.shatteredpixel.shatteredpixeldungeon.ShatteredPixelDungeon;
import com.shatteredpixel.shatteredpixeldungeon.items.Generator;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.utils.DungeonSeed;
import com.shatteredpixel.shatteredpixeldungeon.utils.RenewedSeedSearch;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndRenewedSeedSearch;
import com.watabou.utils.Random;
import com.watabou.utils.Reflection;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/** Local-only WebView presentation of our own native seed search engine. */
final class RenewedSeedSearchDialog {
    private static final String HOST="renewed-seed.local";
    private static final String URL="https://"+HOST+"/index.html";
    private RenewedSeedSearchDialog(){}

    static boolean open(AndroidApplication activity){
        if(!RenewedSeedSearch.available() || activity.isFinishing() || activity.isDestroyed())return false;
        // Catalog and localization are read on the game thread, before the UI opens.
        final Catalog catalog;
        try{catalog=makeCatalog();}catch(RuntimeException failure){return false;}
        activity.runOnUiThread(()->{
            if(activity.isFinishing() || activity.isDestroyed())return;
            try{show(activity,catalog);}
            catch(RuntimeException|LinkageError unavailable){
                Gdx.app.postRunnable(()->ShatteredPixelDungeon.scene().addToFront(new WndRenewedSeedSearch()));
            }
        });
        return true;
    }

    private static String local(String zh,String en){return WndRenewedSeedSearch.local(zh,en);}
    private static String group(Generator.Category category){
        String name=category.name();
        if(name.startsWith("WEP_T"))return local("近战武器 T","Melee T")+name.substring(5);
        if(name.startsWith("MIS_T"))return local("投掷武器 T","Thrown T")+name.substring(5);
        switch(category){
            case ARMOR:return local("护甲","Armor");
            case WAND:return local("法杖","Wands");
            case RING:return local("戒指","Rings");
            case ARTIFACT:return local("神器","Artifacts");
            case FOOD:return local("食物","Food");
            case POTION:return local("药剂","Potions");
            case SCROLL:return local("卷轴","Scrolls");
            case SEED:return local("种子","Seeds");
            case STONE:return local("符石","Runestones");
            default:return name;
        }
    }
    private static final class Catalog{
        final String json; final Set<Long> allowed;
        Catalog(String json,Set<Long> allowed){this.json=json;this.allowed=Collections.unmodifiableSet(allowed);}
    }
    private static long key(int cat,int slot){return ((long)cat<<32)|(slot&0xffffffffL);}
    private static Catalog makeCatalog(){
        JSONArray list=new JSONArray();Set<Long> allowed=new HashSet<>();
        Random.pushGenerator(0x52454e4557454455L);
        try{
            for(Generator.Category cat:Generator.Category.values()){
                if(cat==Generator.Category.TRINKET || cat==Generator.Category.GOLD)continue;
                for(int i=0;i<cat.classes.length;i++){
                    if(cat==Generator.Category.ARMOR&&i>=5)continue;
                    Class<? extends Item> cls=cat.classes[i].asSubclass(Item.class);
                    if(cat.defaultProbs!=null&&cat.defaultProbs[i]<=0&&(cat.defaultProbs2==null||cat.defaultProbs2[i]<=0)
                            &&cat!=Generator.Category.POTION&&cat!=Generator.Category.SCROLL&&cat!=Generator.Category.STONE
                            &&!cls.getSimpleName().equals("Dart"))continue;
                    String name=Messages.get(cls,"name");
                    if(name.equals(Messages.NO_TEXT_FOUND))name=cls.getSimpleName();else name=Messages.titleCase(name);
                    int image=-1;
                    try{Item item=Reflection.newInstance(cls);if(item!=null&&item.image()>0)image=item.image();}
                    catch(RuntimeException ignored){/* Unknown icon, not an unknown item. */}
                    JSONObject entry=new JSONObject();
                    entry.put("category",cat.ordinal());entry.put("slot",i);
                    entry.put("categoryName",group(cat));entry.put("name",name);
                    entry.put("key",cls.getSimpleName());entry.put("image",image);
                    list.put(entry);allowed.add(key(cat.ordinal(),i));
                }
            }
            Locale locale=Messages.locale();
            JSONObject data=new JSONObject();
            data.put("available",true);data.put("language",locale!=null&&"zh".equals(locale.getLanguage())?"zh":"en");
            data.put("totalSeeds",DungeonSeed.TOTAL_SEEDS);data.put("items",list);
            return new Catalog(data.toString(),allowed);
        }catch(JSONException ex){throw new IllegalStateException(ex);}
        finally{Random.popGenerator();}
    }

    // Only these immutable app-packaged assets can ever be requested by the page.
    private static String mime(String path){
        switch(path){
            case "index.html":return "text/html";
            case "search.js":return "application/javascript";
            case "theme.css":return "text/css";
            case "assets/gate.png":case "assets/watch.png":
            case "sprites/items.png":case "custom/items_custom.png":return "image/png";
            default:return null;
        }
    }
    private static WebResourceResponse block(){
        return new WebResourceResponse("text/plain","UTF-8",403,"Forbidden",
                Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));
    }
    private static WebResourceResponse resource(AndroidApplication activity, Uri uri,String method){
        if(!"GET".equals(method)||!"https".equals(uri.getScheme())||!HOST.equals(uri.getHost())
                ||uri.getPort()!=-1||uri.getQuery()!=null)return block();
        String path=uri.getPath();
        if(path==null||!path.startsWith("/"))return block();
        path=path.substring(1);String type=mime(path);
        if(type==null)return block();
        try{return new WebResourceResponse(type,type.startsWith("image/")?null:"UTF-8",activity.getAssets().open(path));}
        catch(java.io.IOException missing){return block();}
    }
    @SuppressLint("SetJavaScriptEnabled")
    private static void show(AndroidApplication activity,Catalog catalog){
        Dialog dialog=new Dialog(activity,android.R.style.Theme_Material_NoActionBar);
        WebView web=new WebView(activity);
        Bridge bridge=new Bridge(activity,dialog,catalog);
        web.setBackgroundColor(Color.rgb(20,27,27));
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        web.getSettings().setJavaScriptCanOpenWindowsAutomatically(false);
        web.getSettings().setSupportMultipleWindows(false);
        web.getSettings().setDomStorageEnabled(false);
        web.getSettings().setMixedContentMode(android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        web.setWebViewClient(new WebViewClient(){
            @Override public WebResourceResponse shouldInterceptRequest(WebView view,WebResourceRequest request){
                return resource(activity,request.getUrl(),request.getMethod());
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest request){return !URL.equals(request.getUrl().toString());}
            @Override @SuppressWarnings("deprecation")
            public boolean shouldOverrideUrlLoading(WebView view,String url){return !URL.equals(url);}
        });
        web.addJavascriptInterface(bridge,"RenewedNative");
        dialog.setContentView(web,new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.MATCH_PARENT));
        dialog.setOnDismissListener(d->{
            bridge.dispose();
            web.removeJavascriptInterface("RenewedNative");
            web.stopLoading();web.destroy();
        });
        dialog.show();
        if(dialog.getWindow()!=null)dialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.MATCH_PARENT);
        web.loadUrl(URL);
    }
    private static final class Progress{
        final String phase;final long total,scanned,hits;final String[] seeds;final double seconds;
        Progress(String phase,long total,long scanned,long hits,String[] seeds,double seconds){
            this.phase=phase;this.total=total;this.scanned=scanned;this.hits=hits;this.seeds=seeds;this.seconds=seconds;
        }
    }
    /** Minimal data bridge, never executes JS-supplied code or exposes game files. */
    public static final class Bridge{
        private final AndroidApplication activity;private final Dialog dialog;private final Catalog catalog;
        private volatile boolean cancel,closed;
        private volatile Progress progress=new Progress("idle",0,0,0,new String[0],0);
        Bridge(AndroidApplication activity,Dialog dialog,Catalog catalog){this.activity=activity;this.dialog=dialog;this.catalog=catalog;}
        @JavascriptInterface public String config(){return catalog.json;}
        @JavascriptInterface public synchronized boolean start(String raw){
            if(closed||progress.phase.equals("running"))return false;
            try{
                JSONObject q=new JSONObject(raw);
                int cat=q.getInt("category"),slot=q.getInt("slot"),min=q.getInt("level"),
                        first=q.getInt("first"),last=q.getInt("last"),count=q.getInt("count"),scope=q.getInt("scope");
                long start=q.getLong("start");boolean uncursed=q.getBoolean("uncursed");
                if(!catalog.allowed.contains(key(cat,slot))||min<0||min>10||first<1||last>24||first>last||
                        count<1||count>1000000||start<0||start>=DungeonSeed.TOTAL_SEEDS||scope<0||scope>3)return false;
                long total=Math.min(count,DungeonSeed.TOTAL_SEEDS-start);
                cancel=false;progress=new Progress("running",total,0,0,new String[0],0);
                Thread thread=new Thread(()->run(cat,slot,min,uncursed,first,last,start,total,scope),"Renewed seed search");
                thread.setDaemon(true);thread.start();return true;
            }catch(JSONException|RuntimeException invalid){return false;}
        }
        private void run(int cat,int slot,int min,boolean uncursed,int first,int last,long start,long total,int scope){
            long scanned=0,hits=0,begin=System.nanoTime();ArrayList<String> seeds=new ArrayList<>();
            String end="done";
            try{
                final int workers=Math.max(1,Math.min(8,Runtime.getRuntime().availableProcessors()));
                while(scanned<total&&!cancel&&!closed){
                    int count=(int)Math.min(8192,total-scanned);
                    long[] result=RenewedSeedSearch.scan(cat,slot,min,uncursed,first,last,start+scanned,count,workers,scope);
                    hits+=result[0];scanned+=count;
                    for(int i=1;i<result.length&&seeds.size()<32;i++)seeds.add(DungeonSeed.renewedSearchCode(result[i]));
                    progress=new Progress("running",total,scanned,hits,seeds.toArray(new String[0]),(System.nanoTime()-begin)/1e9);
                }
                if(cancel||closed)end="stopped";
            }catch(RuntimeException|LinkageError failure){end="failed";}
            finally{progress=new Progress(end,total,scanned,hits,seeds.toArray(new String[0]),(System.nanoTime()-begin)/1e9);}
        }
        @JavascriptInterface public String state(){
            Progress p=progress;
            try{
                JSONObject json=new JSONObject();json.put("phase",p.phase.equals("running")&&cancel?"stopping":p.phase);
                json.put("total",p.total);json.put("scanned",p.scanned);json.put("matches",p.hits);json.put("seconds",p.seconds);
                JSONArray codes=new JSONArray();for(String code:p.seeds)codes.put(code);json.put("seeds",codes);
                return json.toString();
            }catch(JSONException failure){return "{\"phase\":\"idle\"}";}
        }
        @JavascriptInterface public void stop(){cancel=true;}
        @JavascriptInterface public boolean copy(String code){
            if(closed||code==null)return false;
            for(String result:progress.seeds)if(result.equals(code)){
                CountDownLatch done=new CountDownLatch(1);AtomicBoolean ok=new AtomicBoolean(false);
                activity.runOnUiThread(()->{
                    try{
                        ClipboardManager clipboard=(ClipboardManager)activity.getSystemService(Context.CLIPBOARD_SERVICE);
                        if(clipboard!=null){clipboard.setPrimaryClip(ClipData.newPlainText("Renewed seed",code));ok.set(true);}
                    }catch(RuntimeException ignored){}finally{done.countDown();}
                });
                try{return done.await(1,TimeUnit.SECONDS)&&ok.get();}
                catch(InterruptedException interrupted){Thread.currentThread().interrupt();return false;}
            }
            return false;
        }
        @JavascriptInterface public void close(){activity.runOnUiThread(dialog::dismiss);}
        void dispose(){closed=true;cancel=true;}
    }
}
