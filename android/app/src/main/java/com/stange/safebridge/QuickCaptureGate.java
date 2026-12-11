package com.stange.safebridge;

/** One explicit recording request, scoped to the current Activity instance. */
final class QuickCaptureGate {
 enum Step { IDLE, CHOOSE_LOCATION, MIC_CAMERA_PERMISSION, LOCATION_PERMISSION, WAIT_PREVIEW, START }
 private boolean pending, video, location;
 private Step waiting=Step.IDLE;
 void request(boolean video){ clear();pending=true;this.video=video; }
 boolean video(){return video;}
 boolean location(){return location;}
 boolean waitingForPermission(){return waiting==Step.MIC_CAMERA_PERMISSION||waiting==Step.LOCATION_PERMISSION;}
 void resolveChoice(){if(waiting==Step.CHOOSE_LOCATION)waiting=Step.IDLE;}
 boolean permissionResult(Step step,boolean granted){
  if(waiting!=step||!waitingForPermission())return false;
  if(granted){waiting=Step.IDLE;}else{clear();}
  return true;
 }
 void onPause(){if(!waitingForPermission())clear();}
 void clear(){pending=false;waiting=Step.IDLE;}
 Step next(boolean safeToStart,boolean choiceKnown,boolean includeLocation,boolean captureGranted,boolean locationGranted,boolean previewReady){
  if(!pending||!safeToStart||waiting!=Step.IDLE)return Step.IDLE;
  location=includeLocation;
  if(!choiceKnown)return waiting=Step.CHOOSE_LOCATION;
  if(!captureGranted)return waiting=Step.MIC_CAMERA_PERMISSION;
  if(location&&!locationGranted)return waiting=Step.LOCATION_PERMISSION;
  if(video&&!previewReady)return Step.WAIT_PREVIEW;
  pending=false;return Step.START;
 }
}
