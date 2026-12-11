package com.stange.safebridge;
import android.graphics.*;
import android.media.*;
import android.opengl.*;
import android.os.*;
import android.text.*;
import android.view.Surface;
import java.io.*;
import java.nio.*;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;

/** Offline decoder surface -> GL stamp -> AVC encoder, with copied original AAC.
 * Original recording is unchanged. Fail closed rather than silently share unstamped video.
 */
final class VideoOverlay {
 private VideoOverlay(){}
 private static final long LIMIT=RecordingFiles.MAX_BYTES;
 private static void current(BooleanSupplier valid)throws IOException{if(Thread.currentThread().isInterrupted()||!valid.getAsBoolean())throw new IOException("Video share canceled");}
 static void create(File source,File destination,String metadata,BooleanSupplier valid)throws IOException {
  String stamp=VideoStampPolicy.text(metadata);
  if(!Files.isRegularFile(source.toPath(),LinkOption.NOFOLLOW_LINKS)||source.length()<24||source.length()>LIMIT||Files.exists(destination.toPath())||source.getCanonicalFile().equals(destination.getCanonicalFile()))throw new IOException("Invalid private video export");
  current(valid);
  Path temp=Files.createTempFile(destination.getParentFile().toPath(),"metadata-export-",".tmp");
  try{transcode(source,temp.toFile(),stamp,valid);current(valid);MediaMetadataExport.create(temp.toFile(),destination,metadata,true);current(valid);}
  catch(RuntimeException|OutOfMemoryError failed){throw new IOException("Video stamp unavailable; original retained",failed);}
  finally{Files.deleteIfExists(temp);}
 }
 private static void transcode(File source,File temp,String stamp,BooleanSupplier valid)throws IOException {
  MediaExtractor video=new MediaExtractor(),audio=new MediaExtractor();MediaCodec decoder=null,encoder=null;MediaMuxer muxer=null;Surface input=null;Render render=null;
  boolean decoderStarted=false,encoderStarted=false,muxStarted=false;
  try{
   video.setDataSource(source.getAbsolutePath());audio.setDataSource(source.getAbsolutePath());
   int vi=-1,ai=-1;MediaFormat vf=null,af=null;
   for(int i=0;i<video.getTrackCount();i++){
    MediaFormat f=video.getTrackFormat(i);String mime=f.getString(MediaFormat.KEY_MIME);
    if(mime!=null&&mime.startsWith("video/")&&vi<0){vi=i;vf=f;}else if(mime!=null&&mime.startsWith("audio/")&&ai<0){ai=i;af=f;}
   }
   if(vi<0||ai<0||vf==null||af==null||!"audio/mp4a-latm".equals(af.getString(MediaFormat.KEY_MIME)))throw new IOException("Recording must contain supported video and AAC audio");
   int w=vf.getInteger(MediaFormat.KEY_WIDTH),h=vf.getInteger(MediaFormat.KEY_HEIGHT),r=vf.containsKey(MediaFormat.KEY_ROTATION)?vf.getInteger(MediaFormat.KEY_ROTATION):0;
   int[] dims=VideoStampPolicy.outputDimensions(w,h,r);
   int fps=vf.containsKey(MediaFormat.KEY_FRAME_RATE)?Math.max(1,Math.min(60,vf.getInteger(MediaFormat.KEY_FRAME_RATE))):30;
   long duration=vf.containsKey(MediaFormat.KEY_DURATION)?vf.getLong(MediaFormat.KEY_DURATION):0;
   if(duration<=0||duration>310_000_000L)throw new IOException("Unsupported video duration");
   int bitrate=(int)Math.max(120_000,Math.min(2_000_000,source.length()*8_000_000L/duration*80/100));
   MediaFormat out=MediaFormat.createVideoFormat("video/avc",dims[0],dims[1]);
   out.setInteger(MediaFormat.KEY_COLOR_FORMAT,MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface);
   out.setInteger(MediaFormat.KEY_BIT_RATE,bitrate);out.setInteger(MediaFormat.KEY_FRAME_RATE,fps);out.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL,1);
   out.setInteger(MediaFormat.KEY_PROFILE,MediaCodecInfo.CodecProfileLevel.AVCProfileBaseline);
   encoder=MediaCodec.createEncoderByType("video/avc");encoder.configure(out,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE);input=encoder.createInputSurface();encoder.start();encoderStarted=true;
   render=new Render(input,dims[0],dims[1],r,stamp);
   vf.setInteger(MediaFormat.KEY_ROTATION,0);decoder=MediaCodec.createDecoderByType(vf.getString(MediaFormat.KEY_MIME));decoder.configure(vf,render.decoderSurface,null,0);decoder.start();decoderStarted=true;
   video.selectTrack(vi);audio.selectTrack(ai);
   muxer=new MediaMuxer(temp.getAbsolutePath(),MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
   int at=muxer.addTrack(af),vt=-1;
   long fv=video.getSampleTime(),fa=audio.getSampleTime();if(fv<0||fa<0)throw new IOException("Missing media samples");
   long origin=Math.min(fv,fa),lastFrame=-1,lastEncoded=-1;
   AudioCopy copy=new AudioCopy(audio,af,origin);
   MediaCodec.BufferInfo di=new MediaCodec.BufferInfo(),ei=new MediaCodec.BufferInfo();
   boolean inputDone=false,decoderDone=false,encoderDone=false;int frames=0,encoded=0;
   long deadline=SystemClock.elapsedRealtime()+Math.max(120_000L,duration/1000*4);
   while(!encoderDone){
    current(valid);if(SystemClock.elapsedRealtime()>deadline||temp.length()>LIMIT)throw new IOException("Video export exceeded time or size bound");
    for(;;){
     int i=encoder.dequeueOutputBuffer(ei,0);if(i==MediaCodec.INFO_TRY_AGAIN_LATER)break;
     if(i==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){if(muxStarted)throw new IOException("Unexpected encoder format change");vt=muxer.addTrack(encoder.getOutputFormat());muxer.start();muxStarted=true;}
     else if(i>=0){
      ByteBuffer b=encoder.getOutputBuffer(i);
      if((ei.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0&&ei.size>0){
       if(!muxStarted||b==null||ei.presentationTimeUs<0||ei.presentationTimeUs<=lastEncoded)throw new IOException("Invalid encoded sample");
       b.position(ei.offset);b.limit(ei.offset+ei.size);copy.through(muxer,at,ei.presentationTimeUs,valid);
       muxer.writeSampleData(vt,b,ei);lastEncoded=ei.presentationTimeUs;encoded++;
      }
      encoderDone=(ei.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;encoder.releaseOutputBuffer(i,false);if(encoderDone)break;
     }
    }
    if(encoderDone)break;
    if(!inputDone){
     int i=decoder.dequeueInputBuffer(0);if(i>=0){
      ByteBuffer b=decoder.getInputBuffer(i);if(b==null)throw new IOException("Decoder input unavailable");b.clear();
      int n=video.readSampleData(b,0);
      if(n<0){decoder.queueInputBuffer(i,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);inputDone=true;}
      else{long pts=video.getSampleTime()-origin;if(pts<0)throw new IOException("Invalid video timestamp");decoder.queueInputBuffer(i,0,n,pts,0);video.advance();}
     }
    }
    if(!decoderDone){
     int i=decoder.dequeueOutputBuffer(di,10_000);
     if(i>=0){
      boolean show=di.size>0;long pts=di.presentationTimeUs;decoderDone=(di.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;
      if(show&&(pts<0||pts<=lastFrame))throw new IOException("Unsupported video timestamp order");
      decoder.releaseOutputBuffer(i,show);
      if(show){render.draw(pts,valid);lastFrame=pts;if(++frames>20_000)throw new IOException("Frame limit exceeded");}
      if(decoderDone)encoder.signalEndOfInputStream();
     }
    }else SystemClock.sleep(2);
   }
   if(!muxStarted||frames==0||encoded!=frames)throw new IOException("Missing encoded frames");
   copy.through(muxer,at,Long.MAX_VALUE,valid);if(copy.samples==0)throw new IOException("Missing audio");
   muxer.stop();muxStarted=false;if(temp.length()<=0||temp.length()>LIMIT)throw new IOException("Invalid stamped video");
  }finally{
   if(decoder!=null){try{if(decoderStarted)decoder.stop();}catch(RuntimeException ignored){}try{decoder.release();}catch(RuntimeException ignored){}}
   if(render!=null)render.close();
   if(encoder!=null){try{if(encoderStarted)encoder.stop();}catch(RuntimeException ignored){}try{encoder.release();}catch(RuntimeException ignored){}}
   if(input!=null)input.release();
   if(muxer!=null){try{if(muxStarted)muxer.stop();}catch(RuntimeException ignored){}try{muxer.release();}catch(RuntimeException ignored){}}
   video.release();audio.release();
  }
 }
 private static final class AudioCopy {
  final MediaExtractor audio;final long origin;final ByteBuffer buffer;final MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();long last=-1;int samples;
  AudioCopy(MediaExtractor audio,MediaFormat format,long origin)throws IOException{
   this.audio=audio;this.origin=origin;int max=format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)?format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE):262144;
   if(max<1||max>1_048_576)throw new IOException("Unsupported audio buffer");buffer=ByteBuffer.allocateDirect(Math.max(max,262144));
  }
  void through(MediaMuxer muxer,int track,long until,BooleanSupplier valid)throws IOException{
   while(audio.getSampleTime()>=0&&audio.getSampleTime()-origin<=until){
    current(valid);buffer.clear();int n=audio.readSampleData(buffer,0);long pts=audio.getSampleTime()-origin;
    if(n<=0||n>buffer.capacity()||pts<0||pts<=last||samples++>100_000)throw new IOException("Invalid audio samples");
    info.set(0,n,pts,0);buffer.position(0);buffer.limit(n);muxer.writeSampleData(track,buffer,info);last=pts;audio.advance();
   }
  }
 }
 private static final class Render implements AutoCloseable {
  EGLDisplay display=EGL14.EGL_NO_DISPLAY;EGLContext context=EGL14.EGL_NO_CONTEXT;EGLSurface surface=EGL14.EGL_NO_SURFACE;
  SurfaceTexture texture;Surface decoderSurface;HandlerThread callbacks;final Semaphore available=new Semaphore(0);
  final int w,h;int videoProgram,stampProgram,oes,stampTexture,stampHeight;
  final FloatBuffer vertices,normal=buffer(VideoStampPolicy.vertices(0)),uv=buffer(new float[]{0,0,1,0,0,1,1,1}),stampUv=buffer(new float[]{0,1,1,1,0,0,1,0});
  final float[] matrix=new float[16],identity=new float[16];
  static final String VERT="attribute vec4 position; attribute vec4 coord; uniform mat4 transform; varying vec2 tex; void main(){gl_Position=position;tex=(transform*coord).xy;}";
  static final String VIDEO="#extension GL_OES_EGL_image_external : require\nprecision mediump float; varying vec2 tex; uniform samplerExternalOES image; void main(){gl_FragColor=texture2D(image,tex);}";
  static final String STAMP="precision mediump float; varying vec2 tex; uniform sampler2D image; void main(){gl_FragColor=texture2D(image,tex);}";
  Render(Surface input,int width,int height,int rotation,String stamp)throws IOException {
   w=width;h=height;vertices=buffer(VideoStampPolicy.vertices(rotation));android.opengl.Matrix.setIdentityM(identity,0);
   try{
    display=EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);int[] versions=new int[2];
    if(display==EGL14.EGL_NO_DISPLAY||!EGL14.eglInitialize(display,versions,0,versions,1))throw new IOException("EGL unavailable");
    int[] attrs={EGL14.EGL_RED_SIZE,8,EGL14.EGL_GREEN_SIZE,8,EGL14.EGL_BLUE_SIZE,8,EGL14.EGL_RENDERABLE_TYPE,EGL14.EGL_OPENGL_ES2_BIT,EGL14.EGL_SURFACE_TYPE,EGL14.EGL_WINDOW_BIT,0x3142,1,EGL14.EGL_NONE};
    EGLConfig[] configs=new EGLConfig[1];int[] count=new int[1];
    if(!EGL14.eglChooseConfig(display,attrs,0,configs,0,1,count,0)||count[0]<1)throw new IOException("Recordable EGL unavailable");
    context=EGL14.eglCreateContext(display,configs[0],EGL14.EGL_NO_CONTEXT,new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION,2,EGL14.EGL_NONE},0);
    surface=EGL14.eglCreateWindowSurface(display,configs[0],input,new int[]{EGL14.EGL_NONE},0);
    if(context==EGL14.EGL_NO_CONTEXT||surface==EGL14.EGL_NO_SURFACE||!EGL14.eglMakeCurrent(display,surface,surface,context))throw new IOException("EGL surface unavailable");
    videoProgram=program(VERT,VIDEO);stampProgram=program(VERT,STAMP);oes=texture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES);
    texture=new SurfaceTexture(oes);callbacks=new HandlerThread("SafeBridge-video-frame");callbacks.start();
    texture.setOnFrameAvailableListener(t->available.release(),new Handler(callbacks.getLooper()));decoderSurface=new Surface(texture);
    Bitmap bitmap=stampBitmap(w,h,stamp);
    try{stampHeight=bitmap.getHeight();stampTexture=texture(GLES20.GL_TEXTURE_2D);GLUtils.texImage2D(GLES20.GL_TEXTURE_2D,0,bitmap,0);checkGl();}finally{bitmap.recycle();}
   }catch(IOException|RuntimeException|OutOfMemoryError failed){close();throw failed;}
  }
  void draw(long pts,BooleanSupplier valid)throws IOException {
   long until=SystemClock.elapsedRealtime()+5000;
   try{while(!available.tryAcquire(50,TimeUnit.MILLISECONDS)){current(valid);if(SystemClock.elapsedRealtime()>until)throw new IOException("Video frame unavailable");}}
   catch(InterruptedException canceled){Thread.currentThread().interrupt();throw new IOException("Video stamp canceled",canceled);}
   texture.updateTexImage();texture.getTransformMatrix(matrix);
   GLES20.glViewport(0,0,w,h);GLES20.glClearColor(0,0,0,1);GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
   pass(videoProgram,GLES11Ext.GL_TEXTURE_EXTERNAL_OES,oes,vertices,uv,matrix);GLES20.glViewport(0,0,w,stampHeight);
   pass(stampProgram,GLES20.GL_TEXTURE_2D,stampTexture,normal,stampUv,identity);checkGl();current(valid);
   if(!EGLExt.eglPresentationTimeANDROID(display,surface,pts*1000L)||!EGL14.eglSwapBuffers(display,surface))throw new IOException("Encode surface failed");
  }
  static Bitmap stampBitmap(int width,int height,String stamp)throws IOException{
   TextPaint paint=new TextPaint(Paint.ANTI_ALIAS_FLAG);paint.setColor(Color.WHITE);paint.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));
   int padding=Math.max(6,width/70);StaticLayout layout=null;
   for(float size=Math.max(12,width/32f);size>=10;size--){paint.setTextSize(size);layout=StaticLayout.Builder.obtain(stamp,0,stamp.length(),paint,width-2*padding).setIncludePad(false).setLineSpacing(1,1).build();if(layout.getHeight()+2*padding<=height*.48f)break;layout=null;}
   if(layout==null)throw new IOException("Stamp cannot fit legibly");
   Bitmap bitmap=Bitmap.createBitmap(width,layout.getHeight()+padding*2,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(bitmap);canvas.drawColor(0xff14212b);canvas.translate(padding,padding);layout.draw(canvas);return bitmap;
  }
  static FloatBuffer buffer(float[] v){FloatBuffer b=ByteBuffer.allocateDirect(v.length*4).order(ByteOrder.nativeOrder()).asFloatBuffer();b.put(v).position(0);return b;}
  static int texture(int target){int[] t=new int[1];GLES20.glGenTextures(1,t,0);GLES20.glBindTexture(target,t[0]);GLES20.glTexParameteri(target,GLES20.GL_TEXTURE_MIN_FILTER,GLES20.GL_LINEAR);GLES20.glTexParameteri(target,GLES20.GL_TEXTURE_MAG_FILTER,GLES20.GL_LINEAR);GLES20.glTexParameteri(target,GLES20.GL_TEXTURE_WRAP_S,GLES20.GL_CLAMP_TO_EDGE);GLES20.glTexParameteri(target,GLES20.GL_TEXTURE_WRAP_T,GLES20.GL_CLAMP_TO_EDGE);return t[0];}
  static int shader(int type,String code)throws IOException{int id=GLES20.glCreateShader(type);GLES20.glShaderSource(id,code);GLES20.glCompileShader(id);int[] ok=new int[1];GLES20.glGetShaderiv(id,GLES20.GL_COMPILE_STATUS,ok,0);if(ok[0]==0){GLES20.glDeleteShader(id);throw new IOException("Shader unavailable");}return id;}
  static int program(String vert,String frag)throws IOException{int v=shader(GLES20.GL_VERTEX_SHADER,vert),f=shader(GLES20.GL_FRAGMENT_SHADER,frag),p=GLES20.glCreateProgram();GLES20.glAttachShader(p,v);GLES20.glAttachShader(p,f);GLES20.glLinkProgram(p);GLES20.glDeleteShader(v);GLES20.glDeleteShader(f);int[] ok=new int[1];GLES20.glGetProgramiv(p,GLES20.GL_LINK_STATUS,ok,0);if(ok[0]==0){GLES20.glDeleteProgram(p);throw new IOException("Shader link failed");}return p;}
  static void pass(int p,int target,int texture,FloatBuffer vertices,FloatBuffer coords,float[] transform){GLES20.glUseProgram(p);int a=GLES20.glGetAttribLocation(p,"position"),b=GLES20.glGetAttribLocation(p,"coord");vertices.position(0);coords.position(0);GLES20.glEnableVertexAttribArray(a);GLES20.glVertexAttribPointer(a,2,GLES20.GL_FLOAT,false,0,vertices);GLES20.glEnableVertexAttribArray(b);GLES20.glVertexAttribPointer(b,2,GLES20.GL_FLOAT,false,0,coords);GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(p,"transform"),1,false,transform,0);GLES20.glActiveTexture(GLES20.GL_TEXTURE0);GLES20.glBindTexture(target,texture);GLES20.glUniform1i(GLES20.glGetUniformLocation(p,"image"),0);GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP,0,4);GLES20.glDisableVertexAttribArray(a);GLES20.glDisableVertexAttribArray(b);}
  static void checkGl()throws IOException{if(GLES20.glGetError()!=GLES20.GL_NO_ERROR)throw new IOException("Video render failed");}
  public void close(){if(decoderSurface!=null)decoderSurface.release();if(texture!=null)texture.release();if(callbacks!=null)callbacks.quitSafely();if(display!=EGL14.EGL_NO_DISPLAY){EGL14.eglMakeCurrent(display,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_CONTEXT);if(surface!=EGL14.EGL_NO_SURFACE)EGL14.eglDestroySurface(display,surface);if(context!=EGL14.EGL_NO_CONTEXT)EGL14.eglDestroyContext(display,context);EGL14.eglReleaseThread();EGL14.eglTerminate(display);}}
 }
}
