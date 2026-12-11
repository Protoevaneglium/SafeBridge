package com.stange.safebridge;
/** MediaRecorder may exceed its approximate stop threshold slightly while finalizing a container.
 * Reserve real disk headroom. Never count or delete older recordings to make space.
 */
final class CaptureSpacePolicy {
 private CaptureSpacePolicy(){}
 static final long FINALIZATION_RESERVE=2L*1024*1024;
 static final long MIN_CAPTURE_BYTES=512L*1024;
 static final long CONTAINER_HEADROOM=512L*1024;
 static long byteLimit(long usable){
  if(usable<FINALIZATION_RESERVE+MIN_CAPTURE_BYTES)return 0;
  return Math.min(RecordingFiles.MAX_BYTES-CONTAINER_HEADROOM,usable-FINALIZATION_RESERVE);
 }
 static boolean shouldStop(long usable){return usable<=FINALIZATION_RESERVE;}
}
