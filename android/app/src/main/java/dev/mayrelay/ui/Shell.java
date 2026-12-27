package dev.mayrelay.ui;

import android.Manifest;
import android.app.ActivityManager;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import dev.mayrelay.R;
import dev.mayrelay.model.*;
import dev.mayrelay.model.vrm.VrmAvatar;
import dev.mayrelay.net.*;
import dev.mayrelay.render.*;
import dev.mayrelay.tracking.FaceCamera;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;

/** Lifecycle, local state, network controls and a single persistent preview surface. */
public abstract class Shell extends Kit {
    static final int HOME=0,LIBRARY=1,STUDIO=2,PC=3,SETTINGS=4,STATS=5;
    static final String[] ICONS={"home","library","studio","pc","settings"};
    private static final int DOC=101,CAM=103;
    final ExecutorService io=Executors.newSingleThreadExecutor(r->new Thread(r,"May-Assets"));
    final Handler ui=new Handler(Looper.getMainLooper());
    final ActivityManager.MemoryInfo memory=new ActivityManager.MemoryInfo();
    final Adaptive.Load metrics=new Adaptive.Load();
    final Adaptive adaptive=new Adaptive(Adaptive.BALANCED);
    final Map<String,Bitmap> thumbnails=new HashMap<>();
    final List<Catalog.Item> items=new ArrayList<>();
    ActivityManager am;
    PowerManager power;
    Catalog catalog;
    Catalog.Item active;
    Scene scene=new Scene();
    DeviceProfile profile;
    Stage stage;
    Relay relay;
    FaceCamera camera;
    SharedPreferences pref;
    Quality target=Quality.BALANCED;
    int selected=HOME,studioTab,libraryTab,customHeight,customFps,customRate,backTo=HOME;
    boolean foreground,loading,tracking,full,diagnostic;
    String mode,problem="",error="",format="",ip="",code="",lastStatus="";
    int triangles,temperature=-1,battery=-1,thermal=-1,previewH;
    long pssKiB=-1,number,frameCount;
    boolean lowMemory;
    private int previousWidth,previousHeight,previewWidth;
    LinearLayout root,top,page,nav,body;
    ScrollView scroll;
    TextureView preview;
    FrameLayout hero;
    TextView fpsText,linkText,videoText,modelText,statusLine,alert;
    TextView liveState,linkDesc,matchCode,info,info2,nowQuality;
    LinearLayout cameraButton,connectButton;
    EditText pcIP,pcCode;
    Switch cameraSwitch;
    final List<Runnable> bindings=new ArrayList<>();
    private final Runnable tick=this::tick;
    private final Runnable rebuild=this::render;
    private int turn;
    private volatile boolean closing;

