package com.stange.safebridge;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.hardware.Camera;
import android.media.CamcorderProfile;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.WindowManager;
import android.widget.Button;
import android.graphics.Bitmap;
import android.view.PixelCopy;
import java.util.ArrayList;
import java.time.Instant;
import java.util.Date;
import java.util.Locale;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.io.IOException;
import android.util.AtomicFile;

/** Explicit foreground-only capture. No network, external camera app or automatic sharing. */
@SuppressWarnings("deprecation")
public final class RecordingActivity extends Activity implements SurfaceHolder.Callback {
 static final String ACTION_AUDIO="com.stange.safebridge.RECORD_AUDIO";
 static final String ACTION_PHOTO="com.stange.safebridge.TAKE_PHOTO";
 static final String ACTION_VIDEO="com.stange.safebridge.RECORD_VIDEO";
 private static final int CAPTURE_PERMISSION=701, CAPTURE_LOCATION_PERMISSION=703;
 private static final String INCLUDE_LOCATION="capture_location_default_share_v2_opt_in";
 private final QuickCaptureGate quick=new QuickCaptureGate();
 private AtomicFile locationChoice;
 private Boolean includeLocation;
 private RecordingFiles files;
 private MediaRecorder recorder;
 private Camera camera;
 private File pending;
 private boolean visible,recording,video,finishing,awaitingPreview,preparingShare;
 private boolean photoRequested,photoMode,frontPreferred,activeFront,stillPending;
 private int cameraEpoch,frameWidth,frameHeight;
 private Button lensButton,shutterButton,photoButton;
 private volatile long shareRequest;
 private AlertDialog shareDialog;
 private long started,startedWall,captureToken,activeCaptureByteLimit;
 private String captureLocationText="Location unavailable (not collected).";
 private LocationSnapshot locationRequest;
 private TextView status;
 private Button audioButton,videoButton,stopButton,recentButton;
 private LinearLayout saved;
 private ContinuousScroll document;
 private SurfaceView preview;
 private AlertDialog confirmation;
 private final Handler handler=new Handler(Looper.getMainLooper());
 private final Runnable continueCapture=this::advanceCapture;
 private final Runnable previewTimeout=()->{awaitingPreview=false;quick.clear();status.setText("Camera preview did not become ready. Nothing captured. Try opening the photo or video camera again.");};
 private final Runnable tick=new Runnable(){public void run(){
  if(!recording)return;
  long elapsed=SystemClock.elapsedRealtime()-started;
  if(CaptureSpacePolicy.shouldStop(files.usableSpace())){stopCapture("Device storage is almost full.");return;}
  // MediaRecorder is itself responsible for the approximate file-size/duration boundaries.
  // The app's timer is a separate foreground fallback, allowing header finalization headroom.
  if(elapsed>=RecordingFiles.MAX_DURATION_MS || (pending!=null&&pending.length()>=activeCaptureByteLimit)){stopCapture("Per-recording limit reached.");return;}
  status.setText((video?"VIDEO + AUDIO":"AUDIO")+" RECORDING · "+elapsed/1000+" seconds. Tap Stop. Leaving this screen stops recording.");
  handler.postDelayed(this,250);
 }};
 @Override public void onCreate(Bundle state){
  super.onCreate(state);
  ScreenPrivacy.apply(this);
  try{files=new RecordingFiles(getFilesDir(),getNoBackupFilesDir());}catch(Exception unavailable){TextView error=new TextView(this);error.setText("Recording storage could not be opened or safely moved. Existing files have not been deleted. Nothing is recording. Do not uninstall or clear app data; close and retry. If this persists, request recovery help.");LinearLayout fallback=new LinearLayout(this);fallback.setOrientation(LinearLayout.VERTICAL);fallback.addView(error);button(fallback,"Quick exit",()->MainActivity.returnToCalculator(this));setContentView(fallback);return;}
  locationChoice=new AtomicFile(new File(getNoBackupFilesDir(),INCLUDE_LOCATION));
  try { byte[] stored=locationChoice.readFully();if(stored.length==1&&(stored[0]==0||stored[0]==1))includeLocation=stored[0]==1; }catch(IOException missing){}
  if(state==null&&ACTION_AUDIO.equals(getIntent().getAction()))quick.request(false);
  if(state==null&&ACTION_VIDEO.equals(getIntent().getAction()))quick.request(true);
  if(state==null&&ACTION_PHOTO.equals(getIntent().getAction())){photoRequested=true;quick.request(true);}
  LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
  root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft()+dp(12),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight()+dp(12),i.getSystemWindowInsetBottom());return i;});
  LinearLayout captureBar=new LinearLayout(this);
  stopButton=button(captureBar,"Stop recording",this::stopOrCloseCamera);stopButton.setEnabled(false);stopButton.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
  Button exit=button(captureBar,"Quick exit",()->MainActivity.returnToCalculator(this));exit.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));root.addView(captureBar);
  preview=new SurfaceView(this);preview.getHolder().addCallback(this);
  android.content.res.Configuration size=getResources().getConfiguration();
  // Keep the real camera surface attached when someone scrolls the controls.
  root.addView(preview,new LinearLayout.LayoutParams(-1,dp(size.screenHeightDp<500||size.fontScale>=1.35f?60:140)));
  LinearLayout cameraControls=new LinearLayout(this);
  lensButton=button(cameraControls,"Switch camera",this::switchLens);
  lensButton.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
  shutterButton=button(cameraControls,"Take photo",this::takeStill);
  shutterButton.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
  document=new ContinuousScroll(this);root.addView(document,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);
  status=new TextView(this);status.setTextSize(18);status.setText("Not recording. Choose audio or video.");content.addView(status);
  content.addView(cameraControls);recentButton=button(content,"Share recent media",this::shareRecent);
  saved=new LinearLayout(this);saved.setOrientation(LinearLayout.VERTICAL);content.addView(saved);
  button(content,"Close recording screen",()->finish());document.setSource(content);setContentView(UtilityChrome.stage(this,root));root.requestApplyInsets();refreshFiles();
  if(state!=null)document.restoreScroll(state.getInt("recording_scroll"));
 }
 private int dp(float value){return (int)(value*getResources().getDisplayMetrics().density+.5f);}
 @Override protected void onSaveInstanceState(Bundle state){
  if(document!=null)state.putInt("recording_scroll",document.scrollPosition());
  super.onSaveInstanceState(state);
 }
 private Button button(LinearLayout parent,String label,Runnable action){Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setStateListAnimator(null);b.setElevation(0);b.setTextColor(new android.content.res.ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{UtilityChrome.MUTED,label.equals("Stop recording")?android.graphics.Color.WHITE:UtilityChrome.INK}));b.setMinimumHeight(dp(48));b.setMinHeight(dp(48));b.setTextSize(15);b.setPadding(dp(12),dp(10),dp(12),dp(10));b.setBackground(UtilityChrome.action(this,label.equals("Stop recording")?UtilityChrome.EMERGENCY:UtilityChrome.LIGHT,10));b.setOnClickListener(v->action.run());LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(dp(3),dp(4),dp(3),dp(4));parent.addView(b,lp);return b;}
 private void text(LinearLayout parent,String value){TextView t=new TextView(this);t.setText(value);t.setTextSize(16);parent.addView(t);}
 private boolean permitted(boolean wantVideo){return photoRequested?checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED:
  checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED&&(!wantVideo||checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED);}
 private void choose(boolean wantVideo){
  if(!visible||recording||finishing||preparingShare||stillPending)return;
  if(photoMode)releaseCapture();photoRequested=false;
  awaitingPreview=false;handler.removeCallbacks(previewTimeout);quick.request(wantVideo);scheduleCapture();
 }
 private void choosePhoto(){
  if(!visible||recording||finishing||preparingShare||stillPending)return;
  if(photoMode){status.setText("Photo preview ready. Tap Take photo.");document.scrollTo(0,0);return;}
  awaitingPreview=false;handler.removeCallbacks(previewTimeout);photoRequested=true;quick.request(true);scheduleCapture();
 }
 private void scheduleCapture(){handler.removeCallbacks(continueCapture);handler.post(continueCapture);}
 private boolean previewReady(){return preview.getHolder().getSurface()!=null&&preview.getHolder().getSurface().isValid();}
 private void advanceCapture(){
  if(files==null)return;
  boolean wantVideo=quick.video();
  switch(quick.next(visible&&hasWindowFocus()&&!recording&&!finishing&&!preparingShare,includeLocation!=null,Boolean.TRUE.equals(includeLocation),permitted(wantVideo),LocationSnapshot.hasPermission(this),previewReady())){
   case CHOOSE_LOCATION: chooseLocation(true);break;
   case MIC_CAMERA_PERMISSION:
    status.setText("Approve Android’s "+(photoRequested?"camera":wantVideo?"camera and microphone":"microphone")+" prompt. Nothing is recording yet.");
    requestPermissions(photoRequested?new String[]{Manifest.permission.CAMERA}:wantVideo?new String[]{Manifest.permission.RECORD_AUDIO,Manifest.permission.CAMERA}:new String[]{Manifest.permission.RECORD_AUDIO},CAPTURE_PERMISSION);break;
   case LOCATION_PERMISSION:
    status.setText("Android will ask about optional location. If denied, tap the capture button again without location.");
    requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.ACCESS_FINE_LOCATION},CAPTURE_LOCATION_PERMISSION);break;
   case WAIT_PREVIEW:
    if(!awaitingPreview){awaitingPreview=true;handler.postDelayed(previewTimeout,3000);}
    break;
   case START:
    awaitingPreview=false;handler.removeCallbacks(previewTimeout);if(photoRequested)startPhotoPreview();else startCapture(wantVideo,quick.location());break;
   default: break;
  }
 }
 private void chooseLocation(boolean continueRecording){
  if(confirmation!=null)confirmation.dismiss();
  confirmation=new AlertDialog.Builder(this).setTitle("Save location with recordings and photos?")
    .setMessage("Capture is local and visible, and stops when you leave. Record only when safe and permitted. Device time and format are saved locally. Location is optional and may be old or approximate; for photos a recent last-known fix may be used. This is not proof of where the media was captured. When you choose to share a file, any saved capture location is included by default.")
    .setNeutralButton("Quick exit",(d,w)->{quick.clear();MainActivity.returnToCalculator(this);})
    .setNegativeButton(continueRecording?"Continue without location":"No location",(d,w)->saveLocationChoice(false,continueRecording))
    .setPositiveButton(continueRecording?"Continue with location":"Allow location tagging",(d,w)->saveLocationChoice(true,continueRecording))
    .setOnCancelListener(d->{if(continueRecording)quick.clear();}).create();
  ScreenPrivacy.show(this,confirmation);
 }
 private void saveLocationChoice(boolean include,boolean continueRecording){
  setLocationChoice(include);
  if(continueRecording){quick.resolveChoice();scheduleCapture();}
  else status.setText(include?"Location tagging on for future recordings. Android may ask for permission.":"Location tagging off for future recordings.");
 }
 private void setLocationChoice(boolean include){
  includeLocation=include;
  try{
   var out=locationChoice.startWrite();
   try{out.write(include?1:0);locationChoice.finishWrite(out);}
   catch(IOException failure){locationChoice.failWrite(out);}
  }catch(IOException unavailable){/* This choice remains active for this visit only. */}
 }
 @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] grants){
  super.onRequestPermissionsResult(code,permissions,grants);
  if(files==null)return;
  if(code==CAPTURE_PERMISSION){
   boolean granted=grants.length>0&&permitted(quick.video());if(!quick.permissionResult(QuickCaptureGate.Step.MIC_CAMERA_PERMISSION,granted)){
      if(!recording)status.setText(granted?"Permission granted. Tap Record audio, Record video or Open photo camera again.":"Required camera or microphone permission denied. Nothing captured.");return;}
   if(!granted)status.setText("Required camera or microphone permission denied. Nothing captured.");
   scheduleCapture();
  }else if(code==CAPTURE_LOCATION_PERMISSION){
   boolean granted=grants.length>0&&LocationSnapshot.hasPermission(this);if(!quick.permissionResult(QuickCaptureGate.Step.LOCATION_PERMISSION,granted)){
      if(!recording)status.setText("Location permission updated. Tap a capture button again.");return;}
   if(!granted){setLocationChoice(false);status.setText("Location permission denied. Nothing captured. Tap the capture button again to continue without location.");}
   scheduleCapture();
  }
 }
 private int cameraId(boolean front){
  Camera.CameraInfo i=new Camera.CameraInfo();
  for(int n=0;n<Camera.getNumberOfCameras();n++){Camera.getCameraInfo(n,i);if(i.facing==(front?Camera.CameraInfo.CAMERA_FACING_FRONT:Camera.CameraInfo.CAMERA_FACING_BACK))return n;}
  return -1;
 }
 private int preferredCamera(){
  int id=cameraId(frontPreferred);if(id>=0)return id;
  id=cameraId(!frontPreferred);if(id<0)throw new IllegalStateException("No camera available");return id;
 }
 private int rotationDegrees(){
  int r=getWindowManager().getDefaultDisplay().getRotation();
  return r==Surface.ROTATION_90?90:r==Surface.ROTATION_180?180:r==Surface.ROTATION_270?270:0;
 }
 private int setCameraPreview(int id,boolean configurePhoto)throws IOException{
  Camera.CameraInfo info=new Camera.CameraInfo();Camera.getCameraInfo(id,info);activeFront=info.facing==Camera.CameraInfo.CAMERA_FACING_FRONT;
  int degrees=rotationDegrees(),orientation=activeFront?(info.orientation+degrees)%360:(info.orientation-degrees+360)%360;
  camera=Camera.open(id);cameraEpoch++;
  camera.setErrorCallback((error,c)->{if(camera==c){if(recording)stopCapture("Camera interrupted.");else{releaseCapture();buttons();status.setText("Camera preview interrupted. Tap Open photo camera to retry.");}}});
  if(configurePhoto){
   Camera.Parameters p=camera.getParameters();Camera.Size best=null;
   for(Camera.Size size:p.getSupportedPictureSizes()){
    long pixels=(long)size.width*size.height;
    if(pixels<=3_500_000L&&(best==null||pixels>(long)best.width*best.height))best=size;
   }
   if(best==null)throw new IOException("No bounded still image size");
   p.setPictureSize(best.width,best.height);p.setRotation(orientation);p.setJpegQuality(90);camera.setParameters(p);
  }
  camera.setDisplayOrientation(activeFront?(360-orientation)%360:orientation);
  Camera.Size dimensions=camera.getParameters().getPreviewSize();
  frameWidth=orientation%180==0?dimensions.width:dimensions.height;
  frameHeight=orientation%180==0?dimensions.height:dimensions.width;
  camera.setPreviewDisplay(preview.getHolder());camera.startPreview();return orientation;
 }
 private void startPhotoPreview(){
  if(!visible||recording||!previewReady()||!permitted(true))return;
  try{
   setCameraPreview(preferredCamera(),true);
   photoMode=true;buttons();document.scrollTo(0,0);status.setText((activeFront?"Front":"Rear")+" photo camera ready. Tap Take photo. Nothing sent.");
  }catch(Exception unavailable){releaseCapture();buttons();status.setText("Photo camera could not open. Check camera permissions and try again.");}
 }
 private void switchLens(){
  if(!visible||finishing||preparingShare||stillPending||(recording&&!video))return;
  boolean next=!(recording||photoMode?activeFront:frontPreferred);
  try{if(cameraId(next)<0){status.setText("This device has no "+(next?"front":"rear")+" camera.");return;}}
  catch(RuntimeException unavailable){status.setText("Could not check whether the other camera is available.");return;}
  if(recording){
   boolean saved=stopCapture("Camera change. Previous clip ended.");
   frontPreferred=next;
   if(saved)choose(true); // Explicit switch starts a separate clip, not an in-place change.
   return;
  }
  boolean reOpen=photoMode;
  if(reOpen)releaseCapture();
  frontPreferred=next;
  if(reOpen)choosePhoto();
  else{buttons();status.setText((next?"Front":"Rear")+" camera selected for the next photo or video.");}
 }
 private void takeStill(){
  if(!visible||finishing||preparingShare||stillPending||(!photoMode&&!(recording&&video))||camera==null)return;
  if(files.captureByteLimit()==0){status.setText("Not enough free device storage for another capture. Existing media retained.");return;}
  final boolean fromVideo=recording,front=activeFront;
  final int epoch=cameraEpoch;
  final long wall=System.currentTimeMillis();
  final String capturedLocation=photoLocation();
  stillPending=true;buttons();
  if(fromVideo){
   // Copy a separate still from the running viewfinder; never issue takePicture on recorder-owned hardware.
   Bitmap frame=null;
   try{
    if(frameWidth<=0||frameHeight<=0)throw new IllegalStateException("Camera preview size unavailable");
    double shrink=Math.min(1,Math.sqrt(2_000_000.0/((long)frameWidth*frameHeight)));
    frame=Bitmap.createBitmap(Math.max(1,(int)(frameWidth*shrink)),Math.max(1,(int)(frameHeight*shrink)),Bitmap.Config.ARGB_8888);
    final Bitmap snapshot=frame;
    PixelCopy.request(preview,snapshot,result->{
     if(result!=PixelCopy.SUCCESS||!visible||epoch!=cameraEpoch||!recording){snapshot.recycle();stillResult(epoch,false);return;}
     saveStillAsync(epoch,wall,front,true,capturedLocation,null,snapshot);
    },handler);
   }catch(RuntimeException|OutOfMemoryError failed){if(frame!=null)frame.recycle();stillResult(epoch,false);}
  }else{
   try{camera.takePicture(null,null,(jpeg,source)->{
    if(!visible||epoch!=cameraEpoch||source!=camera){stillResult(epoch,false);return;}
    try{source.startPreview();}catch(RuntimeException interrupted){releaseCapture();buttons();status.setText("Photo preview ended unexpectedly. Reopen the camera.");}
    if(jpeg==null||jpeg.length==0){stillResult(epoch,false);return;}
    saveStillAsync(epoch,wall,front,false,capturedLocation,jpeg,null);
   });}catch(RuntimeException unavailable){stillResult(epoch,false);}
  }
 }
 private String photoLocation(){
  if(!Boolean.TRUE.equals(includeLocation)||!LocationSnapshot.hasPermission(this))return "Location unavailable (not collected).";
  final String[] text={"Location unavailable (no fresh device estimate)."};
  final long shutter=SystemClock.elapsedRealtimeNanos();
  try{new LocationSnapshot(this,new LocationSnapshot.Callback(){
   public void onSnapshot(LocationFix fix){if(!fix.isStale(shutter))text[0]="Earlier last-known device estimate, not verified photo location.\n"+fix.description(shutter);}
   public void onFailure(String reason){}
  }).lastKnown();}catch(RuntimeException ignored){}
  return text[0];
 }
 private void saveStillAsync(int epoch,long wall,boolean front,boolean viewfinder,String location,byte[] jpeg,Bitmap frame){
  new Thread(()->{
   boolean saved=false;
   try{
    if(frame!=null){try(java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream()){if(!frame.compress(Bitmap.CompressFormat.JPEG,90,out))throw new IOException("JPEG unavailable");jpegFromCapture(out.toByteArray(),wall,front,viewfinder,location);}}
    else jpegFromCapture(jpeg,wall,front,viewfinder,location);
    saved=true;
   }catch(Exception|OutOfMemoryError unavailable){/* Keep originals private and never claim a complete save if details failed. */}
   finally {if(frame!=null)frame.recycle();}
   boolean complete=saved;runOnUiThread(()->stillResult(epoch,complete));
  },"SafeBridge-private-photo-save").start();
 }
 private void jpegFromCapture(byte[] jpeg,long wall,boolean front,boolean viewfinder,String where)throws IOException{
  File file=files.savePhoto(jpeg);
  files.saveMetadata(file,"SafeBridge photo metadata (original saved separately)\nDevice capture time UTC (unverified): "+Instant.ofEpochMilli(wall)+"\nFormat: JPEG\nCamera: "+(front?"front":"rear")+"\nCapture: "+(viewfinder?"still from video viewfinder, not full sensor resolution":"dedicated photo")+"\n"+where+"\nDevice time and location metadata are not authenticated.\n");
 }
 private void stillResult(int epoch,boolean savedOkay){
  if(epoch!=cameraEpoch||!visible)return;
  stillPending=false;refreshFiles();
  if(!recording)status.setText(savedOkay?"Photo saved locally. Nothing sent.":"Photo could not be fully saved. Nothing sent.");
  else Toast.makeText(this,savedOkay?"Photo saved. Video continues.":"Photo not saved. Video continues.",Toast.LENGTH_SHORT).show();
 }
 private CamcorderProfile videoProfile(int cameraId)throws IOException{
  for(int quality:new int[]{CamcorderProfile.QUALITY_480P,CamcorderProfile.QUALITY_LOW,CamcorderProfile.QUALITY_720P}){
   if(!CamcorderProfile.hasProfile(cameraId,quality))continue;
   CamcorderProfile p=CamcorderProfile.get(cameraId,quality);
   if(p==null||p.videoFrameWidth<2||p.videoFrameHeight<2||p.videoFrameRate<1)continue;
   try{VideoStampPolicy.outputDimensions(p.videoFrameWidth,p.videoFrameHeight,0);return p;}
   catch(IOException invalid){/* try the next supported bounded profile */}
  }
  throw new IOException("No compatible camera video profile");
 }
 private void startCapture(boolean wantVideo,boolean tagLocation){
  if(!visible||recording||finishing||!permitted(wantVideo)||(tagLocation&&!LocationSnapshot.hasPermission(this)))return;
  try{
   activeCaptureByteLimit=files.captureByteLimit();
   if(activeCaptureByteLimit==0){status.setText("Not enough free device storage to record. Existing recordings are retained.");return;}
   if(wantVideo&&!previewReady()){status.setText("Video preview is not ready. Try again while this screen is visible.");return;}
   if(locationRequest!=null){locationRequest.cancel();locationRequest=null;}
   captureToken++;captureLocationText=tagLocation?"Capture-start location requested; no snapshot arrived during active capture.":"Location unavailable (not collected).";
   video=wantVideo;pending=files.createPending(video);
   recorder=Build.VERSION.SDK_INT>=31?new MediaRecorder(this):new MediaRecorder();
   if(video){
    int cameraId=preferredCamera(),orientation=setCameraPreview(cameraId,false);
    camera.unlock();recorder.setCamera(camera);
    recorder.setAudioSource(MediaRecorder.AudioSource.MIC);recorder.setVideoSource(MediaRecorder.VideoSource.CAMERA);
    // Prefer supported camera profiles, but request explicit MP4/AVC/AAC so that originals
    // are playable and the stamped export does not fail because a vendor profile uses another audio codec.
    CamcorderProfile profile=videoProfile(cameraId);
    recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
    recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264);
    recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
    recorder.setVideoSize(profile.videoFrameWidth,profile.videoFrameHeight);
    recorder.setVideoFrameRate(Math.max(1,Math.min(30,profile.videoFrameRate)));
    recorder.setVideoEncodingBitRate(Math.max(128_000,Math.min(1_200_000,profile.videoBitRate)));
    recorder.setAudioChannels(1);recorder.setAudioSamplingRate(44_100);recorder.setAudioEncodingBitRate(96_000);
    recorder.setOrientationHint(orientation);recorder.setPreviewDisplay(preview.getHolder().getSurface());
   }else{
    recorder.setAudioSource(MediaRecorder.AudioSource.MIC);recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);recorder.setAudioChannels(1);recorder.setAudioEncodingBitRate(96000);recorder.setAudioSamplingRate(44100);
   }
   recorder.setOutputFile(pending.getAbsolutePath());recorder.setMaxDuration(RecordingFiles.MAX_DURATION_MS);recorder.setMaxFileSize(activeCaptureByteLimit);
   recorder.setOnInfoListener((r,what,extra)->{if(r==recorder&&(what==MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED||what==MediaRecorder.MEDIA_RECORDER_INFO_MAX_FILESIZE_REACHED))stopCapture("Per-recording limit reached.");});
   recorder.setOnErrorListener((r,what,extra)->{if(r==recorder)stopCapture("Recorder interrupted.");});
   recorder.prepare();recorder.start();recording=true;started=SystemClock.elapsedRealtime();startedWall=System.currentTimeMillis();document.scrollTo(0,0);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);buttons();handler.post(tick);if(tagLocation)requestCaptureLocation(captureToken,pending);
  }catch(Exception failure){releaseCapture();pending=null;refreshFiles();status.setText("Recording could not start ("+failure.getClass().getSimpleName()+"). Any incomplete file is retained for explicit discard. Check Android camera/microphone permission, privacy switches and free storage; close other camera or microphone apps and try again.");buttons();}
 }
 /** Bind the optional request to exactly this active capture, never a later clip. */
 private void requestCaptureLocation(long token,File captureFile){
  final long requestedAt=SystemClock.elapsedRealtime();
  try{
   locationRequest=new LocationSnapshot(this,new LocationSnapshot.Callback(){
    private boolean current(){return visible&&recording&&captureToken==token&&pending==captureFile;}
    public void onSnapshot(LocationFix fix){if(!current())return;long arrivedAt=SystemClock.elapsedRealtime();captureLocationText="Optional capture-start location snapshot, not verified recording location.\nLocation request delay after recorder start: "+Math.max(0,requestedAt-started)+" ms\nCallback delay after request: "+Math.max(0,arrivedAt-requestedAt)+" ms\n"+fix.description(SystemClock.elapsedRealtimeNanos())+"\nFix age above is at callback, not a continuously updated age. Location may be cached; metadata is not authenticated.";}
    public void onFailure(String message){if(!current())return;captureLocationText="Capture-start location unavailable. Request delay after recorder start: "+Math.max(0,requestedAt-started)+" ms; failure callback delay: "+Math.max(0,SystemClock.elapsedRealtime()-requestedAt)+" ms. No coordinates attached. "+message;}
   });locationRequest.request();
  }catch(Exception unavailable){if(visible&&recording&&captureToken==token&&pending==captureFile)captureLocationText="Capture-start location unavailable. No coordinates attached.";if(locationRequest!=null){try{locationRequest.cancel();}catch(RuntimeException ignored){}locationRequest=null;}}
 }
 private boolean stopCapture(String reason){
  if(finishing)return false;if(!recording){releaseCapture();return false;}
  finishing=true;recording=false;captureToken++;if(locationRequest!=null){locationRequest.cancel();locationRequest=null;}handler.removeCallbacks(tick);boolean success=false;
  try{recorder.stop();success=true;}catch(RuntimeException unusable){success=false;}
  releaseCapture();
  if(success)try{File complete=files.finish(pending,video);pending=null;
   String metadata="Recording metadata (original saved separately; not a video overlay)\nDevice start time UTC (unverified): "+Instant.ofEpochMilli(startedWall)+"\nElapsed capture duration estimate: "+Math.max(0,SystemClock.elapsedRealtime()-started)+" ms\nFormat: "+(video?"MP4 video with audio":"M4A / AAC audio")+"\n"+captureLocationText+"\nDevice time/duration are not authenticated. No guarantee of evidentiary integrity.\n";
   boolean metadataSaved=true;try{files.saveMetadata(complete,metadata);}catch(Exception unavailable){metadataSaved=false;}
   status.setText(reason+" Saved locally: "+complete.getName()+". Not shared."+(metadataSaved?" Metadata saved separately.":" Metadata could not be saved."));}catch(Exception invalid){success=false;}
  if(!success){pending=null;status.setText(reason+" No completed clip confirmed. Any incomplete file is retained for explicit discard; it may not be playable.");}
  finishing=false;buttons();refreshFiles();return success;
 }
 private void stopOrCloseCamera(){
  if(photoMode&&!recording){releaseCapture();buttons();status.setText("Photo camera closed. Nothing sent.");}
  else stopCapture("Stopped.");
 }
 private void releaseCapture(){handler.removeCallbacks(tick);recording=false;photoMode=false;stillPending=false;cameraEpoch++;if(recorder!=null){try{recorder.setOnInfoListener(null);recorder.setOnErrorListener(null);recorder.release();}catch(RuntimeException ignored){}recorder=null;}if(camera!=null){try{camera.setErrorCallback(null);camera.release();}catch(RuntimeException ignored){}camera=null;}getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);}
 private void buttons(){if(audioButton==null||photoButton==null)return;
  lensButton.setText(recording?"Switch camera (new clip)":photoMode?"Switch photo camera":(frontPreferred?"Use rear camera":"Use front camera"));
  lensButton.setEnabled(!finishing&&!preparingShare&&!stillPending&&(!recording||video));
  shutterButton.setEnabled(!finishing&&!preparingShare&&!stillPending&&(photoMode||(recording&&video)));
  photoButton.setEnabled(!recording&&!finishing&&!preparingShare&&!stillPending);
  audioButton.setEnabled(!recording&&!finishing&&!preparingShare);videoButton.setEnabled(!recording&&!finishing&&!preparingShare&&!stillPending);recentButton.setEnabled(!recording&&!finishing&&!preparingShare&&!stillPending&&files.list().length>0);stopButton.setText(photoMode?"Close photo camera":"Stop recording");stopButton.setEnabled(recording||photoMode);}
 private void refreshFiles(){saved.removeAllViews();
  audioButton=button(saved,"Record audio",()->choose(false));videoButton=button(saved,"Record video + audio",()->choose(true));photoButton=button(saved,"Open photo camera",this::choosePhoto);
  button(saved,"Change location tagging for future recordings",()->{if(visible&&!recording){quick.clear();chooseLocation(false);}});
  text(saved,"Recording can reveal use through system indicators and device access. Consent and laws vary. No stealth or evidence-quality guarantee. Files stay in this app until deletion or uninstall. Shared copies cannot be recalled. Nothing is sent automatically.");
  text(saved,"No saved-media count limit. Each recording is limited to 5 minutes / approximately 50 MiB (less if device storage is low). Existing media is never removed automatically. No background recording or automatic restart. Interrupted files may be unusable. Metadata stays separate from originals; sharing includes saved capture details as message text and file tags. Photos and videos show a permanent stamp in their shared copies. Video export may take time; originals remain unchanged.");
  text(saved,"Saved recordings");try{File[] clips=files.list();if(clips.length==0)text(saved,"No completed clips saved.");for(File file:clips){text(saved,mediaKind(file)+" · saved "+readableSavedTime(file)+" · "+file.length()/1024+" KiB");button(saved,"View metadata",()->showMetadata(file));button(saved,"Share clip with details",()->openShare(file,false));button(saved,"Share clip + separate metadata file",()->openShare(file,true));button(saved,"Delete this clip",()->delete(file));}File[] partials=files.listPending();if(partials.length>0)button(saved,"Discard incomplete recordings ("+partials.length+")",()->{if(recording||!visible)return;ScreenPrivacy.show(this,new AlertDialog.Builder(this).setTitle("Discard incomplete recordings?").setMessage("These files may contain incomplete captured material. Delete these local partial files? This cannot recall copies or guarantee forensic erasure.").setNeutralButton("Quick exit",(d,w)->MainActivity.returnToCalculator(this)).setNegativeButton("Cancel",null).setPositiveButton("Discard incomplete files",(d,w)->{if(!visible||recording)return;try{for(File part:partials)files.discard(part);status.setText("Incomplete local recordings discarded.");}catch(Exception failed){status.setText("Some incomplete files could not be deleted.");}refreshFiles();}).create());});}catch(Exception failure){text(saved,"Saved recordings could not be listed.");}buttons();}
 private Uri uri(File file){return new Uri.Builder().scheme("content").authority(getPackageName()+".recordings").appendPath(file.getName()).build();}
 private void showMetadata(File file){if(!visible)return;try{new PagedDialog.Builder(this).setTitle("Separate metadata text").setMessage(files.readMetadata(file)).setPositiveButton("Close",null).show();}catch(Exception invalid){status.setText("Metadata could not be read.");}}
 private String mediaKind(File file){return RecordingFiles.isPhoto(file.getName())?"Photo":file.getName().endsWith(".mp4")?"Video":"Audio";}
 private String readableSavedTime(File file){
  Locale locale=getResources().getConfiguration().getLocales().get(0);
  String pattern=android.text.format.DateFormat.getBestDateTimePattern(locale,android.text.format.DateFormat.is24HourFormat(this)?"yMMMdHms":"yMMMdhms");
  return new java.text.SimpleDateFormat(pattern,locale).format(new Date(file.lastModified()));
 }
 private void shareRecent(){
  if(!visible||recording||preparingShare||stillPending)return;
  File[] clips=files.list();
  if(clips.length==0){status.setText("No completed media to share.");return;}
  String[] labels=new String[Math.min(clips.length,5)];
  for(int i=0;i<labels.length;i++){File clip=clips[i];labels[i]=(i==0?"Latest · ":"")+(i+1)+". "+mediaKind(clip)+" · "+readableSavedTime(clip);}
  TextView disclosure=new TextView(this);disclosure.setTextSize(16);disclosure.setPadding(dp(16),dp(8),dp(16),dp(8));
  disclosure.setText("Includes saved capture location and details as text. Photos and videos show a permanent stamp.");
  shareDialog=new AlertDialog.Builder(this).setTitle("Share recent media")
   .setView(disclosure).setItems(labels,(d,i)->{d.dismiss();openShare(clips[i],false);})
   .setNegativeButton("Cancel",null).setNeutralButton("Quick exit",(d,w)->MainActivity.returnToCalculator(this)).create();
  ScreenPrivacy.show(this,shareDialog);
 }
 private Uri sharedUri(RecordingFiles.ShareExport export,String name){
  return new Uri.Builder().scheme("content").authority(getPackageName()+".recordings").appendPath("share").appendPath(export.id).appendPath(name).build();
 }
 private void openShare(File file,boolean separateFile){
  if(!visible||recording||preparingShare||stillPending)return;
  quick.clear();awaitingPreview=false;handler.removeCallbacks(previewTimeout);
  if(photoMode)releaseCapture();
  if(locationRequest!=null){locationRequest.cancel();locationRequest=null;}
  preparingShare=true;long request=++shareRequest;buttons();
  status.setText("Preparing a media copy with details. Video may take time; nothing sent.");
  new Thread(()->{
   try{
    RecordingFiles.ShareExport export=files.prepareExport(file,(source,destination,details)->{
     if(RecordingFiles.isPhoto(source.getName()))PhotoOverlay.create(source,destination,details);
     else if(source.getName().endsWith(".mp4"))VideoOverlay.create(source,destination,details,()->request==shareRequest);
     else MediaMetadataExport.create(source,destination,details,true);
    },()->request==shareRequest,RecordingMetadataText::defaultShare);
    String caption=export.metadataText;
    runOnUiThread(()->{
     if(request!=shareRequest||!visible||recording){forgetShare(export);return;}
     preparingShare=false;buttons();
     if(!launchChooser(sharedUri(export,export.mediaName),sharedUri(export,export.metadataName),RecordingFiles.mime(export.mediaName),caption,separateFile))forgetShare(export);
    });
   }catch(Exception failed){runOnUiThread(()->{
    if(request!=shareRequest||!visible)return;
    preparingShare=false;buttons();status.setText("Could not prepare the required details or overlay. Nothing sent. The original is unchanged.");
   });}
  },"SafeBridge-media-export").start();
 }
 private void forgetShare(RecordingFiles.ShareExport export){
  try{files.discardExport(export);}catch(Exception ignored){/* A bounded private generation is pruned on a later export. */}
 }
 private boolean launchChooser(Uri media,Uri metadata,String mime,String caption,boolean separateFile){
  try{
   ClipData clip=new ClipData("SafeBridge media and details",new String[]{mime,"text/plain"},new ClipData.Item(caption,null,null,media));
   Intent send;
   if(separateFile){
    ArrayList<Uri> uris=new ArrayList<>();uris.add(media);uris.add(metadata);clip.addItem(new ClipData.Item(metadata));
    ArrayList<CharSequence> captions=new ArrayList<>();captions.add(caption);captions.add("");
    send=new Intent(Intent.ACTION_SEND_MULTIPLE).setType("*/*").putParcelableArrayListExtra(Intent.EXTRA_STREAM,uris).putCharSequenceArrayListExtra(Intent.EXTRA_TEXT,captions);
   }else send=new Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM,media).putExtra(Intent.EXTRA_TEXT,caption);
   send.setClipData(clip);send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(Intent.createChooser(send,"Choose app and recipient"));
   status.setText("Sharing screen opened. Some apps may omit text or file tags. Check the message before sending.");return true;
  }catch(Exception unavailable){status.setText("Sharing could not be opened. No delivery is confirmed.");return false;}
 }
 private void delete(File file){if(recording||!visible||preparingShare)return;ScreenPrivacy.show(this,new AlertDialog.Builder(this).setTitle("Delete local recording?").setMessage("Delete this app's copy of "+file.getName()+"? Shared copies cannot be recalled. Deletion is not a guarantee of forensic erasure.").setNeutralButton("Quick exit",(d,w)->MainActivity.returnToCalculator(this)).setNegativeButton("Cancel",null).setPositiveButton("Delete local copy",(d,w)->{if(!visible||recording||preparingShare)return;try{Uri uri=new Uri.Builder().scheme("content").authority(getPackageName()+".recordings").appendPath(file.getName()).build();revokeUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);revokeUriPermission(uri(files.metadataFor(file)),Intent.FLAG_GRANT_READ_URI_PERMISSION);files.discard(file);status.setText("Local deletion requested. Shared copies cannot be recalled.");refreshFiles();}catch(Exception failed){status.setText("Could not confirm deletion.");}}).create());}
 @Override protected void onResume(){super.onResume();ScreenPrivacy.apply(this);visible=true;if(files!=null)refreshFiles();scheduleCapture();}
 @Override public void onWindowFocusChanged(boolean hasFocus){super.onWindowFocusChanged(hasFocus);if(hasFocus)scheduleCapture();}
 @Override protected void onPause(){visible=false;quick.onPause();
  if(preparingShare){shareRequest++;preparingShare=false;status.setText("Share preparation canceled. Nothing sent.");buttons();}
  if(shareDialog!=null){shareDialog.dismiss();shareDialog=null;}PagedDialog.dismissFor(this);
  awaitingPreview=false;handler.removeCallbacks(previewTimeout);handler.removeCallbacks(continueCapture);if(locationRequest!=null){locationRequest.cancel();locationRequest=null;}if(confirmation!=null){confirmation.dismiss();confirmation=null;}stopCapture("Recording stopped because this screen was left.");buttons();super.onPause();}
 @Override protected void onStop(){quick.clear();super.onStop();}
 @Override protected void onDestroy(){quick.clear();handler.removeCallbacks(continueCapture);handler.removeCallbacks(previewTimeout);stopCapture("Recording interrupted.");releaseCapture();pending=null;super.onDestroy();}
 @Override public void surfaceCreated(SurfaceHolder holder){scheduleCapture();}
 @Override public void surfaceChanged(SurfaceHolder holder,int format,int width,int height){if(awaitingPreview)scheduleCapture();}
 @Override public void surfaceDestroyed(SurfaceHolder holder){if(video&&recording)stopCapture("Video preview closed.");else if(photoMode){releaseCapture();buttons();}}
}
