package dev.seventeen.wheel;
import android.accessibilityservice.*;
import android.app.KeyguardManager;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.view.accessibility.AccessibilityEvent;
import android.widget.*;
import rikka.shizuku.Shizuku;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

public class WheelService extends AccessibilityService {
    static WheelService live;
    static boolean granted(){
        try{return Shizuku.pingBinder() && Shizuku.checkSelfPermission()==0;}
        catch(Exception e){return false;}
    }
    SharedPreferences prefs;
    WindowManager wm;
    WindowManager.LayoutParams lp;
    LinearLayout pad;
    Handler h=new Handler(Looper.getMainLooper());
    ExecutorService worker=Executors.newSingleThreadExecutor();
    volatile IBinder remote;
    Shizuku.UserServiceArgs args;
    boolean bound,keys,real;
    int pending;
    long lastError, lastBind;
    String status="等待授权";
    final ServiceConnection conn=new ServiceConnection(){
        public void onServiceConnected(ComponentName n,IBinder b){
            if(bound){remote=b;status="滚轮服务已连接";refresh();}
        }
        public void onServiceDisconnected(ComponentName n){
            remote=null;bound=false;status="连接断开，点击重连";refresh();
        }
    };
    void refresh(){if(Main.active!=null)Main.active.update();}
    void connect(){
        if(!real || !granted() || remote!=null)return;
        if(bound && SystemClock.elapsedRealtime()-lastBind<4000)return;
        try{
            lastBind=SystemClock.elapsedRealtime();
            bound=true;status="正在连接";
            Shizuku.bindUserService(args,conn);
        }catch(Exception e){bound=false;status="连接失败 "+e.getClass().getSimpleName();}
        refresh();
    }
    void disconnect(){
        if(bound)try{Shizuku.unbindUserService(args,conn,true);}catch(Exception ignored){}
        remote=null;bound=false;status="未连接";
    }
    @Override protected void onServiceConnected(){
        live=this;prefs=getSharedPreferences("wheel",0);
        wm=getSystemService(WindowManager.class);
        args=new Shizuku.UserServiceArgs(new ComponentName(this,WheelRemote.class))
            .daemon(false).processNameSuffix("wheel").version(1);
        apply();
    }
    void apply(){
        real=prefs.getBoolean("real",true);
        keys=prefs.getBoolean("keys",false);
        AccessibilityServiceInfo i=getServiceInfo();
        if(i!=null){
            if(keys)i.flags|=AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS;
            else i.flags&=~AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS;
            setServiceInfo(i);
        }
        if(real)connect();else disconnect();
        if(prefs.getBoolean("show",true))show();else hide();
        refresh();
    }
    Point size(){Point p=new Point();wm.getDefaultDisplay().getRealSize(p);return p;}
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    TextView item(String label,int height){
        TextView t=new TextView(this);t.setText(label);t.setGravity(Gravity.CENTER);
        t.setTextSize(20);t.setTextColor(Color.WHITE);pad.addView(t,dp(48),dp(height));return t;
    }
    void show(){
        if(pad!=null)return;
        pad=new LinearLayout(this);pad.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg=new GradientDrawable();bg.setCornerRadius(dp(24));bg.setColor(0xe5115052);pad.setBackground(bg);
        lp=new WindowManager.LayoutParams(-2,-2,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT);
        lp.gravity=Gravity.TOP|Gravity.LEFT;
        lp.x=prefs.getInt("x",size().x-dp(60));lp.y=prefs.getInt("y",size().y/3);
        item("▲",52).setOnClickListener(v->move(1));
        TextView grip=item("≡",36);grip.setTextColor(0xffa9edcf);grip.setContentDescription("拖动调整位置");
        grip.setOnTouchListener(new View.OnTouchListener(){
            int dx,dy;
            public boolean onTouch(View v,MotionEvent e){
                int x=(int)e.getRawX(),y=(int)e.getRawY();
                switch(e.getActionMasked()){
                    case 0:dx=x-lp.x;dy=y-lp.y;break;
                    case 2:Point s=size();lp.x=Math.max(0,Math.min(s.x-pad.getWidth(),x-dx));
                        lp.y=Math.max(0,Math.min(s.y-pad.getHeight(),y-dy));
                        wm.updateViewLayout(pad,lp);break;
                    case 1:prefs.edit().putInt("x",lp.x).putInt("y",lp.y).apply();
                }return true;
            }
        });
        item("▼",52).setOnClickListener(v->move(-1));
        wm.addView(pad,lp);
    }
    void hide(){if(pad!=null){wm.removeView(pad);pad=null;}}
    boolean locked(){return getSystemService(KeyguardManager.class).isKeyguardLocked()||
        !getSystemService(PowerManager.class).isInteractive();}
    @Override protected boolean onKeyEvent(KeyEvent e){
        int k=e.getKeyCode();
        if(!keys||locked()||(real&&remote==null)||(k!=24&&k!=25))return false;
        if(e.getAction()==KeyEvent.ACTION_DOWN && (e.getRepeatCount()==0||e.getRepeatCount()%3==0))
            move(k==KeyEvent.KEYCODE_VOLUME_UP?1:-1);
        return true;
    }
    void error(String msg){
        long now=SystemClock.elapsedRealtime();
        if(now-lastError>2000){lastError=now;Toast.makeText(this,msg,Toast.LENGTH_SHORT).show();}
    }
    void move(int step){
        if(locked())return;
        Point s=size();int x=s.x/2,y=s.y/2;
        if(!real){
            Path path=new Path();path.moveTo(x,y-step*s.y*.12f);path.lineTo(x,y+step*s.y*.12f);
            if(!dispatchGesture(new GestureDescription.Builder().addStroke(
                new GestureDescription.StrokeDescription(path,0,230)).build(),null,null))error("系统未接收手势");
            return;
        }
        IBinder b=remote;
        if(b==null){connect();error(granted()?"等待滚轮服务连接":"请打开指尖滚轮授权 Shizuku");return;}
        if(pending>=3)return;
        pending++;
        worker.execute(()->{
            Parcel in=Parcel.obtain(),out=Parcel.obtain();
            try{
                in.writeInterfaceToken(WheelRemote.TOKEN);in.writeInt(x);in.writeInt(y);in.writeInt(step);
                if(!b.transact(1,in,out,0))throw new RemoteException();
                out.readException();String msg=out.readString();
                if(!msg.isEmpty())h.post(()->error(msg));
            }catch(Exception e){h.post(()->{remote=null;bound=false;error("请重新连接滚轮服务");refresh();});}
            finally{in.recycle();out.recycle();h.post(()->pending--);}
        });
    }
    public void onAccessibilityEvent(AccessibilityEvent e){}
    public void onInterrupt(){}
    public void onDestroy(){live=null;hide();disconnect();worker.shutdownNow();refresh();super.onDestroy();}
}
