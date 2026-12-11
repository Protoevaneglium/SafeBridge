package com.stange.safebridge;
import java.io.*;import java.nio.file.*;import java.nio.charset.StandardCharsets;import java.util.*;
public final class MediaMetadataExportTest {
 static int checks;static void check(boolean value){checks++;if(!value)throw new AssertionError("Check "+checks);}
 static byte[] atom(String type,byte[]...payload)throws Exception{ByteArrayOutputStream b=new ByteArrayOutputStream();DataOutputStream d=new DataOutputStream(b);int length=8;for(byte[] p:payload)length+=p.length;d.writeInt(length);d.write(type.getBytes(StandardCharsets.ISO_8859_1));for(byte[] p:payload)d.write(p);return b.toByteArray();}
 static byte[] concat(byte[]...parts)throws Exception{ByteArrayOutputStream b=new ByteArrayOutputStream();for(byte[] part:parts)b.write(part);return b.toByteArray();}
 static byte[] ints(int...values)throws Exception{ByteArrayOutputStream b=new ByteArrayOutputStream();DataOutputStream d=new DataOutputStream(b);for(int v:values)d.writeInt(v);return b.toByteArray();}
 static byte[] fixture(boolean front)throws Exception{
  byte[] type=atom("ftyp","isom".getBytes(StandardCharsets.US_ASCII),ints(0),"isom".getBytes(StandardCharsets.US_ASCII)),data=atom("mdat",new byte[]{11,12,13,14});
  byte[] moov=movie(type.length+8);if(front)moov=movie(type.length+moov.length+8);
  return front?concat(type,moov,data):concat(type,data,moov);
 }
 static byte[] movie(int offset)throws Exception{
  byte[] entry=atom("mp4a",new byte[]{0,0,0,0,0,0,0,1},new byte[20]);
  byte[] table=atom("stbl",atom("stsd",ints(0,1),entry),atom("stts",ints(0,1,1,1024)),atom("stsc",ints(0,1,1,1,1)),atom("stsz",ints(0,4,1)),atom("stco",ints(0,1,offset)));
  return atom("moov",atom("mvhd",new byte[100]),atom("trak",atom("tkhd",new byte[84]),atom("mdia",atom("mdhd",new byte[24]),atom("hdlr",new byte[24]),atom("minf",atom("smhd",new byte[8]),atom("dinf",atom("dref",ints(0,1),atom("url ",ints(1)))),table))));
 }
 static byte[] aospMetadata(boolean malformed)throws Exception{
  return atom("meta",atom("hdlr",ints(0,0),"mdta".getBytes(StandardCharsets.US_ASCII),new byte[13]),
   atom("keys",ints(0,1),atom("mdta","com.android.version".getBytes(StandardCharsets.US_ASCII))),
   atom("ilst",concat(ints(8+atom("data",ints(1,0),new byte[]{49,55}).length,malformed?2:1),atom("data",ints(1,0),new byte[]{49,55}))));
 }
 static byte[] appendAospMoovMeta(byte[] classic,boolean malformed)throws Exception{
  byte[] meta=aospMetadata(malformed);
  for(int i=0;i<classic.length;){int n=java.nio.ByteBuffer.wrap(classic,i,4).getInt();if(n<8||n>classic.length-i)throw new IOException("Unexpected fixture layout");
   if(new String(classic,i+4,4,StandardCharsets.US_ASCII).equals("moov")&&i+n==classic.length){
    byte[] out=concat(classic,meta);java.nio.ByteBuffer.wrap(out,i,4).putInt(n+meta.length);return out;
   }i+=n;
  }throw new IOException("Fixture must end in moov");
 }
 static void fails(Path source,Path dest,String text,boolean consent)throws Exception{boolean failed=false;try{MediaMetadataExport.create(source.toFile(),dest.toFile(),text,consent);}catch(IOException expected){failed=true;}check(failed);check(!Files.exists(dest));}
 public static void main(String[] args)throws Exception{
  if(args.length==3&&args[0].equals("aosp-fixture")){Files.write(Path.of(args[2]),appendAospMoovMeta(Files.readAllBytes(Path.of(args[1])),false));return;}
  if(args.length==2){MediaMetadataExport.create(new File(args[0]),new File(args[1]),"SafeBridge derivative\nDevice time unverified. Synthetic test only.\nLocation: not included.",true);return;}
  Path dir=Files.createTempDirectory("sb-metadata-unit-");try{
   for(boolean front:new boolean[]{false,true}){Path source=dir.resolve("source"+front+".m4a"),dest=dir.resolve("export"+front+".m4a");byte[] original=fixture(front);Files.write(source,original);MediaMetadataExport.create(source.toFile(),dest.toFile(),"Unverified test metadata: café\nNo location",true);check(Arrays.equals(original,Files.readAllBytes(source)));byte[] derivative=Files.readAllBytes(dest);check(new String(derivative,StandardCharsets.UTF_8).contains("Unverified test metadata: café"));check(derivative.length>original.length);int moovAt=front?20:32;check(new String(derivative,moovAt+4,4,StandardCharsets.US_ASCII).equals("free"));check(derivative[front?original.length-4:28]==11);
    Path second=dir.resolve("second"+front+".m4a");MediaMetadataExport.create(dest.toFile(),second.toFile(),"Updated explicit text",true);String content=new String(Files.readAllBytes(second),StandardCharsets.UTF_8);check(content.contains("Updated explicit text"));check(!content.contains("Unverified test metadata: café"));
   }
   Path source=dir.resolve("sourcefalse.m4a"),dest=dir.resolve("rejected.m4a");fails(source,dest,"secret location",false);fails(source,dest,"",true);fails(source,dest,"x".repeat(16385),true);fails(source,dest,"bad\uD800",true);fails(source,dest,"bad\0text",true);
   Path bad=dir.resolve("bad.mp4");Files.write(bad,concat(atom("ftyp",new byte[8]),atom("moof",new byte[8])));fails(bad,dest,"metadata",true);
   Files.write(bad,new byte[32]);fails(bad,dest,"metadata",true);
   byte[] malformed=fixture(false);malformed[20]=0x7f;Files.write(bad,malformed);fails(bad,dest,"metadata",true);
   byte[] invalidOffset=fixture(false);for(int i=0;i<=invalidOffset.length-16;i++)if(invalidOffset[i]=='s'&&invalidOffset[i+1]=='t'&&invalidOffset[i+2]=='c'&&invalidOffset[i+3]=='o'){Arrays.fill(invalidOffset,i+12,i+16,(byte)0);break;}Files.write(bad,invalidOffset);fails(bad,dest,"metadata",true);
   try(RandomAccessFile oversized=new RandomAccessFile(bad.toFile(),"rw")){oversized.setLength(MediaMetadataExport.MAX_INPUT_BYTES+1);}fails(bad,dest,"metadata",true);
   Thread.currentThread().interrupt();try{fails(source,dest,"metadata",true);}finally{Thread.interrupted();}
   Path aosp=dir.resolve("aosp.m4a"),embedded=dir.resolve("aosp-export.m4a");
   byte[] aospBytes=appendAospMoovMeta(fixture(false),false);Files.write(aosp,aospBytes);
   MediaMetadataExport.create(aosp.toFile(),embedded.toFile(),"Approved derivative text",true);
   check(Arrays.equals(aospBytes,Files.readAllBytes(aosp)));String aospOut=new String(Files.readAllBytes(embedded),StandardCharsets.ISO_8859_1);
   check(aospOut.contains("Approved derivative text"));check(!aospOut.contains("com.android.version"));
   Files.write(aosp,appendAospMoovMeta(fixture(false),true));fails(aosp,dest,"metadata",true);
   Path link=dir.resolve("link.m4a");Files.createSymbolicLink(link,source);fails(link,dest,"metadata",true);
   byte[] before=Files.readAllBytes(source);boolean same=false;try{MediaMetadataExport.create(source.toFile(),source.toFile(),"metadata",true);}catch(IOException expected){same=true;}check(same&&Arrays.equals(before,Files.readAllBytes(source)));
   Files.writeString(dest,"existing");boolean exists=false;try{MediaMetadataExport.create(source.toFile(),dest.toFile(),"metadata",true);}catch(IOException expected){exists=true;}check(exists&&Files.readString(dest).equals("existing"));
   try(var stream=Files.list(dir)){check(stream.noneMatch(p->p.getFileName().toString().endsWith(".tmp")));}
   System.out.println("PASS "+checks+" bounded derivative/consent/original-preservation checks");
  }finally{try(var stream=Files.walk(dir)){for(Path p:stream.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
 }
}
