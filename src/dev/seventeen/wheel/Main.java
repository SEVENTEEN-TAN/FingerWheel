package dev.seventeen.wheel;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import rikka.shizuku.Shizuku;

public class Main extends Activity {
    static Main active;
    LinearLayout panel;
    TextView state,test;
    Button auth;
    SharedPreferences p;
    int count;
    Shizuku.OnRequestPermissionResultListener listener=(code,result)->{
        if(result==0)apply();else toast("未获授权，可关闭真实滚轮改用滑动");
    };
    Shizuku.OnBinderReceivedListener ready=()->{if(WheelService.live!=null)WheelService.live.connect();update();};
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    void box(View v,int height){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,height<0?-2:dp(height));
        lp.topMargin=dp(10);panel.addView(v,lp);
    }
    TextView line(String text,int size,int color){
        TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setTextColor(color);
        t.setLineSpacing(dp(3),1);box(t,-1);return t;
    }
    Button button(String title,View.OnClickListener action){
        Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextColor(Color.WHITE);
        GradientDrawable shape=new GradientDrawable();shape.setColor(0xff115857);shape.setCornerRadius(dp(14));
        b.setBackground(shape);b.setOnClickListener(action);box(b,49);return b;
    }
    void toggle(String name,String key,boolean initial){
        Switch sw=new Switch(this);sw.setText(name);sw.setTextSize(16);sw.setTextColor(0xff163b3a);
        sw.setChecked(p.getBoolean(key,initial));sw.setOnCheckedChangeListener((v,on)->{
            p.edit().putBoolean(key,on).apply();apply();
        });box(sw,46);
    }
    void apply(){if(WheelService.live!=null)WheelService.live.apply();update();}
    void update(){
        WheelService w=WheelService.live;
        boolean real=p.getBoolean("real",true);
        auth.setVisibility(real?View.VISIBLE:View.GONE);
        auth.setText(WheelService.granted()?"连接 / 重连滚轮服务":"授权 Shizuku");
        state.setText((w==null?"无障碍未开启":"无障碍已开启")+"   ·   "+
            (!real?"模拟手指滑动":!WheelService.granted()?"需授权 Shizuku":w==null?"已授权":w.status));
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);p=getSharedPreferences("wheel",0);
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(0xfff3f8f6);
        panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(24),dp(36),dp(24),dp(40));scroll.addView(panel);setContentView(scroll);
        scroll.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),
            i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
        line("指尖滚轮",29,0xff123e3e).setTypeface(Typeface.DEFAULT_BOLD);
        state=line("",15,0xff146965);
        button("打开无障碍设置",v->{try{startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));}
            catch(Exception e){toast("请在系统设置中搜索无障碍");}});
        auth=button("授权 Shizuku",v->{
            try{
                if(!Shizuku.pingBinder())toast("请先安装并启动 Shizuku，再返回本页");
                else if(!WheelService.granted())Shizuku.requestPermission(10);
                else if(WheelService.live==null)toast("请先启用指尖滚轮无障碍服务");
                else{WheelService.live.disconnect();WheelService.live.connect();}
            }catch(Exception e){toast("请在 Shizuku 内检查授权");}
        });
        toggle("真实鼠标滚轮","real",true);
        line("关闭后改用触摸滑动，无需 Shizuku。两种模式均作用于屏幕中心。",14,0xff506965);
        toggle("显示上下浮窗","show",true);
        toggle("音量键控制滚动","keys",false);
        line("拖动 ≡ 移动浮窗。接管音量键后，解锁时按 ＋ 向上，按 − 向下。关闭开关可恢复调音。",14,0xff506965);
        line("滚轮检测",20,0xff123e3e).setTypeface(Typeface.DEFAULT_BOLD);
        test=line("等待鼠标滚轮事件",16,0xff146965);
        line("将浮窗移至边缘，在本页按 ▲ 或 ▼。只统计本页收到的鼠标滚轮事件，触摸滑动不会计数。",14,0xff506965);
        Shizuku.addRequestPermissionResultListener(listener);
        Shizuku.addBinderReceivedListenerSticky(ready);
    }
    public boolean dispatchGenericMotionEvent(MotionEvent e){
        if(e.getActionMasked()==MotionEvent.ACTION_SCROLL && e.isFromSource(InputDevice.SOURCE_MOUSE)){
            float value=e.getAxisValue(MotionEvent.AXIS_VSCROLL);
            test.setText("已收到 "+(++count)+" 次   ·   VSCROLL "+value);return true;
        }
        return super.dispatchGenericMotionEvent(e);
    }
    protected void onResume(){super.onResume();active=this;ready.onBinderReceived();}
    protected void onPause(){active=null;super.onPause();}
    protected void onDestroy(){
        Shizuku.removeRequestPermissionResultListener(listener);
        Shizuku.removeBinderReceivedListener(ready);super.onDestroy();
    }
}
