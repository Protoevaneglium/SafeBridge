package com.stange.safebridge;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.media.ExifInterface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import java.io.*;
import java.nio.file.*;

/** Generates an explicitly requested share copy with the frozen sidecar drawn below the image. */
final class PhotoOverlay {
 private PhotoOverlay(){}
 private static Matrix orientation(int orientation){
  Matrix m=new Matrix();
  switch(orientation){
   case ExifInterface.ORIENTATION_FLIP_HORIZONTAL:m.setScale(-1,1);break;
   case ExifInterface.ORIENTATION_ROTATE_180:m.setRotate(180);break;
   case ExifInterface.ORIENTATION_FLIP_VERTICAL:m.setScale(1,-1);break;
   case ExifInterface.ORIENTATION_TRANSPOSE:m.setRotate(90);m.postScale(-1,1);break;
   case ExifInterface.ORIENTATION_ROTATE_90:m.setRotate(90);break;
   case ExifInterface.ORIENTATION_TRANSVERSE:m.setRotate(-90);m.postScale(-1,1);break;
   case ExifInterface.ORIENTATION_ROTATE_270:m.setRotate(-90);break;
   default:break;
  }
  return m;
 }
 static void create(File source,File destination,String exactMetadata)throws IOException{
  PhotoOverlayPolicy.metadata(exactMetadata);
  Path src=source.toPath(),dst=destination.toPath();
  if(!Files.isRegularFile(src,LinkOption.NOFOLLOW_LINKS)||source.length()>PhotoOverlayPolicy.MAX_BYTES||Files.exists(dst,LinkOption.NOFOLLOW_LINKS)||
     !Files.isDirectory(dst.getParent(),LinkOption.NOFOLLOW_LINKS)||source.getCanonicalFile().equals(destination.getCanonicalFile()))throw new IOException("Use original photo and a new private export");
  if(Thread.currentThread().isInterrupted())throw new IOException("Photo export canceled");
  Bitmap decoded=null,oriented=null,overlay=null;boolean created=false,done=false;
  try{
   BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;BitmapFactory.decodeFile(source.getAbsolutePath(),bounds);
   if(!"image/jpeg".equals(bounds.outMimeType))throw new IOException("Photo is not a JPEG");
   BitmapFactory.Options settings=new BitmapFactory.Options();
   settings.inSampleSize=PhotoOverlayPolicy.sample(bounds.outWidth,bounds.outHeight);
   settings.inPreferredConfig=Bitmap.Config.ARGB_8888;
   decoded=BitmapFactory.decodeFile(source.getAbsolutePath(),settings);
   if(decoded==null||decoded.getWidth()>PhotoOverlayPolicy.MAX_DECODE_DIM||decoded.getHeight()>PhotoOverlayPolicy.MAX_DECODE_DIM||
      (long)decoded.getWidth()*decoded.getHeight()>PhotoOverlayPolicy.MAX_DECODE_PIXELS)throw new IOException("Could not decode bounded photo");
   ExifInterface exif=new ExifInterface(source.getAbsolutePath());
   Matrix orient=orientation(exif.getAttributeInt(ExifInterface.TAG_ORIENTATION,ExifInterface.ORIENTATION_NORMAL));
   oriented=orient.isIdentity()?decoded:Bitmap.createBitmap(decoded,0,0,decoded.getWidth(),decoded.getHeight(),orient,true);
   if(oriented!=decoded){decoded.recycle();decoded=null;}
   int width=Math.max(oriented.getWidth(),640),photoHeight=oriented.getHeight(),padding=Math.round(width*.036f);
   TextPaint paint=new TextPaint(Paint.ANTI_ALIAS_FLAG);paint.setColor(Color.WHITE);paint.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));paint.setTextSize(width*.038f);
   StaticLayout text=StaticLayout.Builder.obtain(exactMetadata,0,exactMetadata.length(),paint,width-padding*2)
     .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(padding*.20f,1).setIncludePad(true).build();
   int footerHeight=text.getHeight()+padding*2;
   PhotoOverlayPolicy.output(width,photoHeight,footerHeight);
   if(Thread.currentThread().isInterrupted())throw new IOException("Photo export canceled");
   overlay=Bitmap.createBitmap(width,photoHeight+footerHeight,Bitmap.Config.ARGB_8888);
   Canvas canvas=new Canvas(overlay);canvas.drawColor(0xff14212b);
   canvas.drawBitmap(oriented,(width-oriented.getWidth())*.5f,0,null);
   canvas.save();canvas.translate(padding,photoHeight+padding);text.draw(canvas);canvas.restore();
   // Fresh pixels only: Bitmap JPEG encoding does not copy original EXIF or GPS blocks.
   try(OutputStream out=Files.newOutputStream(dst,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE)){
    created=true;
    if(!overlay.compress(Bitmap.CompressFormat.JPEG,90,out))throw new IOException("Could not encode photo share copy");
   }
   if(Files.size(dst)<=0||Files.size(dst)>PhotoOverlayPolicy.MAX_BYTES)throw new IOException("Photo share copy exceeds storage limit");
   if(Thread.currentThread().isInterrupted())throw new IOException("Photo export canceled");
   done=true;
  }catch(OutOfMemoryError allocation){throw new IOException("Photo export would exceed device memory; original retained",allocation);}
  finally{
   if(overlay!=null)overlay.recycle();if(oriented!=null&&oriented!=decoded)oriented.recycle();if(decoded!=null)decoded.recycle();
   if(created&&!done)Files.deleteIfExists(dst);
  }
 }
}
