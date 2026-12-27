package dev.mayrelay.ui;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.*;
import android.widget.*;
import dev.mayrelay.model.SafeInput;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static dev.mayrelay.ui.Kit.*;

/** Read the installed notices offline. Virtualize long agency and library notices on low-memory devices. */
final class Notices {
    static void open(Shell a){
        a.io.execute(()->{
            try{
                var titles=new LinkedHashMap<String,String>();
                titles.put("notices/THIRD_PARTY_NOTICES.md",a.t("Nguồn và giấy phép","Credits and terms"));
                titles.put("notices/LICENSE","Cloud Relay · MIT");
                titles.put("2d/LICENSE.txt","Sương & Nắng · MIT");
                titles.put("3d/LICENSE.txt","VRoid & 100Avatars R3");
                titles.put("3d/CC0-1.0.txt","CC0 1.0 Universal");
                titles.put("notices/three-js.txt","Three.js · MIT");
                titles.put("notices/fflate.txt","fflate · MIT");
                titles.put("notices/webrtc-notices.md","WebRTC · BSD");
                titles.put("notices/webrtc-sdk.txt","WebRTC SDKs · MIT");
                titles.put("notices/apache-2.0.txt","MediaPipe · Apache 2.0");
                String[] names=a.getAssets().list("notices");
                if(names!=null){
                    Arrays.sort(names,String.CASE_INSENSITIVE_ORDER);
                    for(String name:names)titles.putIfAbsent("notices/"+name,name);
                }
                a.ui.post(()->{
                    if(!a.alive())return;
                    a.dialog(a.t("Giấy phép","Licenses"),(body,d)->
                        titles.forEach((path,title)->a.add(body,a.alt(null,title,()->load(a,path,title)),9)));
                });
            }catch(IOException e){failed(a);}
        });
    }
    private static void failed(Shell a){
        a.ui.post(()->{if(a.alive())a.toast(a.t("Không đọc được giấy phép.","License unavailable."));});
    }
    private static void load(Shell a,String file,String title){
        a.io.execute(()->{
            try(var in=a.getAssets().open(file)){
                String text=new String(SafeInput.read(in,3*1024*1024),StandardCharsets.UTF_8);
                var blocks=new ArrayList<String>();
                for(int start=0;start<text.length();){
                    int end=Math.min(text.length(),start+1350);
                    if(end<text.length()){
                        int newline=text.lastIndexOf('\n',end-1);
                        if(newline>start+300)end=newline+1;
                        if(Character.isHighSurrogate(text.charAt(end-1)))end--;
                    }
                    blocks.add(text.substring(start,end));start=end;
                }
                a.ui.post(()->{if(a.alive())display(a,title,blocks);});
            }catch(IOException e){failed(a);}
        });
    }
    private static void display(Shell a,String title,List<String> blocks){
        var d=new Dialog(a);d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        var body=a.col();body.setBackground(a.fill(PANEL,22));a.pad(body,18,16);
        var top=a.add(body,a.row(),0);
        a.flex(top,a.text(title,17,TEXT,true),0);
        a.item(top,a.round("close",a.t("Đóng","Close"),ALT,DIM,42,d::dismiss),6);
        ListView list=a.put(body,new ListView(a),MATCH,0,1,0,13);
        list.setDivider(null);list.setFastScrollEnabled(true);
        list.setAdapter(new BaseAdapter(){
            public int getCount(){return blocks.size();}
            public String getItem(int i){return blocks.get(i);}
            public long getItemId(int i){return i;}
            public boolean isEnabled(int i){return false;}
            public boolean areAllItemsEnabled(){return false;}
            public View getView(int i,View v,ViewGroup group){
                TextView text=v instanceof TextView?(TextView)v:a.note("");
                text.setText(getItem(i));return text;
            }
        });
        d.setContentView(body);
        var win=d.getWindow();
        if(win!=null)win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        d.show();
        if(win!=null)win.setLayout(a.dp(Math.min(530,(int)(a.width()*.93f))),a.dp((int)(a.height()*.82f)));
    }
}
