package in.ripple.local;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.os.*;
import android.net.*;
import android.net.wifi.*;
import android.hardware.*;
import android.media.*;
import android.content.*;
import android.view.*;
import android.webkit.*;
import android.widget.Toast;
import android.provider.Settings;
import java.io.*;
import java.nio.charset.StandardCharsets;

public final class MainActivity extends Activity implements SensorEventListener {
    private WebView web;
    private ConnectivityManager connectivity;
    private WifiManager wifi;
    private SensorManager sensors;
    private Sensor accel;
    private ToneGenerator tone;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean foreground, ready, moved, haveGravity;
    private float gx,gy,gz;
    private String pending;
    private Network lastNetwork;
    private int link;

    private String asset(String name) throws IOException {
        try(InputStream in=getAssets().open(name); ByteArrayOutputStream bytes=new ByteArrayOutputStream()){
            byte[] buf=new byte[4096];
            int n;
            while((n=in.read(buf))!=-1) bytes.write(buf,0,n);
            return bytes.toString("UTF-8");
        }
    }
    @SuppressLint("SetJavaScriptEnabled")
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        connectivity=getSystemService(ConnectivityManager.class);
        wifi=getApplicationContext().getSystemService(WifiManager.class);
        sensors=getSystemService(SensorManager.class);
        accel=sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        web=new WebView(this);
        web.setBackgroundColor(0xff0b151b);
        setContentView(web);
        if(Build.VERSION.SDK_INT>=35) {
            web.setOnApplyWindowInsetsListener((v,w)->{
                android.graphics.Insets i=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                v.setPadding(i.left,i.top,i.right,i.bottom);
                return WindowInsets.CONSUMED;
            });
            web.requestApplyInsets();
        }
        WebSettings s=web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setBlockNetworkLoads(true);
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r){return true;}
            @Override public void onPageFinished(WebView v,String u){ready=true; begin();}
        });
        web.addJavascriptInterface(new Controls(),"WaveStridePhone");
        try {
            String html=asset("index.html").replace("<script src=\"meter.js\"></script>", "<script>"+asset("meter.js")+"</script>");
            web.loadDataWithBaseURL("https://wavestride.invalid/",html,"text/html","utf-8",null);
        } catch(IOException e){toast("Missing app files. Please reinstall.");}
    }
    private void toast(String msg){ Toast.makeText(this,msg,Toast.LENGTH_LONG).show(); }
    private void js(String line){ if(ready)web.evaluateJavascript(line,null); }
    private void begin(){
        handler.removeCallbacks(poll);
        if(foreground && ready) handler.post(poll);
    }
    @SuppressWarnings("deprecation")
    private final Runnable poll=new Runnable(){
        @Override public void run(){
            if(!foreground || !ready)return;
            int db=-127, mhz=0;
            try{
                Network n=connectivity.getActiveNetwork();
                NetworkCapabilities cap=connectivity.getNetworkCapabilities(n);
                if(cap!=null && cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                        && !cap.hasTransport(NetworkCapabilities.TRANSPORT_VPN)){
                    WifiInfo info=null;
                    if(Build.VERSION.SDK_INT>=31 && cap.getTransportInfo() instanceof WifiInfo)
                        info=(WifiInfo)cap.getTransportInfo();
                    if(info==null || info.getRssi()<=-127) info=wifi.getConnectionInfo();
                    if(info!=null && info.getSupplicantState()==SupplicantState.COMPLETED){
                        db=info.getRssi();
                        mhz=info.getFrequency();
                        if(!n.equals(lastNetwork)){lastNetwork=n; link++;}
                    }
                }
            }catch(RuntimeException denied){db=-127;}
            js("sample("+db+","+mhz+","+link+","+moved+","+SystemClock.elapsedRealtime()+")");
            moved=false;
            handler.postDelayed(this,1000);
        }
    };
    @Override public void onSensorChanged(SensorEvent ev){
        float x=ev.values[0], y=ev.values[1], z=ev.values[2];
        if(!haveGravity){gx=x;gy=y;gz=z;haveGravity=true;return;}
        float dx=x-gx,dy=y-gy,dz=z-gz;
        if(dx*dx+dy*dy+dz*dz>1.44f) moved=true;
        gx+=.18f*dx; gy+=.18f*dy; gz+=.18f*dz;
    }
    @Override public void onAccuracyChanged(Sensor sensor,int accuracy){}
    @Override public void onResume(){
        super.onResume(); foreground=true; web.onResume();
        haveGravity=false; moved=false;
        if(accel!=null)sensors.registerListener(this,accel,SensorManager.SENSOR_DELAY_NORMAL);
        begin();
    }
    @Override public void onPause(){
        foreground=false;
        handler.removeCallbacks(poll);
        sensors.unregisterListener(this);
        web.setKeepScreenOn(false);
        js("suspendMeter()");
        web.onPause();
        if(tone!=null){tone.release();tone=null;}
        super.onPause();
    }
    @Override public void onDestroy(){ ready=false; web.destroy(); super.onDestroy(); }
    public final class Controls {
        @JavascriptInterface public void settings(){
            runOnUiThread(()->{
                try{startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS));}
                catch(ActivityNotFoundException e){toast("Open Wi-Fi in your phone settings.");}
            });
        }
        @JavascriptInterface public void stayOn(boolean on){
            runOnUiThread(()->web.setKeepScreenOn(on && foreground));
        }
        @JavascriptInterface public void cue(final boolean start){
            runOnUiThread(()->{
                if(!foreground)return;
                try{
                    if(tone==null)tone=new ToneGenerator(AudioManager.STREAM_MUSIC,65);
                    tone.startTone(start?ToneGenerator.TONE_PROP_BEEP:ToneGenerator.TONE_PROP_BEEP2,500);
                }catch(RuntimeException ignored){}
            });
        }
        @JavascriptInterface public void save(final String csv){
            if(csv==null || csv.length()>500000 || !csv.startsWith("elapsed_s,phase,rssi_dbm,frequency_mhz,baseline_dbm,threshold_db,flag\n"))return;
            runOnUiThread(()->{
                pending=csv;
                Intent save=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("text/csv").putExtra(Intent.EXTRA_TITLE,"WaveStride-"+System.currentTimeMillis()+".csv");
                try{startActivityForResult(save,19);}
                catch(ActivityNotFoundException e){pending=null; toast("No document picker installed.");}
            });
        }
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=19)return;
        String csv=pending; pending=null;
        if(result!=RESULT_OK || data==null || data.getData()==null)return;
        if(csv==null){toast("Session ended. Please repeat the test.");return;}
        Uri uri=data.getData();
        new Thread(()->{
            try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
                if(out==null)throw new IOException();
                out.write(csv.getBytes(StandardCharsets.UTF_8));
            }catch(Exception e){runOnUiThread(()->toast("Could not save. Choose a different folder."));return;}
            runOnUiThread(()->toast("CSV saved"));
        }).start();
    }
}
