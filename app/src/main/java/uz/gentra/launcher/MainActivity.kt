
package uz.gentra.launcher
import android.Manifest;import android.app.Activity;import android.bluetooth.*;import android.content.*;import android.content.pm.PackageManager;import android.location.*;import android.os.*;import android.speech.tts.TextToSpeech;import android.view.*;import android.webkit.*;import org.json.JSONArray;import org.json.JSONObject;import java.io.*;import java.util.*
class MainActivity:Activity(),TextToSpeech.OnInitListener{
 lateinit var web:WebView; lateinit var tts:TextToSpeech; var sock:BluetoothSocket?=null; @Volatile var obdOn=false
 override fun onCreate(b:Bundle?){super.onCreate(b);window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
  requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.BLUETOOTH_CONNECT,Manifest.permission.RECORD_AUDIO),1)
  tts=TextToSpeech(this,this); web=WebView(this); setContentView(web)
  web.settings.javaScriptEnabled=true; web.settings.domStorageEnabled=true; web.settings.mediaPlaybackRequiresUserGesture=false
  web.addJavascriptInterface(Bridge(),"Android"); web.loadUrl("file:///android_asset/index.html"); startGps()}
 override fun onInit(s:Int){tts.language=Locale("ru")}
 fun js(s:String){runOnUiThread{web.evaluateJavascript(s,null)}}
 fun startGps(){try{val lm=getSystemService(LOCATION_SERVICE) as LocationManager
  lm.requestLocationUpdates(LocationManager.GPS_PROVIDER,2000,5f){loc->
   Thread{try{val a=Geocoder(this,Locale("uz")).getFromLocation(loc.latitude,loc.longitude,1)?.firstOrNull()
    val city=a?.locality?:a?.adminArea?:""; val dist=a?.subAdminArea?:""; val mah=a?.subLocality?:a?.thoroughfare?:""
    js("onGps(${JSONObject.quote(city)},${JSONObject.quote(dist)},${JSONObject.quote(mah)},${loc.latitude},${loc.longitude},${(loc.speed*3.6).toInt()})")
   }catch(e:Exception){}}.start()}}catch(e:Exception){}}
 inner class Bridge{
  @JavascriptInterface fun speak(t:String){tts.speak(t,TextToSpeech.QUEUE_FLUSH,null,"laska")}
  @JavascriptInterface fun launchApp(pkg:String){try{startActivity(packageManager.getLaunchIntentForPackage(pkg))}catch(e:Exception){}}
  @JavascriptInterface fun apps():String{val arr=JSONArray();packageManager.getInstalledApplications(0).forEach{val i=packageManager.getLaunchIntentForPackage(it.packageName);if(i!=null)arr.put(JSONObject().put("name",packageManager.getApplicationLabel(it).toString()).put("pkg",it.packageName))};return arr.toString()}
  @JavascriptInterface fun connectObd(){Thread{try{
    val ad=(getSystemService(BLUETOOTH_SERVICE) as BluetoothManager).adapter
    val dev=ad.bondedDevices.firstOrNull{it.name?.contains("OBD",true)==true||it.name?.contains("ELM",true)==true}?:ad.bondedDevices.firstOrNull()
    sock=dev?.createRfcommSocketToServiceRecord(UUID.fromString("00001101-0000-1000-8000-00805F9B34FB"));sock?.connect();obdOn=true
    val out=sock!!.outputStream;val inp=BufferedReader(InputStreamReader(sock!!.inputStream))
    fun cmd(c:String):String{out.write((c+"\r").toByteArray());Thread.sleep(250);val sb=StringBuilder();while(inp.ready())sb.append(inp.read().toChar());return sb.toString()}
    cmd("ATZ");cmd("ATE0");cmd("ATSP0");js("onObdStatus('OBD2 уланди')")
    while(obdOn){fun hex(c:String):Int{val r=cmd(c).replace(" ","").replace(">","");val i=r.indexOf("41");return if(i>=0&&r.length>=i+6)r.substring(i+4,i+6).toIntOrNull(16)?:0 else 0}
     val speed=hex("010D");val rpmRaw=cmd("010C").replace(" ","");val rpm=0;val temp=hex("0105")-40;val volt=cmd("ATRV").trim()
     js("onObd($speed,$rpm,$temp,${JSONObject.quote(volt)})");Thread.sleep(500)}
   }catch(e:Exception){js("onObdStatus('OBD2 топилмади: жуфтланган ELM327 керак')")}}.start()}
 }
 override fun onDestroy(){obdOn=false;try{sock?.close()}catch(e:Exception){};super.onDestroy()}
}
