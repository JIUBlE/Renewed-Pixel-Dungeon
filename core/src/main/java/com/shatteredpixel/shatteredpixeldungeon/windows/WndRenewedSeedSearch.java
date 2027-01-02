/* Renewed Pixel Dungeon, GPL-3.0-or-later. */
package com.shatteredpixel.shatteredpixeldungeon.windows;

import com.badlogic.gdx.Gdx;
import com.shatteredpixel.shatteredpixeldungeon.ShatteredPixelDungeon;
import com.shatteredpixel.shatteredpixeldungeon.items.Generator;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.RedButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.shatteredpixel.shatteredpixeldungeon.utils.DungeonSeed;
import com.shatteredpixel.shatteredpixeldungeon.utils.RenewedSeedSearch;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Locale;

/** In-game, offline, bounded native seed search. No actor/render thread generation. */
public final class WndRenewedSeedSearch extends Window {
    public static String local(String zh,String en) {
        Locale locale=Messages.locale();
        return locale!=null && "zh".equals(locale.getLanguage()) ? zh : en;
    }
    private static final int PAGE=5, CHUNK=8192;
    private interface Consumer<T>{void accept(T value);}
    private final int w=PixelScene.landscape()?190:128;
    private final ArrayList<RedButton> controls=new ArrayList<>();
    private Generator.Category category=Generator.Category.ARTIFACT;
    private int slot, first=1,last=4,level=0,count=100000,scope=0;
    private boolean uncursed=true;
    private long start=0;
    private RedButton itemBtn,rangeBtn,levelBtn,curseBtn,seedBtn,countBtn,runBtn,resultBtn;
    private RenderedTextBlock status;
    private volatile boolean cancel=false,running=false;
    private volatile Progress progress=new Progress(0,0,new long[0],0,false,null);
    private Progress shown;
    private static final class Progress {
        final long scanned,matches;final long[] seeds;final double seconds;final boolean ended;final String error;
        Progress(long scanned,long matches,long[] seeds,double seconds,boolean ended,String error){
            this.scanned=scanned;this.matches=matches;this.seeds=seeds;this.seconds=seconds;this.ended=ended;this.error=error;
        }
    }
    public WndRenewedSeedSearch(){
        for(int i=0;i<category.classes.length;i++)if(category.classes[i].getSimpleName().equals("ChronoflowPocketWatch"))slot=i;
        RenderedTextBlock title=PixelScene.renderTextBlock(local("革新寻种","Renewed seed search"),9);
        title.hardlight(0x82DBBF);title.maxWidth(w);title.setPos((w-title.width())/2,0);add(title);
        RenderedTextBlock info=PixelScene.renderTextBlock(local("R5 · 战士／无挑战／无饰物 · 已验证预生成物品",
                "R5 · Warrior / no challenges / no trinkets · verified planned loot"),6);
        info.maxWidth(w);info.setPos(0,title.bottom()+2);add(info);
        float y=info.bottom()+2;
        itemBtn=button("",0,y,w,()->pickCategory());y+=18;
        rangeBtn=button("",0,y,w,()->pickScope());y+=18;
        float half=(w-2)/2f;
        levelBtn=button("",0,y,half,()->input(local("最低等级","Minimum level"),Integer.toString(level),2,v->{
            int n=Integer.parseInt(v);if(n<0||n>10)throw new IllegalArgumentException();level=n;
        }));
        curseBtn=button("",half+2,y,half,()->{uncursed=!uncursed;refresh();});y+=18;
        seedBtn=button("",0,y,w,()->input(local("数值起始种子","Starting numeric seed"),Long.toString(start),13,v->{
            long n=Long.parseLong(v);if(n<0||n>=DungeonSeed.TOTAL_SEEDS)throw new IllegalArgumentException();start=n;
        }));y+=18;
        countBtn=button("",0,y,w,()->input(local("扫描数量 (1–1000000)","Candidates (1–1000000)"),Integer.toString(count),7,v->{
            int n=Integer.parseInt(v);if(n<1||n>1000000)throw new IllegalArgumentException();count=n;
        }));y+=18;
        runBtn=button(local("查种","Search"),0,y,half,()->{if(running){cancel=true;runBtn.enable(false);}else begin();});
        resultBtn=button(local("结果","Results"),half+2,y,half,()->showResults(0));y+=18;
        status=PixelScene.renderTextBlock(local("准备就绪","Ready"),6);status.maxWidth(w);status.setPos(0,y);add(status);
        resize(w,(int)y+19);
        controls.remove(runBtn);controls.remove(resultBtn);
        resultBtn.enable(false);
        refresh();
    }
    private RedButton button(String label,float x,float y,float width,Runnable action){
        RedButton b=new RedButton(label){@Override protected void onClick(){action.run();}};
        b.setRect(x,y,width,16);add(b);controls.add(b);return b;
    }
    private void refresh(){
        itemBtn.text(name(category.classes[slot]));rangeBtn.text(scopeNames()[scope]+" "+first+"–"+last);
        levelBtn.text(local("等级 ≥ +","Level ≥ +")+level);
        curseBtn.text(uncursed?local("无诅咒","Uncursed"):local("任意","Any curse"));
        seedBtn.text(local("起点 ","Start ")+DungeonSeed.convertToCode(start));
        countBtn.text(local("扫描数量 ","Candidates ")+count);
    }
    private static String name(Class<?> cls){
        String label=Messages.get(cls,"name");
        return label.equals(Messages.NO_TEXT_FOUND)?cls.getSimpleName():Messages.titleCase(label);
    }
    private void input(String title,String value,int limit,Consumer<String> setter){
        ShatteredPixelDungeon.scene().addToFront(new WndTextInput(title,null,value,limit,false,local("确定","OK"),local("取消","Cancel")){
            @Override public void onSelect(boolean positive,String text){
                if(!positive)return;
                try{setter.accept(text.trim());refresh();}
                catch(RuntimeException bad){ShatteredPixelDungeon.scene().addToFront(new WndMessage(local("输入范围无效。","Invalid input range.")));}
            }
        });
    }
    private static String[] scopeNames(){
        return new String[]{local("主线","Main"),local("矿洞保底","Mine supplies"),local("金库保底","Vault supplies"),local("全部已验证","All verified")};
    }
    private void pickScope(){
        ShatteredPixelDungeon.scene().addToFront(new WndOptions(local("来源范围","Source scope"),
                local("矿洞食物；金库固定装备与补给。战斗、布局条件及库存／饰物变化不计入。","Mine food and guaranteed Vault gear/supplies only. Combat, layout conditions and inventory/trinket changes excluded."),
                scopeNames()){
            @Override protected void onSelect(int value){
                scope=value;
                if(scope==1){first=12;last=14;}
                else if(scope==2){first=17;last=19;}
                else if(scope==3){first=1;last=24;}
                refresh();
                input(local("楼层范围","Floor range"),first+"-"+last,5,v->{
                    String[] parts=v.split("-");if(parts.length!=2)throw new IllegalArgumentException();
                    int a=Integer.parseInt(parts[0].trim()),b=Integer.parseInt(parts[1].trim());
                    if(a<1||b>24||a>b)throw new IllegalArgumentException();first=a;last=b;
                });
            }
        });
    }
    private void pickCategory(){
        final ArrayList<Generator.Category> categories=new ArrayList<>();
        for(Generator.Category c:Generator.Category.values()){
            if(c!=Generator.Category.TRINKET&&c!=Generator.Category.GOLD&&c.classes.length>0)categories.add(c);
        }
        String[] names=new String[categories.size()];
        for(int i=0;i<names.length;i++)names[i]=categoryLabel(categories.get(i));
        options(local("物品类别","Item category"),names,0,i->pickItem(categories.get(i)));
    }
    private String categoryLabel(Generator.Category c){
        String n=c.name();
        if(n.startsWith("WEP_T"))return local("近战武器 T","Melee T")+n.substring(5);
        if(n.startsWith("MIS_T"))return local("投掷武器 T","Thrown T")+n.substring(5);
        switch(c){
            case ARMOR:return local("护甲","Armor");case WAND:return local("法杖","Wands");
            case RING:return local("戒指","Rings");case ARTIFACT:return local("神器","Artifacts");
            case FOOD:return local("食物","Food");case POTION:return local("药剂","Potions");
            case SCROLL:return local("卷轴","Scrolls");case SEED:return local("种子","Seeds");
            case STONE:return local("符石","Runestones");default:return n;
        }
    }
    private void pickItem(Generator.Category c){
        ArrayList<Integer> slots=new ArrayList<>();
        for(int i=0;i<c.classes.length;i++){
            if(c==Generator.Category.ARMOR && i>=5)continue;
            if(c.defaultProbs!=null && c.defaultProbs[i]<=0 && (c.defaultProbs2==null||c.defaultProbs2[i]<=0)
                    && c!=Generator.Category.POTION && c!=Generator.Category.SCROLL && c!=Generator.Category.STONE)continue;
            slots.add(i);
        }
        String[] names=new String[slots.size()];
        for(int i=0;i<names.length;i++)names[i]=name(c.classes[slots.get(i)]);
        options(categoryLabel(c),names,0,i->{category=c;slot=slots.get(i);refresh();});
    }
    private void options(String title,String[] values,int page,Consumer<Integer> selected){
        int lo=page*PAGE,hi=Math.min(values.length,lo+PAGE);
        ArrayList<String> choices=new ArrayList<>(Arrays.asList(Arrays.copyOfRange(values,lo,hi)));
        if(page>0)choices.add(local("上一页","Previous"));
        if(hi<values.length)choices.add(local("下一页","Next"));
        ShatteredPixelDungeon.scene().addToFront(new WndOptions(title,"",choices.toArray(new String[0])){
            @Override protected void onSelect(int i){
                if(i<hi-lo)selected.accept(lo+i);
                else if(page>0&&i==hi-lo)options(title,values,page-1,selected);
                else options(title,values,page+1,selected);
            }
        });
    }
    private void begin(){
        if(!RenewedSeedSearch.available()){status.text(local("此构建未包含兼容 Rust 引擎。","Compatible Rust engine not installed."));return;}
        final int cat=category.ordinal(),item=slot,min=level,lo=first,hi=last,sourceScope=scope;
        final boolean clean=uncursed;final long from=start,limit=Math.min(count,DungeonSeed.TOTAL_SEEDS-start);
        final int threads=Math.max(1,Math.min(8,Runtime.getRuntime().availableProcessors()));
        cancel=false;running=true;shown=null;progress=new Progress(0,0,new long[0],0,false,null);
        for(RedButton b:controls)b.enable(false);runBtn.text(local("停止","Stop"));resultBtn.enable(false);
        Thread worker=new Thread(()->{
            long scanned=0,matches=0;ArrayList<Long> seeds=new ArrayList<>();
            long begin=System.nanoTime();String error=null;
            try{
                while(scanned<limit&&!cancel){
                    int n=(int)Math.min(CHUNK,limit-scanned);
                    long[] result=RenewedSeedSearch.scan(cat,item,min,clean,lo,hi,from+scanned,n,threads,sourceScope);
                    matches+=result[0];scanned+=n;
                    for(int i=1;i<result.length&&seeds.size()<32;i++)seeds.add(result[i]);
                    progress=new Progress(scanned,matches,snapshot(seeds),(System.nanoTime()-begin)/1e9,false,null);
                }
            }catch(RuntimeException|LinkageError failed){error=local("引擎搜索失败。","Native search failed.");}
            finally{
                progress=new Progress(scanned,matches,snapshot(seeds),(System.nanoTime()-begin)/1e9,true,error);
            }
        },"Renewed seed search");
        worker.setDaemon(true);worker.start();
    }
    private static long[] snapshot(ArrayList<Long> values){
        long[] result=new long[values.size()];
        for(int i=0;i<result.length;i++)result[i]=values.get(i);
        return result;
    }
    @Override public void update(){
        super.update();Progress p=progress;if(p==shown)return;shown=p;
        if(p.scanned>0||p.ended||running){
            long rate=(long)(p.scanned/Math.max(0.001,p.seconds));
            status.text(p.error!=null?p.error:local("扫描 ","Scanned ")+p.scanned+" · "+local("命中 ","Hits ")+p.matches+
                    "\n"+rate+local(" 种子/秒"," seeds/s")+(p.ended?(cancel?local(" · 已停止"," · Stopped"):local(" · 完成"," · Done")):""));
            resultBtn.enable(p.seeds.length>0);
        }
        if(p.ended){running=false;for(RedButton b:controls)b.enable(true);runBtn.text(local("查种","Search"));runBtn.enable(true);}
    }
    private void showResults(int ignored){
        final long[] seeds=progress.seeds;
        if(seeds.length==0)return;
        String[] codes=new String[seeds.length];
        for(int i=0;i<codes.length;i++)codes[i]=DungeonSeed.renewedSearchCode(seeds[i]);
        options(local("匹配种子（最多32个）","Matches (first 32)"),codes,0,i->{
            Gdx.app.getClipboard().setContents(codes[i]);
            ShatteredPixelDungeon.scene().addToFront(new WndMessage(local("已复制 R5 种子。请在战士自定义种子中粘贴，并关闭挑战。使用饰物、改变库存可能影响预测。","R5 seed copied. Paste into Warrior custom seed and disable challenges. Trinket and inventory changes may affect results.")));
        });
    }
    @Override public void destroy(){cancel=true;super.destroy();}
}
