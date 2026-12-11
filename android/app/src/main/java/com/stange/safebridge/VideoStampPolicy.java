package com.stange.safebridge;
import java.io.IOException;
import java.util.*;
/** Compact visible capture details; never extrapolates or samples a location at share time. */
final class VideoStampPolicy {
 private VideoStampPolicy(){}
 static String text(String details)throws IOException{
  PhotoOverlayPolicy.metadata(details);
  List<String> lines=new ArrayList<>();
  lines.add("SafeBridge • capture details (device estimates)");
  String start=field(details,"Device start time UTC (unverified): "),duration=field(details,"Elapsed capture duration estimate: ");
  if(start!=null)lines.add("Start UTC: "+start);
  if(duration!=null)lines.add("Duration: "+duration);
  String lat=field(details,"Latitude: "),lon=field(details,"Longitude: ");
  if(lat!=null&&lon!=null){
   lines.add("Capture location: "+lat+", "+lon);
   String accuracy=field(details,"Accuracy: ");if(accuracy!=null)lines.add("Accuracy: "+accuracy.split(" meters estimated",2)[0]+(accuracy.contains(" meters estimated")?" m (estimate)":""));
   String fix=field(details,"Fix time (UTC, supplied by device/provider): "),age=field(details,"Fix age when this text was prepared: ");
   if(fix!=null)lines.add("Fix UTC: "+fix);
   if(age!=null)lines.add("Fix age at capture: "+age);
   if(details.contains("Older fix")||details.contains("Freshness unknown"))lines.add("Stale or freshness uncertain");
   if(details.contains("approximate location"))lines.add("Approximate location permission");
   if(details.contains("mock/test location"))lines.add("Mock/test location");
  }else lines.add("Location unavailable (no saved capture fix)");
  lines.add("Not authenticated • not live tracking");
  return String.join("\n",lines);
 }
 private static String field(String details,String prefix){for(String line:details.split("\n"))if(line.startsWith(prefix))return line.substring(prefix.length());return null;}
 static int[] outputDimensions(int w,int h,int r)throws IOException{
  if(w<2||h<2||w>1920||h>1920||(long)w*h>2_073_600L||w%2!=0||h%2!=0||(r!=0&&r!=90&&r!=180&&r!=270))throw new IOException("Unsupported capture dimensions or rotation");
  return r%180==0?new int[]{w,h}:new int[]{h,w};
 }
 static float[] vertices(int r){
  float[] v={-1,-1,1,-1,-1,1,1,1};
  for(int i=0;i<v.length;i+=2){float x=v[i],y=v[i+1];switch(r){case 90:v[i]=y;v[i+1]=-x;break;case 180:v[i]=-x;v[i+1]=-y;break;case 270:v[i]=-y;v[i+1]=x;break;default:break;}}
  return v;
 }
}
