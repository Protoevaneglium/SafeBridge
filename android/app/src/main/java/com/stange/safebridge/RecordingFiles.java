package com.stange.safebridge;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
/** Exact app-private recording files. No network or broad filesystem access. */
final class RecordingFiles {
 static final long MAX_BYTES=52_428_800L; static final int MAX_DURATION_MS=300_000;
 private final File root;
 private static final Object EXPORT_LOCK=new Object(),FILE_LOCK=new Object();
 private static final LinkOption NO_LINKS=LinkOption.NOFOLLOW_LINKS;
 private static final long MAX_METADATA_BYTES=16_384;
 private static final long MAX_EXPORT_BYTES=MAX_BYTES+4_194_304L;
 interface MetadataSelection {String select(String stored)throws IOException;}
 interface ExportWriter {void write(File source,File destination,String exactMetadata)throws IOException;}
 static final class ShareExport {
  final String id,mediaName,metadataName,metadataText;
  private ShareExport(String id,String mediaName,String metadataText){this.metadataText=metadataText;this.id=id;this.mediaName=mediaName;this.metadataName="SafeBridge-recording.txt";}
 }
 private static final String AUDIO_EXPORT="SafeBridge-recording.m4a",VIDEO_EXPORT="SafeBridge-recording.mp4",PHOTO_EXPORT="SafeBridge-recording.jpg",META_EXPORT="SafeBridge-recording.txt";
 private static final String EXPORT_STAGING="staging",SOURCE_MARKER="source";
 private static boolean exportId(String id){return id!=null&&id.matches("[0-9a-f]{32}");}
 private static boolean exportName(String name){return AUDIO_EXPORT.equals(name)||VIDEO_EXPORT.equals(name)||PHOTO_EXPORT.equals(name)||META_EXPORT.equals(name);}
 private static boolean realFile(Path path){return Files.isRegularFile(path,NO_LINKS);}
 private Path exportRoot(boolean create)throws IOException {
  if(!Files.isDirectory(root.toPath(),NO_LINKS))throw new IOException("Invalid recording directory");
  Path storage=root.toPath().resolve("share-exports");
  if(create&&!Files.exists(storage,NO_LINKS))Files.createDirectory(storage);
  if(Files.exists(storage,NO_LINKS)&&!Files.isDirectory(storage,NO_LINKS))throw new IOException("Invalid share export directory");
  return storage;
 }
 File resolveExport(String id,String name)throws IOException {
  if(!exportId(id)||!exportName(name))throw new IOException("Invalid export path");
  Path folder=exportRoot(false).resolve(id),file=folder.resolve(name);
  if(!Files.isDirectory(folder,NO_LINKS)||!realFile(file))throw new IOException("Export unavailable");
  return file.toFile();
 }
 private static boolean exporterTemp(String name){return name.matches("metadata-export-[0-9]+[.]tmp");}
 private static void verifyOnlyStagedMedia(Path folder,String expected)throws IOException {
  try(DirectoryStream<Path> paths=Files.newDirectoryStream(folder)){
   for(Path path:paths)if(!expected.equals(path.getFileName().toString()))throw new IOException("Unexpected staged share artifact");
  }
 }
 private static void removeExport(Path folder)throws IOException {
  if(!Files.exists(folder,NO_LINKS))return;
  if(!Files.isDirectory(folder,NO_LINKS))throw new IOException("Invalid export generation");
  try(DirectoryStream<Path> paths=Files.newDirectoryStream(folder)){
   for(Path path:paths){
    String name=path.getFileName().toString();
    if(!exportName(name)&&!SOURCE_MARKER.equals(name)&&!(EXPORT_STAGING.equals(folder.getFileName().toString())&&exporterTemp(name)))throw new IOException("Unexpected export artifact");
    Files.deleteIfExists(path);
   }
  }
  Files.deleteIfExists(folder);
 }
 private static Path activeExport(Path storage)throws IOException {
  if(!Files.isDirectory(storage,NO_LINKS))return null;
  Path current=null;
  try(DirectoryStream<Path> paths=Files.newDirectoryStream(storage)){
   for(Path path:paths){
    String name=path.getFileName().toString();
    if(EXPORT_STAGING.equals(name))continue;
    if(current!=null||!exportId(name)||!Files.isDirectory(path,NO_LINKS))throw new IOException("Invalid export storage state");
    current=path;
   }
  }
  return current;
 }
 /** Publish only complete, immutable derivative + matching sidecar bundles. Original files are never changed. */
 ShareExport prepareExport(File source,ExportWriter writer)throws IOException {return prepareExport(source,writer,()->true);}
 ShareExport prepareExport(File source,ExportWriter writer,java.util.function.BooleanSupplier stillCurrent)throws IOException {
  return prepareExport(source,writer,stillCurrent,stored->stored);
 }
 ShareExport prepareExport(File source,ExportWriter writer,java.util.function.BooleanSupplier stillCurrent,MetadataSelection selection)throws IOException {
  synchronized(EXPORT_LOCK){
   if(stillCurrent==null||!stillCurrent.getAsBoolean())throw new IOException("Share preparation canceled");
   if(source==null||!mediaName(source.getName())||writer==null)throw new IOException("Invalid share source");
   File media=resolve(source.getName());
   if(!source.getCanonicalFile().equals(media)||!realFile(media.toPath())||media.length()==0||media.length()>MAX_BYTES)throw new IOException("Recording unavailable");
   File sidecar=metadataFor(media);
   if(!realFile(sidecar.toPath())||sidecar.length()==0||sidecar.length()>MAX_METADATA_BYTES)throw new IOException("Metadata unavailable");
   byte[] bytes=Files.readAllBytes(sidecar.toPath());
   String snapshot=new String(bytes,StandardCharsets.UTF_8);
   if(bytes.length==0||bytes.length>MAX_METADATA_BYTES||!Arrays.equals(bytes,snapshot.getBytes(StandardCharsets.UTF_8)))throw new IOException("Invalid metadata");
   if(selection==null)throw new IOException("Share details choice missing");
   snapshot=selection.select(snapshot);
   if(snapshot==null||snapshot.isEmpty()||snapshot.length()>MAX_METADATA_BYTES)throw new IOException("Selected metadata unavailable");
   bytes=snapshot.getBytes(StandardCharsets.UTF_8);
   if(bytes.length>MAX_METADATA_BYTES||!snapshot.equals(new String(bytes,StandardCharsets.UTF_8)))throw new IOException("Invalid selected metadata");
   Path storage=exportRoot(true),previous=activeExport(storage),staging=storage.resolve(EXPORT_STAGING);
   removeExport(staging);
   Files.createDirectory(staging);
   String id=UUID.randomUUID().toString().replace("-","");
   String name=isPhoto(media.getName())?PHOTO_EXPORT:media.getName().endsWith(".m4a")?AUDIO_EXPORT:VIDEO_EXPORT;
   Path output=staging.resolve(name);
   try{
    writer.write(media,output.toFile(),snapshot);
    if(!realFile(output)||Files.size(output)==0||Files.size(output)>MAX_EXPORT_BYTES||Files.isSameFile(output,media.toPath())||Files.isSameFile(output,sidecar.toPath()))throw new IOException("Invalid media export");
    verifyOnlyStagedMedia(staging,name);
    Files.write(staging.resolve(META_EXPORT),bytes,StandardOpenOption.CREATE_NEW);
    Files.write(staging.resolve(SOURCE_MARKER),media.getName().getBytes(StandardCharsets.US_ASCII),StandardOpenOption.CREATE_NEW);
    if(!stillCurrent.getAsBoolean())throw new IOException("Share preparation canceled");
    if(previous!=null)removeExport(previous);
    Files.move(staging,storage.resolve(id),StandardCopyOption.ATOMIC_MOVE);
    return new ShareExport(id,name,snapshot);
   }finally{removeExport(staging);}
  }
 }
 void discardExport(ShareExport export)throws IOException{
  if(export==null||!exportId(export.id))return;
  synchronized(EXPORT_LOCK){removeExport(exportRoot(false).resolve(export.id));}
 }
 private void discardExportsOf(File source)throws IOException {
  Path storage=exportRoot(false),current=activeExport(storage);
  // An interrupted transaction has not been granted, and may no longer have a source marker.
  removeExport(storage.resolve(EXPORT_STAGING));
  if(current==null)return;
  Path marker=current.resolve(SOURCE_MARKER);
  if(realFile(marker)&&Files.size(marker)<=36&&source.getName().equals(new String(Files.readAllBytes(marker),StandardCharsets.US_ASCII)))removeExport(current);
 }

