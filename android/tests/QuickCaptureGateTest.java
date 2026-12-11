package com.stange.safebridge;

import static com.stange.safebridge.QuickCaptureGate.Step.*;

public final class QuickCaptureGateTest {
 private static int passed;
 private static void eq(Object expected,Object actual){
  if(!expected.equals(actual))throw new AssertionError("Gate expected "+expected+" but got "+actual);
  passed++;
 }
 public static void main(String[] args){
  QuickCaptureGate entry=new QuickCaptureGate();
  entry.request(false);
  eq(IDLE,entry.next(false,false,false,false,false,false));
  eq(CHOOSE_LOCATION,entry.next(true,false,false,false,false,false));
  eq(IDLE,entry.next(true,true,false,true,false,false)); // choice click is required
  entry.resolveChoice();
  eq(MIC_CAMERA_PERMISSION,entry.next(true,true,false,false,false,false));
  eq(IDLE,entry.next(true,true,false,true,false,false)); // permission callback is required
  eq(false,entry.permissionResult(LOCATION_PERMISSION,true));
  entry.onPause(); // permissions may pause the Activity
  eq(true,entry.permissionResult(MIC_CAMERA_PERMISSION,true));
  eq(IDLE,entry.next(false,true,false,true,false,false));
  eq(START,entry.next(true,true,false,true,false,false)); // no video preview needed
  eq(false,entry.location());
  eq(IDLE,entry.next(true,true,false,true,false,false)); // single use
  entry.request(true);
  eq(LOCATION_PERMISSION,entry.next(true,true,true,true,false,false));
  eq(true,entry.permissionResult(LOCATION_PERMISSION,false));
  eq(IDLE,entry.next(true,true,false,true,false,true)); // no silent capture after denial
  entry.request(true);
  eq(WAIT_PREVIEW,entry.next(true,true,true,true,true,false));
  entry.onPause(); // ordinary backgrounding cancels unconsumed intent
  eq(IDLE,entry.next(true,true,true,true,true,true));
  entry.request(true);
  eq(WAIT_PREVIEW,entry.next(true,true,true,true,true,false));
  eq(START,entry.next(true,true,true,true,true,true));
  eq(true,entry.location());
  eq(true,entry.video());
  eq(IDLE,entry.next(true,true,true,true,true,true));
  QuickCaptureGate recreated=new QuickCaptureGate();
  eq(false,recreated.permissionResult(MIC_CAMERA_PERMISSION,true));
  eq(IDLE,recreated.next(true,true,true,true,true,true)); // no capture restored
  entry.request(false);
  eq(CHOOSE_LOCATION,entry.next(true,false,false,true,true,false));
  entry.clear();
  entry.resolveChoice();
  eq(IDLE,entry.next(true,true,false,true,true,false)); // canceled choice
  System.out.println("PASS quick capture gates: "+passed);
 }
}
