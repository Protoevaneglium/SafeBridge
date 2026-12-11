package com.stange.safebridge;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Bounds for a camera JPEG and its opt-in visible details copy. */
final class PhotoOverlayPolicy {
 static final int MAX_BYTES=16*1024*1024, MAX_SOURCE_DIM=12_288, MAX_DECODE_DIM=2048;
 static final long MAX_SOURCE_PIXELS=60_000_000L, MAX_DECODE_PIXELS=4_194_304L, MAX_OUTPUT_PIXELS=7_000_000L;
 private PhotoOverlayPolicy(){}
 static boolean cameraJpeg(byte[] bytes){
  // Check JPEG framing and a bounded supported frame header; rendering later verifies decoder output.
  if(bytes==null||bytes.length<12||bytes.length>MAX_BYTES)return false;
  int n=bytes.length;
  if(u8(bytes,0)!=255||u8(bytes,1)!=216||u8(bytes,n-2)!=255||u8(bytes,n-1)!=217)return false;
  boolean frame=false;
  for(int at=2,segments=0;at<n-2&&segments++<2048;){
   if(u8(bytes,at++)!=255)return false;
   while(at<n-2&&u8(bytes,at)==255)at++;
   if(at>=n-2)return false;
   int tag=u8(bytes,at++);
   if(at+2>n-2||tag==0||tag==216||tag==217||tag==1||(tag>=208&&tag<=215))return false;
   int length=u16(bytes,at);
   if(length<2||at+length>n-2)return false;
   if(tag==192||tag==193||tag==194){
    if(frame||length<11||u8(bytes,at+2)!=8||length!=8+3*u8(bytes,at+7))return false;
    try{sample(u16(bytes,at+5),u16(bytes,at+3));}catch(IOException invalid){return false;}
    frame=true;
   }
   if(tag==218)return frame&&length>=8&&at+length<n-2;
   at+=length;
  }
  return false;
 }
 private static int u8(byte[] bytes,int at){return bytes[at]&255;}
 private static int u16(byte[] bytes,int at){return (u8(bytes,at)<<8)|u8(bytes,at+1);}

 static int sample(int width,int height)throws IOException{
  if(width<=0||height<=0||width>MAX_SOURCE_DIM||height>MAX_SOURCE_DIM||(long)width*height>MAX_SOURCE_PIXELS)throw new IOException("Invalid photo dimensions");
  int sample=1;
  while(ceilDiv(width,sample)>MAX_DECODE_DIM||ceilDiv(height,sample)>MAX_DECODE_DIM||(long)ceilDiv(width,sample)*ceilDiv(height,sample)>MAX_DECODE_PIXELS)sample*=2;
  return sample;
 }
 private static int ceilDiv(int value,int by){return (value+by-1)/by;}
 static void output(int width,int height,int detailsHeight)throws IOException{
  if(width<1||width>MAX_DECODE_DIM||height<1||height>MAX_DECODE_DIM||detailsHeight<1||detailsHeight>2500||(long)width*(height+detailsHeight)>MAX_OUTPUT_PIXELS)throw new IOException("Photo details do not fit this export");
 }
 static void metadata(String details)throws IOException{
  if(details==null||details.trim().isEmpty()||details.length()>16384||details.getBytes(StandardCharsets.UTF_8).length>16384)throw new IOException("Missing or excessive photo details");
  for(int p=0;p<details.length();){
   int c=details.codePointAt(p);p+=Character.charCount(c);
   int type=Character.getType(c);
   if((type==Character.CONTROL&&c!='\n'&&c!='\t')||type==Character.SURROGATE||type==Character.FORMAT)throw new IOException("Unsupported photo detail characters");
  }
 }
}