 /** One-root constructor retained for isolated host fixtures. Android uses both roots. */
 RecordingFiles(File storageDir)throws IOException {root=initialize(null,storageDir);}
 RecordingFiles(File legacyFilesDir,File noBackupDir)throws IOException {root=initialize(legacyFilesDir,noBackupDir);}
 private static File checkedRoot(File base)throws IOException {
  if(base==null||Files.isSymbolicLink(base.toPath()))throw new IOException("Invalid recording storage directory");
  File canonicalBase=base.getCanonicalFile(),candidate=new File(canonicalBase,"recordings");
  if(Files.isSymbolicLink(candidate.toPath()))throw new IOException("Recording storage symlink rejected; files retained");
  if(Files.exists(candidate.toPath(),java.nio.file.LinkOption.NOFOLLOW_LINKS)&&!candidate.isDirectory())throw new IOException("Recording storage is not a directory; files retained");
  return candidate;
 }
 /** Activity and provider are same-process; serialize all check/move/create operations. */
 private static synchronized File initialize(File legacyBase,File destinationBase)throws IOException {
  File destination=checkedRoot(destinationBase),legacy=legacyBase==null?null:checkedRoot(legacyBase);
  if(legacy!=null&&(destination.equals(legacy)||destination.toPath().startsWith(legacy.toPath())||legacy.toPath().startsWith(destination.toPath())))throw new IOException("Recording storage roots must be separate; files retained");
  if(legacy!=null&&legacy.exists()){
   if(destination.exists())throw new IOException("Both legacy and no-backup recordings exist; no files moved or merged. Retain both directories for recovery");
   // Do not create the destination recording directory before deciding migration.
   if(!destination.getParentFile().isDirectory()&&!destination.getParentFile().mkdirs())throw new IOException("No-backup storage unavailable; legacy recordings retained");
   try{Files.move(legacy.toPath(),destination.toPath(),java.nio.file.StandardCopyOption.ATOMIC_MOVE);}
   catch(IOException failed){throw new IOException("Atomic recording migration unavailable; no copy/delete fallback attempted. Retain recording directories for recovery",failed);}
  }else if(!destination.isDirectory()&&!destination.mkdirs())throw new IOException("No-backup recording storage unavailable; no legacy writes attempted");
  if(!destination.isDirectory()||Files.isSymbolicLink(destination.toPath()))throw new IOException("Recording storage unavailable; retain files for recovery");
  return destination;
 }
 static boolean mediaName(String n){return n!=null&&n.matches("[0-9a-f]{32}\\.(m4a|mp4|jpg)");}
 static boolean readableName(String n){return n!=null&&n.matches("[0-9a-f]{32}\\.(m4a|mp4|jpg|txt)");}
 File resolve(String name)throws IOException {if(!readableName(name))throw new IOException("Invalid recording name");File f=new File(root,name);if(!f.getCanonicalFile().getParentFile().equals(root)||Files.isSymbolicLink(f.toPath()))throw new IOException("Invalid recording path");return f;}
 static boolean isPhoto(String name){return name!=null&&name.endsWith(".jpg");}
 File resolveShareOriginal(String name)throws IOException {
  File file=resolve(name);
  if(isPhoto(name))throw new IOException("Original photo is private; only its tagged share copy is available");
  return file;
 }
 File savePhoto(byte[] jpeg)throws IOException{
  if(!PhotoOverlayPolicy.cameraJpeg(jpeg))throw new IOException("Camera photo unavailable or too large");
  File pending=createPending(false);
  try{
   Files.write(pending.toPath(),jpeg);
   File photo=resolve(pending.getName().replace(".part",".jpg"));
   synchronized(FILE_LOCK){if(photo.exists()||!pending.renameTo(photo))throw new IOException("Could not finalize photo");}
   return photo;
  }finally{Files.deleteIfExists(pending.toPath());}
 }
 File createPending(boolean video)throws IOException {
  synchronized(FILE_LOCK){
   // No retained-file count ceiling and no automatic eviction. Check the actual filesystem.
   if(!root.isDirectory()||Files.isSymbolicLink(root.toPath()))throw new IOException("Recording storage unavailable");
   if(CaptureSpacePolicy.byteLimit(root.getUsableSpace())==0)throw new IOException("Not enough free storage to start safely");
   File f=new File(root,UUID.randomUUID().toString().replace("-","")+".part");
   if(!f.createNewFile())throw new IOException("Could not create recording");
   return f;
  }
 }
 long captureByteLimit(){return CaptureSpacePolicy.byteLimit(root.getUsableSpace());}
 long usableSpace(){return root.getUsableSpace();}
 private static boolean pendingName(String name){return name!=null&&name.matches("[0-9a-f]{32}\\.part");}
 private void checkPending(File f)throws IOException {if(f==null||!f.getName().matches("[0-9a-f]{32}\\.part")||!f.getCanonicalFile().getParentFile().equals(root)||Files.isSymbolicLink(f.toPath()))throw new IOException("Invalid pending recording");}
 File finish(File pending,boolean video)throws IOException {checkPending(pending);if(!pending.isFile()||pending.length()==0||pending.length()>MAX_BYTES)throw new IOException("Recording incomplete or exceeds size limit");File f=resolve(pending.getName().replace(".part",video?".mp4":".m4a"));synchronized(FILE_LOCK){if(f.exists()||!pending.renameTo(f))throw new IOException("Could not finalize recording");}return f;}
 File metadataFor(File media)throws IOException {if(media==null||!mediaName(media.getName()))throw new IOException("Invalid media");resolve(media.getName());return resolve(media.getName().substring(0,32)+".txt");}
 File saveMetadata(File media,String text)throws IOException {if(text==null||text.length()>16384)throw new IOException("Invalid metadata");File f=metadataFor(media);if(!resolve(media.getName()).isFile())throw new IOException("Recording unavailable");
  // Never modify an exported inode: existing readers retain only the old snapshot.
  java.nio.file.Path temporary=Files.createTempFile(root.toPath(),"metadata-",".tmp");
  try{Files.write(temporary,text.getBytes(StandardCharsets.UTF_8));Files.move(temporary,f.toPath(),java.nio.file.StandardCopyOption.ATOMIC_MOVE,java.nio.file.StandardCopyOption.REPLACE_EXISTING);return f;}
  finally{Files.deleteIfExists(temporary);}
}
 String readMetadata(File media)throws IOException {File f=metadataFor(media);if(!f.isFile())return "Metadata unavailable. No location or capture time is verified.";if(f.length()>65536)throw new IOException("Metadata too large");return new String(Files.readAllBytes(f.toPath()),StandardCharsets.UTF_8);}
 File[] listPending(){File[] a=root.listFiles(f->f.getName().matches("[0-9a-f]{32}\\.part")&&f.isFile()&&!Files.isSymbolicLink(f.toPath()));return a==null?new File[0]:a;}
 File[] list(){File[] a=root.listFiles(f->mediaName(f.getName())&&f.isFile()&&!Files.isSymbolicLink(f.toPath()));if(a==null)return new File[0];Arrays.sort(a,(a1,b)->Long.compare(b.lastModified(),a1.lastModified()));return a;}
 void discard(File file)throws IOException {synchronized(EXPORT_LOCK){if(file==null)return;File f;if(file.getName().endsWith(".part")){checkPending(file);f=file;}else{f=resolve(file.getName());if(mediaName(f.getName())){discardExportsOf(f);File m=metadataFor(f);if(m.exists()&&!m.delete())throw new IOException("Metadata deletion failed");}}if(f.exists()&&!f.delete())throw new IOException("Recording deletion failed");}}
 static String mime(String name){return name.endsWith(".m4a")?"audio/mp4":name.endsWith(".mp4")?"video/mp4":isPhoto(name)?"image/jpeg":"text/plain";}
}
