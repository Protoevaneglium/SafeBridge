package com.stange.safebridge;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.nio.file.*;
import java.util.*;

/** Bounded classic MP4/M4A derivative writer, not a transcoder, scrubber or authenticity tool.
 * Caller supplies only explicitly approved metadata and a NEW app-private destination.
 * Standard iTunes UTF-8 comment is readable by supporting tools; app display varies.
 * Never export this derivative when metadata was not explicitly requested.
 */
final class MediaMetadataExport {
 static final long MAX_INPUT_BYTES=52_428_800L;
 static final int MAX_MOOV_BYTES=4_194_304,MAX_METADATA_BYTES=16_384,MAX_BOXES=10_000;
 private MediaMetadataExport(){}
 private static final class Box{final int at,size,header;final String type;Box(int a,int s,int h,String t){at=a;size=s;header=h;type=t;}int data(){return at+header;}int end(){return at+size;}}
 private static final class Budget{int count;void use()throws IOException{if(Thread.currentThread().isInterrupted())throw new IOException("Metadata export interrupted");if(++count>MAX_BOXES)throw new IOException("Too many media boxes");}}
 private static IOException bad(){return new IOException("Unsupported or malformed classic MP4/M4A; original retained");}
 private static long u32(byte[] b,int at){return ((b[at]&255L)<<24)|((b[at+1]&255L)<<16)|((b[at+2]&255L)<<8)|(b[at+3]&255L);}
 private static long u64(byte[] b,int at)throws IOException{long hi=u32(b,at),lo=u32(b,at+4);if(hi>0x7fffffffL)throw bad();return (hi<<32)|lo;}
 private static List<Box> boxes(byte[] b,int start,int end,Budget budget)throws IOException{
  List<Box> out=new ArrayList<>();for(int at=start;at<end;){budget.use();if(end-at<8)throw bad();long size=u32(b,at);int header=8;if(size==1){if(end-at<16)throw bad();size=u64(b,at+8);header=16;}if(size<header||size>end-at)throw bad();out.add(new Box(at,(int)size,header,new String(b,at+4,4,StandardCharsets.ISO_8859_1)));at+=(int)size;}return out;
 }
 private static byte[] atom(String type,byte[]...payload)throws IOException{int length=8;for(byte[] p:payload){if(p.length>MAX_MOOV_BYTES-length)throw bad();length+=p.length;}ByteArrayOutputStream bytes=new ByteArrayOutputStream(length);DataOutputStream out=new DataOutputStream(bytes);out.writeInt(length);out.write(type.getBytes(StandardCharsets.ISO_8859_1));for(byte[] p:payload)out.write(p);return bytes.toByteArray();}
 private static byte[] raw(byte[] b,Box box){return Arrays.copyOfRange(b,box.at,box.end());}
 private static byte[] join(List<byte[]> parts)throws IOException{ByteArrayOutputStream out=new ByteArrayOutputStream();for(byte[] part:parts){if(out.size()+part.length>MAX_MOOV_BYTES)throw bad();out.write(part);}return out.toByteArray();}
 private static byte[] metadata(byte[] old,Box meta,byte[] comment,Budget budget)throws IOException{
  byte[] handler=null;List<byte[]> items=new ArrayList<>();boolean seenList=false;
  if(meta!=null){if(meta.size<meta.header+4||u32(old,meta.data())!=0)throw bad();for(Box child:boxes(old,meta.data()+4,meta.end(),budget)){
   if(child.type.equals("hdlr")){if(handler!=null||child.size<child.header+24||!new String(old,child.data()+8,4,StandardCharsets.ISO_8859_1).equals("mdir"))throw bad();handler=raw(old,child);}
   else if(child.type.equals("ilst")){if(seenList)throw bad();seenList=true;for(Box item:boxes(old,child.data(),child.end(),budget))if(!item.type.equals("\u00a9cmt"))items.add(raw(old,item));}
   else if(!child.type.equals("free"))throw bad();
  }if(handler==null||!seenList)throw bad();}
  if(handler==null){byte[] h=new byte[25];System.arraycopy("mdir".getBytes(StandardCharsets.US_ASCII),0,h,8,4);handler=atom("hdlr",h);}
  items.add(atom("\u00a9cmt",atom("data",new byte[]{0,0,0,1,0,0,0,0},comment)));
  return atom("meta",new byte[4],handler,atom("ilst",join(items)));
 }
 private static byte[] userData(byte[] old,Box udta,byte[] comment,Budget budget)throws IOException{
  List<byte[]> keep=new ArrayList<>();Box meta=null;if(udta!=null)for(Box child:boxes(old,udta.data(),udta.end(),budget)){if(child.type.equals("meta")){if(meta!=null)throw bad();meta=child;}else keep.add(raw(old,child));}
  keep.add(metadata(old,meta,comment,budget));return atom("udta",join(keep));
 }
 /** Android MPEG4Writer writes direct moov/meta without a FullBox prefix.
  * Recognize only self-contained indexed metadata, then omit it from the derivative. */
 private static void validateAndroidMetadata(byte[] b,Box meta,Budget budget)throws IOException{
  if(meta.size>65_536)throw bad();
  List<Box> children=boxes(b,meta.data(),meta.end(),budget);
  if(children.size()!=3)throw bad();
  Box h=children.get(0),k=children.get(1),l=children.get(2);
  if(!h.type.equals("hdlr")||h.size!=h.header+25||!new String(b,h.data()+8,4,StandardCharsets.ISO_8859_1).equals("mdta")||!k.type.equals("keys")||k.size<k.header+8||u32(b,k.data())!=0||!l.type.equals("ilst"))throw bad();
  for(int p=h.data();p<h.end();p++)if((p<h.data()+8||p>=h.data()+12)&&b[p]!=0)throw bad();
  long count=u32(b,k.data()+4);if(count<1||count>128)throw bad();
  List<Box> keys=boxes(b,k.data()+8,k.end(),budget),items=boxes(b,l.data(),l.end(),budget);
  if(keys.size()!=count||items.size()!=count)throw bad();
  Set<String> names=new HashSet<>();
  for(int i=0;i<count;i++){
   Box key=keys.get(i),item=items.get(i);
   if(!key.type.equals("mdta")||key.size<=key.header||key.size>key.header+256||!names.add(new String(b,key.data(),key.size-key.header,StandardCharsets.ISO_8859_1))||u32(b,item.at+4)!=i+1)throw bad();
   for(int p=key.data();p<key.end();p++)if((b[p]&255)<33||(b[p]&255)>126)throw bad();
   List<Box> values=boxes(b,item.data(),item.end(),budget);
   if(values.size()!=1)throw bad();Box data=values.get(0);
   if(!data.type.equals("data")||data.size<data.header+8||data.size>data.header+8200)throw bad();
  }
 }
 private static void validateTrack(byte[] bytes,Box container,List<long[]> media,Budget budget,int depth)throws IOException{
  if(depth>8)throw bad();Set<String> seen=new HashSet<>();for(Box box:boxes(bytes,container.data(),container.end(),budget)){
   if(!seen.add(box.type))throw bad();
   String allowed=container.type.equals("trak")?" tkhd mdia edts tref udta ":container.type.equals("mdia")?" mdhd hdlr minf ":container.type.equals("minf")?" vmhd smhd nmhd dinf stbl ":container.type.equals("dinf")?" dref ":container.type.equals("edts")?" elst ":" stsd stts ctts stsc stsz stz2 stco co64 stss sdtp sgpd sbgp padb stdp ";
   if(!allowed.contains(" "+box.type+" "))throw bad();
   if(Arrays.asList("mdia","minf","dinf","stbl","edts").contains(box.type))validateTrack(bytes,box,media,budget,depth+1);
   if(box.type.equals("stco")||box.type.equals("co64")){
    if(box.size<box.header+8||u32(bytes,box.data())!=0)throw bad();long count=u32(bytes,box.data()+4);int width=box.type.equals("stco")?4:8;if(count<1||count>1_000_000||box.size-box.header-8!=count*width)throw bad();
    for(int i=0;i<count;i++){long offset=width==4?u32(bytes,box.data()+8+i*width):u64(bytes,box.data()+8+i*width);boolean inside=false;for(long[] span:media)if(offset>=span[0]&&offset<span[1])inside=true;if(!inside)throw bad();}
   }
   if(box.type.equals("dref")){
    if(box.size<box.header+8||u32(bytes,box.data())!=0||u32(bytes,box.data()+4)!=1)throw bad();List<Box> refs=boxes(bytes,box.data()+8,box.end(),budget);if(refs.size()!=1||!refs.get(0).type.equals("url ")||refs.get(0).size!=12||u32(bytes,refs.get(0).data())!=1)throw bad();
   }
   if(box.type.equals("stsd")){
    if(box.size<box.header+8||u32(bytes,box.data())!=0)throw bad();List<Box> entries=boxes(bytes,box.data()+8,box.end(),budget);if(entries.isEmpty()||entries.size()!=u32(bytes,box.data()+4))throw bad();
    for(Box entry:entries){if(!Arrays.asList("avc1","avc3","hvc1","hev1","mp4v","s263","mp4a","samr","sawb").contains(entry.type)||entry.size<entry.header+8||bytes[entry.data()+6]!=0||bytes[entry.data()+7]!=1)throw bad();}
   }
  }
  String[] required=container.type.equals("trak")?new String[]{"tkhd","mdia"}:container.type.equals("mdia")?new String[]{"mdhd","hdlr","minf"}:container.type.equals("minf")?new String[]{"dinf","stbl"}:container.type.equals("dinf")?new String[]{"dref"}:container.type.equals("edts")?new String[]{"elst"}:new String[]{"stsd","stts","stsc"};
  for(String type:required)if(!seen.contains(type))throw bad();
  if(container.type.equals("stbl")&&(!(seen.contains("stsz")^seen.contains("stz2"))||!(seen.contains("stco")^seen.contains("co64"))))throw bad();
 }
 /** New destination only. False consent fails before creating any output. No location inference. */
 static synchronized void create(File source,File derivative,String readableMetadata,boolean explicitlyIncludeMetadata)throws IOException{
  if(!explicitlyIncludeMetadata)throw new IOException("Explicit metadata inclusion required");
  if(readableMetadata==null||readableMetadata.trim().isEmpty()||readableMetadata.length()>MAX_METADATA_BYTES)throw new IOException("Missing or excessive metadata");
  byte[] comment;try{ByteBuffer encoded=StandardCharsets.UTF_8.newEncoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).encode(java.nio.CharBuffer.wrap(readableMetadata));comment=new byte[encoded.remaining()];encoded.get(comment);}catch(CharacterCodingException invalid){throw new IOException("Invalid metadata text",invalid);}
  if(comment.length>MAX_METADATA_BYTES||readableMetadata.indexOf('\0')>=0)throw new IOException("Invalid metadata text");
  Path input=source.toPath(),output=derivative.toPath();if(Files.isSymbolicLink(input)||Files.isSymbolicLink(output)||!Files.isRegularFile(input)||Files.exists(output,LinkOption.NOFOLLOW_LINKS)||source.getCanonicalFile().equals(derivative.getCanonicalFile()))throw new IOException("Use original media and a new private derivative path");
  if(!derivative.getParentFile().isDirectory())throw new IOException("Derivative directory unavailable");
  Path temporary=null;
  try(RandomAccessFile in=new RandomAccessFile(source,"r")){
   long length=in.length();if(length<24||length>MAX_INPUT_BYTES)throw bad();Budget budget=new Budget();long moovAt=-1,moovSize=0;int moovHeader=8,ftyp=0;List<long[]> media=new ArrayList<>();
   for(long at=0;at<length;){budget.use();if(length-at<8)throw bad();in.seek(at);long size=Integer.toUnsignedLong(in.readInt());byte[] tag=new byte[4];in.readFully(tag);String type=new String(tag,StandardCharsets.ISO_8859_1);int header=8;if(size==1){if(length-at<16)throw bad();size=in.readLong();header=16;}if(size<header||size>length-at)throw bad();
    if(type.equals("moov")){if(moovAt>=0||size>MAX_MOOV_BYTES)throw bad();moovAt=at;moovSize=size;moovHeader=header;}
    else if(type.equals("mdat")){if(size==header||media.size()>=32)throw bad();media.add(new long[]{at+header,at+size});}
    else if(type.equals("ftyp")){if(++ftyp!=1||at!=0||size<header+8)throw bad();}
    else if(!type.equals("free")&&!type.equals("skip")&&!type.equals("wide"))throw bad();at+=size;
   }
   if(ftyp!=1||moovAt<0||media.isEmpty())throw bad();byte[] old=new byte[(int)moovSize];in.seek(moovAt);in.readFully(old);List<byte[]> keep=new ArrayList<>();Box udta=null;boolean androidMetadata=false;int movies=0,tracks=0;
   for(Box child:boxes(old,moovHeader,old.length,budget)){
    if(child.type.equals("udta")){if(udta!=null)throw bad();udta=child;continue;}
    if(child.type.equals("meta")){if(androidMetadata)throw bad();validateAndroidMetadata(old,child,budget);androidMetadata=true;continue;}
    if(child.type.equals("trak")){validateTrack(old,child,media,budget,0);tracks++;}
    else if(child.type.equals("mvhd"))movies++;
    else if(!Arrays.asList("iods","free","skip").contains(child.type))throw bad();keep.add(raw(old,child));
   }
   if(movies!=1||tracks<1||tracks>8)throw bad();keep.add(userData(old,udta,comment,budget));byte[] replacement=atom("moov",join(keep));
   temporary=Files.createTempFile(derivative.getParentFile().toPath(),"metadata-export-",".tmp");
   try(RandomAccessFile out=new RandomAccessFile(temporary.toFile(),"rw")){
    in.seek(0);byte[] buffer=new byte[65536];long remaining=length;while(remaining>0){if(Thread.currentThread().isInterrupted())throw new IOException("Metadata export interrupted");int n=in.read(buffer,0,(int)Math.min(buffer.length,remaining));if(n<1)throw bad();out.write(buffer,0,n);remaining-=n;}if(in.length()!=length)throw new IOException("Original changed during export");
    out.seek(moovAt);out.writeInt((int)moovSize);out.writeBytes("free");Arrays.fill(buffer,(byte)0);remaining=moovSize-8;while(remaining>0){int n=(int)Math.min(buffer.length,remaining);out.write(buffer,0,n);remaining-=n;}
    out.seek(length);out.write(replacement);out.getFD().sync();
   }
   // No replacement flag: existing outputs are never deliberately overwritten.
   if(Files.exists(output,LinkOption.NOFOLLOW_LINKS))throw new IOException("Derivative already exists");
   Files.move(temporary,output);temporary=null;
  }finally{if(temporary!=null)Files.deleteIfExists(temporary);}
 }
}
