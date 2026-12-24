package com.zakponeck.tumundovivo;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.*;
import android.media.AudioManager;
import android.media.ToneGenerator;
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
    static final byte DEEP=0, WATER=1, SAND=2, GRASS=3, FOREST=4, MOUNT=5, SNOW=6, LAVA=7, BURNT=8, HOUSE=9, FIELD=10, DESERT=11, ICE=12, VOLCANO=13, CASTLE=14;
    static final int[] COLORS = {0xFF0B4F7A,0xFF1B7F9E,0xFFE8D29A,0xFF4CAF50,0xFF1E7A34,0xFF8D8D93,0xFFF4F7F7,0xFFFF5722,0xFF3A2E28,0xFFB5651D,0xFFD9B23C,0xFFF2C14E,0xFFBFEFFF,0xFF5D4037,0xFF7E57C2};
    static final String[] KINGDOMS = {"Valle Verde","Río Azul","Monte Rosa","Bosque Claro"};
    static final int[] TRIBE_COLORS = {0xFFFFE082,0xFF90CAF9,0xFFF48FB1,0xFFA5D6A7};
    // Herramientas
    static final String[] TOOLS = {"✋ Mover","🌱 Tierra","💧 Agua","🏖 Arena","🌲 Bosque","⛰ Montaña","❄ Nieve","🔥 Fuego","🌋 Lava","⚡ Rayo","☄ Meteoro","🧑 Humano","🐑 Oveja","🐺 Lobo","🏠 Casa","🌾 Cultivo","🧹 Borrar",
        "🏜 Desierto","🧊 Hielo","🐄 Vaca","🐖 Cerdo","🐔 Gallina","🐻 Oso","🦌 Ciervo","⛵ Barco","🌋 Volcán","🌎 Terremoto","🦠 Enfermedad","🌦 Clima","⚔ Guerra","🕊 Paz"};
    int tool = 1, brush = 6, speed = 1;
    boolean paused = false;
    byte[] tiles = new byte[W*H];
    byte[] fire = new byte[W*H];
    byte[] owner = new byte[W*H]; // 0 sin dueño, 1-4 reino
    int weather = 0; //0 despejado 1 lluvia 2 nevada
    int weatherTimer = 400, slot = 1;
    boolean soundOn = true;
    boolean[][] wars = new boolean[4][4];
    long births=0, deaths=0, disasters=0, warsStarted=0;
    int maxPop=0;
    long quakeUntil=0;
    ToneGenerator tone;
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
        float x,y,hp=100,age=0,hunger=0; int dir=0, tribe=0, sick=0;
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

        HorizontalScrollView cScroll = new HorizontalScrollView(this);
        cScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.HORIZONTAL); controls.setPadding(dp(8),dp(2),dp(8),dp(16));
        pauseBtn = chip("⏸ Pausa"); pauseBtn.setOnClickListener(v->{paused=!paused;pauseBtn.setText(paused?"▶ Seguir":"⏸ Pausa");});
        speedBtn = chip("⏩ x1"); speedBtn.setOnClickListener(v->{speed=speed>=4?1:speed*2;speedBtn.setText("⏩ x"+speed);});
        brushBtn = chip("🖌 Pincel 6"); brushBtn.setOnClickListener(v->{brush=brush>=18?2:brush+4;brushBtn.setText("🖌 Pincel "+brush);});
        Button newBtn = chip("🆕 Mundo"); newBtn.setOnClickListener(v->confirmNew());
        Button saveBtn = chip("💾 Guardar"); saveBtn.setOnClickListener(v->{saveWorld();toast("Mundo guardado en el teléfono");});
        Button loadBtn = chip("📂 Cargar"); loadBtn.setOnClickListener(v->{if(loadWorld())toast("Mundo cargado");else toast("No hay mundo guardado todavía");});
        Button worldsBtn = chip("🗂 Mundos"); worldsBtn.setOnClickListener(v->showWorlds());
        Button statsBtn = chip("📊 Datos"); statsBtn.setOnClickListener(v->showStats());
        Button soundBtn = chip("🔊 Sonido"); soundBtn.setOnClickListener(v->{soundOn=!soundOn;soundBtn.setText(soundOn?"🔊 Sonido":"🔇 Sonido");if(soundOn)beep(880);});
        for(Button btn:new Button[]{pauseBtn,speedBtn,brushBtn,newBtn,saveBtn,loadBtn,worldsBtn,statsBtn,soundBtn}){
            controls.addView(btn);
        }
        cScroll.addView(controls); root.addView(cScroll);
        setContentView(root);

        if(!loadWorld()) newWorld();
        refreshTools();
        handler.post(loop);
    }

    int dp(int v){return (int)(v*getResources().getDisplayMetrics().density);}
    Button chip(String s){
        Button b=new Button(this); b.setText(s); b.setTextSize(13); b.setAllCaps(false); b.setSingleLine(true); b.setMinHeight(dp(44));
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
        new AlertDialog.Builder(this).setTitle("🌍 Tu Mundo Vivo v1.1.0")
            .setMessage("Juego propio de simulación: crea tierra, agua, bosques y montañas; suelta humanos, ovejas y lobos; provoca fuego, rayos y meteoros y mira cómo vive tu mundo.\n\n"
            +"• Pellizca con dos dedos para zoom y arrastra con ✋ Mover.\n"
            +"• Los humanos buscan comida, construyen casas y cultivos y se reproducen.\n"
            +"• Las ovejas pastan y se reproducen; los lobos cazan.\n"
            +"• El fuego se propaga por bosques y cultivos; el agua lo apaga; la lava con agua se enfría.\n"
            +"• Guardar/Cargar conserva tu mundo en este teléfono; en 🗂 Mundos tienes 3 ranuras.\n"
            +"• Hay 4 reinos con nombre y color; pueden entrar en guerra (⚔) y firmar la paz (🕊).\n"
            +"• Clima con lluvia y nevadas, volcanes, terremotos, enfermedades y barcos.\n"
            +"• Más animales: vacas, cerdos, gallinas, osos y ciervos. Biomas de desierto y hielo.\n"
            +"• Minimapa arriba a la derecha; toca el minimapa con ✋ Mover para saltar ahí.\n"
            +"• En 📊 Datos ves reinos, épocas y estadísticas del mundo.\n\n"
            +"Sin anuncios, sin cuentas y sin internet.\nCréditos: zakponeck · vargvikernes05@gmail.com")
            .setPositiveButton("¡A crear!",null).show();
    }
    void confirmNew(){
        new AlertDialog.Builder(this).setTitle("🆕 Mundo nuevo")
            .setMessage("Se generará un mundo nuevo y se perderá el actual si no lo guardaste. ¿Seguir?")
            .setPositiveButton("Sí, mundo nuevo",(d,w)->{newWorld();toast("Mundo nuevo creado");})
            .setNegativeButton("Cancelar",null).show();
    }

    void beep(int freq){
        if(!soundOn)return;
        try{
            if(tone==null)tone=new ToneGenerator(AudioManager.STREAM_MUSIC,45);
            int t=freq<300?ToneGenerator.TONE_PROP_BEEP2:freq<700?ToneGenerator.TONE_PROP_BEEP:ToneGenerator.TONE_PROP_ACK;
            tone.startTone(t,140);
        }catch(Exception ignored){}
    }
    int tribePop(int tr){int c=0;for(Ent e:ents)if(e.type==0&&e.tribe==tr)c++;return c;}
    int tribeHouses(int tr){int c=0;for(int i=0;i<tiles.length;i++)if((tiles[i]==HOUSE||tiles[i]==CASTLE)&&owner[i]==tr+1)c++;return c;}
    String eraOf(int tr){
        int score=tribePop(tr)+tribeHouses(tr)*3;
        if(score<8)return "Edad de Piedra";
        if(score<30)return "Aldea";
        if(score<80)return "Pueblo";
        if(score<160)return "Reino";
        return "Imperio";
    }
    String weatherName(){return weather==1?"🌧 Lluvia":weather==2?"🌨 Nevada":"☀ Despejado";}
    void showStats(){
        int[] cnt=new int[9]; int sick=0;
        for(Ent e:ents){if(e.type<9)cnt[e.type]++;if(e.sick>0)sick++;}
        int houses=0,fields=0,forest=0,water=0,desert=0,ice=0,volc=0,castles=0;
        for(byte t:tiles){if(t==HOUSE)houses++;else if(t==FIELD)fields++;else if(t==FOREST)forest++;
            else if(t==WATER||t==DEEP)water++;else if(t==DESERT)desert++;else if(t==ICE)ice++;
            else if(t==VOLCANO)volc++;else if(t==CASTLE)castles++;}
        StringBuilder sb=new StringBuilder();
        sb.append("📅 Día ").append(tick/20+1).append(" · ").append(weatherName()).append(" · Ranura ").append(slot).append("\n");
        sb.append("🧑 Humanos ").append(cnt[0]).append(" · 🐑 ").append(cnt[1]).append(" · 🐺 ").append(cnt[2])
          .append(" · 🐄 ").append(cnt[3]).append(" · 🐖 ").append(cnt[4]).append(" · 🐔 ").append(cnt[5])
          .append(" · 🐻 ").append(cnt[6]).append(" · 🦌 ").append(cnt[7]).append(" · ⛵ ").append(cnt[8]).append("\n");
        sb.append("🏠 Casas ").append(houses).append(" · 🏰 Castillos ").append(castles).append(" · 🌾 Cultivos ").append(fields)
          .append(" · 🌲 Bosque ").append(forest).append(" · 🌋 Volcanes ").append(volc).append("\n");
        sb.append("🏜 Desierto ").append(desert).append(" · 🧊 Hielo ").append(ice).append(" · 💧 Agua ").append(water).append("\n");
        sb.append("🦠 Enfermos ").append(sick).append(" · 👶 Nacimientos ").append(births).append(" · ⚰ Muertes ").append(deaths)
          .append(" · 👥 Máx. población ").append(maxPop).append("\n");
        sb.append("💥 Desastres ").append(disasters).append(" · ⚔ Guerras iniciadas ").append(warsStarted).append("\n\n👑 Reinos:\n");
        for(int tr=0;tr<4;tr++){
            sb.append("• ").append(KINGDOMS[tr]).append(": ").append(tribePop(tr)).append(" hab., ")
              .append(tribeHouses(tr)).append(" casas, ").append(eraOf(tr));
            boolean w=false; for(int o=0;o<4;o++)if(wars[tr][o]){sb.append(w?", ":" · en guerra con ").append(KINGDOMS[o]);w=true;}
            sb.append("\n");
        }
        new AlertDialog.Builder(this).setTitle("📊 Estadísticas y reinos").setMessage(sb.toString())
            .setPositiveButton("Cerrar",null).show();
    }
    void showWorlds(){
        String[] items=new String[6];
        for(int i=1;i<=3;i++){
            boolean ex=new File(getFilesDir(),"mundo-vivo-"+i+".save").exists()||(i==1&&saveFile().exists());
            items[i-1]="💾 Guardar en ranura "+i+(i==slot?" (actual)":"");
            items[i+2]="📂 Cargar ranura "+i+(ex?"":" (vacía)");
        }
        new AlertDialog.Builder(this).setTitle("🗂 Tus mundos (3 ranuras)").setItems(items,(d,w)->{
            if(w<3){slot=w+1;saveWorld();toast("Guardado en ranura "+slot);}
            else{slot=w-2;if(loadWorld())toast("Cargada ranura "+slot);else toast("Ranura "+slot+" vacía");}
        }).setNegativeButton("Cancelar",null).show();
    }

    // ---------- Mundo ----------
    int idx(int x,int y){return y*W+x;}
    boolean in(int x,int y){return x>=0&&y>=0&&x<W&&y<H;}
    byte at(int x,int y){return in(x,y)?tiles[idx(x,y)]:DEEP;}
    boolean land(int x,int y){byte t=at(x,y);return t==SAND||t==GRASS||t==FOREST||t==FIELD||t==HOUSE||t==BURNT||t==DESERT||t==ICE||t==CASTLE;}
    boolean waterTile(int x,int y){byte t=at(x,y);return t==WATER||t==DEEP;}
    boolean walkable(int x,int y){byte t=at(x,y);return land(x,y)&&fire[idx(x,y)]==0;}

    void newWorld(){
        ents.clear(); tick=0; Arrays.fill(fire,(byte)0); Arrays.fill(owner,(byte)0);
        weather=0; weatherTimer=400; births=0; deaths=0; disasters=0; warsStarted=0; maxPop=0;
        for(int i=0;i<4;i++)Arrays.fill(wars[i],false);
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
            float moist=n[(x+97)%W][(y+53)%H]/1.87f;
            boolean polar=y<14||y>H-15;
            byte t;
            if(e<0.34)t=polar&&rnd.nextFloat()<0.55?ICE:DEEP;
            else if(e<0.42)t=polar&&rnd.nextFloat()<0.4?ICE:WATER;
            else if(e<0.46)t=SAND;
            else if(polar)t=rnd.nextFloat()<0.7?SNOW:ICE;
            else if(moist<0.38&&e<0.72)t=rnd.nextFloat()<0.85?DESERT:SAND;
            else if(e<0.62)t=rnd.nextFloat()<0.35?FOREST:GRASS;
            else if(e<0.72)t=rnd.nextFloat()<0.6?FOREST:GRASS;
            else if(e<0.82)t=MOUNT;
            else t=rnd.nextFloat()<0.08?VOLCANO:SNOW;
            tiles[idx(x,y)]=t;
        }
        // Un volcán garantizado en tierra alta si no salió ninguno
        boolean hasVolc=false; for(byte t:tiles)if(t==VOLCANO)hasVolc=true;
        if(!hasVolc)for(int tries=0;tries<500;tries++){int x=rnd.nextInt(W),y=rnd.nextInt(H);
            if(at(x,y)==MOUNT){tiles[idx(x,y)]=VOLCANO;break;}}
        // Vida inicial
        for(int i=0;i<24;i++)spawn(0);
        for(int i=0;i<30;i++)spawn(1);
        for(int i=0;i<5;i++)spawn(2);
        for(int i=0;i<14;i++)spawn(3);
        for(int i=0;i<12;i++)spawn(4);
        for(int i=0;i<16;i++)spawn(5);
        for(int i=0;i<3;i++)spawn(6);
        for(int i=0;i<14;i++)spawn(7);
        for(int i=0;i<4;i++)spawn(8);
        world.resetView();
    }
    void spawn(int type){
        for(int tries=0;tries<300;tries++){
            int x=rnd.nextInt(W),y=rnd.nextInt(H);
            boolean ok=type==8?waterTile(x,y):walkable(x,y);
            if(ok){ents.add(new Ent(type,x,y,rnd.nextInt(4)));return;}
        }
    }
    void spawnAt(int type,int x,int y){
        if(ents.size()>=900){toast("Límite de seres alcanzado (900) para que no se trabe");return;}
        if(!in(x,y))return;
        boolean ok=type==8?waterTile(x,y):walkable(x,y);
        if(ok){ents.add(new Ent(type,x,y,rnd.nextInt(4)));beep(660);}
        else toast(type==8?"El barco va en el agua":"Ahí no puede vivir ese ser");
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
            case 17: paint(cx,cy,DESERT); return;
            case 18: paint(cx,cy,ICE); return;
            case 19: spawnAt(3,cx,cy); return;
            case 20: spawnAt(4,cx,cy); return;
            case 21: spawnAt(5,cx,cy); return;
            case 22: spawnAt(6,cx,cy); return;
            case 23: spawnAt(7,cx,cy); return;
            case 24: spawnAt(8,cx,cy); return;
            case 25: paint(cx,cy,VOLCANO); beep(220); return;
            case 26: earthquake(cx,cy); return;
            case 27: infect(cx,cy); return;
            case 28: cycleWeather(); return;
            case 29: startWar(cx,cy); return;
            case 30: makePeace(); return;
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
            tiles[idx(x,y)]=t; owner[idx(x,y)]=0; if(t==WATER||t==DEEP||t==ICE)fire[idx(x,y)]=0;
        }
    }
    void lightning(int cx,int cy){
        disasters++; world.flash(cx,cy); beep(1200);
        for(int x=cx-3;x<=cx+3;x++)for(int y=cy-3;y<=cy+3;y++){
            if(!in(x,y))continue;
            if(at(x,y)==FOREST||at(x,y)==GRASS||at(x,y)==FIELD||at(x,y)==HOUSE)fire[idx(x,y)]=80;
        }
        for(Ent e:ents)if(dist2((int)e.x,(int)e.y,cx,cy)<=16)e.hp-=70;
    }
    void meteor(int cx,int cy){
        disasters++; world.flash(cx,cy); beep(140);
        int r=Math.max(8,brush*2);
        for(int x=cx-r;x<=cx+r;x++)for(int y=cy-r;y<=cy+r;y++){
            if(!in(x,y))continue; int d=dist2(x,y,cx,cy);
            if(d<=r*r/4){tiles[idx(x,y)]=LAVA;fire[idx(x,y)]=0;}
            else if(d<=r*r){tiles[idx(x,y)]=BURNT;fire[idx(x,y)]=50;}
        }
        for(Ent e:ents)if(dist2((int)e.x,(int)e.y,cx,cy)<=r*r)e.hp-=120;
    }

    void earthquake(int cx,int cy){
        disasters++; quakeUntil=System.currentTimeMillis()+900; world.flash(cx,cy); beep(160);
        int r=Math.max(14,brush*3);
        for(int i=0;i<260;i++){
            int x=cx+rnd.nextInt(r*2+1)-r, y=cy+rnd.nextInt(r*2+1)-r;
            if(!in(x,y))continue;
            byte t=at(x,y);
            if(t==HOUSE||t==CASTLE){if(rnd.nextFloat()<0.5f){tiles[idx(x,y)]=BURNT;owner[idx(x,y)]=0;}}
            else if(t==GRASS||t==FOREST||t==FIELD){if(rnd.nextFloat()<0.12f)tiles[idx(x,y)]=MOUNT;}
            else if(t==SAND&&rnd.nextFloat()<0.1f)tiles[idx(x,y)]=WATER;
        }
        for(Ent e:ents)if(dist2((int)e.x,(int)e.y,cx,cy)<=r*r)e.hp-=18;
        toast("🌎 ¡Terremoto!");
    }
    void infect(int cx,int cy){
        int n=0;
        for(Ent e:ents)if(e.type!=8&&dist2((int)e.x,(int)e.y,cx,cy)<=brush*brush*4){e.sick=600;n++;}
        beep(330); toast(n>0?"🦠 Enfermedad soltada ("+n+" contagiados)":"🦠 Nadie cerca para contagiar");
    }
    void cycleWeather(){
        weather=(weather+1)%3; weatherTimer=500; beep(weather==1?520:weather==2?740:880);
        toast(weatherName());
    }
    void startWar(int cx,int cy){
        Ent near=null; int bd=Integer.MAX_VALUE;
        for(Ent e:ents)if(e.type==0){int d=dist2((int)e.x,(int)e.y,cx,cy);if(d<bd){bd=d;near=e;}}
        if(near==null){toast("⚔ No hay humanos para la guerra");return;}
        int a=near.tribe, b=-1, best=-1;
        for(int tr=0;tr<4;tr++)if(tr!=a&&!wars[a][tr]&&tribePop(tr)>best){best=tribePop(tr);b=tr;}
        if(b<0||best==0){toast("⚔ No hay otro reino con gente");return;}
        wars[a][b]=wars[b][a]=true; warsStarted++; beep(196);
        toast("⚔ "+KINGDOMS[a]+" declara la guerra a "+KINGDOMS[b]);
    }
    void makePeace(){
        boolean any=false;
        for(int i=0;i<4;i++)for(int j=0;j<4;j++){if(wars[i][j])any=true;wars[i][j]=false;}
        beep(880); toast(any?"🕊 Paz firmada entre todos los reinos":"🕊 Ya había paz");
    }
    void erupt(int cx,int cy){
        disasters++; world.flash(cx,cy); beep(180);
        int r=6+rnd.nextInt(7);
        for(int x=cx-r;x<=cx+r;x++)for(int y=cy-r;y<=cy+r;y++){
            if(!in(x,y))continue; int d=dist2(x,y,cx,cy);
            if(d<=r*r/3&&at(x,y)!=VOLCANO)tiles[idx(x,y)]=LAVA;
            else if(d<=r*r&&(at(x,y)==FOREST||at(x,y)==GRASS||at(x,y)==FIELD||at(x,y)==HOUSE))fire[idx(x,y)]=70;
        }
        for(Ent e:ents)if(dist2((int)e.x,(int)e.y,cx,cy)<=r*r)e.hp-=45;
    }

    // ---------- Simulación ----------
    final Runnable loop=new Runnable(){public void run(){
        if(!paused)for(int i=0;i<speed;i++)simulate();
        world.invalidate(); updateStats();
        handler.postDelayed(this,90);
    }};
    void updateStats(){
        int hum=0,anim=0,boats=0,casas=0,sick=0; boolean war=false;
        for(Ent e:ents){if(e.type==0)hum++;else if(e.type==8)boats++;else anim++;if(e.sick>0)sick++;}
        for(byte t:tiles)if(t==HOUSE||t==CASTLE)casas++;
        for(int i=0;i<4;i++)for(int j=0;j<4;j++)if(wars[i][j])war=true;
        if(hum>maxPop)maxPop=hum;
        stats.setText("📅 Día "+(tick/20+1)+"  "+weatherName()+"  🧑 "+hum+"  🐾 "+anim+"  ⛵ "+boats+"  🏠 "+casas
            +(sick>0?"  🦠 "+sick:"")+(war?"  ⚔ ¡Guerra!":""));
    }
    void simulate(){
        tick++;
        // Clima: cambia solo cada cierto tiempo
        if(--weatherTimer<=0){
            weather=rnd.nextFloat()<0.55f?0:(rnd.nextBoolean()?1:2);
            weatherTimer=350+rnd.nextInt(500);
        }
        // Fuego, lava, clima, crecimiento (muestreo para rendimiento en gama baja)
        for(int i=0;i<2600;i++){
            int x=rnd.nextInt(W),y=rnd.nextInt(H),id=idx(x,y);
            if(weather==1&&fire[id]>0&&rnd.nextFloat()<0.3f)fire[id]=0;
            if(weather==1&&tiles[id]==BURNT&&rnd.nextFloat()<0.05f)tiles[id]=GRASS;
            if(weather==1&&tiles[id]==DESERT&&rnd.nextFloat()<0.002f)tiles[id]=GRASS;
            if(weather==2&&(tiles[id]==WATER)&&rnd.nextFloat()<0.01f)tiles[id]=ICE;
            if(weather==2&&tiles[id]==GRASS&&rnd.nextFloat()<0.004f)tiles[id]=SNOW;
            if(weather==0&&tiles[id]==ICE&&(y>20&&y<H-21)&&rnd.nextFloat()<0.004f)tiles[id]=WATER;
            if(weather==0&&tiles[id]==SNOW&&(y>20&&y<H-21)&&rnd.nextFloat()<0.003f)tiles[id]=GRASS;
            if(fire[id]>0){
                fire[id]--;
                if(fire[id]==0&&(tiles[id]==FOREST||tiles[id]==FIELD||tiles[id]==HOUSE||tiles[id]==CASTLE||tiles[id]==GRASS)){tiles[id]=BURNT;owner[id]=0;}
                int nx=x+rnd.nextInt(3)-1,ny=y+rnd.nextInt(3)-1;
                if(in(nx,ny)&&(at(nx,ny)==FOREST||at(nx,ny)==FIELD||at(nx,ny)==HOUSE)&&rnd.nextFloat()<(weather==1?0.05f:0.25f))fire[idx(nx,ny)]=60;
                if(at(x,y)==WATER||at(x,y)==ICE)fire[id]=0;
            }else if(tiles[id]==LAVA){
                int nx=x+rnd.nextInt(3)-1,ny=y+rnd.nextInt(3)-1;
                if(in(nx,ny)){
                    if(at(nx,ny)==WATER||at(nx,ny)==DEEP||at(nx,ny)==ICE)tiles[id]=MOUNT;
                    else if(at(nx,ny)==FOREST||at(nx,ny)==GRASS||at(nx,ny)==FIELD)fire[idx(nx,ny)]=60;
                    else if(at(nx,ny)==SAND&&rnd.nextFloat()<0.02f)tiles[idx(nx,ny)]=LAVA;
                }
            }else if(tiles[id]==VOLCANO){
                if(rnd.nextFloat()<0.00035f)erupt(x,y);
            }else if(tiles[id]==BURNT&&rnd.nextFloat()<0.01f)tiles[id]=GRASS;
            else if(tiles[id]==GRASS&&rnd.nextFloat()<0.004f){
                int nx=x+rnd.nextInt(3)-1,ny=y+rnd.nextInt(3)-1;
                if(in(nx,ny)&&at(nx,ny)==FOREST)tiles[id]=FOREST;
            }else if(tiles[id]==FIELD&&rnd.nextFloat()<0.002f){tiles[id]=GRASS;owner[id]=0;}
            else if(tiles[id]==DESERT&&rnd.nextFloat()<0.001f){
                int nx=x+rnd.nextInt(3)-1,ny=y+rnd.nextInt(3)-1;
                if(in(nx,ny)&&(at(nx,ny)==WATER||at(nx,ny)==FIELD))tiles[id]=GRASS;
            }
        }
        // Seres: 0 humano 1 oveja 2 lobo 3 vaca 4 cerdo 5 gallina 6 oso 7 ciervo 8 barco
        ArrayList<Ent> born=new ArrayList<>();
        Iterator<Ent> it=ents.iterator();
        while(it.hasNext()){
            Ent e=it.next(); e.age+=0.05f;
            if(e.type!=8)e.hunger+=(e.type==0?0.35f:0.25f);
            int ex=(int)e.x,ey=(int)e.y;
            if(e.type==8){
                if(!in(ex,ey)||!waterTile(ex,ey)){it.remove();deaths++;continue;}
            }else if(!in(ex,ey)||at(ex,ey)==DEEP||at(ex,ey)==WATER||at(ex,ey)==LAVA)e.hp-=4;
            if(in(ex,ey)&&fire[idx(ex,ey)]>0)e.hp-=6;
            if(e.hunger>100)e.hp-=1.2f;
            float life=e.type==0?90:e.type==1||e.type==5?40:e.type==8?100000:55;
            if(e.age>life)e.hp-=1.5f;
            // Enfermedad: daña, contagia cerca y se cura con el tiempo
            if(e.sick>0){
                e.sick--; e.hp-=0.25f;
                if(rnd.nextFloat()<0.02f)for(Ent o:ents)
                    if(o!=e&&o.type!=8&&o.sick==0&&dist2((int)o.x,(int)o.y,ex,ey)<=9&&rnd.nextFloat()<0.3f)o.sick=500;
            }
            if(e.hp<=0){it.remove();deaths++;continue;}

            boolean moved=false;
            if(e.type==0){
                // Guerra: buscar enemigo de un reino en guerra (muestreo para rendimiento)
                boolean atWar=false; for(int o=0;o<4;o++)if(wars[e.tribe][o])atWar=true;
                if(atWar&&rnd.nextFloat()<0.25f){
                    Ent foe=null; int bd=32*32;
                    for(Ent o:ents)if(o.type==0&&wars[e.tribe][o.tribe]){
                        int d=dist2((int)o.x,(int)o.y,ex,ey); if(d<bd){bd=d;foe=o;}}
                    if(foe!=null){
                        moveToward(e,foe.x,foe.y,0.7f); moved=true;
                        if(bd<=4)foe.hp-=9;
                    }
                }
                if(!moved){
                    if(at(ex,ey)==FIELD&&e.hunger>25){e.hunger=0;tiles[idx(ex,ey)]=GRASS;owner[idx(ex,ey)]=0;}
                    else if(at(ex,ey)==FOREST&&e.hunger>60&&rnd.nextFloat()<0.3f)e.hunger-=40;
                    else if(e.hunger>70&&rnd.nextFloat()<0.05f){
                        Ent food=nearestOf(e,new int[]{5,4,1},7);
                        if(food!=null){food.hp-=60;e.hunger=Math.max(0,e.hunger-55);}
                    }
                    if(rnd.nextFloat()<0.0016f&&at(ex,ey)==GRASS&&nearTile(ex,ey,HOUSE,10)<14){tiles[idx(ex,ey)]=HOUSE;owner[idx(ex,ey)]=(byte)(e.tribe+1);}
                    else if(rnd.nextFloat()<0.00035f&&at(ex,ey)==GRASS&&tribeHouses(e.tribe)>=8&&nearTile(ex,ey,CASTLE,14)==0){tiles[idx(ex,ey)]=CASTLE;owner[idx(ex,ey)]=(byte)(e.tribe+1);}
                    else if(rnd.nextFloat()<0.0012f&&(at(ex,ey)==GRASS||at(ex,ey)==DESERT)){tiles[idx(ex,ey)]=FIELD;owner[idx(ex,ey)]=(byte)(e.tribe+1);}
                    else if(rnd.nextFloat()<0.0004f&&nearWater(ex,ey)&&ents.size()<900){
                        int[] wp=waterNear(ex,ey); if(wp!=null){Ent b=new Ent(8,wp[0],wp[1],e.tribe);born.add(b);}
                    }
                    if(e.age>16&&e.hunger<45&&e.sick==0&&rnd.nextFloat()<0.0016f&&ents.size()+born.size()<900&&nearEnt(e,0,5)>1)
                        born.add(new Ent(0,e.x,e.y,e.tribe));
                }
            }else if(e.type==1||e.type==3||e.type==4||e.type==5||e.type==7){
                // Herbívoros y granja
                if((at(ex,ey)==GRASS||at(ex,ey)==FIELD||at(ex,ey)==FOREST)&&e.hunger>30){
                    e.hunger=0; if(at(ex,ey)==FIELD){tiles[idx(ex,ey)]=GRASS;owner[idx(ex,ey)]=0;}}
                // Huir de lobos y osos
                Ent danger=nearestOf(e,new int[]{2,6},10);
                if(danger!=null){moveToward(e,e.x*2-danger.x,e.y*2-danger.y,e.type==7?0.8f:0.55f);moved=true;}
                float repro=e.type==5?0.0035f:0.0018f;
                if(e.age>8&&e.hunger<40&&e.sick==0&&rnd.nextFloat()<repro&&ents.size()+born.size()<900&&nearEnt(e,e.type,6)>1)
                    born.add(new Ent(e.type,e.x,e.y,0));
            }else if(e.type==2||e.type==6){
                // Depredadores: lobo caza ovejas/ciervos/gallinas; oso también humanos
                Ent prey=nearestOf(e,e.type==6?new int[]{1,7,0,4}:new int[]{1,7,5},26);
                if(prey!=null){
                    moveToward(e,prey.x,prey.y,e.type==6?0.65f:0.85f); moved=true;
                    if(dist2(ex,ey,(int)prey.x,(int)prey.y)<=2){prey.hp-=e.type==6?45:35;e.hunger=Math.max(0,e.hunger-45);}
                }else if(e.age>10&&e.hunger<40&&e.sick==0&&rnd.nextFloat()<0.0012f&&ents.size()+born.size()<900&&nearEnt(e,e.type,7)>1)
                    born.add(new Ent(e.type,e.x,e.y,0));
            }else if(e.type==8){
                // Barco: navega, pesca y a veces cambia de rumbo
                if(rnd.nextFloat()<0.03f)e.dir=rnd.nextInt(4);
                float sp=0.5f;
                float nx=e.x+(e.dir==0?sp:e.dir==1?-sp:0), ny=e.y+(e.dir==2?sp:e.dir==3?-sp:0);
                if(in((int)nx,(int)ny)&&waterTile((int)nx,(int)ny)){e.x=nx;e.y=ny;}
                else e.dir=rnd.nextInt(4);
                moved=true;
            }
            if(!moved){
                if(rnd.nextFloat()<0.08f)e.dir=rnd.nextInt(4);
                float sp=e.type==2?0.55f:e.type==7?0.6f:e.type==5?0.35f:0.42f;
                float nx=e.x+(e.dir==0?sp:e.dir==1?-sp:0), ny=e.y+(e.dir==2?sp:e.dir==3?-sp:0);
                if(in((int)nx,(int)ny)&&walkable((int)nx,(int)ny)){e.x=nx;e.y=ny;}
                else e.dir=rnd.nextInt(4);
            }
        }
        births+=born.size();
        ents.addAll(born);
    }
    boolean nearWater(int x,int y){return waterNear(x,y)!=null;}
    int[] waterNear(int x,int y){
        for(int i=x-2;i<=x+2;i++)for(int j=y-2;j<=y+2;j++)if(in(i,j)&&waterTile(i,j))return new int[]{i,j};
        return null;
    }
    Ent nearestOf(Ent e,int[] types,int r){
        Ent best=null; int bd=r*r;
        for(Ent o:ents){boolean ok=false;for(int t:types)if(o.type==t)ok=true;if(!ok)continue;
            int d=dist2((int)o.x,(int)o.y,(int)e.x,(int)e.y);if(d<bd){bd=d;best=o;}}
        return best;
    }
    int nearTile(int x,int y,byte t,int r){int c=0;for(int i=x-r;i<=x+r;i++)for(int j=y-r;j<=y+r;j++)if(in(i,j)&&at(i,j)==t)c++;return c;}
    int nearEnt(Ent e,int type,int r){int c=0;for(Ent o:ents)if(o.type==type&&dist2((int)o.x,(int)o.y,(int)e.x,(int)e.y)<=r*r)c++;return c;}
    Ent nearest(Ent e,int type,int r){Ent best=null;int bd=r*r;for(Ent o:ents){if(o.type!=type)continue;int d=dist2((int)o.x,(int)o.y,(int)e.x,(int)e.y);if(d<bd){bd=d;best=o;}}return best;}
    void moveToward(Ent e,float tx,float ty,float sp){
        float dx=tx-e.x,dy=ty-e.y;float m=(float)Math.sqrt(dx*dx+dy*dy);if(m<0.1f)return;
        float nx=e.x+dx/m*sp,ny=e.y+dy/m*sp;
        if(in((int)nx,(int)ny)&&walkable((int)nx,(int)ny)){e.x=nx;e.y=ny;}
    }

    // ---------- Guardar / cargar (3 ranuras, compatible con v1.0.0) ----------
    File saveFile(){return new File(getFilesDir(),"mundo-vivo.save");}
    File slotFile(){return new File(getFilesDir(),"mundo-vivo-"+slot+".save");}
    void saveWorld(){
        try(DataOutputStream o=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(slotFile())))){
            o.writeInt(2); o.writeLong(tick); o.write(tiles); o.write(fire); o.write(owner);
            o.writeInt(weather); o.writeInt(weatherTimer);
            o.writeLong(births); o.writeLong(deaths); o.writeLong(disasters); o.writeLong(warsStarted); o.writeInt(maxPop);
            for(int i=0;i<4;i++)for(int j=0;j<4;j++)o.writeBoolean(wars[i][j]);
            o.writeInt(ents.size());
            for(Ent e:ents){o.writeInt(e.type);o.writeFloat(e.x);o.writeFloat(e.y);o.writeFloat(e.hp);
                o.writeFloat(e.age);o.writeFloat(e.hunger);o.writeInt(e.tribe);o.writeInt(e.sick);}
        }catch(Exception ignored){}
    }
    boolean loadWorld(){
        File f=slotFile();
        if(!f.exists()&&slot==1)f=saveFile(); // mundo de v1.0.0
        if(!f.exists())return false;
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(f)))){
            int ver=in.readInt(); if(ver!=1&&ver!=2)return false;
            tick=in.readLong(); in.readFully(tiles); in.readFully(fire);
            if(ver==2){
                in.readFully(owner); weather=in.readInt(); weatherTimer=in.readInt();
                births=in.readLong(); deaths=in.readLong(); disasters=in.readLong(); warsStarted=in.readLong(); maxPop=in.readInt();
                for(int i=0;i<4;i++)for(int j=0;j<4;j++)wars[i][j]=in.readBoolean();
            }else{
                Arrays.fill(owner,(byte)0); weather=0; weatherTimer=400;
                births=deaths=disasters=warsStarted=0; maxPop=0;
                for(int i=0;i<4;i++)Arrays.fill(wars[i],false);
            }
            int n=in.readInt(); ents.clear();
            for(int i=0;i<n;i++){Ent e=new Ent(in.readInt(),in.readFloat(),in.readFloat(),0);
                e.hp=in.readFloat();e.age=in.readFloat();e.hunger=in.readFloat();e.tribe=in.readInt();
                if(ver==2)e.sick=in.readInt();
                ents.add(e);}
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
            float shakeX=0,shakeY=0;
            if(System.currentTimeMillis()<quakeUntil){shakeX=(float)(Math.random()*14-7);shakeY=(float)(Math.random()*14-7);}
            c.save(); c.translate(offX+shakeX,offY+shakeY); c.scale(scale,scale);
            c.drawBitmap(bmp,0,0,paint);
            float s=Math.max(1.4f,2.2f/Math.max(1f,scale/fit()));
            int[] entColors={0,0xFFFFFFFF,0xFF424242,0xFF8D6E63,0xFFF8BBD0,0xFFFFF59D,0xFF5D4037,0xFFBCAAA4,0xFF6D4C41};
            for(Ent e:ents){
                float es=e.type==5?s*0.65f:e.type==3||e.type==6||e.type==8?s*1.35f:s;
                entPaint.setColor(e.type==0?TRIBE_COLORS[e.tribe&3]:entColors[Math.min(8,e.type)]);
                c.drawRect(e.x-es/2,e.y-es/2,e.x+es/2,e.y+es/2,entPaint);
                entPaint.setColor(e.type==8?0xFFFFFFFF:0xFF263238);
                c.drawRect(e.x-es/4,e.y-es/2,e.x+es/4,e.y-es/6,entPaint);
                if(e.sick>0){entPaint.setColor(0xFF76FF03);c.drawCircle(e.x+es/2,e.y-es/2,Math.max(0.5f,es/4),entPaint);}
            }
            // Etiquetas de reinos sobre su centro de casas
            if(scale/fit()>1.6f){
                entPaint.setTextSize(5f); entPaint.setTypeface(Typeface.DEFAULT_BOLD); entPaint.setTextAlign(Paint.Align.CENTER);
                for(int tr=0;tr<4;tr++){
                    long sx=0,sy=0; int cnt=0;
                    for(int i=0;i<tiles.length;i++)if((tiles[i]==HOUSE||tiles[i]==CASTLE)&&owner[i]==tr+1){sx+=i%W;sy+=i/W;cnt++;}
                    if(cnt>=2){
                        float lx=sx/(float)cnt, ly=sy/(float)cnt-4;
                        entPaint.setColor(0xAA000000); c.drawText(KINGDOMS[tr],lx+0.3f,ly+0.3f,entPaint);
                        entPaint.setColor(TRIBE_COLORS[tr]); c.drawText(KINGDOMS[tr],lx,ly,entPaint);
                    }
                }
                entPaint.setTextAlign(Paint.Align.LEFT);
            }
            if(System.currentTimeMillis()<flashUntil&&flashX>=0){
                entPaint.setColor(0xAAFFF59D);
                c.drawCircle(flashX,flashY,10,entPaint);
            }
            c.restore();
            // Clima visual
            if(weather!=0){
                entPaint.setColor(weather==1?0xAA90CAF9:0xCCFFFFFF);
                entPaint.setStrokeWidth(weather==1?2f:1f);
                java.util.Random wr=new java.util.Random(tick*31);
                for(int i=0;i<110;i++){
                    float px=wr.nextFloat()*getWidth(), py=wr.nextFloat()*getHeight();
                    if(weather==1)c.drawLine(px,py,px-4,py+12,entPaint);
                    else c.drawCircle(px,py,2.4f,entPaint);
                }
            }
            // Minimapa arriba a la derecha con rectángulo de vista
            float mm=Math.min(getWidth(),getHeight())*0.26f;
            float mx=getWidth()-mm-10, my=10;
            entPaint.setStyle(Paint.Style.FILL); entPaint.setColor(0xCC07201D);
            c.drawRect(mx-3,my-3,mx+mm+3,my+mm+3,entPaint);
            c.drawBitmap(bmp,null,new RectF(mx,my,mx+mm,my+mm),paint);
            entPaint.setStyle(Paint.Style.STROKE); entPaint.setColor(0xFFFFC53D); entPaint.setStrokeWidth(2f);
            float vx=mx+(-offX/scale)/W*mm, vy=my+(-offY/scale)/H*mm;
            float vw=(getWidth()/scale)/W*mm, vh=(getHeight()/scale)/H*mm;
            c.drawRect(Math.max(mx,vx),Math.max(my,vy),Math.min(mx+mm,vx+vw),Math.min(my+mm,vy+vh),entPaint);
            entPaint.setStyle(Paint.Style.FILL);
        }
        boolean minimapTap(float x,float y){
            float mm=Math.min(getWidth(),getHeight())*0.26f;
            float mx=getWidth()-mm-10, my=10;
            if(x<mx||x>mx+mm||y<my||y>my+mm)return false;
            float wx=(x-mx)/mm*W, wy=(y-my)/mm*H;
            offX=getWidth()/2f-wx*scale; offY=getHeight()/2f-wy*scale; clamp(); invalidate();
            return true;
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
                    if(tool==0&&minimapTap(x,y))return true;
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
