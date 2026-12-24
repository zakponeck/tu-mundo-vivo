package com.zakponeck.tumundovivo;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;

/** Tu Mundo Vivo: simulador de mundo propio, arte y código originales.
 *  Sin anuncios, sin cuentas, sin internet. Créditos: zakponeck. */
public class MainActivity extends Activity {
    static final int W = 256, H = 256;
    // Terreno
    static final byte DEEP=0, WATER=1, SAND=2, GRASS=3, FOREST=4, MOUNT=5, SNOW=6, LAVA=7, BURNT=8, HOUSE=9, FIELD=10;
    static final int[] COLORS = {0xFF0B4F7A,0xFF1B7F9E,0xFFE8D29A,0xFF4CAF50,0xFF1E7A34,0xFF8D8D93,0xFFF4F7F7,0xFFFF5722,0xFF3A2E28,0xFFB5651D,0xFFD9B23C};
    // Herramientas
    static final String[] TOOLS = {"✋ Mover","🌱 Tierra","💧 Agua","🏖 Arena","🌲 Bosque","⛰ Montaña","❄ Nieve","🔥 Fuego","🌋 Lava","⚡ Rayo","☄ Meteoro","🧑 Humano","🐑 Oveja","🐺 Lobo","🏠 Casa","🌾 Cultivo","🧹 Borrar"};
    int tool = 1, brush = 6, speed = 1;
    boolean paused = false;
    byte[] tiles = new byte[W*H];
    byte[] fire = new byte[W*H];
    ArrayList<Ent> ents = new ArrayList<>();
    Random rnd = new Random();
    long tick = 0;
    WorldView world;
    TextView stats, toolLabel;
    Button pauseBtn, speedBtn, brushBtn;
    ArrayList<Button> toolBtns = new ArrayList<>();
    Handler handler = new Handler(Looper.getMainLooper());

