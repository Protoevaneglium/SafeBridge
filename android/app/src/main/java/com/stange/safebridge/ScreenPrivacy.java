package com.stange.safebridge;
import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.util.AtomicFile;
import android.view.Window;
import android.view.WindowManager;
import java.io.File;
import java.io.IOException;
/** User-controlled normal Android screenshot restriction; not a promise against other cameras,
 * privileged or compromised devices, monitoring, or any capture outside SafeBridge. */
final class ScreenPrivacy {
 private ScreenPrivacy(){}
 private static AtomicFile setting(Context c){return new AtomicFile(new File(c.getNoBackupFilesDir(),"screenshot_protection_v1"));}
 static boolean enabled(Context c){
  try{byte[] value=setting(c).readFully();return value.length!=1||value[0]!=0;}
  catch(IOException|RuntimeException unreadable){return true;}
 }
 static boolean set(Context c,boolean protect){
  AtomicFile file=setting(c);
  try{
   var out=file.startWrite();
   try{out.write(protect?1:0);file.finishWrite(out);return enabled(c)==protect;}
   catch(IOException|RuntimeException failed){file.failWrite(out);}
  }catch(IOException|RuntimeException failed){/* retain previous choice */}
  return false;
 }
 static void apply(Activity a){apply(a.getWindow(),enabled(a));}
 private static void apply(Window window,boolean protect){
  if(window!=null){if(protect)window.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
   else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE);}
 }
 static void show(Activity a,Dialog d){apply(d.getWindow(),enabled(a));d.show();}
}