    String modelName(){
        if(!diagnostic&&(active==Catalog.HAIR_F||active==Catalog.HAIR_M)&&catalog.name(active).equals(active.original)){
            return active==Catalog.HAIR_F?t("Mẫu tóc nữ","Hair · Female"):t("Mẫu tóc nam","Hair · Male");
        }
        return diagnostic?t("Kiểm tra khung hình","Frame test"):
                active==null?t("Đang mở…","Opening…"):catalog.name(active);
    }
    String[] labels(){return new String[]{t("Trang chủ","Home"),t("Thư viện","Library"),"Studio",
            t("Kết nối","Connect"),t("Cài đặt","Settings"),t("Thống kê","Statistics")};}
    boolean alive(){return !closing&&!isFinishing()&&!isDestroyed();}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        pref=getSharedPreferences("ui",MODE_PRIVATE);
        vi=pref.getBoolean("vi",true);
        am=getSystemService(ActivityManager.class);power=getSystemService(PowerManager.class);
        mode=pref.getString("mode","auto");
        customHeight=pref.getInt("height",720);customFps=pref.getInt("fps",30);customRate=pref.getInt("rate",2500);
        full=pref.getBoolean("full",false);ip=pref.getString("ip","");
        catalog=new Catalog(this);
        items.add(Catalog.SUONG);items.add(Catalog.NANG);items.add(Catalog.HAIR_F);items.add(Catalog.HAIR_M);items.add(Catalog.COSMIC);
        getWindow().setDecorFitsSystemWindows(false);
        if(Build.VERSION.SDK_INT>=33)getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,this::back);
        root=col();root.setBackgroundColor(BG);root.setFocusableInTouchMode(true);
        root.setOnApplyWindowInsetsListener((v,ins)->{
            var bars=ins.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
            v.setPadding(bars.left,bars.top,bars.right,bars.bottom);
            nav.setVisibility(ins.isVisible(WindowInsets.Type.ime())?View.GONE:View.VISIBLE);
            return ins;
        });
        top=add(root,row(),0);
        body=put(root,col(),MATCH,0,1,0,0);
        hero=add(body,new FrameLayout(this),0);
        hero.setBackground(fill(PANEL,23));hero.setClipToOutline(true);
        preview=floatAt(hero,new TextureView(this),MATCH,MATCH,Gravity.CENTER,0,0);
        preview.setOpaque(true);
        scroll=put(body,new ScrollView(this),MATCH,0,1,0,0);
        scroll.setVerticalScrollBarEnabled(false);scroll.setFillViewport(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        page=col();scroll.addView(page);page.setPadding(0,0,0,dp(26));
        nav=add(root,row(),0);nav.setBackgroundColor(0xff181823);pad(nav,4,6);
        root.addOnLayoutChangeListener((v,x,y,r,b,x0,y0,r0,b0)->{
            if((r-x)!=previousWidth||b-y!=previousHeight){
                previousWidth=r-x;previousHeight=b-y;
                ui.removeCallbacks(rebuild);ui.post(rebuild);
            }
        });
        setContentView(root);render();
        io.execute(()->{
            try{
                DeviceProfile d=new DeviceProfile(this);
                Stage ready=new Stage(getApplicationContext(),e->ui.post(()->{
                    if(alive()){problem="gpu";render();}
                }));
                List<Catalog.Item> models=catalog.list();
                String id=catalog.active();
                ui.post(()->{
                    if(!alive()){ready.close();return;}
                    items.clear();items.addAll(models);profile=d;
                    stage=ready;relay=new Relay(stage);
                    stage.motion.sensitivity=pref.getFloat("sensitivity",1);
                    stage.motion.smoothing=pref.getFloat("smoothing",.45f);
                    camera=new FaceCamera(this,stage.motion,()->getDisplay().getRotation()*90);
                    stage.attach(preview);stage.setVisible(foreground);
                    camera.fast=pref.getBoolean("fast",true);
                    applyQuality(false);
                    Catalog.Item start=Catalog.SUONG;
                    for(var item:items)if(item.id.equals(id)){start=item;break;}
                    choose(start,false);render();
                });
            }catch(RuntimeException|LinkageError|OutOfMemoryError e){
                ui.post(()->{if(alive()){problem="start";render();}});
            }
        });
    }

    @Override public void onConfigurationChanged(android.content.res.Configuration c){
        super.onConfigurationChanged(c);ui.removeCallbacks(rebuild);ui.post(rebuild);
    }
    @Override protected void onStart(){
        super.onStart();foreground=true;
        if(stage!=null)stage.setVisible(true);
        ui.removeCallbacks(tick);ui.post(tick);
    }
    @Override protected void onStop(){
        foreground=false;ui.removeCallbacks(tick);
        if(stage!=null){
            stage.setVisible(false);relay.stop();camera.enable(false);tracking=false;
        }
        code="";
        if(pcCode!=null)pcCode.getText().clear();
        setAwake(false);
        super.onStop();
    }
    @Override protected void onDestroy(){
        closing=true;ui.removeCallbacksAndMessages(null);
        io.shutdownNow();
        if(camera!=null)camera.close();if(relay!=null)relay.destroy();
        thumbnails.clear();
        super.onDestroy();
    }
    private boolean awake;
    void setAwake(boolean next){
        if(awake==next)return;awake=next;
        if(next)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
    private void back(){
        keyboardOff();
        if(selected==STATS)go(backTo);else if(selected!=HOME)go(HOME);
        else moveTaskToBack(true);
    }
    @SuppressWarnings("deprecation") @Override public void onBackPressed(){back();}
    void go(int screen){
        keyboardOff();if(screen==STATS&&selected!=STATS)backTo=selected;
        selected=screen;render();
    }
    void language(){
        vi=!vi;pref.edit().putBoolean("vi",vi).apply();render();
    }
    void keepScene(){
        if(active!=null&&!diagnostic)catalog.save(active,scene);
    }
    void applyQuality(boolean reload){
        if(profile==null||stage==null)return;
        pref.edit().putString("mode",mode).putInt("height",customHeight).putInt("fps",customFps).putInt("rate",customRate).apply();
        adaptive.reset(Adaptive.level(mode,profile.recommended));
        Quality q=mode.equals("custom")?new Quality(customHeight,customFps,customRate):adaptive.current();
        int old=Adaptive.texture(target);
        updateTarget(q);
        if(reload&&old!=Adaptive.texture(q)&&!loading&&active!=null&&!diagnostic)choose(active,false);
    }
    void updateTarget(Quality value){
        target=value;stage.setQuality(value);camera.rate=Adaptive.tracking(value);
    }
    void setTracking(boolean on){
        if(camera==null||!foreground)return;
        if(on&&checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{Manifest.permission.CAMERA},CAM);return;
        }
        tracking=on;camera.enable(on);
        setAwake(on||relay.busy());
        if(on)error="";
        refresh();
    }
    @Override public void onRequestPermissionsResult(int request,String[] names,int[] result){
        super.onRequestPermissionsResult(request,names,result);
        if(request!=CAM)return;
        if(result.length>0&&result[0]==PackageManager.PERMISSION_GRANTED)setTracking(true);
        else{tracking=false;error="permission";refresh();toast(message(error));}
    }
    void pick(){
        if(loading||stage==null){toast(message("loading"));return;}
        Runnable launch=()->{
            Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("*/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            i.putExtra(Intent.EXTRA_LOCAL_ONLY,true);
            try{startActivityForResult(i,DOC);}catch(ActivityNotFoundException ex){toast(message("picker"));}
        };
        if(relay.busy()||tracking)dialog(t("Mở bộ chọn tệp","Open file picker"),(box,d)->{
            add(box,note(t("Camera và đường truyền sẽ dừng khi bạn rời ứng dụng để chọn tệp.",
                    "The camera and video link will stop when you leave the app to choose a file.")),14);
            add(box,main("plus",t("Chọn tệp","Choose file"),()->{d.dismiss();launch.run();}),18);
        });else launch.run();
    }
    @Override public void onActivityResult(int req,int code,Intent result){
        super.onActivityResult(req,code,result);
        if(req==DOC&&code==RESULT_OK&&result!=null){
            Uri uri=result.getData();
            if(uri==null||!"content".equalsIgnoreCase(uri.getScheme())){toast(message("format"));return;}
            toast(t("Đang nhập mẫu. Giữ ứng dụng mở cho đến khi hiện avatar.","Importing. Keep the app open until the avatar appears."));
            open(null,uri,true);
        }
    }
    void choose(Catalog.Item next,boolean home){open(next,null,home);}
    void open(Catalog.Item next,Uri uri,boolean home){open(next,uri,home,null);}
    private void open(Catalog.Item next,Uri uri,boolean home,String selected){
        if(loading||stage==null){toast(message("loading"));return;}
        int cap=Math.min(stage.textureLimit(),Adaptive.texture(target));
        loading=true;error="";refresh();
        io.execute(()->{
            try{
                Catalog.Loaded loaded;
                if(uri!=null){
                    try(var input=getContentResolver().openInputStream(uri)){loaded=catalog.add(input,cap,selected);}
                }else loaded=next==null?null:catalog.open(next,cap);
                if(closing){if(loaded!=null)loaded.avatar.close();return;}
                Scene options=loaded==null?new Scene():loaded.scene;
                stage.show(loaded==null?null:loaded.avatar,options,e->ui.post(()->{
                    if(!alive())return;
                    loading=false;
                    if(loaded!=null&&uri!=null)items.add(loaded.item);
                    if(!e.isEmpty()){onLoadError(e,next);return;}
                    diagnostic=loaded==null;
                    if(loaded!=null){
                        active=loaded.item;catalog.select(active);
                        libraryTab=active.three?1:0;
                        if(loaded.avatar instanceof VrmAvatar vrm){
                            format=vrm.legacy?"VRM 0.x":"VRM 1.0";triangles=vrm.triangles();
                        }else{format="2D";triangles=0;}
                        if(uri!=null)capture(active);
                    }else {format="TEST";triangles=0;}
                    scene=options;adaptive.warmup();
                    if(home)go(HOME);else render();
                }));
            }catch(Catalog.Candidates choices){
                ui.post(()->{
                    if(!alive())return;
                    loading=false;refresh();
                    dialog(t("Chọn mẫu trong ZIP","Choose an avatar in ZIP"),(box,d)->{
                        for(String path:choices.paths){
                            String display=path.replaceAll("[\\p{Cc}\\p{Cf}]"," ");
                            add(box,alt("plus",display,()->{
                                d.dismiss();open(next,uri,home,path);
                            }),8);
                        }
                    });
                });
            }catch(OutOfMemoryError ex){ui.post(()->onLoadError("memory",next));}
            catch(Exception ex){
                String key=ex instanceof SafeInput.Invalid v?v.code:ex instanceof SecurityException?"read":
                        ex instanceof org.json.JSONException?"json":"read";
                ui.post(()->onLoadError(key,next));
            }
        });
    }
    private void capture(Catalog.Item item){
        stage.thumbnail(image->{
            if(image==null)return;
            try{
                io.execute(()->{
                    try{catalog.writePreview(item,image);}
                    catch(IOException ignored){}
                    ui.post(()->{if(alive()&&items.contains(item))thumbnails.put(item.id,image);});
                });
            }catch(RejectedExecutionException ignored){image.recycle();}
        });
    }
    private void onLoadError(String code,Catalog.Item next){
        if(!alive())return;
        loading=false;error=code;toast(message(code));
        if(active==null&&next!=Catalog.SUONG)choose(Catalog.SUONG,false);
        render();
    }
    void erase(Catalog.Item i){
        if(loading||i.sample)return;
        loading=true;
        io.execute(()->{
            try{
                catalog.remove(i);
                ui.post(()->{
                    if(!alive())return;
                    loading=false;items.remove(i);thumbnails.remove(i.id);
                    if(active==i){active=null;choose(i.three?Catalog.HAIR_F:Catalog.SUONG,false);}
                    render();
                });
            }catch(IOException ex){ui.post(()->onLoadError("storage",i));}
        });
    }

    void tick(){
        if(!foreground||!alive())return;
        if(stage!=null&&relay!=null){
            boolean busy=relay.busy();
            if(tracking&&Set.of("camera_error","permission","tracker","no_camera").contains(camera.status)){
                tracking=false;error=camera.status;
            }
            setAwake(tracking||busy);
            frameCount=stage.count();
            if(stage.measuring&&number%5==0)recordMetrics();
            if(number++%4==0){
                am.getMemoryInfo(memory);
                lowMemory=memory.lowMemory||memory.availMem<memory.threshold*1.23;
                thermal=power.getCurrentThermalStatus();
                Intent i=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                if(i!=null){
                    int level=i.getIntExtra(BatteryManager.EXTRA_LEVEL,-1),scale=i.getIntExtra(BatteryManager.EXTRA_SCALE,100);
                    battery=level>=0&&scale>0?Math.round(100f*level/scale):-1;
                    temperature=i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,-1);
                }
                if(selected==STATS)io.execute(()->{
                    long n=Debug.getPss();ui.post(()->pssKiB=n);
                });
            }
            VideoStats v=relay.stats();
            metrics.delivered=stage.fps();metrics.gpuMs=stage.gpuMs();metrics.lowMemory=lowMemory;
            metrics.thermal=thermal;metrics.rtt=v.rtt;metrics.loss=v.loss;metrics.encoded=v.fps;
            metrics.live="live".equals(relay.state());metrics.encoderHeight=v.height;
            metrics.receiveFps=v.receiveFps;metrics.receiveMs=v.receiveMs;
            if(!loading&&adaptive.tick(metrics,target,"auto".equals(mode)))updateTarget(adaptive.current());
            if(!lastStatus.equals(relay.state())){
                lastStatus=relay.state();
                if("confirm".equals(lastStatus)){
                    code="";pref.edit().putString("ip",ip).apply();
                }
                if(selected==PC)render();
            }
        }
        refresh();
        ui.postDelayed(tick,1000);
    }
    private long startedWriting;
    private void recordMetrics(){
        var v=relay.stats();
        boolean append=startedWriting!=0;
        long t=SystemClock.elapsedRealtime();
        if(!append)startedWriting=t;
        String details=fmt("%d,%s,%d,%d,%d,%.3f,%.3f,%d,%d,%d,%d,%d,%s,%d,%d,%.1f,%d,%d,%s,%s,%d,%d,%d,%d,%.5f",
                t-startedWriting,format.replace(' ','_'),target.height,stage.fps(),frameCount,stage.gpuMs(),
                stage.drawMs(),camera.actual,camera.inferenceMs,camera.inputAge,camera.conversionMs,camera.frameRate,
                camera.status,v.width,v.height,v.fps,v.encoded,v.kbps,v.codec,v.encoder.replace(',','_'),
                temperature,battery,thermal,v.rtt,v.loss);
        io.execute(()->{
            long pss=Debug.getPss();
            var out=new java.io.File(getCacheDir(),"may-timing.csv");
            try(var log=new java.io.FileWriter(out,append&&out.length()<2_000_000)){
                if(!append||out.length()==0)log.write("elapsed_ms,format,target_h,fps,frames,gpu_ms,draw_ms,track_hz,process_ms,input_age_ms,convert_ms,camera_fps_cap,tracking,enc_w,enc_h,enc_fps,encoded,kbps,codec,encoder,battery_tenths_c,battery_pct,thermal,rtt_ms,loss,pss_kib\n");
                log.write(details+","+pss+"\n");
            }catch(IOException ignored){}
        });
    }
    abstract void render();
    abstract void refresh();
    abstract String message(String key);
}
