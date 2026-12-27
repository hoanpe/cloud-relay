package dev.mayrelay.ui;

import android.content.*;
import android.graphics.*;
import android.os.Build;
import android.text.*;
import android.view.*;
import android.widget.*;
import dev.mayrelay.model.*;
import dev.mayrelay.render.Adaptive;
import dev.mayrelay.render.Quality;
import dev.mayrelay.tracking.Pose;
import java.util.ArrayList;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Model library and camera controls. Store is internal, only the system picker opens documents. */
abstract class Panels extends LinkPanels {
    abstract void expressions(LinearLayout outer);
    void library(){
        var pair=add(page,row(),3);
        flex(pair,note(t("Mẫu và tệp trên máy","Built-ins and local files")),0);
        item(pair,main("plus",t("Nhập tệp","Import"),this::pick),10);
        tabs(page,new String[]{t("Avatar 2D","2D avatars"),t("Avatar 3D","3D avatars")},libraryTab,15,n->{libraryTab=n;render();});
        ArrayList<Catalog.Item> shown=new ArrayList<>();
        for(var i:items)if(i.three==(libraryTab==1))shown.add(i);
        int columns=width()<335?1:width()>590?3:2;
        int tile=Math.max(105,Math.min(260,(Math.min(width()-36,668)-12*(columns-1))/columns));
        LinearLayout line=null;
        for(int j=0;j<shown.size();j++){
            var i=shown.get(j);boolean on=active==i&&!diagnostic;
            if(j%columns==0){line=add(page,row(),14);line.setGravity(Gravity.TOP);}
            var cell=flex(line,col(),j%columns==0?0:11);cell.setBackground(border(PANEL,19,on?PURPLE:EDGE));
            var preview=put(cell,new FrameLayout(this),MATCH,tile,0,0,0);
            preview.setBackground(fill(i.three?0xffc2cbef:i==Catalog.NANG?0xfff5cd95:0xffb6adf1,18));
            preview.setClipToOutline(true);
            press(preview,i.three?0xffc2cbef:i==Catalog.NANG?0xfff5cd95:0xffb6adf1,18,()->choose(i,true));
            announce(preview,t("Chọn ","Select ")+catalog.name(i));
            var img=floatAt(preview,new ImageView(this),MATCH,MATCH,Gravity.CENTER,0,0);
            img.setScaleType(i.three?ImageView.ScaleType.CENTER_CROP:ImageView.ScaleType.FIT_CENTER);
            img.setImageDrawable(new android.graphics.drawable.ColorDrawable(0x12000000));
            if(thumbnails.containsKey(i.id))img.setImageBitmap(thumbnails.get(i.id));
            else io.execute(()->{
                Bitmap bitmap=catalog.thumbnail(i);
                ui.post(()->{
                    if(!alive()||!items.contains(i))return;
                    if(bitmap!=null){thumbnails.put(i.id,bitmap);img.setImageBitmap(bitmap);}
                    else if(img.isAttachedToWindow())floatAt(preview,new Glyph(this,"box",DEEP),46,46,Gravity.CENTER,0,0);
                });
            });
            if(on){
                var dot=new FrameLayout(this);dot.setBackground(fill(0xff241942,19));
                floatAt(dot,new Glyph(this,"check",MINT),17,17,Gravity.CENTER,0,0);
                floatAt(preview,dot,27,27,Gravity.TOP|Gravity.END,9,9);
            }
            var desc=add(cell,row(),0);desc.setPadding(dp(11),dp(11),dp(5),dp(11));
            var label=flex(desc,col(),0);
            String name=catalog.name(i);
            if((i==Catalog.HAIR_F||i==Catalog.HAIR_M)&&name.equals(i.original))name=i==Catalog.HAIR_F?t("Mẫu tóc nữ","Hair · Female"):t("Mẫu tóc nam","Hair · Male");
            var title=add(label,text(name,14,TEXT,true),0);
            title.setSingleLine();title.setEllipsize(TextUtils.TruncateAt.END);
            String source=i==Catalog.COSMIC?t("Nhẹ · CC0","Light · CC0"):i.three?"VRoid · CC0":"Mây · MIT";
            add(label,text(i.sample?source:t("Đã nhập","Imported"),11,DIM,false),4);
            item(desc,round("dots",t("Tùy chọn ","Options for ")+name,0,DIM,38,()->details(i)),2);
            label.setOnClickListener(v->choose(i,true));
        }
        if(line!=null&&shown.size()%columns!=0)for(int j=shown.size()%columns;j<columns;j++)flex(line,new Space(this),11);
        var info=add(page,row(),18);icon(info,"info",DIM,16,0);
        flex(info,note(libraryTab==0?t("Nhập .vstage gồm model.json và các lớp PNG. Tệp tối đa 16 MiB.",
                "Import a .vstage with model.json and PNG layers. Maximum 16 MiB."):
                t("Nhập .vrm hoặc ZIP ≤ 512 MiB chứa một VRM hoặc FBX có xương người và ảnh màu. Giữ ứng dụng mở khi chuyển FBX (tối đa 2 phút).",
                        "Import VRM or a ZIP up to 512 MiB with one VRM or rigged humanoid FBX and textures. Keep the app open for conversion (up to 2 minutes).")),8);
        add(page,small(t("Bản sao được lưu riêng trên điện thoại.","Copies are stored privately on this phone.")),10);
    }
    private void details(Catalog.Item i){
        dialog(catalog.name(i),(box,d)->{
            String credit=i==Catalog.COSMIC?"100Avatars R3":"VRoid Project";
            add(box,note(i.sample?(i.three?i.original+" · "+credit+" · CC0 1.0":"Cloud Relay · MIT"):
                    t("Bản sao cục bộ","Local copy")+" · "+i.type()),10);
            add(box,main("play",t("Xem trên trang chủ","Preview on Home"),()->{d.dismiss();choose(i,true);}),18);
            add(box,alt("edit",t("Đổi tên","Rename"),()->{
                d.dismiss();
                dialog(t("Đổi tên avatar","Rename avatar"),(form,f)->{
                    EditText name=add(form,input(t("Tên avatar","Avatar name"),false),15);
                    name.setText(catalog.name(i));name.selectAll();
                    add(form,main("check",t("Lưu tên","Save name"),()->{
                        try{catalog.rename(i,name.getText().toString());f.dismiss();render();}
                        catch(SafeInput.Invalid ex){name.setError(message("name"));}
                    }),14);
                });
            }),9);
            if(!i.sample)add(box,btn("delete",t("Xóa bản sao","Delete local copy"),DARK_RED,DANGER,()->{
                d.dismiss();
                dialog(t("Xóa avatar?","Delete avatar?"),(form,f)->{
                    add(form,note(t("Ứng dụng sẽ xóa bản sao và thiết lập của ","Remove the copy and settings for ")+catalog.name(i)+
                            t(". Tệp gốc được giữ nguyên.",". Your original file stays intact.")),14);
                    add(form,btn("delete",t("Xóa bản sao","Delete copy"),DARK_RED,DANGER,()->{f.dismiss();erase(i);}),16);
                    add(form,alt(null,t("Hủy","Cancel"),f::dismiss),8);
                });
            }),9);
        });
    }
    void studio(){
        if(diagnostic){
            add(page,main("back",t("Trở lại avatar","Return to avatar"),()->choose(active==null?Catalog.SUONG:active,false)),14);
            return;
        }
        tabs(page,new String[]{t("Khuôn mặt","Face"),t("Góc máy","Camera"),t("Phông nền","Backdrop")},studioTab,9,n->{studioTab=n;render();});
        if(stage==null||active==null)return;
        if(studioTab==0)faceControls();else if(studioTab==1)framing();else backdrop();
    }
    private void faceControls(){
        var box=card(page,12);
        cameraSwitch=toggle(box,t("Theo dõi khuôn mặt","Face tracking"),
                t("Xử lý trên điện thoại","Processed on this phone"),tracking,on->{if(on!=tracking)setTracking(on);});
        statusLine=add(box,note(""),8);
        add(box,alt("scan",t("Hiệu chỉnh tư thế","Calibrate neutral pose"),()->{
            if(!tracking){toast(t("Bật camera trước.","Turn on the camera first."));return;}
            boolean ok=stage.motion.calibrate(android.os.SystemClock.elapsedRealtime());
            toast(ok?t("Đã lưu tư thế thẳng","Neutral pose set"):t("Nhìn thẳng vào camera rồi thử lại.","Face the camera and try again."));
        }),14);
        add(box,small(t("Nhìn thẳng, mở mắt và khép miệng khi hiệu chỉnh.",
                "Look straight ahead with eyes open and mouth closed.")),9);
        range(box,t("Độ nhạy","Sensitivity"),25,250,stage.motion.sensitivity*100,45,"%",0,
                x->stage.motion.sensitivity=x/100,()->pref.edit().putFloat("sensitivity",stage.motion.sensitivity).apply());
        range(box,t("Làm mượt","Smoothing"),0,100,stage.motion.smoothing*100,50,"%",0,
                x->stage.motion.smoothing=x/100,()->pref.edit().putFloat("smoothing",stage.motion.smoothing).apply());
        rule(box,6);
        var fast=toggle(box,t("Ưu tiên độ trễ thấp","Prefer low latency"),
                t("Dùng ảnh nhỏ hơn từ lần bật camera kế tiếp.","Smaller input on the next camera start."),camera.fast,
                on->{camera.fast=on;pref.edit().putBoolean("fast",on).apply();});
        h2(page,t("Biểu cảm","Expressions"),16);expressions(page);
    }
    private void framing(){
        var box=card(page,12);add(box,label(modelName()),0);
        if(active.three)toggle(box,t("Toàn thân","Full body"),t("Lấy khung từ đầu tới chân","Frame from head to feet"),scene.fullBody,on->{scene.fullBody=on;keepScene();});
        range(box,t("Kích thước","Size"),45,175,scene.size*100,130,"%",0,x->scene.size=x/100,this::keepScene);
        range(box,t("Khoảng cách","Distance"),.65f,2f,scene.distance,54,"×",2,x->scene.distance=x,this::keepScene);
        range(box,t("Vị trí ngang","Horizontal"),-55,55,scene.offsetX*100,110,"%",0,x->scene.offsetX=x/100,this::keepScene);
        range(box,t("Vị trí dọc","Vertical"),-50,50,scene.offsetY*100,100,"%",0,x->scene.offsetY=x/100,this::keepScene);
        float max=active.three?180:36;
        range(box,t("Góc xoay","Orbit"),-max,max,(float)Math.toDegrees(scene.pan),(int)max*2,"°",0,
                x->scene.pan=(float)Math.toRadians(x),this::keepScene);
        range(box,t("Góc nghiêng","Tilt"),-32,32,(float)Math.toDegrees(scene.tilt),64,"°",0,
                x->scene.tilt=(float)Math.toRadians(x),this::keepScene);
        rule(box,10);
        if(active.three){
            range(box,t("Độ sáng","Brightness"),50,155,scene.light*100,105,"%",0,x->scene.light=x/100,this::keepScene);
            range(box,t("Hướng sáng","Light direction"),-100,100,scene.lightX*100,100,"%",0,
                    x->scene.lightX=x/100,this::keepScene);
        }
        toggle(box,t("Chuyển động phụ","Secondary motion"),active.three?t("Tóc và phụ kiện","Hair and accessories"):
                t("Tóc và nhịp thở","Hair and breathing"),scene.effects,on->{scene.effects=on;keepScene();});
        add(page,alt("reset",t("Đặt lại góc máy và hiệu ứng","Reset camera and effects"),()->{
            scene.offsetX=scene.offsetY=scene.pan=scene.tilt=0;
            scene.size=scene.distance=scene.light=1;scene.lightX=-.36f;scene.effects=true;
            keepScene();render();
        }),12);
    }
    private void backdrop(){
        var box=card(page,12);
        var header=add(box,row(),0);flex(header,label(t("Màu nền","Background")),0);
        String hex=fmt("#%06X",scene.color&0xffffff);
        item(header,badge(hex,PURPLE,PLUM),6);
        var palette=add(box,row(),17);
        int[] colors={0xff00ed44,0xff005aff,0xff00ff00,0xff8b85bc,0xffffcabc,0xff171827};
        for(int i=0;i<colors.length;i++){
            int color=colors[i];FrameLayout item=put(palette,new FrameLayout(this),0,45,1,i==0?0:7,0);
            boolean on=color==scene.color;
            if(on)floatAt(item,new Glyph(this,"check",i==1||i==5?TEXT:DEEP),22,22,Gravity.CENTER,0,0);
            press(item,color,14,()->{scene.color=color;keepScene();render();});
            item.setSelected(on);announce(item,fmt("#%06X",color&0xffffff));
        }
        var line=add(box,row(),16);
        var color=flex(line,input("#RRGGBB",false),0);color.setText(hex);color.setSelectAllOnFocus(true);
        item(line,main("check",t("Áp dụng","Apply"),()->{
            String value=color.getText().toString().trim();
            if(!value.matches("#?[a-fA-F0-9]{6}")){color.setError("#RRGGBB");return;}
            scene.color=Color.parseColor(value.startsWith("#")?value:"#"+value);
            keyboardOff();keepScene();render();
        }),9);
        h2(page,"Chroma Key",20);
        add(page,note(t("Trong OBS, mở Bộ lọc của nguồn Trình duyệt, thêm Chroma Key và chọn màu tùy chỉnh trùng mã ở trên. Tránh màu trùng tóc hoặc trang phục.",
                "In OBS, open the Browser Source filters, add Chroma Key and set its custom color to the hex value above. Avoid colors in hair or clothing.")),7);
        add(page,small(t("Video truyền màu nền đặc. Không có kênh alpha.","The video carries an opaque background. No alpha channel.")),10);
    }
}
