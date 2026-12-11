package com.stange.safebridge;
public final class CaptureSpacePolicyTest {
 static int checks;
 static void test(boolean value){checks++;if(!value)throw new AssertionError("Storage budget case "+checks);}
 public static void main(String[] ignored){
  long r=CaptureSpacePolicy.FINALIZATION_RESERVE,m=CaptureSpacePolicy.MIN_CAPTURE_BYTES,h=CaptureSpacePolicy.CONTAINER_HEADROOM;
  test(CaptureSpacePolicy.byteLimit(-1)==0);
  test(CaptureSpacePolicy.byteLimit(0)==0);
  test(CaptureSpacePolicy.byteLimit(r+m-1)==0);
  test(CaptureSpacePolicy.byteLimit(r+m)==m);
  test(CaptureSpacePolicy.byteLimit(r+5*m)==5*m);
  test(CaptureSpacePolicy.byteLimit(Long.MAX_VALUE)==RecordingFiles.MAX_BYTES-h);
  test(!CaptureSpacePolicy.shouldStop(r+1));
  test(CaptureSpacePolicy.shouldStop(r));
  test(CaptureSpacePolicy.shouldStop(0));
  System.out.println("PASS "+checks+" actual-storage capture budget cases");
 }
}
