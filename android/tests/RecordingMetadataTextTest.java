package com.stange.safebridge;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;

public final class RecordingMetadataTextTest {
 private static int checks;
 private static final String V113="Recording metadata (separate text, not embedded or a video overlay)\n";
 private static final String V114="Recording metadata (original saved separately; not a video overlay)\n";
 private static final String FIELDS="Device start time UTC (unverified): 2026-11-24T18:55:05.123Z\nElapsed capture duration estimate: 5000 ms\nFormat: M4A / AAC audio\n";
 private static final String LOCATION="Optional snapshot, not verified:\nLatitude 37.500000; Longitude -122.250000\nAccuracy 20 m\nLocation fix time: 2026-11-24T18:55:04Z\nLater location snapshot: 30.2222, -100.1234\n";
 private static void check(boolean value){if(!value)throw new AssertionError("Details test "+(checks+1));checks++;}
 private static void failing(String stored)throws Exception{boolean rejected=false;try{RecordingMetadataText.basic(stored);}catch(IOException e){rejected=true;}check(rejected);}
 public static void main(String[] args)throws Exception{
  String old=V113+FIELDS+LOCATION,fresh=V114+FIELDS+LOCATION;
  String basic=RecordingMetadataText.basic(fresh);
  check(basic.equals(RecordingMetadataText.basic(old)));
  check(basic.equals(RecordingMetadataText.basic(V114+FIELDS+"Malicious or unexpected location text\n")));
  check(basic.contains("2026-11-24T18:55:05.123Z")&&basic.contains("5000 ms")&&basic.contains("M4A / AAC audio"));
  check(!basic.contains("37.500000")&&!basic.contains("30.2222")&&!basic.contains("Accuracy")&&!basic.contains("18:55:04Z"));
  check(RecordingMetadataText.basic(fresh.replace("M4A / AAC audio","MP4 video with audio")).contains("MP4 video with audio"));
  failing("unrecognized header\n"+FIELDS+LOCATION);
  failing(fresh.replace("5000","-5"));
  failing(fresh.replace("5000","5 Latitude"));
  failing(fresh.replace("2026-11-24T18:55:05.123Z","2026-11-24T18:55:05.123Z 37.55"));
  failing(fresh.replace("2026-11-24","2026-15-24"));
  failing(fresh.replace("M4A / AAC audio","M4A / AAC audio 37.55"));
  failing(fresh.replace("Format:","Unknown:"));
  failing(V114+FIELDS+"x".repeat(16_384));
  String captureFix="Result of current device request (may be cached)\nLatitude: 37.500000\nLongitude: -122.250000\nFix age when this text was prepared: 12 seconds\n";
  String laterFix="\nExplicitly attached later location snapshot, not recording location proof:\nLatitude: 31.002900\nLongitude: -103.400200\n";
  String defaultWithFix=RecordingMetadataText.defaultShare(V114+FIELDS+captureFix+laterFix);
  check(defaultWithFix.equals(V114+FIELDS+captureFix));
  check(RecordingMetadataText.hasCaptureLocation(V114+FIELDS+captureFix+laterFix));
  check(!RecordingMetadataText.hasCaptureLocation(V114+FIELDS+laterFix));
  check(!defaultWithFix.contains("31.002900")&&defaultWithFix.contains("12 seconds"));
  check(RecordingMetadataText.defaultShare(V113+FIELDS+laterFix).startsWith("Location unavailable"));
  check(RecordingMetadataText.defaultShare(V114+FIELDS+"Location unavailable (not collected).").endsWith("Location unavailable (not collected)."));
  String photo="SafeBridge photo metadata (original saved separately)\nDevice capture time UTC (unverified): 2026-11-24T18:55:05.123Z\nFormat: JPEG\nCamera: front\n";
  check(RecordingMetadataText.defaultShare(photo+captureFix).equals(photo+captureFix));
  boolean incomplete=false;try{RecordingMetadataText.defaultShare(V114+FIELDS+"Latitude: 37.500000");}catch(IOException rejected){incomplete=true;}check(incomplete);
  Path temp=Files.createTempDirectory("safe-bridge-selected-details");
  try{
   RecordingFiles files=new RecordingFiles(temp.toFile());
   var pending=files.createPending(false);
   byte[] original=MediaMetadataExportTest.fixture(true);
   Files.write(pending.toPath(),original);
   var clip=files.finish(pending,false);
   var text=files.saveMetadata(clip,fresh);
   var selected=files.prepareExport(clip,(source,output,data)->MediaMetadataExport.create(source,output,data,true),()->true,RecordingMetadataText::basic);
   String basicText=new String(Files.readAllBytes(files.resolveExport(selected.id,selected.metadataName).toPath()),StandardCharsets.UTF_8);
   String basicMedia=new String(Files.readAllBytes(files.resolveExport(selected.id,selected.mediaName).toPath()),StandardCharsets.UTF_8);
   check(basicText.equals(basic)&&basicMedia.contains(basic));
   check(!basicMedia.contains("37.500000")&&!basicText.contains("37.500000"));
   check(Files.readString(text.toPath()).equals(fresh)&&Arrays.equals(original,Files.readAllBytes(clip.toPath())));
   var full=files.prepareExport(clip,(source,output,data)->MediaMetadataExport.create(source,output,data,true),()->true,s->s);
   check(Files.readString(files.resolveExport(full.id,full.metadataName).toPath()).equals(fresh));
   check(new String(Files.readAllBytes(files.resolveExport(full.id,full.mediaName).toPath()),StandardCharsets.UTF_8).contains(fresh));
   check(Arrays.equals(original,Files.readAllBytes(clip.toPath())));
   files.saveMetadata(clip,V114+FIELDS+captureFix+laterFix);
   var byDefault=files.prepareExport(clip,(source,output,data)->MediaMetadataExport.create(source,output,data,true),()->true,RecordingMetadataText::defaultShare);
   String defaultText=Files.readString(files.resolveExport(byDefault.id,byDefault.metadataName).toPath());
   String defaultMedia=new String(Files.readAllBytes(files.resolveExport(byDefault.id,byDefault.mediaName).toPath()),StandardCharsets.UTF_8);
   check(defaultText.equals(defaultWithFix)&&defaultMedia.contains(defaultText)&&!defaultMedia.contains("31.002900"));
   check(Files.readString(text.toPath()).contains("31.002900")&&Arrays.equals(original,Files.readAllBytes(clip.toPath())));
  }finally{try(var paths=Files.walk(temp)){for(Path p:paths.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
  System.out.println("PASS "+checks+" default capture details, legacy privacy and original-preservation metadata checks");
 }
}
