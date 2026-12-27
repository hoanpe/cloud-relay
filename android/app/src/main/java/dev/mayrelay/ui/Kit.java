package dev.mayrelay.ui;

import android.app.Activity;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.ColorDrawable;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** Small framework-only controls with physical touch targets, text scaling and TalkBack labels. */
public abstract class Kit extends Activity {
    static final int BG=0xff111119,PANEL=0xff1d1d29,ALT=0xff2a293b,EDGE=0xff39384b,
            TEXT=0xfff6f4fe,DIM=0xffb9b7ce,SOFT=0xff948fa8,PURPLE=0xffc1aeff,DEEP=0xff201535,
            PLUM=0xff393050,MINT=0xff84ebcc,MOSS=0xff1b3938,PEACH=0xffffcb8d,
            DANGER=0xffffa6b6,DARK_RED=0xff452333;
    static final int MATCH=-1,WRAP=-2;
    boolean vi=true;
    String t(String local,String english){return vi?local:english;}
    int dp(float v){return Math.round(getResources().getDisplayMetrics().density*v);}
    int measure(int size){return size<0?size:dp(size);}
    int width(){return Math.round(getResources().getDisplayMetrics().widthPixels/getResources().getDisplayMetrics().density);}
    int height(){return Math.round(getResources().getDisplayMetrics().heightPixels/getResources().getDisplayMetrics().density);}
    static String fmt(String f,Object... args){return String.format(Locale.ROOT,f,args);}
    void pad(View v,int a,int b){v.setPadding(dp(a),dp(b),dp(a),dp(b));}
    GradientDrawable fill(int color,int radius){
        GradientDrawable s=new GradientDrawable();s.setColor(color);s.setCornerRadius(dp(radius));return s;
    }
    GradientDrawable border(int color,int radius,int edge){
        GradientDrawable g=fill(color,radius);g.setStroke(Math.max(1,dp(.8f)),edge);return g;
    }
    void press(View v,int color,int radius,Runnable action){
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(color==PURPLE?0x33201a3c:0x27ffffff),
                fill(color,radius),fill(Color.WHITE,radius)));
        v.setFocusable(true);v.setOnClickListener(ignored->action.run());
    }
    void announce(View v,String label){v.setContentDescription(label);v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);}
    <T extends View> T put(LinearLayout parent,T v,int w,int h,float weight,int start,int top){
        var lp=new LinearLayout.LayoutParams(measure(w),measure(h),weight);
        lp.setMarginStart(dp(start));lp.topMargin=dp(top);parent.addView(v,lp);return v;
    }
    <T extends View> T add(LinearLayout parent,T v,int top){return put(parent,v,MATCH,WRAP,0,0,top);}
    <T extends View> T item(LinearLayout parent,T v,int left){return put(parent,v,WRAP,WRAP,0,left,0);}
    <T extends View> T flex(LinearLayout parent,T v,int left){return put(parent,v,0,WRAP,1,left,0);}
    <T extends View> T floatAt(FrameLayout parent,T v,int w,int h,int align,int dx,int dy){
        FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(measure(w),measure(h),align);
        p.setMargins(dp(dx),dp(dy),dp(dx),dp(dy));parent.addView(v,p);return v;
    }
    LinearLayout row(){
        LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);l.setBaselineAligned(false);return l;
    }
    LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    LinearLayout card(LinearLayout parent,int top){
        LinearLayout c=add(parent,col(),top);c.setBackground(fill(PANEL,20));pad(c,16,16);return c;
    }
    void rule(LinearLayout box,int top){
        View v=new View(this);v.setBackgroundColor(EDGE);
        var lp=new LinearLayout.LayoutParams(MATCH,Math.max(1,dp(.65f)));lp.topMargin=dp(top);box.addView(v,lp);
    }
    TextView text(String title,float size,int color,boolean bold){
        TextView v=new TextView(this);v.setText(title);v.setTextColor(color);
        v.setTextSize(size);v.setIncludeFontPadding(false);
        v.setTypeface(Typeface.create(Typeface.SANS_SERIF,bold?650:400,false));
        v.setLineSpacing(dp(2),1f);v.setGravity(Gravity.CENTER_VERTICAL);
        return v;
    }
    TextView label(String title){return text(title,15,TEXT,true);}
    TextView note(String title){return text(title,13,DIM,false);}
    TextView small(String title){return text(title,12,DIM,false);}
    TextView center(TextView v){v.setGravity(Gravity.CENTER);return v;}
    TextView badge(String title,int fg,int bg){
        TextView v=center(text(title,12,fg,true));pad(v,10,6);v.setBackground(fill(bg,30));return v;
    }
    TextView h2(LinearLayout parent,String title,int top){
        TextView v=add(parent,text(title,17,TEXT,true),top);v.setAccessibilityHeading(true);return v;
    }
    LinearLayout icon(LinearLayout parent,String key,int tint,int side,int margin){
        var l=put(parent,row(),side,side,0,margin,0);l.setGravity(Gravity.CENTER);
        put(l,new Glyph(this,key,tint),side,side,0,0,0);return l;
    }
    LinearLayout btn(String key,String title,int bg,int ink,Runnable action){
        var l=row();l.setGravity(Gravity.CENTER);l.setMinimumHeight(dp(48));pad(l,10,9);
        if(key!=null)icon(l,key,ink,20,0);
        var tv=item(l,center(text(title,14,ink,true)),key==null?0:8);tv.setMaxLines(2);
        press(l,bg,15,action);announce(l,title);return l;
    }
    LinearLayout main(String key,String title,Runnable action){return btn(key,title,PURPLE,DEEP,action);}
    LinearLayout alt(String key,String title,Runnable action){return btn(key,title,ALT,TEXT,action);}
    LinearLayout round(String key,String title,int bg,int fg,int side,Runnable action){
        var l=row();l.setGravity(Gravity.CENTER);l.setMinimumHeight(dp(side));l.setMinimumWidth(dp(side));
        icon(l,key,fg,side>38?21:17,0);press(l,bg,side/2,action);announce(l,title);return l;
    }
    void tabs(LinearLayout parent,String[] names,int active,int top,IntConsumer onSelect){
        var bar=add(parent,row(),top);bar.setBackground(fill(PANEL,16));pad(bar,4,4);
        for(int i=0;i<names.length;i++){
            final int index=i;
            var v=flex(bar,center(text(names[i],names.length>=4?12:14,i==active?PURPLE:DIM,i==active)),0);
            v.setMinimumHeight(dp(40));pad(v,3,7);v.setSelected(i==active);
            press(v,i==active?PLUM:0,12,()->onSelect.accept(index));
        }
    }
    EditText input(String hint,boolean number){
        var e=new EditText(this);
        e.setTextColor(TEXT);e.setHintTextColor(SOFT);e.setHint(hint);e.setSingleLine();
        e.setTypeface(Typeface.create(Typeface.SANS_SERIF,500,false));e.setTextSize(16);
        e.setBackground(border(BG,14,EDGE));pad(e,14,11);e.setMinimumHeight(dp(50));
        e.setSaveEnabled(false);e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        e.setInputType(number?android.text.InputType.TYPE_CLASS_NUMBER:android.text.InputType.TYPE_CLASS_TEXT);
        e.setOnFocusChangeListener((v,f)->e.setBackground(border(BG,14,f?PURPLE:EDGE)));
        return e;
    }
    void keyboardOff(){
        View v=getCurrentFocus();if(v!=null){
            getSystemService(InputMethodManager.class).hideSoftInputFromWindow(v.getWindowToken(),0);v.clearFocus();
        }
    }
    void range(LinearLayout parent,String name,float a,float b,float start,int steps,String unit,int digits,
               Consumer<Float> onChange,Runnable done){
        var line=add(parent,row(),13);flex(line,text(name,14,TEXT,false),0);
        TextView value=item(line,text("",13,PURPLE,true),4);
        SeekBar seek=add(parent,new SeekBar(this),0);seek.setMax(steps);
        seek.setMinimumHeight(dp(41));seek.setPadding(dp(9),0,dp(9),0);
        seek.setProgressTintList(ColorStateList.valueOf(PURPLE));seek.setThumbTintList(ColorStateList.valueOf(PURPLE));
        seek.setProgressBackgroundTintList(ColorStateList.valueOf(EDGE));seek.setSplitTrack(false);
        int n=Math.round((start-a)/(b-a)*steps);seek.setProgress(n);
        Consumer<Float> label=x->{
            String current=fmt("%."+digits+"f",x)+unit;
            value.setText(current);seek.setStateDescription(current);
        };
        label.accept(start);announce(seek,name);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            boolean dragging;
            @Override public void onProgressChanged(SeekBar v,int progress,boolean user){
                if(user){
                    float x=a+(b-a)*progress/steps;label.accept(x);onChange.accept(x);
                    if(!dragging)done.run();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar v){dragging=true;}
            @Override public void onStopTrackingTouch(SeekBar v){dragging=false;done.run();}
        });
    }
    Switch toggle(LinearLayout parent,String title,String subtitle,boolean current,Consumer<Boolean> onToggle){
        var row=add(parent,row(),0);row.setMinimumHeight(dp(48));
        var stack=flex(row,col(),0);add(stack,label(title),0);
        if(subtitle!=null)add(stack,small(subtitle),4);
        var sw=item(row,new Switch(this),12);sw.setShowText(false);sw.setChecked(current);
        sw.setMinimumHeight(dp(44));sw.setSwitchMinWidth(dp(48));announce(sw,title);
        int[][] states={{android.R.attr.state_checked},{}};
        sw.setThumbTintList(new ColorStateList(states,new int[]{PURPLE,DIM}));
        sw.setTrackTintList(new ColorStateList(states,new int[]{0xff6a5599,EDGE}));
        sw.setOnCheckedChangeListener((v,check)->onToggle.accept(check));
        row.setOnClickListener(v->sw.toggle());return sw;
    }
    void toast(String message){Toast.makeText(this,message,Toast.LENGTH_SHORT).show();}
    Dialog dialog(String title,java.util.function.BiConsumer<LinearLayout,Dialog> build){
        Dialog d=new Dialog(this);d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        ScrollView scroll=new ScrollView(this);
        var body=col();scroll.addView(body);scroll.setBackground(fill(PANEL,25));pad(body,21,21);
        var top=add(body,row(),0);flex(top,text(title,19,TEXT,true),0);
        item(top,round("close",t("Đóng","Close"),ALT,DIM,38,d::dismiss),6);
        build.accept(body,d);d.setContentView(scroll);
        Window win=d.getWindow();
        if(win!=null){
            win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            win.setDimAmount(.67f);win.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        d.show();
        if(win!=null)win.setLayout(Math.min(dp(428),Math.round(getResources().getDisplayMetrics().widthPixels*.91f)),WRAP);
        return d;
    }
}
