package com.stange.safebridge;
import java.io.*;import java.nio.file.*;import java.util.*;
public final class RecordingFilesTest{
 static int checks;static void check(boolean b){checks++;if(!b)throw new AssertionError();}
 static void rejectedMigration(Path old,Path target)throws Exception{boolean rejected=false;try{new RecordingFiles(old.toFile(),target.toFile());}catch(IOException expected){rejected=true;}check(rejected);}
 static void migration(Path dir)throws Exception{
  Path old=Files.createDirectory(dir.resolve("old")),next=Files.createDirectory(dir.resolve("no-backup"));
  RecordingFiles before=new RecordingFiles(old.toFile());File pending=before.createPending(false);Files.write(pending.toPath(),new byte[]{7,8,9});File media=before.finish(pending,false);before.saveMetadata(media,"Original metadata");File partial=before.createPending(true);Files.write(partial.toPath(),new byte[]{4,5});
  try(InputStream held=new FileInputStream(media)){
   RecordingFiles after=new RecordingFiles(old.toFile(),next.toFile());
   check(!Files.exists(old.resolve("recordings")));check(after.list().length==1&&after.listPending().length==1);
   check(Arrays.equals(Files.readAllBytes(after.list()[0].toPath()),new byte[]{7,8,9}));check(after.readMetadata(after.list()[0]).equals("Original metadata"));check(Arrays.equals(held.readAllBytes(),new byte[]{7,8,9}));
   check(Arrays.equals(Files.readAllBytes(after.listPending()[0].toPath()),new byte[]{4,5}));
   File created=after.createPending(false);check(created.getCanonicalFile().getParentFile().equals(next.resolve("recordings").toFile().getCanonicalFile()));check(!Files.exists(old.resolve("recordings")));
  }
  RecordingFiles reopened=new RecordingFiles(old.toFile(),next.toFile());check(reopened.list().length==1);
  Files.createDirectory(old.resolve("recordings"));Path legacyMarker=Files.writeString(old.resolve("recordings/retained"),"legacy");rejectedMigration(old,next);check(Files.readString(legacyMarker).equals("legacy"));check(reopened.readMetadata(reopened.list()[0]).equals("Original metadata"));
  Path source=Files.createDirectory(dir.resolve("source"));RecordingFiles sourceFiles=new RecordingFiles(source.toFile());File sourcePartial=sourceFiles.createPending(false);Files.write(sourcePartial.toPath(),new byte[]{3});
  Path blocked=Files.writeString(dir.resolve("blocked"),"not a directory");rejectedMigration(source,blocked);check(sourcePartial.isFile()&&Files.readAllBytes(sourcePartial.toPath())[0]==3);
  rejectedMigration(source,source);check(sourcePartial.isFile());
  Path symlinkBase=Files.createDirectory(dir.resolve("symlink-base"));Files.createSymbolicLink(symlinkBase.resolve("recordings"),source.resolve("recordings"));rejectedMigration(symlinkBase,dir.resolve("unused-destination"));check(sourcePartial.isFile());check(!Files.exists(dir.resolve("unused-destination")));
  Path badTarget=Files.createDirectory(dir.resolve("bad-target"));Files.createSymbolicLink(badTarget.resolve("recordings"),source.resolve("recordings"));rejectedMigration(source,badTarget);check(sourcePartial.isFile());
  Path concurrentOld=Files.createDirectory(dir.resolve("concurrent-old")),concurrentNew=Files.createDirectory(dir.resolve("concurrent-new"));RecordingFiles initial=new RecordingFiles(concurrentOld.toFile());File cp=initial.createPending(true);Files.write(cp.toPath(),new byte[]{11});initial.finish(cp,true);
  java.util.concurrent.ExecutorService pool=java.util.concurrent.Executors.newFixedThreadPool(2);
  try{java.util.concurrent.Callable<RecordingFiles> open=()->new RecordingFiles(concurrentOld.toFile(),concurrentNew.toFile());var a=pool.submit(open);var b=pool.submit(open);check(a.get().list().length==1);check(b.get().list().length==1);check(!Files.exists(concurrentOld.resolve("recordings")));}finally{pool.shutdownNow();}
  Path freshOld=dir.resolve("fresh-old"),freshNext=dir.resolve("fresh-no-backup");RecordingFiles fresh=new RecordingFiles(freshOld.toFile(),freshNext.toFile());check(fresh.createPending(false).getParentFile().equals(freshNext.resolve("recordings").toFile()));check(!Files.exists(freshOld));
 }
 interface Checked {void run()throws IOException;}
 static void rejects(Checked operation)throws Exception{boolean rejected=false;try{operation.run();}catch(IOException expected){rejected=true;}check(rejected);}
 static File sample(RecordingFiles files,boolean video,int mark)throws Exception{
  File pending=files.createPending(video);Files.write(pending.toPath(),new byte[]{(byte)mark});
  return files.finish(pending,video);
 }
 static void exports(Path dir)throws Exception{
  Path legacy=dir.resolve("legacy"),noBackup=dir.resolve("no-backup");
  RecordingFiles files=new RecordingFiles(legacy.toFile(),noBackup.toFile());
  File audio=sample(files,false,42),video=sample(files,true,43);
  files.saveMetadata(audio,"Version 1: separate snapshot ✓");
  files.saveMetadata(video,"Other clip");
  RecordingFiles.ExportWriter writer=(source,destination,metadata)->{
   byte[] original=Files.readAllBytes(source.toPath());
   Files.write(destination.toPath(),original);
   Files.write(destination.toPath(),metadata.getBytes(java.nio.charset.StandardCharsets.UTF_8),StandardOpenOption.APPEND);
  };
  var first=files.prepareExport(audio,writer);
  check(files.list().length==2&&files.listPending().length==0);
  File firstMedia=files.resolveExport(first.id,first.mediaName),firstText=files.resolveExport(first.id,first.metadataName);
  check(firstMedia.getCanonicalPath().startsWith(noBackup.toFile().getCanonicalPath()+File.separator));
  check(first.mediaName.endsWith(".m4a")&&first.metadataName.endsWith(".txt"));
  check(!Files.exists(legacy));
  check(Files.readString(firstText.toPath()).equals("Version 1: separate snapshot ✓"));
  check(first.metadataText.equals(Files.readString(firstText.toPath())));
  check(Files.readString(firstMedia.toPath()).substring(1).equals(Files.readString(firstText.toPath())));
  check(Arrays.equals(Files.readAllBytes(audio.toPath()),new byte[]{42}));
  rejects(()->files.resolveExport("../"+first.id,first.mediaName));
  rejects(()->files.resolveExport(first.id,"../"+first.mediaName));
  rejects(()->files.resolveExport(first.id,"source"));
  rejects(()->files.resolveExport("staging",first.mediaName));
  rejects(()->files.resolveExport(first.id,"SafeBridge-recording.mp4"));
  try(InputStream oldSidecar=new FileInputStream(firstText)){
   // Editing the original before the next share must not change a previously granted file or its open FD.
   files.saveMetadata(audio,"Version 2: location added later");
   check(Files.readString(firstText.toPath()).equals("Version 1: separate snapshot ✓"));
   rejects(()->files.prepareExport(audio,(source,destination,metadata)->{
    Files.write(destination.toPath(),new byte[]{1});throw new IOException("interrupted writer");
   }));
   Path staging=firstMedia.toPath().getParent().getParent().resolve("staging");
   check(!Files.exists(staging));
   rejects(()->files.prepareExport(audio,(source,destination,metadata)->{
    try(RandomAccessFile huge=new RandomAccessFile(destination,"rw")){huge.setLength(RecordingFiles.MAX_BYTES+4_194_305L);}
   }));
   check(!Files.exists(staging));
   Files.createDirectory(staging); // Abandoned, uncommitted exporter temp after a simulated process death.
   Path stale=Files.createTempFile(staging,"metadata-export-",".tmp");
   rejects(()->files.resolveExport("staging",stale.getFileName().toString()));
   check(Files.readString(files.resolveExport(first.id,first.metadataName).toPath()).startsWith("Version 1"));
   var wanted=new java.util.concurrent.atomic.AtomicBoolean(false);
   rejects(()->files.prepareExport(audio,(source,destination,metadata)->{throw new AssertionError("canceled export should not start");},wanted::get));
   wanted.set(true);
   rejects(()->files.prepareExport(audio,(source,destination,metadata)->{
    writer.write(source,destination,metadata);wanted.set(false);
   },wanted::get));
   check(!Files.exists(staging)&&Files.readString(files.resolveExport(first.id,first.metadataName).toPath()).startsWith("Version 1"));
   var second=files.prepareExport(audio,(source,destination,metadata)->{
    // Simulate edit/replacement after capture of the snapshot but before share publication.
    files.saveMetadata(audio,"Version 3: edited mid-export");writer.write(source,destination,metadata);
   });
   check(!second.id.equals(first.id)&&!Files.exists(stale));
   rejects(()->files.resolveExport(first.id,first.mediaName));
   rejects(()->files.resolveExport(first.id,first.metadataName));
   check(new String(oldSidecar.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8).startsWith("Version 1"));
   check(files.readMetadata(audio).startsWith("Version 3"));
   String exact=Files.readString(files.resolveExport(second.id,second.metadataName).toPath());
   check(second.metadataText.equals(exact));
   check(exact.startsWith("Version 2")&&Files.readString(files.resolveExport(second.id,second.mediaName).toPath()).substring(1).equals(exact));
   files.discardExport(first); // A superseded cleanup must not erase the current generation.
   check(files.resolveExport(second.id,second.mediaName).isFile());
   files.discardExport(second);
   rejects(()->files.resolveExport(second.id,second.mediaName));
   check(audio.isFile()&&files.metadataFor(audio).isFile());
  }
  var third=files.prepareExport(video,writer);
  check(third.mediaName.endsWith(".mp4"));
  check(third.metadataText.equals(Files.readString(files.resolveExport(third.id,third.metadataName).toPath())));
  Path thirdMedia=files.resolveExport(third.id,third.mediaName).toPath(),outside=Files.writeString(dir.resolve("outside"),"private");
  Files.delete(thirdMedia);Files.createSymbolicLink(thirdMedia,outside);rejects(()->files.resolveExport(third.id,third.mediaName));
  files.discard(audio);
  check(files.resolveExport(third.id,third.metadataName).isFile());
  files.discard(video);
  rejects(()->files.resolveExport(third.id,third.metadataName));
  check(Files.readString(outside).equals("private")&&files.list().length==0);
 }
 public static void main(String[] a)throws Exception{Path dir=Files.createTempDirectory("recording-test-");try{RecordingFiles f=new RecordingFiles(dir.toFile());check(f.list().length==0);File p=f.createPending(false);check(f.listPending().length==1);check(f.list().length==0);boolean rejected=false;try{f.finish(p,false);}catch(IOException e){rejected=true;}check(rejected);Files.write(p.toPath(),new byte[]{1,2,3});File media=f.finish(p,false);check(media.getName().endsWith(".m4a"));check(f.listPending().length==0);check(f.list().length==1);File meta=f.saveMetadata(media,"Device time unverified; location unavailable.");check(meta.getName().endsWith(".txt"));check(f.readMetadata(media).contains("unverified"));
try(InputStream original=new FileInputStream(meta)){
 f.saveMetadata(media,"New explicitly attached location snapshot");
 check(new String(original.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8).equals("Device time unverified; location unavailable."));
 check(f.readMetadata(media).equals("New explicitly attached location snapshot"));
}
try(var privatePaths=Files.list(meta.getParentFile().toPath())){check(privatePaths.noneMatch(path->path.getFileName().toString().endsWith(".tmp")));}
boolean tempRejected=false;try{f.resolve("metadata-private.tmp");}catch(IOException invalid){tempRejected=true;}check(tempRejected);
for(String bad:new String[]{"../password","%2fetc","a.mp4","00000000000000000000000000000000.part","00000000000000000000000000000000.mp4/../x"}){rejected=false;try{f.resolve(bad);}catch(IOException e){rejected=true;}check(rejected);}Path secret=dir.resolve("private");Files.writeString(secret,"private");Path link=dir.resolve("recordings/00000000000000000000000000000000.mp4");Files.createSymbolicLink(link,secret);rejected=false;try{f.resolve(link.getFileName().toString());}catch(IOException e){rejected=true;}check(rejected);check(f.list().length==1);f.discard(media);check(!media.exists()&&!meta.exists());// Regression: interrupted files used to exhaust the shared ten-item cap, preventing audio and video.
for(int i=0;i<16;i++){File part=f.createPending(i%2==0);Files.write(part.toPath(),new byte[]{(byte)i});}
check(f.listPending().length==16);
for(int i=0;i<30;i++){File clip=sample(f,i%2==0,i+50);f.saveMetadata(clip,"Private test metadata "+i);}
check(f.list().length==30&&f.listPending().length==16);
RecordingFiles reopened=new RecordingFiles(dir.toFile());
check(reopened.list().length==30&&reopened.listPending().length==16);
for(File clip:reopened.list()){check(clip.isFile()&&reopened.metadataFor(clip).isFile());check(Files.readAllBytes(clip.toPath()).length==1);}
for(File x:reopened.listPending())reopened.discard(x);check(reopened.listPending().length==0);check(reopened.list().length==30);
for(File x:reopened.list())reopened.discard(x);check(reopened.list().length==0);File tooBig=f.createPending(true);try(RandomAccessFile sparse=new RandomAccessFile(tooBig,"rw")){sparse.setLength(RecordingFiles.MAX_BYTES+1);}rejected=false;try{f.finish(tooBig,true);}catch(IOException e){rejected=true;}check(rejected);check(f.list().length==0);f.discard(tooBig);check(RecordingFiles.mime("x.mp4").equals("video/mp4"));check(RecordingFiles.mime("x.m4a").equals("audio/mp4"));migration(Files.createDirectory(dir.resolve("migration")));exports(Files.createDirectory(dir.resolve("exports")));System.out.println("PASS "+checks+" recording private-file, metadata, path and storage-count and free-space regression checks");}finally{try(var paths=Files.walk(dir)){paths.sorted(Comparator.reverseOrder()).forEach(p->{try{Files.delete(p);}catch(IOException e){throw new RuntimeException(e);}});}}}
}
