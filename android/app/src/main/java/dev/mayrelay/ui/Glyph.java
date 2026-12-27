package dev.mayrelay.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Hand-drawn 24 unit strokes shared across the toolbar, controls and tabs. */
final class Glyph extends View {
    private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private final String name;
    Glyph(Context ctx,String key,int color){
        super(ctx);name=key;
        pen.setColor(color);pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(1.85f);
        pen.setStrokeJoin(Paint.Join.ROUND);pen.setStrokeCap(Paint.Cap.ROUND);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        switch(key){
            case "home":l(3,10,12,2.5f,21,10,21,20,15,20,15,14,9,14,9,20,3,20,3,10);break;
            case "library":rect(3,3,10,10,2);rect(14,3,21,10,2);rect(3,14,10,21,2);rect(14,14,21,21,2);break;
            case "studio":l(3,5,7,5);l(12,5,21,5);o(9.5f,5,2.25f);l(3,12,14,12);l(19,12,21,12);
                o(16.5f,12,2.25f);l(3,19,5,19);l(10,19,21,19);o(7.5f,19,2.25f);break;
            case "pc":rect(2,4,22,17,2.8f);l(12,17,12,21);l(8,21,16,21);break;
            case "settings":o(12,12,3);o(12,12,8);
                for(int j=0;j<8;j++){double a=j*Math.PI/4;float x=(float)Math.cos(a),y=(float)Math.sin(a);
                    l(12+x*8,12+y*8,12+x*10,12+y*10);}
                break;
            case "pulse":l(2,13,6,13,9,4,14,20,17,10,19,13,22,13);break;
            case "scan":l(8,3,4,3,4,7);l(16,3,20,3,20,7);l(4,17,4,21,8,21);l(20,17,20,21,16,21);
                l(8.5f,10,8.5f,11);l(15.5f,10,15.5f,11);path.moveTo(9,15);path.quadTo(12,17.5f,15,15);break;
            case "video":rect(2,5,16,19,3);l(16,10,22,6.5f,22,17.5f,16,14);break;
            case "play":l(7,4,20,12,7,20,7,4);break;
            case "stop":rect(5,5,19,19,2);break;
            case "next":l(9,6,15,12,9,18);break;
            case "back":l(20,12,4,12);l(11,5,4,12,11,19);break;
            case "expand":l(9,4,4,4,4,9);l(15,4,20,4,20,9);l(4,15,4,20,9,20);l(20,15,20,20,15,20);break;
            case "collapse":l(4,9,9,9,9,4);l(15,4,15,9,20,9);l(9,20,9,15,4,15);l(20,15,15,15,15,20);break;
            case "link":path.moveTo(10,7);path.cubicTo(18,-4,28,6,17,14);path.moveTo(14,17);
                path.cubicTo(6,28,-4,18,7,10);l(8,16,16,8);break;
            case "plus":l(5,12,19,12);l(12,5,12,19);break;
            case "check":l(4,12,9,17,20,6);pen.setStrokeWidth(2.5f);break;
            case "dots":o(5,12,.7f);o(12,12,.7f);o(19,12,.7f);break;
            case "close":l(5,5,19,19);l(19,5,5,19);break;
            case "reset":path.addArc(4,4,20,20,-139,279);l(4,4,4,10,10,10);break;
            case "sun":o(12,12,4.4f);for(int j=0;j<8;j++){double a=j*Math.PI/4;
                float x=(float)Math.cos(a),y=(float)Math.sin(a);l(12+x*8,12+y*8,12+x*10,12+y*10);}break;
            case "box":l(12,2,21,7,21,17,12,22,3,17,3,7,12,2);l(3,7,12,12,21,7);l(12,12,12,22);break;
            case "shield":l(12,2,21,6,20,14,17,18,12,22,7,18,4,14,3,6,12,2);l(8,11,11,14,16,9);break;
            case "edit":l(4,20,5,15,16,4,20,8,9,19,4,20);l(14,6,18,10);break;
            case "delete":l(3,6,21,6);l(5,6,7,21,17,21,19,6);l(9,6,9,3,15,3,15,6);l(10,10,10,17);l(14,10,14,17);break;
            case "info":o(12,12,9);l(12,11,12,17);l(12,7,12,7.3f);break;
            case "qr":rect(3,3,10,10,1);rect(14,3,21,10,1);rect(3,14,10,21,1);
                l(14,14,17,14,17,18,21,18,21,21);l(14,18,14,21,17,21);l(21,14,21,14.3f);break;
            case "layers":l(2,8,12,3,22,8,12,13,2,8);l(3,12,12,17,21,12);l(3,16,12,21,21,16);break;
            case "auto":path.moveTo(10,2);path.quadTo(10,11,2,12);path.quadTo(10,13,10,22);
                path.quadTo(11,13,19,12);path.quadTo(11,11,10,2);l(18,2,18,8);l(15,5,21,5);break;
            case "joy":case "wink":case "surprise":case "calm":
                o(12,12,9.4f);
                if(key.equals("wink")||key.equals("calm"))l(6.5f,11,8.3f,10,10,11);
                else l(8.3f,9,8.3f,10.6f);
                if(key.equals("calm"))l(14,11,15.7f,10,17.5f,11);
                else l(15.7f,9,15.7f,10.6f);
                if(key.equals("surprise"))o(12,15.3f,1.9f);
                else{path.moveTo(8.7f,14.5f);path.quadTo(12,key.equals("calm")?16.3f:19.1f,15.3f,14.5f);}
                break;
            default:o(12,12,8);
        }
    }
    private void l(float... a){
        path.moveTo(a[0],a[1]);for(int i=2;i<a.length;i+=2)path.lineTo(a[i],a[i+1]);
    }
    private void o(float x,float y,float radius){path.addCircle(x,y,radius,Path.Direction.CW);}
    private void rect(float x,float y,float a,float b,float r){path.addRoundRect(x,y,a,b,r,r,Path.Direction.CW);}
    void color(int color){pen.setColor(color);invalidate();}
    @Override protected void onDraw(Canvas canvas){
        float d=Math.min(getWidth(),getHeight())/24f;
        canvas.save();canvas.translate((getWidth()-24*d)/2,(getHeight()-24*d)/2);
        canvas.scale(d,d);canvas.drawPath(path,pen);canvas.restore();
    }
}
