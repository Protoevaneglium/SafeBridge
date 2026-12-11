package com.stange.safebridge;

import java.io.IOException;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Basic export is a strict allowlist, never an attempt to redact arbitrary location lines. */
final class RecordingMetadataText {
 private static final Pattern BASIC=Pattern.compile(
  "\\ARecording metadata \\(original saved separately; not a video overlay\\)\\n"+
  "|\\ARecording metadata \\(separate text, not embedded or a video overlay\\)\\n");
 private static final Pattern FIELDS=Pattern.compile(
  "Device start time UTC \\(unverified\\): ([0-9T:.Z-]{10,40})\\n"+
  "Elapsed capture duration estimate: ([0-9]{1,12}) ms\\n"+
  "Format: (MP4 video with audio|M4A / AAC audio)\\n");
 private RecordingMetadataText(){}
 private static final String LATER="\nExplicitly attached later location snapshot, not recording location proof:\n";
 private static final String PHOTO="SafeBridge photo metadata (original saved separately)\n";
 private static final Pattern LAT=Pattern.compile("(?m)^Latitude: -?[0-9]{1,3}\\.[0-9]{6}$");
 private static final Pattern LON=Pattern.compile("(?m)^Longitude: -?[0-9]{1,3}\\.[0-9]{6}$");
 /** Default export contains previously saved capture details; a later manually attached fix is not capture location. */
 static String defaultShare(String stored)throws IOException{
  if(stored==null||stored.length()>16_384||(!BASIC.matcher(stored).lookingAt()&&!stored.startsWith(PHOTO)))throw new IOException("Unrecognized capture details");
  int later=stored.indexOf(LATER);
  String capture=later<0?stored:stored.substring(0,later);
  boolean lat=LAT.matcher(capture).find(),lon=LON.matcher(capture).find();
  if(lat!=lon)throw new IOException("Incomplete capture location");
  if(lat)return capture;
  return capture.contains("Location unavailable")?capture:"Location unavailable (no capture location was saved).\n"+capture;
 }
 static boolean hasCaptureLocation(String stored)throws IOException{return LAT.matcher(defaultShare(stored)).find();}
 static String basic(String stored)throws IOException{
  if(stored==null||stored.length()>16_384)throw new IOException("Recording details unavailable");
  Matcher header=BASIC.matcher(stored);
  if(!header.lookingAt())throw new IOException("Unrecognized recording details");
  Matcher fields=FIELDS.matcher(stored).region(header.end(),stored.length());
  if(!fields.lookingAt())throw new IOException("Recording details unavailable");
  final Instant start;
  try{start=Instant.parse(fields.group(1));}catch(DateTimeParseException invalid){throw new IOException("Invalid recording time",invalid);}
  return "SafeBridge recording details (no SafeBridge location included)\n"+
   "Device start time UTC (unverified): "+start+"\n"+
   "Elapsed capture duration estimate: "+Long.parseLong(fields.group(2))+" ms\n"+
   "Format: "+fields.group(3)+"\n"+
   "Device time and duration are not authenticated.\n";
 }
}
