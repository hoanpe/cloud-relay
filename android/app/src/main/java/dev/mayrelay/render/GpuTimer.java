package dev.mayrelay.render;

import static android.opengl.GLES30.*;

/** Sparse, asynchronous samples of GL command time. No glFinish or busy wait.
 * Only used on ES 3 contexts with EXT_disjoint_timer_query and working entry points. */
final class GpuTimer {
    private static final int TIME_ELAPSED=0x88bf,DISJOINT=0x8fbb;
    private final int[] buf=new int[1];
    private boolean active,pending,enabled;
    private int id;
    private long frame;
    volatile float milliseconds=-1;
    GpuTimer(){
        String info=glGetString(GL_VERSION),ext=glGetString(GL_EXTENSIONS);
        if(info==null||!info.contains("OpenGL ES 3")||ext==null||!ext.contains("GL_EXT_disjoint_timer_query"))return;
        glGenQueries(1,buf,0);id=buf[0];
        enabled=id!=0&&glGetError()==GL_NO_ERROR;
    }
    void start(){
        if(!enabled)return;
        if(pending){
            glGetQueryObjectuiv(id,GL_QUERY_RESULT_AVAILABLE,buf,0);
            if(glGetError()!=GL_NO_ERROR){enabled=false;milliseconds=-1;return;}
            if(buf[0]==0)return;
            glGetQueryObjectuiv(id,GL_QUERY_RESULT,buf,0);
            float ms=buf[0]*.000001f;
            glGetIntegerv(DISJOINT,buf,0);
            if(glGetError()!=GL_NO_ERROR){enabled=false;milliseconds=-1;return;}
            if(buf[0]!=0||ms<=0||ms>500)milliseconds=-1;
            else milliseconds=milliseconds<0?ms:.75f*milliseconds+.25f*ms;
            pending=false;
        }
        if((frame++%12)!=0)return;
        glBeginQuery(TIME_ELAPSED,id);
        active=enabled=glGetError()==GL_NO_ERROR;
        if(!enabled)milliseconds=-1;
    }
    void end(){
        if(!active)return;
        glEndQuery(TIME_ELAPSED);
        pending=enabled=glGetError()==GL_NO_ERROR;active=false;
        if(!enabled)milliseconds=-1;
    }
    void close(){if(id!=0){buf[0]=id;glDeleteQueries(1,buf,0);id=0;}}
}