    static class Ent {
        int type; //0 humano 1 oveja 2 lobo
        float x,y,hp=100,age=0,hunger=0; int dir=0, tribe=0;
        Ent(int t,float x,float y,int tribe){type=t;this.x=x;this.y=y;this.tribe=tribe;dir=(int)(Math.random()*4);}
    }

    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF0B2E2A);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setPadding(dp(12),dp(8),dp(12),dp(4));
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText("🌍 Tu Mundo Vivo");
        title.setTextColor(Color.WHITE); title.setTextSize(19); title.setTypeface(Typeface.DEFAULT_BOLD);
        top.addView(title, new LinearLayout.LayoutParams(0,-2,1));
        Button info = smallBtn("ⓘ"); info.setOnClickListener(v->showInfo()); top.addView(info);
        root.addView(top);

        stats = new TextView(this);
        stats.setTextColor(0xFFBFE8D8); stats.setTextSize(13); stats.setPadding(dp(12),0,dp(12),dp(6));
        root.addView(stats);

        world = new WorldView(this);
        root.addView(world, new LinearLayout.LayoutParams(-1,0,1));

        toolLabel = new TextView(this);
        toolLabel.setTextColor(0xFFFFC53D); toolLabel.setTextSize(14); toolLabel.setTypeface(Typeface.DEFAULT_BOLD);
        toolLabel.setPadding(dp(12),dp(6),dp(12),dp(2));
        root.addView(toolLabel);

        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout bar = new LinearLayout(this); bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setPadding(dp(8),dp(4),dp(8),dp(4));
        for(int i=0;i<TOOLS.length;i++){
            final int idx=i;
            Button btn = chip(TOOLS[i]);
            btn.setOnClickListener(v->{tool=idx;refreshTools();});
            toolBtns.add(btn); bar.addView(btn);
        }
        hsv.addView(bar); root.addView(hsv);

        LinearLayout controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.HORIZONTAL); controls.setPadding(dp(8),dp(2),dp(8),dp(10));
        pauseBtn = chip("⏸ Pausa"); pauseBtn.setOnClickListener(v->{paused=!paused;pauseBtn.setText(paused?"▶ Seguir":"⏸ Pausa");});
        speedBtn = chip("⏩ x1"); speedBtn.setOnClickListener(v->{speed=speed>=4?1:speed*2;speedBtn.setText("⏩ x"+speed);});
        brushBtn = chip("🖌 Pincel 6"); brushBtn.setOnClickListener(v->{brush=brush>=18?2:brush+4;brushBtn.setText("🖌 Pincel "+brush);});
        Button newBtn = chip("🆕 Mundo"); newBtn.setOnClickListener(v->confirmNew());
        Button saveBtn = chip("💾 Guardar"); saveBtn.setOnClickListener(v->{saveWorld();toast("Mundo guardado en el teléfono");});
        Button loadBtn = chip("📂 Cargar"); loadBtn.setOnClickListener(v->{if(loadWorld())toast("Mundo cargado");else toast("No hay mundo guardado todavía");});
        for(Button btn:new Button[]{pauseBtn,speedBtn,brushBtn,newBtn,saveBtn,loadBtn}){
            controls.addView(btn,new LinearLayout.LayoutParams(0,-2,1));
        }
        root.addView(controls);
        setContentView(root);

        if(!loadWorld()) newWorld();
        refreshTools();
        handler.post(loop);
    }

    int dp(int v){return (int)(v*getResources().getDisplayMetrics().density);}
    Button chip(String s){
        Button b=new Button(this); b.setText(s); b.setTextSize(13); b.setAllCaps(false);
        b.setTextColor(Color.WHITE); b.setPadding(dp(10),dp(6),dp(10),dp(6));
        GradientDrawableUnused(b,0xFF14532D);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2); lp.setMargins(dp(3),0,dp(3),0); b.setLayoutParams(lp);
        return b;
    }
    Button smallBtn(String s){Button b=chip(s);return b;}
    void GradientDrawableUnused(Button b,int color){
        android.graphics.drawable.GradientDrawable g=new android.graphics.drawable.GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(14)); b.setBackground(g);
    }
    void refreshTools(){
        toolLabel.setText("Poder: "+TOOLS[tool]+"   ·   Toca o arrastra sobre el mundo · Pellizca para zoom");
        for(int i=0;i<toolBtns.size();i++) GradientDrawableUnused(toolBtns.get(i), i==tool?0xFFB7791F:0xFF14532D);
    }
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    void showInfo(){
        new AlertDialog.Builder(this).setTitle("🌍 Tu Mundo Vivo v1.0.0")
            .setMessage("Juego propio de simulación: crea tierra, agua, bosques y montañas; suelta humanos, ovejas y lobos; provoca fuego, rayos y meteoros y mira cómo vive tu mundo.\n\n"
            +"• Pellizca con dos dedos para zoom y arrastra con ✋ Mover.\n"
            +"• Los humanos buscan comida, construyen casas y cultivos y se reproducen.\n"
            +"• Las ovejas pastan y se reproducen; los lobos cazan.\n"
            +"• El fuego se propaga por bosques y cultivos; el agua lo apaga; la lava con agua se enfría.\n"
            +"• Guardar/Cargar conserva tu mundo en este teléfono.\n\n"
            +"Sin anuncios, sin cuentas y sin internet.\nCréditos: zakponeck · vargvikernes05@gmail.com")
            .setPositiveButton("¡A crear!",null).show();
    }
    void confirmNew(){
        new AlertDialog.Builder(this).setTitle("🆕 Mundo nuevo")
            .setMessage("Se generará un mundo nuevo y se perderá el actual si no lo guardaste. ¿Seguir?")
            .setPositiveButton("Sí, mundo nuevo",(d,w)->{newWorld();toast("Mundo nuevo creado");})
            .setNegativeButton("Cancelar",null).show();
    }

    // ---------- Mundo ----------
    int idx(int x,int y){return y*W+x;}
    boolean in(int x,int y){return x>=0&&y>=0&&x<W&&y<H;}
    byte at(int x,int y){return in(x,y)?tiles[idx(x,y)]:DEEP;}
    boolean land(int x,int y){byte t=at(x,y);return t==SAND||t==GRASS||t==FOREST||t==FIELD||t==HOUSE||t==BURNT;}
    boolean walkable(int x,int y){byte t=at(x,y);return land(x,y)&&fire[idx(x,y)]==0;}

    void newWorld(){
        ents.clear(); tick=0; Arrays.fill(fire,(byte)0);
        // Ruido por octavas con semilla aleatoria
        float[][] n=new float[W][H];
        int[] scales={8,16,32,64}; float[] amps={1f,.5f,.25f,.12f};
        for(int s=0;s<scales.length;s++){
            int sc=scales[s]; float[][] g=new float[sc+1][sc+1];
            for(int i=0;i<=sc;i++)for(int j=0;j<=sc;j++)g[i][j]=rnd.nextFloat();
            for(int x=0;x<W;x++)for(int y=0;y<H;y++){
                float fx=(float)x/W*sc, fy=(float)y/H*sc;
                int ix=(int)fx, iy=(int)fy; float tx=fx-ix, ty=fy-iy;
                tx=tx*tx*(3-2*tx); ty=ty*ty*(3-2*ty);
                float v=(g[ix][iy]*(1-tx)+g[ix+1][iy]*tx)*(1-ty)+(g[ix][iy+1]*(1-tx)+g[ix+1][iy+1]*tx)*ty;
                n[x][y]+=v*amps[s];
            }
        }
        for(int x=0;x<W;x++)for(int y=0;y<H;y++){
            float dx=(x-W/2f)/(W/2f), dy=(y-H/2f)/(H/2f);
            float e=n[x][y]/1.87f - 0.28f*(dx*dx+dy*dy);
            byte t;
            if(e<0.34)t=DEEP; else if(e<0.42)t=WATER; else if(e<0.46)t=SAND;
            else if(e<0.62)t=rnd.nextFloat()<0.35?FOREST:GRASS;
            else if(e<0.72)t=rnd.nextFloat()<0.6?FOREST:GRASS;
            else if(e<0.82)t=MOUNT; else t=SNOW;
            tiles[idx(x,y)]=t;
        }
        // Vida inicial
        for(int i=0;i<24;i++)spawn(0);
        for(int i=0;i<30;i++)spawn(1);
        for(int i=0;i<5;i++)spawn(2);
        world.resetView();
    }
    void spawn(int type){
        for(int tries=0;tries<200;tries++){
            int x=rnd.nextInt(W),y=rnd.nextInt(H);
            if(walkable(x,y)){ents.add(new Ent(type,x,y,rnd.nextInt(4)));return;}
        }
    }
    void spawnAt(int type,int x,int y){
        if(ents.size()>=700){toast("Límite de seres alcanzado (700) para que no se trabe");return;}
        if(in(x,y)&&walkable(x,y))ents.add(new Ent(type,x,y,rnd.nextInt(4)));
    }

    void applyTool(int cx,int cy){
        switch(tool){
            case 0: return; // mover
            case 8: paint(cx,cy,LAVA); return;
            case 7: // fuego
                for(int x=cx-brush;x<=cx+brush;x++)for(int y=cy-brush;y<=cy+brush;y++)
                    if(in(x,y)&&dist2(x,y,cx,cy)<=brush*brush&&(at(x,y)==FOREST||at(x,y)==GRASS||at(x,y)==FIELD||at(x,y)==HOUSE))fire[idx(x,y)]=60;
                return;
            case 9: lightning(cx,cy); return;
            case 10: meteor(cx,cy); return;
            case 11: spawnAt(0,cx,cy); return;
            case 12: spawnAt(1,cx,cy); return;
            case 13: spawnAt(2,cx,cy); return;
            case 14: paint(cx,cy,HOUSE); return;
            case 15: paint(cx,cy,FIELD); return;
            case 16: // borrar: vuelve a agua profunda y quita seres
                paint(cx,cy,DEEP);
                ents.removeIf(e->dist2((int)e.x,(int)e.y,cx,cy)<=brush*brush);
                return;
            default:
                byte t = tool==1?GRASS:tool==2?WATER:tool==3?SAND:tool==4?FOREST:tool==5?MOUNT:SNOW;
                paint(cx,cy,t);
        }
    }
    int dist2(int x,int y,int cx,int cy){int dx=x-cx,dy=y-cy;return dx*dx+dy*dy;}
    void paint(int cx,int cy,byte t){
        for(int x=cx-brush;x<=cx+brush;x++)for(int y=cy-brush;y<=cy+brush;y++){
            if(!in(x,y)||dist2(x,y,cx,cy)>brush*brush)continue;
            if(t==WATER&&at(x,y)==LAVA){tiles[idx(x,y)]=MOUNT;continue;}
            if(t==LAVA&&at(x,y)==WATER){tiles[idx(x,y)]=MOUNT;continue;}
            tiles[idx(x,y)]=t; if(t==WATER||t==DEEP)fire[idx(x,y)]=0;
        }
    }
    void lightning(int cx,int cy){
        world.flash(cx,cy);
        for(int x=cx-3;x<=cx+3;x++)for(int y=cy-3;y<=cy+3;y++){
            if(!in(x,y))continue;
            if(at(x,y)==FOREST||at(x,y)==GRASS||at(x,y)==FIELD||at(x,y)==HOUSE)fire[idx(x,y)]=80;
        }
        for(Ent e:ents)if(dist2((int)e.x,(int)e.y,cx,cy)<=16)e.hp-=70;
    }
    void meteor(int cx,int cy){
        world.flash(cx,cy);
        int r=Math.max(8,brush*2);
        for(int x=cx-r;x<=cx+r;x++)for(int y=cy-r;y<=cy+r;y++){
            if(!in(x,y))continue; int d=dist2(x,y,cx,cy);
            if(d<=r*r/4){tiles[idx(x,y)]=LAVA;fire[idx(x,y)]=0;}
            else if(d<=r*r){tiles[idx(x,y)]=BURNT;fire[idx(x,y)]=50;}
        }
        for(Ent e:ents)if(dist2((int)e.x,(int)e.y,cx,cy)<=r*r)e.hp-=120;
    }

    // ---------- Simulación ----------
    final Runnable loop=new Runnable(){public void run(){
        if(!paused)for(int i=0;i<speed;i++)simulate();
        world.invalidate(); updateStats();
        handler.postDelayed(this,90);
    }};
    void updateStats(){
        int hum=0,ove=0,lob=0,casas=0;
        for(Ent e:ents){if(e.type==0)hum++;else if(e.type==1)ove++;else lob++;}
        for(byte t:tiles)if(t==HOUSE)casas++;
        stats.setText("📅 Día "+(tick/20+1)+"   🧑 Humanos "+hum+"   🐑 Ovejas "+ove+"   🐺 Lobos "+lob+"   🏠 Casas "+casas);
    }
    void simulate(){
        tick++;
        // Fuego, lava, crecimiento (muestreo para rendimiento en gama baja)
        for(int i=0;i<2600;i++){
            int x=rnd.nextInt(W),y=rnd.nextInt(H),id=idx(x,y);
            if(fire[id]>0){
                fire[id]--;
                if(fire[id]==0&&(tiles[id]==FOREST||tiles[id]==FIELD||tiles[id]==HOUSE||tiles[id]==GRASS))tiles[id]=BURNT;
                int nx=x+rnd.nextInt(3)-1,ny=y+rnd.nextInt(3)-1;
                if(in(nx,ny)&&(at(nx,ny)==FOREST||at(nx,ny)==FIELD||at(nx,ny)==HOUSE)&&rnd.nextFloat()<0.25f)fire[idx(nx,ny)]=60;
                if(at(x,y)==WATER)fire[id]=0;
            }else if(tiles[id]==LAVA){
                int nx=x+rnd.nextInt(3)-1,ny=y+rnd.nextInt(3)-1;
                if(in(nx,ny)){
                    if(at(nx,ny)==WATER||at(nx,ny)==DEEP)tiles[id]=MOUNT;
                    else if(at(nx,ny)==FOREST||at(nx,ny)==GRASS||at(nx,ny)==FIELD)fire[idx(nx,ny)]=60;
                    else if(at(nx,ny)==SAND&&rnd.nextFloat()<0.02f)tiles[idx(nx,ny)]=LAVA;
                }
            }else if(tiles[id]==BURNT&&rnd.nextFloat()<0.01f)tiles[id]=GRASS;
            else if(tiles[id]==GRASS&&rnd.nextFloat()<0.004f){
                int nx=x+rnd.nextInt(3)-1,ny=y+rnd.nextInt(3)-1;
                if(in(nx,ny)&&at(nx,ny)==FOREST)tiles[id]=FOREST;
            }else if(tiles[id]==FIELD&&rnd.nextFloat()<0.002f)tiles[id]=GRASS;
        }
        // Seres
        ArrayList<Ent> born=new ArrayList<>();
        Iterator<Ent> it=ents.iterator();
        while(it.hasNext()){
            Ent e=it.next(); e.age+=0.05f; e.hunger+=e.type==0?0.35f:0.25f;
            int ex=(int)e.x,ey=(int)e.y;
            if(!in(ex,ey)||at(ex,ey)==DEEP||at(ex,ey)==WATER||at(ex,ey)==LAVA)e.hp-=4;
            if(in(ex,ey)&&fire[idx(ex,ey)]>0)e.hp-=6;
            if(e.hunger>100)e.hp-=1.2f;
            if(e.age>(e.type==0?90:e.type==1?45:55))e.hp-=1.5f;
            if(e.hp<=0){it.remove();continue;}

            // Comer / cazar / construir
            if(e.type==0){
                if(at(ex,ey)==FIELD&&e.hunger>25){e.hunger=0;tiles[idx(ex,ey)]=GRASS;}
                else if(at(ex,ey)==FOREST&&e.hunger>60&&rnd.nextFloat()<0.3f)e.hunger-=40;
                if(rnd.nextFloat()<0.0016f&&at(ex,ey)==GRASS&&nearTile(ex,ey,HOUSE,10)<14)tiles[idx(ex,ey)]=HOUSE;
                else if(rnd.nextFloat()<0.0012f&&at(ex,ey)==GRASS)tiles[idx(ex,ey)]=FIELD;
                if(e.age>16&&e.hunger<45&&rnd.nextFloat()<0.0016f&&ents.size()+born.size()<700&&nearEnt(e,0,5)>1)
                    born.add(new Ent(0,e.x,e.y,e.tribe));
            }else if(e.type==1){
                if((at(ex,ey)==GRASS||at(ex,ey)==FIELD)&&e.hunger>30){e.hunger=0;if(at(ex,ey)==FIELD)tiles[idx(ex,ey)]=GRASS;}
                if(e.age>8&&e.hunger<40&&rnd.nextFloat()<0.002f&&ents.size()+born.size()<700&&nearEnt(e,1,6)>1)
                    born.add(new Ent(1,e.x,e.y,0));
            }else{
                Ent prey=nearest(e,1,26);
                if(prey!=null){
                    moveToward(e,prey.x,prey.y,0.85f);
                    if(dist2(ex,ey,(int)prey.x,(int)prey.y)<=2){prey.hp-=35;e.hunger=Math.max(0,e.hunger-45);}
                    continue;
                }
                if(e.age>10&&e.hunger<40&&rnd.nextFloat()<0.0012f&&ents.size()+born.size()<700&&nearEnt(e,2,7)>1)
                    born.add(new Ent(2,e.x,e.y,0));
            }
            // Movimiento errante, evitando agua profunda y lava
            if(rnd.nextFloat()<0.08f)e.dir=rnd.nextInt(4);
            float sp=e.type==2?0.55f:0.42f;
            float nx=e.x+(e.dir==0?sp:e.dir==1?-sp:0), ny=e.y+(e.dir==2?sp:e.dir==3?-sp:0);
            if(in((int)nx,(int)ny)&&walkable((int)nx,(int)ny)){e.x=nx;e.y=ny;}
            else e.dir=rnd.nextInt(4);
        }
        ents.addAll(born);
    }
    int nearTile(int x,int y,byte t,int r){int c=0;for(int i=x-r;i<=x+r;i++)for(int j=y-r;j<=y+r;j++)if(in(i,j)&&at(i,j)==t)c++;return c;}
    int nearEnt(Ent e,int type,int r){int c=0;for(Ent o:ents)if(o.type==type&&dist2((int)o.x,(int)o.y,(int)e.x,(int)e.y)<=r*r)c++;return c;}
    Ent nearest(Ent e,int type,int r){Ent best=null;int bd=r*r;for(Ent o:ents){if(o.type!=type)continue;int d=dist2((int)o.x,(int)o.y,(int)e.x,(int)e.y);if(d<bd){bd=d;best=o;}}return best;}
    void moveToward(Ent e,float tx,float ty,float sp){
        float dx=tx-e.x,dy=ty-e.y;float m=(float)Math.sqrt(dx*dx+dy*dy);if(m<0.1f)return;
        float nx=e.x+dx/m*sp,ny=e.y+dy/m*sp;
        if(in((int)nx,(int)ny)&&walkable((int)nx,(int)ny)){e.x=nx;e.y=ny;}
    }

    // ---------- Guardar / cargar ----------
    File saveFile(){return new File(getFilesDir(),"mundo-vivo.save");}
    void saveWorld(){
        try(DataOutputStream o=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(saveFile())))){
            o.writeInt(1); o.writeLong(tick); o.write(tiles); o.write(fire);
            o.writeInt(ents.size());
            for(Ent e:ents){o.writeInt(e.type);o.writeFloat(e.x);o.writeFloat(e.y);o.writeFloat(e.hp);o.writeFloat(e.age);o.writeFloat(e.hunger);o.writeInt(e.tribe);}
        }catch(Exception ignored){}
    }
    boolean loadWorld(){
        File f=saveFile(); if(!f.exists())return false;
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(f)))){
            if(in.readInt()!=1)return false;
            tick=in.readLong(); in.readFully(tiles); in.readFully(fire);
            int n=in.readInt(); ents.clear();
            for(int i=0;i<n;i++){Ent e=new Ent(in.readInt(),in.readFloat(),in.readFloat(),0);
                e.hp=in.readFloat();e.age=in.readFloat();e.hunger=in.readFloat();e.tribe=in.readInt();ents.add(e);}
            if(world!=null)world.resetView();
            return true;
        }catch(Exception ex){return false;}
    }
    @Override protected void onPause(){super.onPause();saveWorld();}

    // ---------- Vista del mundo ----------
    class WorldView extends View{
        Bitmap bmp=Bitmap.createBitmap(W,H,Bitmap.Config.ARGB_8888);
        int[] pixels=new int[W*H];
        Paint paint=new Paint(), entPaint=new Paint();
        float scale=1,offX=0,offY=0,lastX,lastY,lastDist=0;
        int flashX=-1,flashY=-1; long flashUntil=0;
        WorldView(android.content.Context c){super(c);paint.setFilterBitmap(false);setBackgroundColor(0xFF07201D);}
        void resetView(){scale=0;offX=0;offY=0;}
        void flash(int x,int y){flashX=x;flashY=y;flashUntil=System.currentTimeMillis()+350;}
        float fit(){return Math.min(getWidth(),getHeight())/(float)W;}
        @Override protected void onDraw(Canvas c){
            if(scale==0)scale=fit();
            for(int i=0;i<tiles.length;i++){
                int col=COLORS[tiles[i]];
                if(fire[i]>0)col=((tick+i)%2==0)?0xFFFF9800:0xFFFF5722;
                pixels[i]=col;
            }
            bmp.setPixels(pixels,0,W,0,0,W,H);
            c.save(); c.translate(offX,offY); c.scale(scale,scale);
            c.drawBitmap(bmp,0,0,paint);
            float s=Math.max(1.4f,2.2f/Math.max(1f,scale/fit()));
            for(Ent e:ents){
                entPaint.setColor(e.type==0?new int[]{0xFFFFE082,0xFF90CAF9,0xFFF48FB1,0xFFA5D6A7}[e.tribe&3]:e.type==1?0xFFFFFFFF:0xFF424242);
                c.drawRect(e.x-s/2,e.y-s/2,e.x+s/2,e.y+s/2,entPaint);
                entPaint.setColor(0xFF263238);
                c.drawRect(e.x-s/4,e.y-s/2,e.x+s/4,e.y-s/6,entPaint);
            }
            if(System.currentTimeMillis()<flashUntil&&flashX>=0){
                entPaint.setColor(0xAAFFF59D);
                c.drawCircle(flashX,flashY,10,entPaint);
            }
            c.restore();
        }
        @Override public boolean onTouchEvent(MotionEvent ev){
            if(ev.getPointerCount()==2){
                float d=(float)Math.hypot(ev.getX(0)-ev.getX(1),ev.getY(0)-ev.getY(1));
                if(ev.getActionMasked()==MotionEvent.ACTION_MOVE&&lastDist>0){
                    float f=fit(); float ns=Math.max(f,Math.min(f*10,scale*d/lastDist));
                    float cx=(ev.getX(0)+ev.getX(1))/2,cy=(ev.getY(0)+ev.getY(1))/2;
                    offX=cx-(cx-offX)*(ns/scale); offY=cy-(cy-offY)*(ns/scale); scale=ns; clamp();
                }
                lastDist=d; return true;
            }
            lastDist=0;
            float x=ev.getX(),y=ev.getY();
            switch(ev.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    lastX=x;lastY=y;
                    if(tool!=0)applyAt(x,y);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if(tool==0){offX+=x-lastX;offY+=y-lastY;clamp();}
                    else applyAt(x,y);
                    lastX=x;lastY=y; invalidate(); return true;
            }
            return true;
        }
        void clamp(){
            float w=W*scale,h=H*scale;
            offX=Math.max(Math.min(0,getWidth()-w),Math.min(0,offX));
            if(w<getWidth())offX=(getWidth()-w)/2;
            offY=Math.max(Math.min(0,getHeight()-h),Math.min(0,offY));
            if(h<getHeight())offY=(getHeight()-h)/2;
        }
        void applyAt(float sx,float sy){
            int cx=(int)((sx-offX)/scale),cy=(int)((sy-offY)/scale);
            if(in(cx,cy))applyTool(cx,cy);
        }
    }
}
