package com.stange.safebridge;
import java.io.IOException;
import java.util.Arrays;
public final class VideoStampPolicyTest {
 static int count;static void check(boolean pass){if(!pass)throw new AssertionError("check "+count);count++;}
 public static void main(String[] args)throws Exception{
  String base="Recording metadata (original saved separately; not a video overlay)\nDevice start time UTC (unverified): 2026-12-07T04:00:00Z\nElapsed capture duration estimate: 2000 ms\nFormat: MP4 video with audio\n";
  String captured=base+"Latitude: 12.345678\nLongitude: -98.765432\nAccuracy: 8.5 meters estimated horizontal radius (about 68% confidence; not a guaranteed boundary)\nFix time (UTC, supplied by device/provider): 2026-12-07T03:59:59Z\nFix age when this text was prepared: 1 seconds\nPermission: approximate location\nOlder fix — over 2 minutes old\nWarning: Android marks this as a mock/test location.\n";
  String stamp=VideoStampPolicy.text(RecordingMetadataText.defaultShare(captured));
  for(String expected:new String[]{"12.345678, -98.765432","Start UTC: 2026-12-07T04:00:00Z","Duration: 2000 ms","Accuracy: 8.5 m (estimate)","Fix UTC: 2026-12-07T03:59:59Z","Fix age at capture: 1 seconds","Approximate location permission","Stale or freshness uncertain","Mock/test location","Not authenticated"})check(stamp.contains(expected));
  String no=VideoStampPolicy.text(RecordingMetadataText.defaultShare(base+"Location unavailable (not collected).\n\nExplicitly attached later location snapshot, not recording location proof:\nLatitude: 55.555555\nLongitude: 66.666666\n"));check(no.contains("Location unavailable"));check(!no.contains("55.555555"));
  for(int r:new int[]{0,90,180,270}){int[] d=VideoStampPolicy.outputDimensions(640,480,r);check(Arrays.equals(d,r%180==0?new int[]{640,480}:new int[]{480,640}));float[] v=VideoStampPolicy.vertices(r);check(v.length==8);}
  check(Arrays.equals(VideoStampPolicy.vertices(90),new float[]{-1,1,-1,-1,1,1,1,-1}));
  for(int[] bad:new int[][]{{1,480,0},{640,481,0},{4000,480,0},{640,480,45}}){try{VideoStampPolicy.outputDimensions(bad[0],bad[1],bad[2]);throw new AssertionError();}catch(IOException rejected){count++;}}
  System.out.println("PASS "+count+" video stamp metadata, consent-bound location and orientation policy checks");
 }
}
