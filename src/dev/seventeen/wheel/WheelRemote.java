package dev.seventeen.wheel;
import android.os.*;
import android.view.*;
import java.lang.reflect.Method;

// Loaded only by Shizuku. No command execution or arbitrary event interface.
public final class WheelRemote extends Binder {
    static final String TOKEN="dev.seventeen.wheel.Scroll";
    public WheelRemote(){attachInterface(null,TOKEN);}
    @Override protected boolean onTransact(int code, Parcel in, Parcel out,int flags) throws RemoteException {
        if(code==16777115){System.exit(0);return true;}
        if(code!=1)return super.onTransact(code,in,out,flags);
        in.enforceInterface(TOKEN);
        int x=in.readInt(),y=in.readInt(),step=in.readInt();
        long id=Binder.clearCallingIdentity();
        String result="";
        try {
            if(Math.abs(step)!=1 || x<0 || y<0)throw new IllegalArgumentException();
            MotionEvent.PointerCoords p=new MotionEvent.PointerCoords();
            p.x=x;p.y=y;p.setAxisValue(MotionEvent.AXIS_VSCROLL,step);
            MotionEvent.PointerProperties prop=new MotionEvent.PointerProperties();
            prop.id=0;prop.toolType=MotionEvent.TOOL_TYPE_MOUSE;
            long now=SystemClock.uptimeMillis();
            MotionEvent e=MotionEvent.obtain(now,now,MotionEvent.ACTION_SCROLL,1,
                new MotionEvent.PointerProperties[]{prop},new MotionEvent.PointerCoords[]{p},0,0,1,1,0,0,InputDevice.SOURCE_MOUSE,0);
            try {
                Class<?> manager;
                try{manager=Class.forName("android.hardware.input.InputManagerGlobal");}
                catch(ClassNotFoundException old){manager=Class.forName("android.hardware.input.InputManager");}
                Object m=manager.getMethod("getInstance").invoke(null);
                Method inject=manager.getMethod("injectInputEvent",InputEvent.class,int.class);
                if(!Boolean.TRUE.equals(inject.invoke(m,e,0)))result="系统拒绝注入";
            }finally{e.recycle();}
        } catch(Throwable t){result=String.valueOf(t.getCause()==null?t:t.getCause());}
        finally{Binder.restoreCallingIdentity(id);}
        out.writeNoException();out.writeString(result);return true;
    }
}
