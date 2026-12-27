package dev.mayrelay.tracking;

/** Radians. Positive yaw, pitch and roll mean screen right, down and clockwise.
 * Eye L/R are screen sides. Blinks and expressions are weights in [0,1]. */
public final class Pose {
    public float yaw,pitch,roll,blinkL,blinkR,gazeX,gazeY,jaw,smile,brow;
    public long sourceMs;
    public int sourceKind;
    public void set(Pose p){
        sourceKind=p.sourceKind;sourceMs=p.sourceMs;
        yaw=p.yaw;pitch=p.pitch;roll=p.roll;
        blinkL=p.blinkL;blinkR=p.blinkR;gazeX=p.gazeX;gazeY=p.gazeY;
        jaw=p.jaw;smile=p.smile;brow=p.brow;
    }
    public void clear(){yaw=pitch=roll=blinkL=blinkR=gazeX=gazeY=jaw=smile=brow=0;sourceKind=0;sourceMs=0;}
    public static float clip(float v,float lo,float hi){return Float.isFinite(v)?Math.max(lo,Math.min(hi,v)):0;}
    public static float weight(float v){return clip(v,0,1);}
    public void matrix(float[] m){
        if(m.length!=16)return;
        yaw=(float)Math.atan2(m[8],m[10]);
        pitch=(float)Math.atan2(-m[9],Math.hypot(m[8],m[10]));
        roll=(float)-Math.atan2(m[1],m[0]);
    }
    public void blend(String category,float score){
        switch(category){
            case "eyeBlinkRight":blinkL=score;break;
            case "eyeBlinkLeft":blinkR=score;break;
            case "jawOpen":jaw=score;break;
            case "mouthSmileLeft":case "mouthSmileRight":smile+=score*.5f;break;
            case "browInnerUp":brow+=score;break;
            case "browDownLeft":case "browDownRight":brow-=score*.5f;break;
            case "eyeLookOutRight":case "eyeLookInLeft":gazeX-=score;break;
            case "eyeLookOutLeft":case "eyeLookInRight":gazeX+=score;break;
            case "eyeLookUpLeft":case "eyeLookUpRight":gazeY-=score;break;
            case "eyeLookDownLeft":case "eyeLookDownRight":gazeY+=score;break;
            default: break;
        }
    }
}
