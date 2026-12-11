package com.stange.safebridge;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.*;
import java.nio.file.*;
import java.util.*;

public final class PhotoOverlayPolicyTest {
 private static int checks;
 private static void check(boolean test){checks++;if(!test)throw new AssertionError("photo check "+checks);}
 private interface Io {void run()throws IOException;}
 private static void rejects(Io io){try{io.run();throw new AssertionError("expected rejection");}catch(IOException expected){checks++;}}
 private static byte[] fixture()throws IOException {
  BufferedImage image=new BufferedImage(16,12,BufferedImage.TYPE_INT_RGB);
  image.setRGB(7,6,0xFFC800);
  ByteArrayOutputStream bytes=new ByteArrayOutputStream();
  if(!ImageIO.write(image,"jpeg",bytes))throw new IOException("JPEG encoder unavailable");
  return bytes.toByteArray();
 }
 public static void main(String[] args)throws Exception {
  byte[] jpeg=fixture();
  check(PhotoOverlayPolicy.cameraJpeg(jpeg));
  check(!PhotoOverlayPolicy.cameraJpeg(null));
  check(!PhotoOverlayPolicy.cameraJpeg(Arrays.copyOf(jpeg,jpeg.length-1)));
  byte[] truncated=Arrays.copyOf(jpeg,20);
  truncated[18]=(byte)255;truncated[19]=(byte)217;
  check(!PhotoOverlayPolicy.cameraJpeg(truncated));
  byte[] fake={(byte)255,(byte)216,(byte)255,1,0,0,0,0,0,0,(byte)255,(byte)217};
  check(!PhotoOverlayPolicy.cameraJpeg(fake));
  check(PhotoOverlayPolicy.sample(4032,3024)==2);
  check(PhotoOverlayPolicy.sample(8000,6000)==4);
  check(PhotoOverlayPolicy.sample(640,480)==1);
  rejects(()->PhotoOverlayPolicy.sample(20_000,100));
  rejects(()->PhotoOverlayPolicy.sample(10000,10000));
  rejects(()->PhotoOverlayPolicy.output(2048,2048,2500));
  PhotoOverlayPolicy.output(2048,1536,600);checks++;
  PhotoOverlayPolicy.metadata("Unverified capture time\nNo location. café");checks++;
  rejects(()->PhotoOverlayPolicy.metadata("secret\u202E"));
  rejects(()->PhotoOverlayPolicy.metadata("blocked\r"));
  rejects(()->PhotoOverlayPolicy.metadata(""));
  Path root=Files.createTempDirectory("safe-photo-");
  try{
   Path legacy=root.resolve("legacy"),privateDir=root.resolve("no-backup");
   var files=new RecordingFiles(legacy.toFile(),privateDir.toFile());
   rejects(()->files.savePhoto(fake));
   File source=files.savePhoto(jpeg);
   check(RecordingFiles.isPhoto(source.getName())&&RecordingFiles.mime(source.getName()).equals("image/jpeg"));
   check(Arrays.equals(Files.readAllBytes(source.toPath()),jpeg));
   check(source.toPath().startsWith(privateDir)&&!Files.exists(legacy));
   check(files.list().length==1&&files.listPending().length==0);
   rejects(()->files.resolveShareOriginal(source.getName()));
   rejects(()->files.prepareExport(source,(input,output,text)->Files.copy(input.toPath(),output.toPath())));
   files.saveMetadata(source,"Photo capture time unverified. No location.");
   var export=files.prepareExport(source,(input,output,text)->{
    check(text.equals("Photo capture time unverified. No location."));
    Files.write(output.toPath(),fixture());
   });
   check(export.mediaName.endsWith(".jpg"));
   File derivative=files.resolveExport(export.id,export.mediaName);
   check(!derivative.equals(source)&&PhotoOverlayPolicy.cameraJpeg(Files.readAllBytes(derivative.toPath())));
   check(Files.readString(files.resolveExport(export.id,export.metadataName).toPath()).equals(files.readMetadata(source)));
   check(Arrays.equals(Files.readAllBytes(source.toPath()),jpeg));
   files.discard(source);
   rejects(()->files.resolveExport(export.id,export.mediaName));
   rejects(()->files.resolveExport(export.id,export.metadataName));
   var workers=java.util.concurrent.Executors.newFixedThreadPool(6);
   try{
    java.util.ArrayList<java.util.concurrent.Future<Boolean>> outcomes=new java.util.ArrayList<>();
    for(int i=0;i<12;i++){final int call=i;outcomes.add(workers.submit(()->{
     try{if(call%2==0)files.savePhoto(jpeg);else files.createPending(false);return true;}
     catch(IOException expected){return false;}
    }));}
    int retained=0;for(var outcome:outcomes)if(outcome.get())retained++;
    check(retained==12);
    check(files.list().length+files.listPending().length==retained);
   }finally{workers.shutdownNow();}
  }finally{
   try(var stream=Files.walk(root)){for(Path path:stream.sorted(Comparator.reverseOrder()).toList())Files.delete(path);}
  }
  System.out.println("PASS "+checks+" JPEG framing, photo bounds, metadata, private original and share storage checks");
 }
}
