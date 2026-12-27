package dev.mayrelay.ui;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import dev.mayrelay.R;
import dev.mayrelay.render.Adaptive;
import dev.mayrelay.render.Quality;

/** The UI is never part of the encoded texture. */
public class Dashboard extends Panels {
    @Override String message(String key){
        return switch(key){
            case "loading" -> t("Đang mở avatar…","Opening avatar…");
            case "no_camera" -> t("Không tìm thấy camera trước tương thích.","No compatible front camera found.");
            case "camera_error" -> t("Không mở được camera. Đóng ứng dụng đang dùng camera rồi thử lại.","Camera unavailable. Close other camera apps and retry.");
            case "tracker" -> t("Không khởi động được bộ theo dõi khuôn mặt.","Face tracking failed to start on this device.");
            case "permission" -> t("Cần quyền camera để theo dõi. Bạn có thể cấp trong cài đặt Android.","Allow the camera in Android settings for face tracking.");
            case "storage" -> t("Không thể lưu. Kiểm tra dung lượng trống.","Cannot save. Check storage space.");
            case "read","picker" -> t("Không đọc được tệp. Hãy chọn một bản sao trên máy.","Cannot read that file. Choose a local copy.");
            case "library" -> t("Đã đủ 64 mẫu nhập. Xóa một bản sao để tiếp tục.","64 imported avatars reached. Remove a copy to import another.");
            case "name" -> t("Dùng tên từ 1 đến 48 ký tự, bỏ ký tự điều khiển.","Use 1–48 characters without control characters.");
            case "start" -> t("Không khởi tạo được WebRTC hoặc OpenGL trên máy này.","WebRTC or OpenGL could not start on this device.");
            case "gpu" -> t("GPU không tải được mẫu. Thử chế độ Eco.","The GPU could not load this avatar. Try Eco.");
            case "no_avatar" -> t("Gói Unity không có FBX nhân vật. Hãy chọn gói avatar gốc.","No binary FBX in the Unity package. Select the original avatar archive.");
            case "zip_size" -> t("ZIP vượt 512 MiB. Hãy chọn riêng tệp VRM.","ZIP exceeds 512 MiB. Select a VRM directly.");
            case "zip_many" -> t("Có nhiều mẫu trong ZIP. Hãy đóng gói mỗi mẫu riêng.","Multiple models found. Use one avatar per ZIP.");
            case "zip_format" -> t("ZIP cần có VRM, FBX hoặc model.json của gói 2D.","ZIP needs a VRM, FBX or 2D model.json.");
            case "fbx" -> t("Không chuyển được FBX. Kiểm tra bộ xương người hoặc xuất VRM trước.","Cannot convert FBX. Check the humanoid rig or export VRM first.");
            case "pack_size" -> t("ZIP vượt 16 MiB cho mẫu 2D. Với 3D, giải nén và chọn .vrm. Nếu chỉ có FBX hoặc Blender, cần xuất sang VRM trước.","ZIP exceeds the 16 MiB 2D limit. For 3D, extract and select a .vrm file or export FBX/Blender to VRM first.");
            case "vrm_size" -> t("Tệp VRM quá lớn cho máy này. Giảm độ phân giải ảnh nhúng rồi xuất lại.","VRM exceeds the device file limit. Reduce embedded textures and export again.");
            case "memory","complex","size" -> t("Mẫu vượt giới hạn dung lượng hoặc bộ nhớ. Giảm số lớp, lưới hoặc kích thước ảnh.",
                    "This model exceeds file or memory limits. Reduce layers, geometry or textures.");
            case "external","path","extension" -> t("Tệp có đường dẫn ngoài hoặc phần mở rộng chưa hỗ trợ.","External files or unsupported extensions were found.");
            case "texture","uv" -> t("Kiểm tra kích thước, tọa độ UV và ảnh PNG/JPEG nhúng.","Check UVs, dimensions and embedded PNG/JPEG images.");
            case "humanoid","hierarchy","joint","skin","weights" -> t("Bộ xương hoặc trọng số VRM không hợp lệ.","Invalid VRM skeleton or skin weights.");
            case "format","vrm","version" -> t("Chọn gói .vstage hoặc VRM 1.0 / 0.x tự chứa.","Choose a .vstage pack or a self-contained VRM 1.0 / 0.x.");
            case "idle" -> t("Chưa kết nối","Not connected");
            case "ip" -> t("Nhập địa chỉ IPv4 nội bộ trên bảng điều khiển PC.","Enter the private IPv4 address on your PC.");
            case "invalid_pin" -> t("Mã không đúng hoặc đã hết hạn. Kiểm tra mã mới trên PC.","Incorrect or expired code. Check the new code on your PC.");
            case "slow_down" -> t("Quá nhiều lần thử. Chờ 30 giây và nhập mã mới.","Too many attempts. Wait 30 seconds and use a new code.");
            case "busy" -> t("PC đang ghép với máy khác. Ngắt thiết bị cũ trên PC.","Receiver busy. Disconnect the other phone on the PC.");
            case "expired" -> t("Phiên đã kết thúc hoặc bị từ chối. Hãy ghép lại.","Session closed or declined. Pair again.");
            case "network" -> t("Không tới được PC. Kiểm tra Wi-Fi, IPv4 và tường lửa Windows.","PC unreachable. Check Wi-Fi, IPv4 and the Windows firewall.");
            case "identity" -> t("Danh tính PC đã thay đổi. Kiểm tra PC rồi ghép lại.","PC identity changed. Check the receiver and pair again.");
            case "rtc" -> t("Không tạo được luồng WebRTC. Kiểm tra OBS và mạng LAN.","Could not start WebRTC. Check OBS and your LAN.");
            case "pairing" -> t("Đang liên hệ PC…","Contacting PC…");
            case "confirm" -> t("Xác nhận trên PC","Confirm on PC");
            case "negotiating" -> t("Đang mở video…","Starting video…");
            case "retry" -> t("Đang kết nối lại…","Reconnecting…");
            case "waiting" -> t("Đã ghép · Đang chờ OBS","Paired · Waiting for OBS");
            case "live" -> t("Đang gửi video","Sending video");
            case "face" -> t("Đã nhận khuôn mặt","Face detected");
            case "search" -> t("Đang tìm khuôn mặt","Looking for a face");
            case "opening" -> t("Đang bật camera…","Starting camera…");
            case "off" -> t("Camera tắt","Camera off");
            case "" -> "";
            default -> t("Không thể mở tệp này. Kiểm tra cấu trúc và dữ liệu.","Cannot open this file. Check its structure and data.")+" ("+key+")";
        };
    }
    private String pressure(String key){
        String cause=switch(key){
            case "heat" -> t("Máy đang nóng","Thermal pressure");
            case "gpu" -> t("GPU đang bận","High GPU time");
            case "fps" -> t("FPS giảm","Frame rate low");
            case "memory" -> t("Sắp hết RAM","Low memory");
            case "encoder" -> t("Bộ mã hóa đang chậm","Encoder falling behind");
            case "receiver" -> t("PC nhận hình không kịp","PC is falling behind");
            default -> t("Mạng không ổn định","Unstable link");
        };
        return cause+" · "+(mode.equals("auto")?t("Auto đang điều chỉnh","Auto tuning active"):
                t("Thử giảm chất lượng","Try lowering quality"));
    }
    @Override void render(){
        if(root==null||!alive())return;
        int offset=scroll.getScrollY();
        int prev=lastPage;lastPage=selected;
        bindings.clear();top.removeAllViews();nav.removeAllViews();page.removeAllViews();
        if(hero.getChildCount()>1)hero.removeViews(1,hero.getChildCount()-1);
        pcCode=pcIP=null;cameraSwitch=null;cameraButton=connectButton=null;
        liveState=linkDesc=matchCode=info=info2=nowQuality=null;
        linkText=videoText=modelText=statusLine=null;
        int side=Math.max(width()<360?14:19,(width()-668)/2);
        int topSide=side;
        boolean shortScreen=height()<690;
        pad(top,topSide,shortScreen?8:13);pad(body,side,0);
        if(selected==HOME){
            var mark=put(top,new ImageView(this),34,34,0,0,0);mark.setImageResource(R.drawable.ic_may);
            TextView logo=flex(top,text("Cloud Relay",21,TEXT,true),10);logo.setLetterSpacing(-.022f);
        }else{
            if(selected==STATS)item(top,round("back",t("Quay lại","Back"),ALT,TEXT,40,this::onBackPressed),0);
            TextView title=flex(top,text(labels()[selected],22,TEXT,true),selected==STATS?10:0);
            title.setAccessibilityHeading(true);title.setLetterSpacing(-.02f);
        }
        var status=item(top,row(),4);pad(status,9,7);status.setMinimumHeight(dp(38));
        icon(status,"pulse",MINT,16,0);fpsText=item(status,text("—",12,MINT,true),5);
        press(status,selected==STATS?MOSS:0xff202d31,18,()->{if(selected!=STATS)go(STATS);});
        announce(status,t("Xem thống kê","View statistics"));
        var language=item(top,center(text(vi?"EN":"VI",13,PURPLE,true)),6);
        language.setMinimumWidth(dp(38));language.setMinimumHeight(dp(38));press(language,ALT,18,this::language);
        announce(language,vi?"English":"Tiếng Việt");
        for(int i=0;i<ICONS.length;i++){
            int index=i;boolean on=selected==i;
            var tab=flex(nav,col(),0);tab.setGravity(Gravity.CENTER_HORIZONTAL);pad(tab,0,3);
            var plate=add(tab,row(),0);plate.setGravity(Gravity.CENTER);plate.setMinimumHeight(dp(32));
            var iconBox=item(plate,row(),0);pad(iconBox,14,5);
            if(on)iconBox.setBackground(fill(PLUM,20));
            icon(iconBox,ICONS[i],on?PURPLE:DIM,21,0);
            var title=add(tab,center(text(labels()[i],width()<360?10.5f:11.4f,on?PURPLE:DIM,on)),3);
            title.setMaxLines(1);title.setEllipsize(TextUtils.TruncateAt.END);
            tab.setSelected(on);press(tab,0,16,()->go(index));announce(tab,labels()[i]);
        }
        boolean show=selected==HOME||selected==STUDIO;
        int avail=width()-side*2;
        int normal=Math.round(avail*9f/16);
        previewH=selected==STUDIO?Math.min(normal,Math.max(110,(int)(height()*.26f))):
                full?normal:Math.min((int)(height()*.415f),Math.round(avail*1.03f));
        if(width()>height())previewH=Math.max(90,Math.round(height()*.29f));
        var lp=(LinearLayout.LayoutParams)hero.getLayoutParams();
        lp.height=show?dp(previewH):1;lp.width=show?MATCH:1;
        lp.bottomMargin=show?dp(6):0;hero.setLayoutParams(lp);
        hero.setAlpha(show?1:0);
        if(show)previewBadges();
        alert=add(page,text("",13,PEACH,true),8);alert.setBackground(fill(0xff362a27,14));pad(alert,13,12);
        alert.setVisibility(View.GONE);
        alert.setOnClickListener(v->{if(!error.isEmpty()){error="";refresh();}else go(SETTINGS);});
        switch(selected){
            case HOME -> home();
            case LIBRARY -> library();
            case STUDIO -> studio();
            case PC -> pc();
            case SETTINGS -> settings();
            case STATS -> statistics();
        }
        refresh();
        scroll.post(()->{if(alive())scroll.scrollTo(0,prev==selected?offset:0);});
    }
    private int lastPage=-1;
    private void previewBadges(){
        int align=Gravity.TOP|Gravity.START;
        linkText=floatAt(hero,badge("",TEXT,0xca161423),WRAP,WRAP,align,12,12);
        linkText.setOnClickListener(v->go(PC));
        videoText=floatAt(hero,badge("",TEXT,0xca161423),WRAP,WRAP,Gravity.BOTTOM|Gravity.START,12,12);
        videoText.setOnClickListener(v->go(SETTINGS));
        if(selected==HOME){
            var zoom=round(full?"collapse":"expand",full?t("Cận cảnh","Close up"):t("Xem trọn khung","Fit frame"),
                    0xc4181825,TEXT,39,()->{full=!full;pref.edit().putBoolean("full",full).apply();render();});
            floatAt(hero,zoom,39,39,Gravity.BOTTOM|Gravity.END,11,11);
        }
    }
    private void home(){
        var title=add(page,row(),12);
        var left=flex(title,col(),0);modelText=add(left,text(modelName(),23,TEXT,true),0);
        modelText.setEllipsize(TextUtils.TruncateAt.END);modelText.setMaxLines(1);
        statusLine=add(left,note(""),4);
        item(title,round("studio",t("Mở Studio","Open Studio"),ALT,PURPLE,46,()->go(STUDIO)),10);
        var actions=add(page,row(),17);
        cameraButton=flex(actions,main("video",t("Bật camera","Start camera"),()->setTracking(!tracking)),0);
        connectButton=flex(actions,alt("pc",t("Kết nối PC","Connect PC"),()->go(PC)),10);
        h2(page,t("Biểu cảm","Expressions"),22);
        expressions(page);
        var infoRow=add(page,row(),18);icon(infoRow,"shield",MINT,17,0);
        flex(infoRow,small(t("Khuôn mặt được xử lý trên điện thoại.","Face tracking stays on your phone.")),7);
    }
    void expressions(LinearLayout outer){
        var choices=add(outer,row(),10);
        String[] ids={"auto","joy","wink","surprise","calm"};
        String[] labels={t("Tự động","Auto"),t("Vui","Happy"),t("Nháy","Wink"),t("Ngạc nhiên","Surprise"),t("Nhắm","Rest")};
        for(int i=0;i<ids.length;i++){
            String id=ids[i];
            boolean active=stage!=null&&id.equals(stage.motion.expression);
            var box=flex(choices,col(),i==0?0:5);pad(box,0,10);box.setGravity(Gravity.CENTER_HORIZONTAL);
            put(box,new Glyph(this,id,active?PURPLE:DIM),24,24,0,0,0);
            var tv=add(box,center(text(labels[i],width()<365?10:11,active?PURPLE:TEXT,true)),7);
            tv.setMaxLines(1);tv.setAutoSizeTextTypeUniformWithConfiguration(9,12,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            box.setSelected(active);press(box,active?PLUM:PANEL,15,()->{
                if(stage!=null){stage.motion.expression=active?"auto":id;render();}
            });announce(box,labels[i]);
        }
    }
    @Override void refresh(){
        if(fpsText==null)return;
        boolean busy=relay!=null&&relay.busy();
        String state=relay==null?"idle":relay.state();
        boolean live="live".equals(state);
        int fps=stage==null?-1:stage.fps();
        fpsText.setText((fps<0?"—":""+fps)+" FPS");
        if(alert!=null){
            String warning=!problem.isEmpty()?message(problem):!error.isEmpty()?message(error):
                    loading?message("loading"):!adaptive.warning().isEmpty()?pressure(adaptive.warning()):"";
            alert.setText(warning);alert.setVisibility(warning.isEmpty()?View.GONE:View.VISIBLE);
        }
        if(videoText!=null)videoText.setText(target.height+"p  ·  "+target.fps+" FPS");
        if(linkText!=null){
            linkText.setText(live?t("●  Đang gửi","●  Sending"):busy?message(state):t("Xem trước","Preview"));
            linkText.setTextColor(live?MINT:TEXT);
        }
        String cameraState=tracking&&camera!=null?camera.status:"off";
        if(modelText!=null)modelText.setText(modelName());
        if(statusLine!=null)statusLine.setText(format+(format.isEmpty()?"":"  ·  ")+message(cameraState));
        if(cameraButton!=null){
            String title=tracking?t("Tắt camera","Camera off"):t("Bật camera","Start camera");
            ((TextView)cameraButton.getChildAt(1)).setText(title);announce(cameraButton,title);
        }
        if(cameraSwitch!=null&&cameraSwitch.isChecked()!=tracking)cameraSwitch.setChecked(tracking);
        if(connectButton!=null){
            String title=busy?t("Xem kết nối","View link"):t("Kết nối PC","Connect PC");
            ((TextView)connectButton.getChildAt(1)).setText(title);announce(connectButton,title);
        }
        if(liveState!=null){
            liveState.setText(message(state));liveState.setTextColor(live?MINT:busy?PURPLE:state.equals("idle")?DIM:PEACH);
        }
        if(matchCode!=null)matchCode.setText(relay==null?"":relay.check());
        if(nowQuality!=null)nowQuality.setText(rate(target));
        for(Runnable run:bindings)run.run();
    }
    String rate(Quality q){return q.height+"p  ·  "+q.fps+" FPS  ·  "+fmt("%.2f",q.kbps/1000f)+" Mbps";}
}
