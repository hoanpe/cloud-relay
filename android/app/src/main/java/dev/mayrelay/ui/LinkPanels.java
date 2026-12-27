package dev.mayrelay.ui;

import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.text.*;
import android.view.*;
import android.widget.*;
import dev.mayrelay.model.Catalog;
import dev.mayrelay.net.VideoStats;
import dev.mayrelay.render.Adaptive;
import dev.mayrelay.render.Quality;
import java.util.Arrays;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;

abstract class LinkPanels extends Shell {
    static final String UNKNOWN="—";
    abstract String rate(Quality q);
    private void watch(EditText input,Consumer<String> store){
        input.addTextChangedListener(new TextWatcher(){
            @Override public void onTextChanged(CharSequence s,int start,int before,int count){store.accept(s.toString());}
            @Override public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            @Override public void afterTextChanged(Editable e){}
        });
    }
    private void numbered(LinearLayout parent,int n,String title){
        var line=add(parent,row(),13);line.setGravity(Gravity.TOP);
        var badge=put(line,center(text(Integer.toString(n),12,PURPLE,true)),24,24,0,0,0);
        badge.setBackground(fill(PLUM,8));flex(line,note(title),10);
    }
    private void section(LinearLayout parent,String key,String title){
        var line=add(parent,row(),0);
        var i=item(line,row(),0);pad(i,8,8);i.setBackground(fill(PLUM,12));icon(i,key,PURPLE,19,0);
        var v=flex(line,text(title,18,TEXT,true),11);v.setAccessibilityHeading(true);
    }
    void pc(){
        String state=relay==null?"idle":relay.state();
        boolean busy=relay!=null&&relay.busy();
        var box=card(page,4);section(box,"link",t("Ghép nối với PC","Pair with PC"));
        liveState=add(box,text("",15,PURPLE,true),14);
        liveState.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        if(!busy){
            add(box,note(t("Mở Cloud Relay trên Windows. Kết nối hai thiết bị vào cùng mạng LAN rồi nhập thông tin hiển thị trên PC.",
                    "Open Cloud Relay on Windows. Join the same LAN and enter the details shown on your PC.")),7);
            add(box,small(t("Địa chỉ IPv4 của PC","PC IPv4 address")),17);
            pcIP=add(box,input("192.168.1.x",false),6);pcIP.setInputType(InputType.TYPE_CLASS_PHONE);
            pcIP.setFilters(new InputFilter[]{new InputFilter.LengthFilter(15)});
            pcIP.setKeyListener(android.text.method.DigitsKeyListener.getInstance("0123456789."));
            pcIP.setText(ip);pcIP.setSelection(ip.length());watch(pcIP,value->ip=value);
            pcIP.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_NEXT);
            add(box,small(t("Mã ghép nối dùng một lần","One-time pairing code")),15);
            pcCode=add(box,input("• • • • • •",true),6);
            pcCode.setLetterSpacing(.22f);pcCode.setTextSize(20);
            pcCode.setFilters(new InputFilter[]{new InputFilter.LengthFilter(6)});pcCode.setText(code);
            pcCode.setSelection(code.length());watch(pcCode,value->code=value);
            pcCode.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
            Runnable connect=()->{
                if(relay==null)return;
                keyboardOff();error="";
                relay.connect(ip.trim(),code.trim(),"");
                lastStatus=relay.state();render();
            };
            pcCode.setOnEditorActionListener((view,action,event)->{connect.run();return true;});
            add(box,main("link",t("Kết nối PC","Connect PC"),connect),15);
        }else{
            if("confirm".equals(state)){
                add(box,note(t("So sánh dãy ký tự bên dưới với dãy trên PC. Chỉ nhấn Cho phép trên PC khi cả hai trùng khớp.",
                        "Compare these characters with the PC. Approve on the PC only when both match.")),9);
                matchCode=add(box,center(text(relay.check(),22,PURPLE,true)),16);
                matchCode.setTypeface(Typeface.MONOSPACE);matchCode.setBackground(fill(PLUM,15));pad(matchCode,5,15);
            }else if("waiting".equals(state)){
                add(box,note(t("Mở nguồn Trình duyệt trong OBS hoặc cửa sổ xem thử trên PC. OBS được ưu tiên.",
                        "Open the Browser Source in OBS or the receiver preview. OBS takes priority.")),10);
            }else if("live".equals(state)){
                add(box,note(t("Chỉ video avatar được gửi. Dùng micro PC trong OBS.","Only avatar video is sent. Use the PC microphone in OBS.")),9);
                add(box,alt("pulse",t("Thống kê trực tiếp","Live statistics"),()->go(STATS)),15);
            }
            add(box,btn("close",t("Ngắt kết nối","Disconnect"),DARK_RED,DANGER,()->{
                relay.stop();lastStatus="idle";code="";render();
            }),14);
        }
        var guide=card(page,14);section(guide,"pc",t("Đưa vào OBS","Add to OBS"));
        numbered(guide,1,t("Tạo nguồn Trình duyệt. Sao chép địa chỉ từ bảng điều khiển Windows.",
                "Add a Browser Source. Copy the address from the Windows dashboard."));
        var address=add(guide,text("http://127.0.0.1:58641/obs",13,MINT,true),10);pad(address,11,11);
        address.setBackground(fill(BG,12));address.setTextIsSelectable(true);
        numbered(guide,2,t("Đặt kích thước và FPS trùng với video. Thêm Chroma Key rồi chọn màu trong Studio.",
                "Match the video dimensions and FPS. Add Chroma Key using the color in Studio."));
        numbered(guide,3,t("Dùng micro PC. Chỉnh độ trễ trong Thuộc tính âm thanh nâng cao.",
                "Use the PC microphone. Adjust Sync Offset in Advanced Audio Properties."));
        add(page,small(t("Khi đưa ứng dụng xuống nền, camera và đường truyền sẽ dừng.",
                "Moving this app to the background stops the camera and video link.")),16);
    }

    private String modeTitle(String name){
        return switch(name){case "auto"->t("Tự động","Auto");case "eco"->"Eco";case "balanced"->"Balanced";
            case "high"->"High";default->t("Tùy chỉnh","Custom");};
    }
    private String nameFor(int level){return level<=1?"360p":level==2?"Eco":level==3?"Balanced":"High";}
    private String pretty(Quality q){return q.width+" × "+q.height+" · "+q.fps+" FPS";}
    void settings(){
        var box=card(page,3);section(box,"studio",t("Chất lượng video","Video quality"));
        nowQuality=add(box,text(rate(target),15,MINT,true),14);
        if(profile!=null){
            String hint=nameFor(profile.recommended);
            add(box,note(t("Đề xuất cho máy này · ","Suggested for this phone · ")+hint),5);
        }
        String[] options={"auto","eco","balanced","high","custom"};
        for(int i=0;i<options.length;i++){
            String key=options[i];boolean active=mode.equals(key);
            var row=add(box,row(),i==0?16:6);pad(row,12,12);
            var stack=flex(row,col(),0);
            add(stack,text(modeTitle(key),15,active?PURPLE:TEXT,true),0);
            String desc=switch(key){
                case "auto" -> t("Điều chỉnh khi máy nóng, mạng yếu hoặc FPS giảm","Adjust for heat, weak links and frame drops");
                case "eco" -> t("480p · 30 FPS · Theo dõi 10 Hz","480p · 30 FPS · 10 Hz tracking");
                case "balanced" -> "720p · 30 FPS · 2.5 Mbps";
                case "high" -> "1080p · 30 FPS · 4.8 Mbps";
                default -> t("Độ phân giải, FPS và bitrate","Resolution, FPS and bitrate");
            };
            add(stack,small(desc),4);
            if(active)icon(row,"check",MINT,19,6);
            press(row,active?PLUM:ALT,13,()->{
                if(loading||stage==null){toast(message("loading"));return;}
                mode=key;applyQuality(true);render();
            });
            row.setSelected(active);announce(row,modeTitle(key)+". "+desc);
        }
        if(mode.equals("custom")){
            var custom=card(page,12);add(custom,label(t("Độ phân giải","Resolution")),0);
            tabs(custom,new String[]{"360p","480p","720p","1080p"},switch(customHeight){case 360->0;case 480->1;case 1080->3;default->2;},9,
                    k->{customHeight=new int[]{360,480,720,1080}[k];applyQuality(true);render();});
            add(custom,label(t("Khung hình mỗi giây","Frames per second")),14);
            tabs(custom,new String[]{"15","24","30","60"},switch(customFps){case 15->0;case 24->1;case 60->3;default->2;},9,
                    k->{customFps=new int[]{15,24,30,60}[k];applyQuality(false);render();});
            range(custom,"Bitrate",.4f,16,customRate/1000f,156," Mbps",1,
                    v->customRate=Math.round(v*1000),()->{applyQuality(false);refresh();});
            if(customHeight==1080&&profile!=null&&(!profile.avc1080||customFps==60&&!profile.avc60))
                add(custom,text(t("Máy chưa xác nhận hỗ trợ mã hóa H.264 phần cứng ở mức này.",
                        "Hardware H.264 support at this rate is unconfirmed."),13,PEACH,false),6);
        }
        add(page,small(t("Chất lượng là mục tiêu. Mạng và bộ mã hóa có thể làm giảm bitrate hoặc FPS thực tế. Auto giữ nguyên avatar.",
                "These are targets. Actual rate and FPS depend on network and encoder. Auto keeps your avatar.")),12);
        var lower=card(page,17);
        add(lower,alt("pulse",t("Thống kê và thiết bị","Statistics and device"),()->go(STATS)),0);
        add(lower,alt("play",diagnostic?t("Trở lại avatar","Return to avatar"):t("Kiểm tra khung hình","Frame test"),
                ()->choose(diagnostic?(active==null?Catalog.SUONG:active):null,true)),10);
        add(lower,alt(null,vi?"Switch to English":"Chuyển sang tiếng Việt",this::language),10);
        add(lower,alt("info",t("Thông tin và giấy phép","About and licenses"),this::about),10);
        add(page,center(small("Cloud Relay  ·  v0.1.0")),17);
    }
    private void about(){
        dialog("Cloud Relay 0.1.0",(box,d)->{
            add(box,note(t("Thử nghiệm · Android 11 trở lên. Mã nguồn và avatar 2D do Cloud Relay đóng góp theo MIT. Các thành phần khác có giấy phép riêng.",
                    "Experimental · Android 11+. Cloud Relay code and original 2D assets are MIT. Other components have separate licenses.")),14);
            add(box,note("HairSample_Female & HairSample_Male · VRoid Project / pixiv · CC0 1.0"),12);
            add(box,note("Cosmic Bot · 100Avatars R3 · CC0 1.0"),8);
            add(box,note("WebRTC · MediaPipe Face Landmarker · Android Open Source Project"),12);
            add(box,small(t("Camera xử lý cục bộ. Chỉ video đã dựng được truyền qua WebRTC trên LAN. Không thu tiếng.",
                    "Camera input is processed locally. Only rendered video travels by LAN WebRTC. No audio is recorded.")),12);
            add(box,alt("info",t("Xem giấy phép","Read licenses"),()->Notices.open(this)),15);
        });
    }
    private String thermalStatus(){
        return switch(thermal){
            case 0 -> t("Bình thường","Normal");
            case 1 -> t("Nhẹ","Light");
            case 2 -> t("Vừa","Moderate");
            case 3 -> t("Cao","Severe");
            case 4,5,6 -> t("Nguy cấp","Critical");
            default -> UNKNOWN;
        };
    }
    private String yes(Boolean b){return b==null?UNKNOWN:b?t("Có","Yes"):t("Không","No");}
    private String value(double n,String suffix){return n<0?UNKNOWN:fmt("%.0f",n)+suffix;}
    private String ms(float n){return n<0?UNKNOWN:fmt("%.1f ms",n);}
    private void stat(LinearLayout box,String title,Supplier<String> get){
        var line=add(box,row(),13);line.setGravity(Gravity.TOP);
        put(line,note(title),0,WRAP,.87f,0,0);
        var v=put(line,text(UNKNOWN,13,TEXT,true),0,WRAP,1.13f,7,0);v.setGravity(Gravity.END);
        Runnable update=()->{
            String s=get.get();if(s==null||s.isEmpty())s=UNKNOWN;
            if(!s.contentEquals(v.getText()))v.setText(s);
        };
        bindings.add(update);update.run();
    }
    private Boolean hardware(VideoStats s){
        Boolean info=profile.hardware(s.encoder);
        return info;
    }
    void statistics(){
        if(stage==null||profile==null)return;
        var stream=card(page,3);
        section(stream,"pulse",t("Đường truyền","Video link"));
        liveState=add(stream,text("",15,PURPLE,true),14);
        stat(stream,t("Cấu hình","Target"),()->pretty(target));
        stat(stream,t("Đã mã hóa","Encoded"),()->{
            var v=relay.stats();return v.width<=0?UNKNOWN:v.width+" × "+v.height;
        });
        stat(stream,"FPS · "+t("mã hóa","encode"),()->value(relay.stats().fps,""));
        stat(stream,"Bitrate",()->value(relay.stats().kbps," kbps"));
        stat(stream,t("RTT mạng","Network RTT"),()->value(relay.stats().rtt," ms"));
        stat(stream,t("Mất gói","Packet loss"),()->relay.stats().loss<0?UNKNOWN:fmt("%.2f%%",relay.stats().loss*100));
        stat(stream,t("Khung đã gửi","Frames sent"),()->value(relay.stats().sent,""));
        stat(stream,"Codec",()->relay.stats().codec);
        stat(stream,t("Bộ mã hóa","Encoder"),()->relay.stats().encoder);
        stat(stream,t("Tăng tốc phần cứng","Hardware encoding"),()->yes(hardware(relay.stats())));
        stat(stream,t("FPS nhận trên PC","PC receive FPS"),()->value(relay.stats().receiveFps,""));
        stat(stream,t("Từ nhận đến giải mã","Receive to decode"),()->value(relay.stats().receiveMs," ms"));
        add(stream,small(t("RTT là thời gian mạng khứ hồi. Độ trễ từ camera đến màn hình cần đo riêng.",
                "RTT measures network round trips. Camera-to-display latency needs a separate test.")),13);
        var test=card(page,14);
        toggle(test,t("Dải đo khung hình","Frame measurement strip"),
                t("Chèn mã thời gian vào video avatar. Tắt khi livestream.","Adds visible timestamps to avatar video. Turn off before streaming."),
                stage.measuring,on->stage.measuring=on);
        var render=card(page,14);section(render,"scan",t("Dựng hình và camera","Render and tracking"));
        stat(render,"Avatar",this::modelName);
        stat(render,t("Định dạng","Format"),()->format);
        if(triangles>0)stat(render,t("Tam giác","Triangles"),()->Integer.toString(triangles));
        stat(render,t("Khung cục bộ","Local frames"),()->Long.toString(frameCount));
        stat(render,t("Dựng và chuyển khung","Draw and swap"),()->ms(stage.drawMs()));
        stat(render,t("GPU mỗi khung","GPU frame time"),()->ms(stage.gpuMs()));
        stat(render,"Camera",()->message(tracking?camera.status:"off"));
        stat(render,t("Ảnh đầu vào","Input size"),()->tracking?camera.format:UNKNOWN);
        stat(render,t("Tần suất tracking","Tracking rate"),()->value(camera.actual," Hz"));
        stat(render,t("Cảm biến đến ứng dụng","Sensor to app"),()->value(camera.inputAge," ms"));
        stat(render,t("Xử lý khuôn mặt","Face processing"),()->value(camera.inferenceMs," ms"));
        var device=card(page,14);section(device,"settings",t("Thiết bị","Device"));
        stat(device,"Android",()->Build.VERSION.RELEASE+" · API "+Build.VERSION.SDK_INT);
        stat(device,"ABI",()->profile.abi);
        stat(device,"GPU",()->stage.gpu().split(" @| V@| \\(V@")[0]);
        stat(device,t("Camera trước","Front camera"),()->yes(profile.front));
        stat(device,"AVC 1080p60",()->yes(profile.avc60));
        stat(device,t("RAM còn trống","Available RAM"),()->memory.totalMem==0?UNKNOWN:
                (memory.availMem/1048576L)+" / "+profile.ramMiB+" MiB");
        stat(device,t("PSS ứng dụng","App PSS"),()->pssKiB<=0?UNKNOWN:fmt("%.1f MiB",pssKiB/1024f));
        stat(device,t("Dung lượng pin","Battery"),()->value(battery,"%"));
        stat(device,t("Nhiệt độ pin","Battery temp"),()->temperature<0?UNKNOWN:fmt("%.1f °C",temperature/10f));
        stat(device,t("Trạng thái nhiệt","Thermal status"),this::thermalStatus);
        add(page,small(t("Dấu — chỉ số liệu chưa có hoặc máy không cung cấp.","A dash means data is missing or unsupported.")),12);
    }
}
