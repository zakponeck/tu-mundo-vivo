package com.zakponeck.tumundovivo;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.*;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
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
    static final byte DEEP=0, WATER=1, SAND=2, GRASS=3, FOREST=4, MOUNT=5, SNOW=6, LAVA=7, BURNT=8, HOUSE=9, FIELD=10, DESERT=11, ICE=12, VOLCANO=13, CASTLE=14, PATH=15;
    static final int[] COLORS = {0xFF0B4F7A,0xFF1B7F9E,0xFFE8D29A,0xFF4CAF50,0xFF1E7A34,0xFF8D8D93,0xFFF4F7F7,0xFFFF5722,0xFF3A2E28,0xFFB5651D,0xFFD9B23C,0xFFF2C14E,0xFFBFEFFF,0xFF5D4037,0xFF7E57C2,0xFFC2A878};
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
    long lastSfx=0, nextAmbient=0;
    ArrayList<Ent> ents = new ArrayList<>();
    Random rnd = new Random();
    long tick = 0;
    WorldView world;
    TextView stats, toolLabel;
    Button pauseBtn, speedBtn, brushBtn;
    ArrayList<Button> toolBtns = new ArrayList<>();
    ArrayList<Button> catBtns = new ArrayList<>();
    int category=0;
    static final String[] CATEGORIES={"🌍 Mundo","🧑 Seres","🏰 Construir","🔥 Poderes","👑 Reinos"};
    static final int[][] CATEGORY_TOOLS={{0,1,2,3,4,5,6,17,18},{11,12,13,19,20,21,22,23,24},{14,15,16},{7,8,9,10,25,26,27,28},{29,30}};
    float[] tribeCx={128,128,128,128}, tribeCy={128,128,128,128};
    int[] tribeHousesCache=new int[4];
    Handler handler = new Handler(Looper.getMainLooper());

    static class Ent {
        int type; //0 humano 1 oveja 2 lobo 3 vaca 4 cerdo 5 gallina 6 oso 7 ciervo 8 barco
        float x,y,hp=100,age=0,hunger=0; int dir=0, tribe=0, sick=0;
        // Inteligencia propia: rol, objetivo recordado, estado y energía.
        float tx=-1,ty=-1,energy=100; int role=0,state=0,think=0;
        Ent(int t,float x,float y,int tribe){type=t;this.x=x;this.y=y;this.tribe=tribe;dir=(int)(Math.random()*4);
            role=t==0?(int)(Math.random()*5):0;think=(int)(Math.random()*30);}
    }

    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF10251F);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setPadding(dp(14),dp(9),dp(10),dp(9));
        android.graphics.drawable.GradientDrawable topBg=new android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
            new int[]{0xFF173B2E,0xFF3E2A18});
        topBg.setCornerRadius(dp(18)); topBg.setStroke(dp(1),0xFF8A6D3B); top.setBackground(topBg);
        LinearLayout.LayoutParams topLp=new LinearLayout.LayoutParams(-1,-2);
        topLp.setMargins(dp(8),dp(8),dp(8),dp(4)); top.setLayoutParams(topLp);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText("🏰 Tu Mundo Vivo medieval v1.3");
        title.setTextColor(Color.WHITE); title.setTextSize(19); title.setTypeface(Typeface.DEFAULT_BOLD);
        top.addView(title, new LinearLayout.LayoutParams(0,-2,1));
        Button info = smallBtn("ⓘ"); info.setOnClickListener(v->showInfo()); top.addView(info);
        root.addView(top);

        stats = new TextView(this);
        stats.setTextColor(0xFFBFE8D8); stats.setTextSize(13); stats.setPadding(dp(12),0,dp(12),dp(6));
        root.addView(stats);

        world = new WorldView(this);
        root.addView(world, new LinearLayout.LayoutParams(-1,0,1));

        // Dock moderno propio por categorías (inspiración de simuladores, arte/código originales)
        LinearLayout dock=new LinearLayout(this);
        dock.setOrientation(LinearLayout.VERTICAL);
        dock.setPadding(dp(6),dp(6),dp(6),dp(4));
        android.graphics.drawable.GradientDrawable dockBg=new android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0xFF173B2E,0xFF0B211B});
        dockBg.setCornerRadius(dp(22)); dockBg.setStroke(dp(1),0xFF8A6D3B); dock.setBackground(dockBg);
        LinearLayout.LayoutParams dockLp=new LinearLayout.LayoutParams(-1,-2);
        dockLp.setMargins(dp(6),dp(4),dp(6),dp(6)); dock.setLayoutParams(dockLp);

        toolLabel = new TextView(this);
        toolLabel.setTextColor(0xFFFFD166); toolLabel.setTextSize(13); toolLabel.setTypeface(Typeface.DEFAULT_BOLD);
        toolLabel.setPadding(dp(10),dp(2),dp(10),dp(4)); toolLabel.setSingleLine(true);
        toolLabel.setEllipsize(android.text.TextUtils.TruncateAt.END);
        dock.addView(toolLabel);

        HorizontalScrollView catScroll=new HorizontalScrollView(this);
        catScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout catBar=new LinearLayout(this); catBar.setOrientation(LinearLayout.HORIZONTAL);
        catBar.setPadding(dp(2),dp(2),dp(2),dp(2));
        for(int i=0;i<CATEGORIES.length;i++){
            final int idx=i; Button btn=bigChip(CATEGORIES[i]); btn.setTextSize(13);
            btn.setOnClickListener(v->{category=idx;sfx("click");refreshTools();});
            catBtns.add(btn);catBar.addView(btn);
        }
        catScroll.addView(catBar);dock.addView(catScroll);

        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout bar = new LinearLayout(this); bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setPadding(dp(2),dp(3),dp(2),dp(3));
        for(int i=0;i<TOOLS.length;i++){
            final int idx=i;
            Button btn = bigChip(TOOLS[i]);
            btn.setOnClickListener(v->{tool=idx;refreshTools();sfx("click");});
            toolBtns.add(btn); bar.addView(btn);
        }
        hsv.addView(bar); dock.addView(hsv);

        HorizontalScrollView cScroll = new HorizontalScrollView(this);
        cScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.HORIZONTAL); controls.setPadding(dp(2),dp(2),dp(2),dp(8));
        pauseBtn = chip("⏸ Pausa"); pauseBtn.setOnClickListener(v->{paused=!paused;pauseBtn.setText(paused?"▶ Seguir":"⏸ Pausa");sfx(paused?"pausa":"seguir");});
        speedBtn = chip("⏩ x1"); speedBtn.setOnClickListener(v->{speed=speed>=4?1:speed*2;speedBtn.setText("⏩ x"+speed);sfx("velocidad");});
        brushBtn = chip("🖌 Pincel 6"); brushBtn.setOnClickListener(v->{brush=brush>=18?2:brush+4;brushBtn.setText("🖌 Pincel "+brush);sfx("pincel");});
        Button newBtn = chip("🆕 Mundo"); newBtn.setOnClickListener(v->confirmNew());
        Button saveBtn = chip("💾 Guardar"); saveBtn.setOnClickListener(v->{saveWorld();sfx("guardar");toast("Mundo guardado en el teléfono");});
        Button loadBtn = chip("📂 Cargar"); loadBtn.setOnClickListener(v->{if(loadWorld()){sfx("cargar");toast("Mundo cargado");}else{sfx("error");toast("No hay mundo guardado todavía");}});
        Button worldsBtn = chip("🗂 Mundos"); worldsBtn.setOnClickListener(v->showWorlds());
        Button statsBtn = chip("📊 Datos"); statsBtn.setOnClickListener(v->showStats());
        Button soundBtn = chip("🔊 Sonido"); soundBtn.setOnClickListener(v->{soundOn=!soundOn;soundBtn.setText(soundOn?"🔊 Sonido":"🔇 Sonido");if(soundOn)sfx("campana");});
        for(Button btn:new Button[]{pauseBtn,speedBtn,brushBtn,newBtn,saveBtn,loadBtn,worldsBtn,statsBtn,soundBtn}){
            controls.addView(btn);
        }
        cScroll.addView(controls); dock.addView(cScroll);
        root.addView(dock);
        setContentView(root);

        if(!loadWorld()) newWorld();
        refreshTools();
        handler.post(loop);
    }

    int dp(int v){return (int)(v*getResources().getDisplayMetrics().density);}
    Button chip(String s){
        Button b=new Button(this); b.setText(s); b.setTextSize(13); b.setAllCaps(false); b.setSingleLine(true); b.setMinHeight(dp(44));
        b.setTextColor(Color.WHITE); b.setPadding(dp(10),dp(6),dp(10),dp(6));
        GradientDrawableUnused(b,0xFF1D4A38);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2); lp.setMargins(dp(3),0,dp(3),0); b.setLayoutParams(lp);
        return b;
    }
    Button smallBtn(String s){Button b=chip(s);return b;}
    // Botón grande estilo dock de simulador: icono arriba, nombre abajo (arte propio).
    Button bigChip(String s){
        int sp=s.indexOf(' ');
        String label=sp>0?s.substring(0,sp)+"\n"+s.substring(sp+1):s;
        Button b=new Button(this); b.setText(label); b.setTextSize(12); b.setAllCaps(false);
        b.setSingleLine(false); b.setMaxLines(2); b.setGravity(Gravity.CENTER);
        b.setMinWidth(dp(74)); b.setMinHeight(dp(62)); b.setTextColor(Color.WHITE);
        b.setPadding(dp(4),dp(4),dp(4),dp(4)); b.setLineSpacing(0,0.95f);
        GradientDrawableUnused(b,0xFF1D4A38);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(78),dp(64)); lp.setMargins(dp(3),0,dp(3),0); b.setLayoutParams(lp);
        return b;
    }
    void GradientDrawableUnused(Button b,int color){
        android.graphics.drawable.GradientDrawable g=new android.graphics.drawable.GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(16)); g.setStroke(dp(1),0xFF527A63); b.setBackground(g);
    }
    void refreshTools(){
        // Si el poder actual no está en la categoría, elige el primero de esa categoría.
        boolean inCat=false; for(int t:CATEGORY_TOOLS[category])if(t==tool)inCat=true;
        if(!inCat)tool=CATEGORY_TOOLS[category][0];
        toolLabel.setText(CATEGORIES[category]+"  ·  "+TOOLS[tool]+"  ·  toca o arrastra · pellizca para zoom");
        for(int i=0;i<catBtns.size();i++)GradientDrawableUnused(catBtns.get(i),i==category?0xFFB7791F:0xFF243B31);
        java.util.HashSet<Integer> visible=new java.util.HashSet<>();
        for(int t:CATEGORY_TOOLS[category])visible.add(t);
        for(int i=0;i<toolBtns.size();i++){
            toolBtns.get(i).setVisibility(visible.contains(i)?View.VISIBLE:View.GONE);
            GradientDrawableUnused(toolBtns.get(i), i==tool?0xFFB7791F:0xFF1D4A38);
        }
    }
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    void showInfo(){
        new AlertDialog.Builder(this).setTitle("🌍 Tu Mundo Vivo v1.3.0 medieval")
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
            +"• En 📊 Datos ves reinos, épocas y estadísticas del mundo.\n"
            +"• Al hacer zoom se ven aldeanos y soldados medievales, animales, casas de madera y castillos con banderas.\n"
            +"• Sonidos propios sintetizados para poderes, desastres, clima y seres; se apagan con 🔊 Sonido.\n"
            +"• Menú moderno por categorías: Mundo, Seres, Construir, Poderes y Reinos.\n"
            +"• NPC con roles (aldeano, granjero, constructor, soldado y explorador): buscan comida, huyen del peligro, se curan en su aldea, construyen según necesidad y en guerra los soldados pelean y los demás se refugian.\n"
            +"• Animales con manada, huida, caza al más débil, búsqueda de pasto/agua y descanso; barcos con ruta propia.\n"
            +"• v1.3: menú con iconos grandes, aldeas con caminos y casas con límite según población (ya no 400 casas pegadas), etiquetas de reino pequeñas, niños/ancianos y herramientas por rol al zoom, sonidos con eco y ambiente, y NPC que rodean agua/fuego, reparan ruinas y vuelven a casa.\n\n"
            +"Sin anuncios, sin cuentas y sin internet.\nCréditos: zakponeck · vargvikernes05@gmail.com")
            .setPositiveButton("¡A crear!",null).show();
    }
    void confirmNew(){
        new AlertDialog.Builder(this).setTitle("🆕 Mundo nuevo")
            .setMessage("Se generará un mundo nuevo y se perderá el actual si no lo guardaste. ¿Seguir?")
            .setPositiveButton("Sí, mundo nuevo",(d,w)->{newWorld();toast("Mundo nuevo creado");})
            .setNegativeButton("Cancelar",null).show();
    }

    // Sonidos 100% sintetizados en la app: sin archivos ni sonidos copiados.
    void sfx(String kind){sfx(kind,0.55f);}
    void sfx(String kind,float volume){
        if(!soundOn)return;
        long now=System.currentTimeMillis();
        if(now-lastSfx<75)return;
        lastSfx=now;
        final float vol=Math.max(0.05f,Math.min(0.9f,volume));
        new Thread(()->{
            try{
                int sr=22050;
                // Cada nota: frecuencia Hz (0=ruido), duración ms, onda 0 seno 1 triángulo 2 ruido grave
                int[][] notes;
                switch(kind){
                    case "click": notes=new int[][]{{740,45,1},{980,55,1}};break;
                    case "pausa": notes=new int[][]{{520,90,1},{390,130,1}};break;
                    case "seguir": notes=new int[][]{{440,80,1},{660,120,1}};break;
                    case "velocidad": notes=new int[][]{{620,55,1},{820,55,1},{1080,90,1}};break;
                    case "pincel": notes=new int[][]{{0,110,2},{900,45,1}};break;
                    case "guardar": notes=new int[][]{{523,90,0},{659,90,0},{784,150,0}};break;
                    case "cargar": notes=new int[][]{{784,80,0},{659,80,0},{523,130,0}};break;
                    case "error": notes=new int[][]{{220,120,1},{185,170,1}};break;
                    case "campana": notes=new int[][]{{880,180,0},{1320,260,0}};break;
                    case "tierra": notes=new int[][]{{0,90,2},{180,70,1}};break;
                    case "agua": notes=new int[][]{{420,90,0},{620,110,0},{520,140,0}};break;
                    case "arena": notes=new int[][]{{0,160,2}};break;
                    case "bosque": notes=new int[][]{{660,70,0},{880,70,0},{990,110,0}};break;
                    case "montana": notes=new int[][]{{196,130,1},{262,160,1}};break;
                    case "nieve": notes=new int[][]{{1180,80,0},{1480,120,0}};break;
                    case "fuego": notes=new int[][]{{0,260,2},{0,180,2}};break;
                    case "lava": notes=new int[][]{{92,220,2},{73,260,2}};break;
                    case "casa": notes=new int[][]{{0,70,2},{330,80,1},{0,70,2},{440,110,1}};break;
                    case "cultivo": notes=new int[][]{{587,80,0},{740,80,0},{880,120,0}};break;
                    case "borrar": notes=new int[][]{{720,70,1},{480,90,1},{260,140,1}};break;
                    case "desierto": notes=new int[][]{{0,220,2},{740,90,0}};break;
                    case "hielo": notes=new int[][]{{1560,90,0},{1240,130,0}};break;
                    case "volcan": notes=new int[][]{{65,320,2},{55,420,2}};break;
                    case "rayo": notes=new int[][]{{1800,45,1},{0,260,2},{0,180,2}};break;
                    case "meteoro": notes=new int[][]{{900,120,1},{520,140,1},{0,380,2}};break;
                    case "terremoto": notes=new int[][]{{48,420,2},{42,520,2}};break;
                    case "enfermedad": notes=new int[][]{{330,130,0},{311,160,0},{294,220,0}};break;
                    case "lluvia": notes=new int[][]{{0,420,2},{0,320,2}};break;
                    case "nevada": notes=new int[][]{{1040,130,0},{880,170,0},{1170,220,0}};break;
                    case "despejado": notes=new int[][]{{659,100,0},{880,160,0}};break;
                    case "guerra": notes=new int[][]{{196,180,1},{196,180,1},{262,280,1}};break;
                    case "paz": notes=new int[][]{{523,130,0},{659,130,0},{784,240,0}};break;
                    case "humano": notes=new int[][]{{520,75,0},{690,95,0}};break;
                    case "oveja": notes=new int[][]{{740,65,1},{700,65,1},{760,90,1}};break;
                    case "lobo": notes=new int[][]{{392,180,0},{494,260,0},{587,340,0}};break;
                    case "vaca": notes=new int[][]{{165,240,1},{147,300,1}};break;
                    case "cerdo": notes=new int[][]{{220,70,2},{196,90,2},{220,110,2}};break;
                    case "gallina": notes=new int[][]{{980,55,1},{840,55,1},{1100,85,1}};break;
                    case "oso": notes=new int[][]{{98,260,2},{82,340,2}};break;
                    case "ciervo": notes=new int[][]{{880,80,0},{1170,120,0}};break;
                    case "barco": notes=new int[][]{{0,180,2},{392,160,0},{330,220,0}};break;
                    case "espada": notes=new int[][]{{1560,45,1},{0,90,2},{1180,80,1}};break;
                    case "nacimiento": notes=new int[][]{{784,80,0},{988,110,0}};break;
                    default: notes=new int[][]{{660,100,0}};
                }
                double pitch=0.94+Math.random()*0.12;
                int total=0; for(int[] n:notes)total+=sr*n[1]/1000;
                total+=sr/6; // cola de eco medieval
                short[] pcm=new short[total]; int pos=0; double phase=0; Random nr=new Random(kind.hashCode());
                for(int[] n:notes){
                    int len=sr*n[1]/1000;
                    for(int i=0;i<len&&pos<total;i++,pos++){
                        double env=Math.sin(Math.PI*i/Math.max(1,len));
                        double v;
                        if(n[0]==0||n[2]==2){
                            v=(nr.nextDouble()*2-1)*(n[2]==2?0.75:0.45);
                            if(n[0]>0){phase+=2*Math.PI*n[0]*pitch/sr;v=v*0.45+Math.sin(phase)*0.35;}
                        }else{
                            phase+=2*Math.PI*n[0]*pitch/sr;
                            v=n[2]==1?(2/Math.PI)*Math.asin(Math.sin(phase)):Math.sin(phase);
                            v+=0.18*Math.sin(phase*2)+0.07*Math.sin(phase*3);
                        }
                        pcm[pos]=(short)(Math.max(-1,Math.min(1,v*env))*32767*vol);
                    }
                }
                int echo=sr/9;
                for(int i=echo;i<total;i++)pcm[i]=(short)Math.max(-32767,Math.min(32767,pcm[i]+pcm[i-echo]*0.28f));
                AudioTrack track=new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(new AudioFormat.Builder().setSampleRate(sr)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(Math.max(4096,pcm.length*2))
                    .setTransferMode(AudioTrack.MODE_STATIC).build();
                track.write(pcm,0,pcm.length); track.play();
                Thread.sleep(total*1000L/sr+80);
                track.stop(); track.release();
            }catch(Exception ignored){}
        }).start();
    }
    String entSound(int type){
        switch(type){case 0:return "humano";case 1:return "oveja";case 2:return "lobo";case 3:return "vaca";
            case 4:return "cerdo";case 5:return "gallina";case 6:return "oso";case 7:return "ciervo";default:return "barco";}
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
    boolean land(int x,int y){byte t=at(x,y);return t==SAND||t==GRASS||t==FOREST||t==FIELD||t==HOUSE||t==BURNT||t==DESERT||t==ICE||t==CASTLE||t==PATH;}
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
        if(ok){ents.add(new Ent(type,x,y,rnd.nextInt(4)));sfx(entSound(type));}
        else toast(type==8?"El barco va en el agua":"Ahí no puede vivir ese ser");
    }

    void applyTool(int cx,int cy){
        switch(tool){
            case 0: return; // mover
            case 8: paint(cx,cy,LAVA); sfx("lava"); return;
            case 7: // fuego
                for(int x=cx-brush;x<=cx+brush;x++)for(int y=cy-brush;y<=cy+brush;y++)
                    if(in(x,y)&&dist2(x,y,cx,cy)<=brush*brush&&(at(x,y)==FOREST||at(x,y)==GRASS||at(x,y)==FIELD||at(x,y)==HOUSE))fire[idx(x,y)]=60;
                sfx("fuego"); return;
            case 9: lightning(cx,cy); return;
            case 10: meteor(cx,cy); return;
            case 11: spawnAt(0,cx,cy); return;
            case 12: spawnAt(1,cx,cy); return;
            case 13: spawnAt(2,cx,cy); return;
            case 14: paint(cx,cy,HOUSE); sfx("casa"); return;
            case 15: paint(cx,cy,FIELD); sfx("cultivo"); return;
            case 16: // borrar: vuelve a agua profunda y quita seres
                paint(cx,cy,DEEP);
                ents.removeIf(e->dist2((int)e.x,(int)e.y,cx,cy)<=brush*brush);
                sfx("borrar"); return;
            case 17: paint(cx,cy,DESERT); sfx("desierto"); return;
            case 18: paint(cx,cy,ICE); sfx("hielo"); return;
            case 19: spawnAt(3,cx,cy); return;
            case 20: spawnAt(4,cx,cy); return;
            case 21: spawnAt(5,cx,cy); return;
            case 22: spawnAt(6,cx,cy); return;
            case 23: spawnAt(7,cx,cy); return;
            case 24: spawnAt(8,cx,cy); return;
            case 25: paint(cx,cy,VOLCANO); sfx("volcan"); return;
            case 26: earthquake(cx,cy); return;
            case 27: infect(cx,cy); return;
            case 28: cycleWeather(); return;
            case 29: startWar(cx,cy); return;
            case 30: makePeace(); return;
            default:
                byte t = tool==1?GRASS:tool==2?WATER:tool==3?SAND:tool==4?FOREST:tool==5?MOUNT:SNOW;
                paint(cx,cy,t);
                sfx(tool==1?"tierra":tool==2?"agua":tool==3?"arena":tool==4?"bosque":tool==5?"montana":"nieve");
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
        disasters++; world.flash(cx,cy); sfx("rayo",0.8f);
        for(int x=cx-3;x<=cx+3;x++)for(int y=cy-3;y<=cy+3;y++){
            if(!in(x,y))continue;
            if(at(x,y)==FOREST||at(x,y)==GRASS||at(x,y)==FIELD||at(x,y)==HOUSE)fire[idx(x,y)]=80;
        }
        for(Ent e:ents)if(dist2((int)e.x,(int)e.y,cx,cy)<=16)e.hp-=70;
    }
    void meteor(int cx,int cy){
        disasters++; world.flash(cx,cy); sfx("meteoro",0.85f);
        int r=Math.max(8,brush*2);
        for(int x=cx-r;x<=cx+r;x++)for(int y=cy-r;y<=cy+r;y++){
            if(!in(x,y))continue; int d=dist2(x,y,cx,cy);
            if(d<=r*r/4){tiles[idx(x,y)]=LAVA;fire[idx(x,y)]=0;}
            else if(d<=r*r){tiles[idx(x,y)]=BURNT;fire[idx(x,y)]=50;}
        }
        for(Ent e:ents)if(dist2((int)e.x,(int)e.y,cx,cy)<=r*r)e.hp-=120;
    }

    void earthquake(int cx,int cy){
        disasters++; quakeUntil=System.currentTimeMillis()+900; world.flash(cx,cy); sfx("terremoto",0.85f);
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
        sfx("enfermedad"); toast(n>0?"🦠 Enfermedad soltada ("+n+" contagiados)":"🦠 Nadie cerca para contagiar");
    }
    void cycleWeather(){
        weather=(weather+1)%3; weatherTimer=500; sfx(weather==1?"lluvia":weather==2?"nevada":"despejado");
        toast(weatherName());
    }
    void startWar(int cx,int cy){
        Ent near=null; int bd=Integer.MAX_VALUE;
        for(Ent e:ents)if(e.type==0){int d=dist2((int)e.x,(int)e.y,cx,cy);if(d<bd){bd=d;near=e;}}
        if(near==null){toast("⚔ No hay humanos para la guerra");return;}
        int a=near.tribe, b=-1, best=-1;
        for(int tr=0;tr<4;tr++)if(tr!=a&&!wars[a][tr]&&tribePop(tr)>best){best=tribePop(tr);b=tr;}
        if(b<0||best==0){toast("⚔ No hay otro reino con gente");return;}
        wars[a][b]=wars[b][a]=true; warsStarted++; sfx("guerra",0.75f);
        toast("⚔ "+KINGDOMS[a]+" declara la guerra a "+KINGDOMS[b]);
    }
    void makePeace(){
        boolean any=false;
        for(int i=0;i<4;i++)for(int j=0;j<4;j++){if(wars[i][j])any=true;wars[i][j]=false;}
        sfx("paz"); toast(any?"🕊 Paz firmada entre todos los reinos":"🕊 Ya había paz");
    }
    void erupt(int cx,int cy){
        disasters++; world.flash(cx,cy); sfx("volcan",0.8f);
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
        if(soundOn&&!paused&&!ents.isEmpty()&&System.currentTimeMillis()>nextAmbient){
            Ent e=ents.get(rnd.nextInt(ents.size()));
            boolean war=false; if(e.type==0)for(int o=0;o<4;o++)if(wars[e.tribe][o])war=true;
            sfx(war&&rnd.nextBoolean()?"espada":rnd.nextFloat()<0.22f?(weather==1?"lluvia":weather==2?"nevada":"bosque"):entSound(e.type),0.16f);
            nextAmbient=System.currentTimeMillis()+4500+rnd.nextInt(5000);
        }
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
        if(tick%80==1)updateTribeCenters();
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
            }else if(tiles[id]==HOUSE&&owner[id]>=1&&owner[id]<=4&&rnd.nextFloat()<0.002f){
                int tr=owner[id]-1,pop=0; for(Ent o:ents)if(o.type==0&&o.tribe==tr)pop++;
                if(tribeHousesCache[tr]>pop+24){tiles[id]=PATH;owner[id]=0;} // casa abandonada -> camino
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
            e.energy=Math.max(0,Math.min(100,e.energy+(e.state==8?1.4f:-0.16f)));
            if(e.state==8&&e.energy>72)e.state=0;
            think(e);
            boolean moved=false;
            if(e.type==0){
                // Guerra: buscar enemigo de un reino en guerra (muestreo para rendimiento)
                boolean atWar=false; for(int o=0;o<4;o++)if(wars[e.tribe][o])atWar=true;
                if(e.state==6&&(nearTile(ex,ey,HOUSE,4)>0||nearTile(ex,ey,CASTLE,4)>0)){
                    e.hp=Math.min(100,e.hp+0.55f); if(e.sick>0)e.sick=Math.max(0,e.sick-3);
                }
                if(atWar&&e.role==3&&e.hp>=35&&rnd.nextFloat()<0.35f){
                    Ent foe=null; int bd=32*32;
                    for(Ent o:ents)if(o.type==0&&wars[e.tribe][o.tribe]){
                        int d=dist2((int)o.x,(int)o.y,ex,ey); if(d<bd){bd=d;foe=o;}}
                    if(foe!=null){
                        moveToward(e,foe.x,foe.y,0.7f); moved=true;
                        if(bd<=4)foe.hp-=9;
                    }
                }
                if(!moved&&e.state!=8){
                    float hs=e.state==5?0.82f:e.state==7?0.72f:0.50f;
                    if(goTarget(e,hs))moved=true;
                }
                if(!moved||e.state==1||e.state==2||e.state==3){
                    if(at(ex,ey)==FIELD&&e.hunger>25){e.hunger=0;tiles[idx(ex,ey)]=e.role==1&&rnd.nextFloat()<0.5f?FIELD:GRASS;if(tiles[idx(ex,ey)]==GRASS)owner[idx(ex,ey)]=0;}
                    else if(at(ex,ey)==FOREST&&e.hunger>60&&rnd.nextFloat()<0.3f)e.hunger-=40;
                    else if(e.hunger>70&&rnd.nextFloat()<0.05f){
                        Ent food=nearestOf(e,new int[]{5,4,1},7);
                        if(food!=null){food.hp-=60;e.hunger=Math.max(0,e.hunger-55);}
                    }
                    float buildP=e.role==2?0.006f:e.role==0?0.0016f:0.0005f;
                    float farmP=e.role==1?0.006f:0.0012f;
                    int popTribe=0; for(Ent o:ents)if(o.type==0&&o.tribe==e.tribe)popTribe++;
                    int houseCap=popTribe/2+8;
                    if(e.role==2&&at(ex,ey)==BURNT&&rnd.nextFloat()<0.02f){tiles[idx(ex,ey)]=HOUSE;owner[idx(ex,ey)]=(byte)(e.tribe+1);sfx("casa",0.18f);}
                    else if(rnd.nextFloat()<buildP&&(at(ex,ey)==GRASS||at(ex,ey)==PATH)&&tribeHousesCache[e.tribe]<houseCap&&nearTile(ex,ey,HOUSE,2)<=2&&nearTile(ex,ey,HOUSE,6)<10){
                        tiles[idx(ex,ey)]=HOUSE;owner[idx(ex,ey)]=(byte)(e.tribe+1);
                        // Camino de tierra frente a la casa: aldeas con calles, no bloques pegados
                        int[][] dirs={{1,0},{-1,0},{0,1},{0,-1}};
                        for(int[] d:dirs){int px=ex+d[0],py=ey+d[1];
                            if(in(px,py)&&at(px,py)==GRASS&&rnd.nextFloat()<0.8f)tiles[idx(px,py)]=PATH;}
                    }
                    else if(rnd.nextFloat()<(e.role==2?0.0016f:0.00035f)&&at(ex,ey)==GRASS&&tribeHousesCache[e.tribe]>=8&&nearTile(ex,ey,CASTLE,14)==0){tiles[idx(ex,ey)]=CASTLE;owner[idx(ex,ey)]=(byte)(e.tribe+1);}
                    else if(rnd.nextFloat()<farmP&&(at(ex,ey)==GRASS||at(ex,ey)==DESERT)){tiles[idx(ex,ey)]=FIELD;owner[idx(ex,ey)]=(byte)(e.tribe+1);}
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
                if(danger!=null){moveToward(e,e.x*2-danger.x,e.y*2-danger.y,e.type==7?0.92f:0.68f);moved=true;}
                else if(e.state!=8&&goTarget(e,e.type==7?0.62f:e.type==5?0.38f:0.46f))moved=true;
                float repro=e.type==5?0.0035f:0.0018f;
                if(e.age>8&&e.hunger<40&&e.sick==0&&rnd.nextFloat()<repro&&ents.size()+born.size()<900&&nearEnt(e,e.type,6)>1)
                    born.add(new Ent(e.type,e.x,e.y,0));
            }else if(e.type==2||e.type==6){
                // Depredadores: lobo caza ovejas/ciervos/gallinas; oso también humanos
                Ent prey=weakestOf(e,e.type==6?new int[]{1,7,0,4}:new int[]{1,7,5},30);
                if(prey!=null&&e.state!=8){
                    int pd=dist2(ex,ey,(int)prey.x,(int)prey.y);
                    float ps=pd>100?(e.type==6?0.48f:0.58f):(e.type==6?0.72f:0.95f); // acecha y luego corre
                    e.dir=Math.abs(prey.x-e.x)>Math.abs(prey.y-e.y)?(prey.x>e.x?0:1):(prey.y>e.y?2:3);
                    moveToward(e,prey.x,prey.y,ps); moved=true;
                    if(dist2(ex,ey,(int)prey.x,(int)prey.y)<=2){prey.hp-=e.type==6?45:35;e.hunger=Math.max(0,e.hunger-45);}
                }else if(e.age>10&&e.hunger<40&&e.sick==0&&rnd.nextFloat()<0.0012f&&ents.size()+born.size()<900&&nearEnt(e,e.type,7)>1)
                    born.add(new Ent(e.type,e.x,e.y,0));
            }else if(e.type==8){
                // Barco con ruta: sigue su destino y rodea la costa si se bloquea
                float sp=0.55f; boolean sailed=false;
                if(e.tx>=0){
                    float dx=e.tx-e.x,dy=e.ty-e.y,m=(float)Math.sqrt(dx*dx+dy*dy);
                    if(m<1.5f)e.tx=-1;
                    else{
                        float nx=e.x+dx/m*sp,ny=e.y+dy/m*sp;
                        if(in((int)nx,(int)ny)&&waterTile((int)nx,(int)ny)){e.x=nx;e.y=ny;sailed=true;}
                        else{
                            float px=e.x-dy/m*sp,py=e.y+dx/m*sp;
                            if(in((int)px,(int)py)&&waterTile((int)px,(int)py)){e.x=px;e.y=py;sailed=true;}
                            else e.tx=-1;
                        }
                        e.dir=Math.abs(dx)>Math.abs(dy)?(dx>0?0:1):(dy>0?2:3);
                    }
                }
                if(!sailed){
                    if(rnd.nextFloat()<0.05f)e.dir=rnd.nextInt(4);
                    float nx=e.x+(e.dir==0?sp:e.dir==1?-sp:0), ny=e.y+(e.dir==2?sp:e.dir==3?-sp:0);
                    if(in((int)nx,(int)ny)&&waterTile((int)nx,(int)ny)){e.x=nx;e.y=ny;}
                    else e.dir=rnd.nextInt(4);
                }
                moved=true;
            }
            if(!moved&&e.state!=8){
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

    void updateTribeCenters(){
        long[] sx=new long[4],sy=new long[4]; int[] cnt=new int[4];
        for(int i=0;i<tiles.length;i++)if((tiles[i]==HOUSE||tiles[i]==CASTLE)&&owner[i]>=1&&owner[i]<=4){
            int tr=owner[i]-1;sx[tr]+=i%W;sy[tr]+=i/W;cnt[tr]++;}
        for(int tr=0;tr<4;tr++){tribeHousesCache[tr]=cnt[tr];
            if(cnt[tr]>0){tribeCx[tr]=sx[tr]/(float)cnt[tr];tribeCy[tr]=sy[tr]/(float)cnt[tr];}}
    }
    int[] nearestTileLocal(Ent e,byte[] types,int r){
        int ex=(int)e.x,ey=(int)e.y,bd=Integer.MAX_VALUE; int[] best=null;
        for(int x=Math.max(0,ex-r);x<=Math.min(W-1,ex+r);x++)
        for(int y=Math.max(0,ey-r);y<=Math.min(H-1,ey+r);y++){
            byte t=tiles[idx(x,y)]; boolean ok=false; for(byte q:types)if(t==q)ok=true;
            if(!ok||fire[idx(x,y)]>0)continue;
            int d=dist2(x,y,ex,ey); if(d<bd){bd=d;best=new int[]{x,y};}
        }
        return best;
    }
    Ent weakestOf(Ent e,int[] types,int r){
        Ent best=null; double bs=1e9;
        for(Ent o:ents){boolean ok=false;for(int t:types)if(o.type==t)ok=true;if(!ok)continue;
            int d=dist2((int)o.x,(int)o.y,(int)e.x,(int)e.y); if(d>r*r)continue;
            double score=d+o.hp*2.2+(o.sick>0?-180:0);
            if(score<bs){bs=score;best=o;}}
        return best;
    }
    boolean goTarget(Ent e,float speed){
        if(e.tx<0)return false;
        float dx=e.tx-e.x,dy=e.ty-e.y;
        if(dx*dx+dy*dy<1.2f){e.tx=-1;return false;}
        e.dir=Math.abs(dx)>Math.abs(dy)?(dx>0?0:1):(dy>0?2:3);
        moveToward(e,e.tx,e.ty,speed);
        return true;
    }
    void setTarget(Ent e,float x,float y,int state){
        e.tx=Math.max(1,Math.min(W-2,x));e.ty=Math.max(1,Math.min(H-2,y));e.state=state;
    }
    // Cerebro propio por turnos: decide de vez en cuando y recuerda su objetivo.
    void think(Ent e){
        if(--e.think>0)return;
        e.think=18+rnd.nextInt(35);
        int ex=(int)e.x,ey=(int)e.y;
        if(e.type==0){
            boolean atWar=false; for(int o=0;o<4;o++)if(wars[e.tribe][o])atWar=true;
            Ent danger=nearestOf(e,new int[]{2,6},11);
            boolean fireNear=in(ex,ey)&&fire[idx(ex,ey)]>0;
            if(fireNear||danger!=null){
                float ax=danger!=null?e.x*2-danger.x:e.x+(rnd.nextInt(21)-10);
                float ay=danger!=null?e.y*2-danger.y:e.y+(rnd.nextInt(21)-10);
                setTarget(e,ax,ay,5); return; // huir
            }
            if(e.sick>0||e.hp<38){
                setTarget(e,tribeCx[e.tribe],tribeCy[e.tribe],6); return; // refugio/curación
            }
            if(atWar&&e.role==3&&e.hp>=35){
                Ent foe=weakestOf(e,new int[]{0},42);
                // weakestOf no filtra reino; busca enemigo real cercano
                Ent real=null;int bd=42*42;
                for(Ent o:ents)if(o.type==0&&wars[e.tribe][o.tribe]){
                    int d=dist2((int)o.x,(int)o.y,ex,ey);if(d<bd){bd=d;real=o;}}
                if(real!=null){setTarget(e,real.x,real.y,7);return;}
            }
            if(atWar&&e.role!=3){setTarget(e,tribeCx[e.tribe],tribeCy[e.tribe],6);return;}
            if(e.hunger>48){
                int[] food=nearestTileLocal(e,new byte[]{FIELD,FOREST},20);
                if(food!=null){setTarget(e,food[0],food[1],1);return;}
                Ent prey=nearestOf(e,new int[]{5,4,1},16);
                if(prey!=null){setTarget(e,prey.x,prey.y,1);return;}
            }
            if(e.energy<18){setTarget(e,tribeCx[e.tribe],tribeCy[e.tribe],8);return;} // descansar
            // Trabajo según rol y necesidad de la aldea
            if(e.role==1){ // granjero: cerca de cultivos o tierra fértil
                int[] f=nearestTileLocal(e,new byte[]{FIELD,GRASS,DESERT},16);
                if(f!=null){setTarget(e,f[0],f[1],2);return;}
            }else if(e.role==2){ // constructor: alrededor del centro
                setTarget(e,tribeCx[e.tribe]+rnd.nextInt(17)-8,tribeCy[e.tribe]+rnd.nextInt(17)-8,3);return;
            }else if(e.role==4){ // explorador: lejos, busca costa
                int[] coast=nearestTileLocal(e,new byte[]{SAND},26);
                if(coast!=null&&rnd.nextBoolean()){setTarget(e,coast[0],coast[1],4);return;}
                setTarget(e,e.x+rnd.nextInt(61)-30,e.y+rnd.nextInt(61)-30,4);return;
            }else if(e.role==3){ // soldado en paz: patrulla la aldea
                setTarget(e,tribeCx[e.tribe]+rnd.nextInt(25)-12,tribeCy[e.tribe]+rnd.nextInt(25)-12,7);return;
            }
            // Aldeano social: sigue a un vecino de su reino o vuelve al centro
            Ent mate=null;int bd=24*24;
            for(Ent o:ents)if(o!=e&&o.type==0&&o.tribe==e.tribe){
                int d=dist2((int)o.x,(int)o.y,ex,ey);if(d<bd){bd=d;mate=o;}}
            if(mate!=null&&rnd.nextFloat()<0.65f)setTarget(e,mate.x+rnd.nextInt(5)-2,mate.y+rnd.nextInt(5)-2,0);
            else setTarget(e,tribeCx[e.tribe]+rnd.nextInt(19)-9,tribeCy[e.tribe]+rnd.nextInt(19)-9,0);
        }else if(e.type==1||e.type==3||e.type==4||e.type==5||e.type==7){
            Ent danger=nearestOf(e,new int[]{2,6},12);
            if(danger!=null){setTarget(e,e.x*2-danger.x,e.y*2-danger.y,5);return;}
            if(e.hunger>42){
                int[] food=nearestTileLocal(e,new byte[]{FIELD,GRASS,FOREST},15);
                if(food!=null){setTarget(e,food[0],food[1],1);return;}
            }
            if(e.energy<15){e.state=8;e.tx=-1;return;} // dormir
            // Manada: mantenerse cerca de los suyos sin amontonarse
            Ent mate=nearest(e,e.type,18);
            if(mate!=null){
                int d=dist2((int)mate.x,(int)mate.y,ex,ey);
                if(d>36)setTarget(e,mate.x+rnd.nextInt(7)-3,mate.y+rnd.nextInt(7)-3,0);
                else if(rnd.nextFloat()<0.5f)setTarget(e,e.x+rnd.nextInt(13)-6,e.y+rnd.nextInt(13)-6,0);
            }else setTarget(e,e.x+rnd.nextInt(25)-12,e.y+rnd.nextInt(25)-12,0);
        }else if(e.type==2||e.type==6){
            if(e.energy<12){e.state=8;e.tx=-1;return;}
            Ent prey=weakestOf(e,e.type==6?new int[]{1,7,0,4}:new int[]{1,7,5},34);
            if(prey!=null&&e.hunger>18)setTarget(e,prey.x,prey.y,7);
            else setTarget(e,e.x+rnd.nextInt(41)-20,e.y+rnd.nextInt(41)-20,4);
        }else if(e.type==8){
            // Ruta propia: elige un destino lejano en agua y navega hacia él
            for(int tries=0;tries<24;tries++){
                int x=Math.max(2,Math.min(W-3,ex+rnd.nextInt(121)-60));
                int y=Math.max(2,Math.min(H-3,ey+rnd.nextInt(121)-60));
                if(waterTile(x,y)){setTarget(e,x,y,4);break;}
            }
        }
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
        float ux=dx/m,uy=dy/m;
        float boost=(in((int)e.x,(int)e.y)&&at((int)e.x,(int)e.y)==PATH)?1.25f:1f; // por el camino va más rápido
        float[][] tries={{ux,uy},{-uy,ux},{uy,-ux},{ux*0.7f-uy*0.7f,uy*0.7f+ux*0.7f},{ux*0.7f+uy*0.7f,uy*0.7f-ux*0.7f}};
        for(float[] t:tries){
            float nx=e.x+t[0]*sp*boost,ny=e.y+t[1]*sp*boost;
            if(in((int)nx,(int)ny)&&walkable((int)nx,(int)ny)){e.x=nx;e.y=ny;return;}
        }
        e.think=Math.min(e.think,4); // bloqueado: repensar pronto otro objetivo
    }

    // ---------- Guardar / cargar (3 ranuras, compatible con v1.0.0) ----------
    File saveFile(){return new File(getFilesDir(),"mundo-vivo.save");}
    File slotFile(){return new File(getFilesDir(),"mundo-vivo-"+slot+".save");}
    void saveWorld(){
        try(DataOutputStream o=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(slotFile())))){
            o.writeInt(3); o.writeLong(tick); o.write(tiles); o.write(fire); o.write(owner);
            o.writeInt(weather); o.writeInt(weatherTimer);
            o.writeLong(births); o.writeLong(deaths); o.writeLong(disasters); o.writeLong(warsStarted); o.writeInt(maxPop);
            for(int i=0;i<4;i++)for(int j=0;j<4;j++)o.writeBoolean(wars[i][j]);
            o.writeInt(ents.size());
            for(Ent e:ents){o.writeInt(e.type);o.writeFloat(e.x);o.writeFloat(e.y);o.writeFloat(e.hp);
                o.writeFloat(e.age);o.writeFloat(e.hunger);o.writeInt(e.tribe);o.writeInt(e.sick);
                o.writeInt(e.role);o.writeFloat(e.energy);o.writeFloat(e.tx);o.writeFloat(e.ty);o.writeInt(e.state);}
        }catch(Exception ignored){}
    }
    boolean loadWorld(){
        File f=slotFile();
        if(!f.exists()&&slot==1)f=saveFile(); // mundo de v1.0.0
        if(!f.exists())return false;
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(f)))){
            int ver=in.readInt(); if(ver<1||ver>3)return false;
            tick=in.readLong(); in.readFully(tiles); in.readFully(fire);
            if(ver>=2){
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
                if(ver>=2)e.sick=in.readInt();
                if(ver>=3){e.role=in.readInt();e.energy=in.readFloat();e.tx=in.readFloat();e.ty=in.readFloat();e.state=in.readInt();}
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
                int vx=i%W,vy=i/W; int hash=(vx*73856093)^(vy*19349663);
                byte tt=tiles[i];
                if(tt==GRASS)col=(hash&7)==0?0xFF43A047:(hash&7)==1?0xFF66BB6A:0xFF4CAF50;
                else if(tt==FOREST)col=(hash&3)==0?0xFF14532D:0xFF1E7A34;
                else if(tt==WATER)col=((vx+vy+(int)(tick/6))%9==0)?0xFF29B6F6:0xFF1B7F9E;
                else if(tt==DEEP)col=(hash&15)==0?0xFF0D5C86:0xFF0B4F7A;
                else if(tt==SAND)col=(hash&7)==0?0xFFF0DFA8:0xFFE8D29A;
                else if(tt==FIELD)col=(vy%2==0)?0xFFD9B23C:0xFFB98A2E;
                else if(tt==HOUSE)col=0xFFA9713F;
                else if(tt==PATH)col=(hash&7)==0?0xFFB79A68:0xFFC2A878;
                if(fire[i]>0)col=((tick+i)%2==0)?0xFFFF9800:0xFFFF5722;
                pixels[i]=col;
            }
            bmp.setPixels(pixels,0,W,0,0,W,H);
            float shakeX=0,shakeY=0;
            if(System.currentTimeMillis()<quakeUntil){shakeX=(float)(Math.random()*14-7);shakeY=(float)(Math.random()*14-7);}
            c.save(); c.translate(offX+shakeX,offY+shakeY); c.scale(scale,scale);
            c.drawBitmap(bmp,0,0,paint);
            float zoom=scale/fit();
            float s=Math.max(1.4f,2.2f/Math.max(1f,zoom));
            if(zoom>1.75f)drawMedievalTiles(c);
            int[] entColors={0,0xFFFFFFFF,0xFF424242,0xFF8D6E63,0xFFF8BBD0,0xFFFFF59D,0xFF5D4037,0xFFBCAAA4,0xFF6D4C41};
            float viewL=-offX/scale-3,viewR=(getWidth()-offX)/scale+3,viewT=-offY/scale-3,viewB=(getHeight()-offY)/scale+3;
            for(Ent e:ents){
                if(e.x<viewL||e.x>viewR||e.y<viewT||e.y>viewB)continue;
                if(zoom>1.75f){drawMedievalEnt(c,e);continue;}
                float es=e.type==5?s*0.65f:e.type==3||e.type==6||e.type==8?s*1.35f:s;
                entPaint.setColor(e.type==0?TRIBE_COLORS[e.tribe&3]:entColors[Math.min(8,e.type)]);
                c.drawRect(e.x-es/2,e.y-es/2,e.x+es/2,e.y+es/2,entPaint);
                entPaint.setColor(e.type==8?0xFFFFFFFF:0xFF263238);
                c.drawRect(e.x-es/4,e.y-es/2,e.x+es/4,e.y-es/6,entPaint);
                if(e.sick>0){entPaint.setColor(0xFF76FF03);c.drawCircle(e.x+es/2,e.y-es/2,Math.max(0.5f,es/4),entPaint);}
            }
            // Etiquetas de reinos pequeñas (antes tapaban el mapa al zoom)
            if(zoom>1.6f&&zoom<6.5f){
                entPaint.setTextSize(Math.max(1.5f,3.2f/zoom)); entPaint.setTypeface(Typeface.DEFAULT_BOLD); entPaint.setTextAlign(Paint.Align.CENTER);
                for(int tr=0;tr<4;tr++){
                    if(tribeHousesCache[tr]>=2){
                        float lx=tribeCx[tr], ly=tribeCy[tr]-3;
                        float tw=entPaint.measureText(KINGDOMS[tr]);
                        entPaint.setColor(0x99000000);
                        c.drawRoundRect(new RectF(lx-tw/2-0.7f,ly-entPaint.getTextSize()-0.4f,lx+tw/2+0.7f,ly+0.5f),0.6f,0.6f,entPaint);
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

        void rect(Canvas c,int color,float l,float t,float r,float b){entPaint.setColor(color);c.drawRect(l,t,r,b,entPaint);}
        void circ(Canvas c,int color,float x,float y,float r){entPaint.setColor(color);c.drawCircle(x,y,r,entPaint);}
        void line(Canvas c,int color,float x1,float y1,float x2,float y2,float w){
            entPaint.setColor(color);entPaint.setStrokeWidth(w);entPaint.setStrokeCap(Paint.Cap.ROUND);
            c.drawLine(x1,y1,x2,y2,entPaint);}
        void tri(Canvas c,int color,float x1,float y1,float x2,float y2,float x3,float y3){
            Path path=new Path();path.moveTo(x1,y1);path.lineTo(x2,y2);path.lineTo(x3,y3);path.close();
            entPaint.setColor(color);c.drawPath(path,entPaint);}
        void drawMedievalTiles(Canvas c){
            int x0=Math.max(0,(int)(-offX/scale)-2), x1=Math.min(W-1,(int)((getWidth()-offX)/scale)+2);
            int y0=Math.max(0,(int)(-offY/scale)-2), y1=Math.min(H-1,(int)((getHeight()-offY)/scale)+2);
            for(int y=y0;y<=y1;y++)for(int x=x0;x<=x1;x++){
                byte t=tiles[idx(x,y)]; int own=owner[idx(x,y)];
                int banner=own>0?TRIBE_COLORS[own-1]:0xFFFFC53D;
                if(t==FOREST){
                    rect(c,0xFF5D4037,x+0.43f,y+0.62f,x+0.57f,y+0.95f);
                    tri(c,0xFF14532D,x+0.5f,y+0.05f,x+0.08f,y+0.68f,x+0.92f,y+0.68f);
                    tri(c,0xFF1E7A34,x+0.5f,y+0.22f,x+0.18f,y+0.78f,x+0.82f,y+0.78f);
                }else if(t==HOUSE){
                    rect(c,0xFFD7B98A,x+0.14f,y+0.42f,x+0.86f,y+0.94f);
                    line(c,0xFF8D6E63,x+0.2f,y+0.58f,x+0.8f,y+0.58f,0.07f);
                    line(c,0xFF8D6E63,x+0.2f,y+0.78f,x+0.8f,y+0.78f,0.07f);
                    tri(c,0xFF8E3B2F,x+0.5f,y+0.08f,x+0.02f,y+0.48f,x+0.98f,y+0.48f);
                    rect(c,0xFF5D4037,x+0.42f,y+0.62f,x+0.60f,y+0.94f);
                    rect(c,0xFFFFE082,x+0.22f,y+0.60f,x+0.34f,y+0.72f);
                    tri(c,banner,x+0.5f,y+0.08f,x+0.5f,y+0.28f,x+0.72f,y+0.18f);
                }else if(t==CASTLE){
                    rect(c,0xFF9E9E9E,x+0.12f,y+0.34f,x+0.88f,y+0.96f);
                    rect(c,0xFF757575,x+0.08f,y+0.18f,x+0.30f,y+0.96f);
                    rect(c,0xFF757575,x+0.70f,y+0.18f,x+0.92f,y+0.96f);
                    for(int i=0;i<4;i++)rect(c,0xFF616161,x+0.14f+i*0.2f,y+0.24f,x+0.26f+i*0.2f,y+0.38f);
                    tri(c,0xFF37474F,x+0.19f,y+0.02f,x+0.02f,y+0.22f,x+0.36f,y+0.22f);
                    tri(c,0xFF37474F,x+0.81f,y+0.02f,x+0.64f,y+0.22f,x+0.98f,y+0.22f);
                    rect(c,0xFF263238,x+0.40f,y+0.62f,x+0.60f,y+0.96f);
                    rect(c,0xFFFFE082,x+0.46f,y+0.44f,x+0.54f,y+0.56f);
                    line(c,0xFF4E342E,x+0.5f,y+0.02f,x+0.5f,y+0.34f,0.05f);
                    tri(c,banner,x+0.5f,y+0.03f,x+0.5f,y+0.24f,x+0.82f,y+0.14f);
                }else if(t==PATH){
                    circ(c,0xFFB79A68,x+0.3f,y+0.35f,0.10f);circ(c,0xFFA98B5C,x+0.68f,y+0.66f,0.12f);
                }else if(t==FIELD){
                    for(int i=0;i<4;i++)line(c,i%2==0?0xFF8BC34A:0xFFFFC53D,x+0.12f,y+0.18f+i*0.2f,x+0.88f,y+0.12f+i*0.2f,0.09f);
                }else if(t==MOUNT){
                    tri(c,0xFF757575,x+0.5f,y+0.06f,x+0.04f,y+0.96f,x+0.96f,y+0.96f);
                    tri(c,0xFFFFFFFF,x+0.5f,y+0.06f,x+0.36f,y+0.34f,x+0.64f,y+0.34f);
                }else if(t==VOLCANO){
                    tri(c,0xFF4E342E,x+0.5f,y+0.08f,x+0.02f,y+0.96f,x+0.98f,y+0.96f);
                    circ(c,0xFFFF5722,x+0.5f,y+0.20f,0.16f);
                    line(c,0xFFFF9800,x+0.5f,y+0.28f,x+0.38f,y+0.72f,0.10f);
                    line(c,0xFFFF5722,x+0.55f,y+0.30f,x+0.68f,y+0.66f,0.08f);
                }else if(t==DESERT&&((x*31+y*17)%11==0)){
                    line(c,0xFF2E7D32,x+0.5f,y+0.25f,x+0.5f,y+0.88f,0.16f);
                    line(c,0xFF2E7D32,x+0.5f,y+0.48f,x+0.28f,y+0.48f,0.12f);
                    line(c,0xFF2E7D32,x+0.28f,y+0.48f,x+0.28f,y+0.30f,0.12f);
                    line(c,0xFF2E7D32,x+0.5f,y+0.62f,x+0.72f,y+0.62f,0.12f);
                    line(c,0xFF2E7D32,x+0.72f,y+0.62f,x+0.72f,y+0.42f,0.12f);
                }else if(t==ICE&&((x*13+y*29)%7==0)){
                    line(c,0xFFFFFFFF,x+0.15f,y+0.72f,x+0.48f,y+0.42f,0.05f);
                    line(c,0xFFFFFFFF,x+0.48f,y+0.42f,x+0.84f,y+0.58f,0.05f);
                }
            }
        }
        void drawMedievalEnt(Canvas c,Ent e){
            float x=e.x+0.5f,y=e.y+0.55f;
            float bob=(float)Math.sin(tick*0.55f+(e.x+e.y)*2.1f)*0.045f;
            float step=(float)Math.sin(tick*0.8f+(e.x-e.y)*3f);
            int flip=e.dir==1?-1:1;
            entPaint.setColor(0x55000000);
            c.drawOval(new RectF(x-0.42f,y+0.38f,x+0.42f,y+0.58f),entPaint);
            if(e.type==0){
                boolean atWar=false; for(int o=0;o<4;o++)if(wars[e.tribe][o])atWar=true;
                boolean soldier=e.role==3&&(atWar||e.state==7);
                float ageScale=e.age<12?0.68f:e.age>62?0.92f:1f;
                c.save(); c.translate(x,y+0.5f); c.scale(ageScale,ageScale); c.translate(-x,-(y+0.5f));
                int tunic=TRIBE_COLORS[e.tribe&3];
                // Piernas y botas medievales animadas
                line(c,0xFF4E342E,x-0.13f,y+0.18f,x-0.18f+step*0.10f,y+0.48f,0.13f);
                line(c,0xFF4E342E,x+0.13f,y+0.18f,x+0.18f-step*0.10f,y+0.48f,0.13f);
                // Túnica con cinturón
                tri(c,tunic,x,y-0.48f+bob,x-0.34f,y+0.28f,x+0.34f,y+0.28f);
                rect(c,0xFF5D4037,x-0.25f,y+0.02f+bob,x+0.25f,y+0.13f+bob);
                rect(c,0xFFFFC53D,x-0.07f,y+0.03f+bob,x+0.07f,y+0.12f+bob);
                // Brazos
                line(c,tunic,x-0.20f,y-0.28f+bob,x-0.42f,y+0.08f-step*0.06f,0.13f);
                line(c,tunic,x+0.20f,y-0.28f+bob,x+0.42f,y+0.08f+step*0.06f,0.13f);
                circ(c,0xFFFFCC80,x-0.43f,y+0.10f-step*0.06f,0.09f);
                circ(c,0xFFFFCC80,x+0.43f,y+0.10f+step*0.06f,0.09f);
                // Cabeza, pelo o casco de soldado
                circ(c,0xFFFFCC80,x,y-0.62f+bob,0.24f);
                if(soldier){
                    entPaint.setColor(0xFF90A4AE);
                    c.drawArc(new RectF(x-0.27f,y-0.92f+bob,x+0.27f,y-0.38f+bob),180,180,true,entPaint);
                    rect(c,0xFF78909C,x-0.05f,y-0.66f+bob,x+0.05f,y-0.42f+bob);
                    tri(c,tunic,x,y-1.08f+bob,x-0.08f,y-0.82f+bob,x+0.24f,y-0.90f+bob);
                    // Escudo del reino y espada
                    circ(c,tunic,x-flip*0.48f,y-0.02f,0.30f);
                    circ(c,0xFFFFC53D,x-flip*0.48f,y-0.02f,0.13f);
                    line(c,0xFFECEFF1,x+flip*0.43f,y+0.08f,x+flip*0.78f,y-0.42f,0.09f);
                    line(c,0xFF8D6E63,x+flip*0.36f,y+0.14f,x+flip*0.50f,y+0.02f,0.08f);
                }else{
                    entPaint.setColor(e.age>55?0xFFEEEEEE:0xFF4E342E);
                    c.drawArc(new RectF(x-0.25f,y-0.90f+bob,x+0.25f,y-0.40f+bob),180,180,true,entPaint);
                    if(e.role==1)tri(c,0xFFFFC53D,x,y-0.98f+bob,x-0.34f,y-0.72f+bob,x+0.34f,y-0.72f+bob); // sombrero granjero
                    else if(e.role==2)rect(c,0xFF8D6E63,x-0.26f,y-0.80f+bob,x+0.26f,y-0.68f+bob); // gorro constructor
                    else if(e.role==4)tri(c,0xFF2E7D32,x,y-1.0f+bob,x-0.26f,y-0.68f+bob,x+0.26f,y-0.68f+bob); // capucha explorador
                }
                circ(c,0xFF263238,x-0.08f,y-0.62f+bob,0.035f);
                circ(c,0xFF263238,x+0.08f,y-0.62f+bob,0.035f);
                if(e.age>62){tri(c,0xFFEEEEEE,x,y-0.38f+bob,x-0.14f,y-0.58f+bob,x+0.14f,y-0.58f+bob);} // barba anciano
                if(!soldier){ // herramienta según rol
                    if(e.role==1){line(c,0xFF8D6E63,x+flip*0.43f,y+0.10f,x+flip*0.66f,y+0.44f,0.07f);
                        line(c,0xFFB0BEC5,x+flip*0.60f,y+0.38f,x+flip*0.78f,y+0.34f,0.07f);} // azada granjero
                    else if(e.role==2){line(c,0xFF8D6E63,x+flip*0.43f,y+0.10f,x+flip*0.62f,y-0.14f,0.07f);
                        rect(c,0xFF78909C,x+flip*0.52f-0.10f,y-0.30f,x+flip*0.52f+0.14f,y-0.12f);} // martillo
                    else if(e.role==4){line(c,0xFF6D4C41,x+flip*0.46f,y+0.30f,x+flip*0.46f,y-0.48f,0.06f);} // bastón explorador
                    else if(e.role==3){line(c,0xFF8D6E63,x+flip*0.43f,y+0.20f,x+flip*0.60f,y-0.52f,0.06f);
                        tri(c,0xFFECEFF1,x+flip*0.60f,y-0.70f,x+flip*0.52f,y-0.46f,x+flip*0.68f,y-0.46f);} // lanza patrulla
                }
                c.restore();
                // Icono de estado al zoom fuerte: hambre, huida, descanso, trabajo
                if(scale/fit()>3.2f){
                    String icon=e.sick>0?"🦠":e.state==5?"!":e.state==8?"Z":e.hunger>65?"🍞":e.state==1?"🍞":e.state==7?"⚔":"";
                    if(!icon.isEmpty()){
                        entPaint.setTextSize(0.62f);entPaint.setTextAlign(Paint.Align.CENTER);
                        entPaint.setColor(0xCCFFFFFF);c.drawCircle(x+0.55f,y-0.95f,0.34f,entPaint);
                        c.drawText(icon,x+0.55f,y-0.74f,entPaint);entPaint.setTextAlign(Paint.Align.LEFT);
                    }
                }
            }else if(e.type==8){
                // Barco medieval con vela y bandera del reino
                tri(c,0xFF6D4C41,x-0.62f,y+0.12f,x+0.62f,y+0.12f,x+0.38f,y+0.48f);
                tri(c,0xFF6D4C41,x-0.62f,y+0.12f,x-0.38f,y+0.48f,x+0.38f,y+0.48f);
                line(c,0xFF4E342E,x,y+0.16f,x,y-0.78f,0.09f);
                tri(c,0xFFFFF8E1,x,y-0.72f,x,y+0.02f,x+flip*0.52f,y-0.08f);
                tri(c,TRIBE_COLORS[e.tribe&3],x,y-0.82f,x,y-0.58f,x+flip*0.34f,y-0.70f);
            }else{
                drawAnimal(c,e,x,y+bob,flip,step);
            }
            if(e.sick>0)circ(c,0xFF76FF03,x+0.42f,y-0.55f,0.13f);
            if(e.hp<45){
                rect(c,0xAA000000,x-0.35f,y-1.02f,x+0.35f,y-0.92f);
                rect(c,e.hp<22?0xFFFF5252:0xFF69F0AE,x-0.33f,y-1.0f,x-0.33f+0.66f*Math.max(0,e.hp)/100f,y-0.94f);
            }
        }
        void drawAnimal(Canvas c,Ent e,float x,float y,int flip,float step){
            int body=e.type==1?0xFFFFFFFF:e.type==2?0xFF616161:e.type==3?0xFFBCAAA4:e.type==4?0xFFF8BBD0:
                e.type==5?0xFFFFF59D:e.type==6?0xFF5D4037:0xFFA1887F;
            float w=e.type==6?0.58f:e.type==3?0.54f:e.type==5?0.34f:0.46f;
            float h=e.type==6?0.42f:e.type==5?0.30f:0.34f;
            // Patas animadas
            line(c,0xFF4E342E,x-w*0.55f,y+h*0.55f,x-w*0.62f+step*0.06f,y+0.48f,0.09f);
            line(c,0xFF4E342E,x+w*0.45f,y+h*0.55f,x+w*0.52f-step*0.06f,y+0.48f,0.09f);
            entPaint.setColor(body);
            c.drawOval(new RectF(x-w,y-h,x+w,y+h),entPaint);
            float hx=x+flip*(w+0.12f),hy=y-h*0.55f;
            circ(c,body,hx,hy,e.type==5?0.18f:0.24f);
            if(e.type==1){ // oveja lanuda
                for(int i=0;i<7;i++)circ(c,0xFFFFFFFF,x-w+0.14f*i,y-h+((i%2)*0.12f),0.20f);
                circ(c,0xFF424242,hx,hy,0.17f);
            }else if(e.type==2){ // lobo
                tri(c,body,hx-0.16f,hy-0.16f,hx-0.05f,hy-0.42f,hx+0.05f,hy-0.14f);
                tri(c,body,hx+0.05f,hy-0.14f,hx+0.18f,hy-0.40f,hx+0.24f,hy-0.10f);
                tri(c,0xFF424242,hx+flip*0.12f,hy-0.05f,hx+flip*0.42f,hy+0.08f,hx+flip*0.10f,hy+0.16f);
                line(c,body,x-flip*w,y-h*0.4f,x-flip*(w+0.34f),y-h*0.85f,0.13f);
            }else if(e.type==3){ // vaca con manchas y cuernos
                circ(c,0xFF6D4C41,x-0.18f,y-0.08f,0.18f);circ(c,0xFF6D4C41,x+0.22f,y+0.10f,0.15f);
                line(c,0xFFFFF8E1,hx-0.18f,hy-0.16f,hx-0.34f,hy-0.34f,0.07f);
                line(c,0xFFFFF8E1,hx+0.18f,hy-0.16f,hx+0.34f,hy-0.34f,0.07f);
                entPaint.setColor(0xFFF8BBD0);c.drawOval(new RectF(hx-0.16f,hy+0.02f,hx+0.16f,hy+0.24f),entPaint);
            }else if(e.type==4){ // cerdo
                circ(c,0xFFF48FB1,hx+flip*0.16f,hy+0.05f,0.14f);
                tri(c,0xFFF48FB1,hx-0.14f,hy-0.14f,hx-0.04f,hy-0.34f,hx+0.08f,hy-0.12f);
                line(c,0xFFF48FB1,x-flip*w,y-h*0.5f,x-flip*(w+0.18f),y-h*0.82f,0.06f);
            }else if(e.type==5){ // gallina
                circ(c,0xFFFF5252,hx,hy-0.20f,0.11f);
                tri(c,0xFFFF9800,hx+flip*0.12f,hy-0.04f,hx+flip*0.38f,hy+0.05f,hx+flip*0.12f,hy+0.14f);
                tri(c,0xFFFFC53D,x-flip*w,y-h*0.4f,x-flip*(w+0.28f),y-h*1.15f,x-flip*(w-0.05f),y-h*0.75f);
            }else if(e.type==6){ // oso
                circ(c,body,hx-0.18f,hy-0.20f,0.13f);circ(c,body,hx+0.18f,hy-0.20f,0.13f);
                entPaint.setColor(0xFFBCAAA4);c.drawOval(new RectF(hx-0.16f,hy,hx+0.16f,hy+0.24f),entPaint);
            }else if(e.type==7){ // ciervo con cuernos
                line(c,0xFF8D6E63,hx-0.08f,hy-0.18f,hx-0.28f,hy-0.55f,0.06f);
                line(c,0xFF8D6E63,hx+0.08f,hy-0.18f,hx+0.28f,hy-0.55f,0.06f);
                line(c,0xFF8D6E63,hx-0.20f,hy-0.42f,hx-0.38f,hy-0.48f,0.05f);
                line(c,0xFF8D6E63,hx+0.20f,hy-0.42f,hx+0.38f,hy-0.48f,0.05f);
                circ(c,0xFFFFFFFF,x-0.15f,y-0.05f,0.07f);circ(c,0xFFFFFFFF,x+0.18f,y+0.08f,0.06f);
            }
            circ(c,0xFF263238,hx+flip*0.08f,hy-0.04f,0.04f);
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
