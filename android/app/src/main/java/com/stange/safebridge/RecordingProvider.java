package com.stange.safebridge;
import android.content.*;import android.database.Cursor;import android.database.MatrixCursor;import android.net.Uri;import android.os.ParcelFileDescriptor;import android.provider.OpenableColumns;import java.io.*;
/** Unexported; external readers need an explicit temporary exact-URI grant. */
public final class RecordingProvider extends ContentProvider {
 public boolean onCreate(){return true;}
 private File file(Uri uri)throws FileNotFoundException {try{
  if(!"content".equals(uri.getScheme())||!getContext().getPackageName().concat(".recordings").equals(uri.getAuthority())||uri.getEncodedQuery()!=null||uri.getEncodedFragment()!=null)throw new IOException();
  java.util.List<String> parts=uri.getPathSegments();
  String encoded=uri.getEncodedPath();
  boolean original=parts.size()==1&&("/"+parts.get(0)).equals(encoded);
  boolean export=parts.size()==3&&"share".equals(parts.get(0))&&("/share/"+parts.get(1)+"/"+parts.get(2)).equals(encoded);
  if(!original&&!export)throw new IOException();
  RecordingFiles recordings=new RecordingFiles(getContext().getFilesDir(),getContext().getNoBackupFilesDir());
  File f=original?recordings.resolveShareOriginal(parts.get(0)):recordings.resolveExport(parts.get(1),parts.get(2));
  if(!f.isFile())throw new IOException();return f;
 }catch(IOException e){throw new FileNotFoundException("Recording unavailable");}}
 public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException {if(!"r".equals(mode))throw new FileNotFoundException("Read only");return ParcelFileDescriptor.open(file(uri),ParcelFileDescriptor.MODE_READ_ONLY);}
 public String getType(Uri uri){try{return RecordingFiles.mime(file(uri).getName());}catch(FileNotFoundException e){return null;}}
 public Cursor query(Uri uri,String[] projection,String selection,String[] args,String order){try{File f=file(uri);String[] cols=projection==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:projection;MatrixCursor c=new MatrixCursor(cols);Object[] row=new Object[cols.length];for(int i=0;i<cols.length;i++){if(OpenableColumns.DISPLAY_NAME.equals(cols[i]))row[i]="SafeBridge-recording."+f.getName().substring(f.getName().lastIndexOf('.')+1);else if(OpenableColumns.SIZE.equals(cols[i]))row[i]=f.length();}c.addRow(row);return c;}catch(FileNotFoundException e){return null;}}
 public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException("Read only");}public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException("Read only");}public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException("Read only");}
}
