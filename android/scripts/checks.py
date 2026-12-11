from pathlib import Path
import re,xml.etree.ElementTree as ET
from urllib.parse import urlparse
root=Path(__file__).resolve().parents[1];a='{http://schemas.android.com/apk/res/android}'
m=ET.parse(root/'app/src/main/AndroidManifest.xml').getroot()
s=(root/'app/src/main/java/com/stange/safebridge/MainActivity.java').read_text()
d=(root/'app/src/main/java/com/stange/safebridge/ContinuousScroll.java').read_text()
p=(root/'app/src/main/java/com/stange/safebridge/PagedDialog.java').read_text()
code={x.name:x.read_text() for x in (root/'app/src/main/java').rglob('*.java')};allcode='\n'.join(code.values())
assert m.get('package')=='com.stange.safebridge.maplab'
permissions={x.get(a+'name') for x in m.findall('uses-permission')}
assert permissions=={'android.permission.ACCESS_COARSE_LOCATION','android.permission.ACCESS_FINE_LOCATION','android.permission.FOREGROUND_SERVICE','android.permission.FOREGROUND_SERVICE_LOCATION','android.permission.POST_NOTIFICATIONS','android.permission.INTERNET','android.permission.RECORD_AUDIO','android.permission.CAMERA'}
assert m.find('application').get(a+'allowBackup')=='false' and m.find('application').get(a+'usesCleartextTraffic')=='false'
services=m.find('application').findall('service');assert len(services)==2
assert all(x.get(a+'exported')=='false' and x.get(a+'foregroundServiceType')=='location' and x.get(a+'stopWithTask')=='false' for x in services)
for forbidden in ['ACTION_CALL','SharedPreferences','SEND_SMS','PageDeck','ViewPager','setTextScaleX','android.util.Log','System.out']:
    assert forbidden not in allcode,forbidden
# Map continuation explicitly introduces one unexported, same-origin WebView shell.
# The earlier blanket ban stays in force everywhere else.
assert 'WebView' not in '\n'.join(v for k,v in code.items() if k!='NearbyMapActivity.java')
mapcode=code['NearbyMapActivity.java']
for token in ['setAllowFileAccess(false)','setAllowContentAccess(false)','setDomStorageEnabled(false)','MIXED_CONTENT_NEVER_ALLOW','h.cancel()','visible&&consent&&sameOrigin(origin)','r.deny()']:
    assert token in mapcode,token
assert 'addJavascriptInterface' not in allcode
assert 'return LiveConfig.endpoint();' in code['NearbyMapConfig.java'] and 'PROVIDER_DISCLOSURE=""' in code['NearbyMapConfig.java']
mapactivities=[x for x in m.find('application').findall('activity') if x.get(a+'name')=='com.stange.safebridge.NearbyMapActivity']
assert len(mapactivities)==1 and mapactivities[0].get(a+'exported')=='false'
for name,text in code.items():
    if name not in {'LiveSessionStore.java','PreparedAccessStore.java'}:assert 'FileOutputStream' not in text,name
    if name not in {'HttpsLiveTransport.java','NearbyMapResource.java'}:assert 'URLConnection' not in text,name
assert 'public static final String ENDPOINT=""' in code['LiveConfig.java']
assert 'HttpsURLConnection' in code['HttpsLiveTransport.java'] and 'setInstanceFollowRedirects(false)' in code['HttpsLiveTransport.java']
for v in ['AndroidKeyStore','AES/GCM/NoPadding','AtomicFile','getNoBackupFilesDir','setRandomizedEncryptionRequired(true)']:
    assert v in code['LiveSessionStore.java'],v
print('PASS static lab: isolated package; optional permission allowlist; unexported location services; blank HTTPS endpoint; scoped network/encrypted-store code')
assert 'Intent.ACTION_DIAL' in s and 'Uri.parse("tel:911")' in s and 'You decide whether to call' in s
assert 'setNegativeButton("Cancel",null)' in s and 'finishAndRemoveTask' in s
assert 'Phone dialer unavailable' in s and 'No compatible app found' in s
assert 'Intent.ACTION_SEND' in s and 'Intent.createChooser' in s
assert 'receipt are not confirmed' in s and 'Selecting an app or opening the sharing screen does not prove sending or receipt' in s
for v in ['Submitted reports cannot be canceled','every report available to law enforcement','not emergency response','may be monitored','increase danger','Do not download or forward','device where it was originally taken','mandatory reporters','Current session availability and schedule are unverified']:
    assert v in s,v
urls=re.findall(r'"(https://[^\"]+)"',s)
allowed={'humantraffickinghotline.org','report.cybertip.org','www.missingkids.org','takeitdown.ncmec.org','stopncii.org','www.techsafety.org','rainn.org','1in6.org','www.aftersilence.org','www.thehotline.org','211.org'}
assert all(urlparse(x).hostname in allowed for x in urls)
print('PASS static lab: emergency remains dialer-only; explicit snapshot/read-link chooser; critical reporting/device/peer disclosures; reviewed provider domains')
def route_block(route,next_route):
    return s.split(f'\n        case "{route}":',1)[1].split(f'\n        case "{next_route}":',1)[0]
home=route_block('home','urgent');quiet=route_block('quiet','staying')
assert 'showHomeActions(compact)' in home and 'supportTile("Can’t speak","Quiet help options","quiet")' in s
assert quiet.index('text 911 in your phone’s Messages app where available') < quiet.index('233733') < quiet.index('https://')
for phrase in ['Call 911 if you safely can','give your location','without attachments or a group chat','not available everywhere','the text fails or no dispatcher replies','send a test text','This screen does not send messages or your location','not emergency dispatch','internet needed']:
    assert phrase in quiet,phrase
assert quiet.index('note("Immediate danger') < quiet.index('link(')
assert 'startActivity' not in quiet and 'requestPermissions' not in quiet
assert 'smsto:911' not in allcode and 'sms:911' not in allcode
print('PASS action-first Home and dedicated offline support: direct emergency dialer, U.S. emergency-text copy, separate hotline, no automated contact')
assert 'route("Safety tools","tools")' in s and 'supportTile("For someone"' in s
assert 'homeTile("Find me","Location tools and sharing"' in s and 'this::showFindMeFromTop' in s
assert 'document.restoreScroll(0)' in s
assert 'frame.addView(compactStop,sl)' in s and 'this::stopFromCompactBar' in s
assert 'compactStopActions.size()==1' in s and 'setItems(labels,(d,i)->actions[i].run())' in s
assert 'if(compact)flow.addView(sessionStrip);else frame.addView(sessionStrip);updateSessionStrip();' in s
assert s.index('frame.addView(controls)') < s.index('frame.addView(document,')
assert s.index('frame.addView(sessionStrip)') < s.index('frame.addView(document,')
assert 'status.pendingRevocation' in s and 'Retry revoke' in s
assert 'registerReceiver(stateReceiver' in s and 'LocalLocationService.ACTION_STATE' in s
assert 'navigation.back(document.scrollPosition())' in s and 'navigation.restore(' in s and 'document.restoreScroll(scrollPosition)' in s
assert 'state.putIntArray("scroll_positions",navigation.scrollPositions())' in s
assert 'extends ScrollView' in d and 'setFillViewport(true)' in d and 'setHorizontalScrollBarEnabled(false)' in d
assert 'LayoutParams.WRAP_CONTENT' in d and 'scrollTo(0,position)' in d
assert 'ScrollView' in p and 'setFillViewport(true)' in p and 'setOnCancelListener' in p and 'setCanceledOnTouchOutside(false)' in p
assert 'onPageChanged' not in p and 'Read to the last disclosure page first' not in p
assert not any('location' in x.lower() or 'fix' in x.lower() or 'token' in x.lower() or 'prepared' in x.lower() or 'secret' in x.lower() or 'uri' in x.lower() for x in re.findall(r'state.put\w+\("([^"]+)"',s))
assert 'LiveConfig.configured()' in s and 'Live sharing is not set up in this test build' in s
for v in ['START_NOT_STICKY','FOREGROUND_SERVICE_TYPE_LOCATION','ACTION_STOP','ACTION_STATE']:
    assert v in code['LiveLocationService.java'],v
print('PASS static lab: direct support/family routes; Home Find Me and pinned active Stop; state broadcasts; native vertical scroll/Back/rotation; honest unconfigured live gate')
assert 'Share until I stop' in s and 'Choose an end date & time' in s
assert 'LiveLocationService.EXTRA_END_AT_MS,liveEndAtMs' in s
assert 'liveAdmissionTicket' not in s and 'EXTRA_ADMISSION_TICKET' not in s
assert 'Intent.ACTION_OPEN_DOCUMENT' in s and 'PreparedSetupFile.read(input,LiveConfig.endpoint())' in s
assert 'setOnCancel(this::cancelPreparedImport)' in s
assert 'LiveLocationService.ACTION_RESUME' in s and 'LiveLocationService.resetPrepared(this)' in s
assert s.count('LiveLocationService.canReplacePrepared(')==2
assert 'SharedPreferences' not in code['PreparedAccessStore.java']
for v in ['AndroidKeyStore','AES/GCM/NoPadding','AtomicFile','getNoBackupFilesDir']:
    assert v in code['PreparedAccessStore.java'],v
print('PASS static durable lab: prepared file import, separate encrypted store, explicit resume/reset and no per-session code entry')
print('Source assertions only. No Android runtime, device location, TalkBack, recipient delivery or screen-lock execution is implied.')

recording=m.find("application/activity[@"+a+"name='com.stange.safebridge.RecordingActivity']")
assert recording is not None and recording.get(a+'exported')=='false'
provider=m.find('application/provider')
assert provider is not None and provider.get(a+'exported')=='false' and provider.get(a+'grantUriPermissions')=='true'
assert provider.get(a+'authorities')=='com.stange.safebridge.maplab.recordings'
print('PASS recording declarations: optional camera/microphone permissions, private activity and grant-only provider')

rec=code['RecordingActivity.java'];rp=code['RecordingProvider.java']
assert 'new ContinuousScroll(this)' in rec and 'document.setSource(content)' in rec
assert rec.index('stopButton=button(captureBar,') < rec.index('root.addView(document,')
assert rec.index('root.addView(preview,') < rec.index('root.addView(document,')
assert 'saved.removeAllViews()' in rec and 'document.restoreScroll(state.getInt("recording_scroll"))' in rec
assert 'Intent.createChooser' in rec and 'FLAG_GRANT_READ_URI_PERMISSION' in rec
assert 'FLAG_GRANT_WRITE_URI_PERMISSION' not in rec and 'FLAG_GRANT_PERSISTABLE_URI_PERMISSION' not in rec
assert 'MediaRecorder' in rec and 'onPause' in rec and 'stopCapture' in rec
assert 'READ_EXTERNAL_STORAGE' not in allcode and 'WRITE_EXTERNAL_STORAGE' not in allcode
assert 'MODE_READ_ONLY' in rp and '"r".equals(mode)' in rp
assert 'URLConnection' not in rec and 'HttpsLiveTransport' not in rec
print('PASS recording source boundaries: foreground capture, explicit read-only sharesheet, no recording network path')
assert 'includeLocation!=null,Boolean.TRUE.equals(includeLocation)' in rec
assert 'new AtomicFile(new File(getNoBackupFilesDir(),INCLUDE_LOCATION))' in rec
assert rec.index('recorder.start()') < rec.index('if(tagLocation)requestCaptureLocation')
assert 'if(state==null&&ACTION_AUDIO.equals' in rec and 'if(state==null&&ACTION_VIDEO.equals' in rec
assert 'visible&&hasWindowFocus()' in rec
assert 'quick.permissionResult(QuickCaptureGate.Step.MIC_CAMERA_PERMISSION,granted)' in rec
assert 'quick.permissionResult(QuickCaptureGate.Step.LOCATION_PERMISSION,granted)' in rec
assert 'MediaMetadataExport.create(source,destination,details,true)' in rec
assert 'RecordingMetadataText::defaultShare' in rec and 'PhotoOverlay.create(source,destination,details)' in rec
assert 'capture_location_default_share_v2_opt_in' in rec and 'RecordingMetadataText::defaultShare' in rec
assert 'ACTION_SEND_MULTIPLE' in rec and 'ACTION_SEND)' in rec and 'putExtra(Intent.EXTRA_TEXT,caption)' in rec
assert 'saved capture location' in rec and 'Photos and videos show a permanent stamp' in rec
assert 'readableSavedTime' in rec and 'Photo camera' in rec and 'ACTION_PHOTO' in s
assert 'PixelCopy.request(preview,snapshot' in rec and 'camera.takePicture' in rec
assert 'boolean saved=stopCapture("Camera change. Previous clip ended.")' in rec and 'if(saved)choose(true)' in rec
assert 'if(request!=shareRequest||!visible||recording)' in rec
assert 'Intent.ACTION_SEND_MULTIPLE' in rec and 'shareRecent' in rec
assert 'captureToken==token&&pending==captureFile' in rec
assert 'if(tagLocation)requestCaptureLocation(captureToken,pending)' in rec
assert 'recording=false;captureToken++;if(locationRequest!=null)' in rec
assert 'no snapshot arrived during active capture' in rec
assert 'Callback delay after request:' in rec
assert 'revokeUriPermission(uri(files.metadataFor(file))' in rec and 'resolveShareOriginal' in rp
print('PASS capture-start location opt-in, capture binding, stop cancellation and metadata revocation source assertions')
application=m.find('application')
assert application.get(a+'allowBackup')=='false'
assert application.get(a+'fullBackupContent')=='@xml/backup_rules'
assert application.get(a+'dataExtractionRules')=='@xml/data_extraction_rules'
for name,groups in [('backup_rules.xml',[None]),('data_extraction_rules.xml',['cloud-backup','device-transfer'])]:
    rules=ET.parse('app/src/main/res/xml/'+name).getroot()
    for group in groups:
        node=rules if group is None else rules.find(group)
        assert node is not None
        assert {(e.get('domain'),e.get('path')) for e in node.findall('exclude')} >= {(d,'.') for d in ['root','file','database','sharedpref','external','device_root','device_file','device_database','device_sharedpref']}
assert 'new RecordingFiles(getFilesDir(),getNoBackupFilesDir())' in rec
assert 'new RecordingFiles(getContext().getFilesDir(),getContext().getNoBackupFilesDir())' in rp
print('PASS no-backup recording paths and cloud/device-transfer exclusion source assertions')

assert 'if(!copy){shareSnapshotNow(fix);return;}' in s
assert 'if(!snapshotPermissionValid(fix))return;' in s
assert 'openShare(clips[i],false)' in rec and 'Share clip with details' in rec
assert 'String caption=export.metadataText' in rec and 'return new ShareExport(id,name,snapshot);' in code['RecordingFiles.java']
assert 'putExtra(Intent.EXTRA_STREAM,media).putExtra(Intent.EXTRA_TEXT,caption)' in rec
assert 'putCharSequenceArrayListExtra(Intent.EXTRA_TEXT,captions)' in rec
assert 'VideoOverlay.create(source,destination,details,()->request==shareRequest)' in rec
assert 'MediaMetadataExport.create(temp.toFile(),destination,metadata,true)' in code['VideoOverlay.java']
print('PASS one-tap sharing and video stamp routing source assertions')

# No count-based block or eviction; capture remains explicit and foreground-only.
assert not re.search(r"\bMAX_FILES\b",rec+code["RecordingFiles.java"])
assert "root.getUsableSpace()" in code["RecordingFiles.java"]
assert "CaptureSpacePolicy.byteLimit(root.getUsableSpace())" in code["RecordingFiles.java"]
assert "recorder.setMaxFileSize(activeCaptureByteLimit)" in rec
assert "new MediaRecorder(this)" in rec and "MediaRecorder.VideoEncoder.H264" in rec
assert "MediaRecorder.AudioEncoder.AAC" in rec and "new MediaRecorder()" in rec
assert "if(awaitingPreview)scheduleCapture()" in rec
assert "Screenshot protection: " in s and "toggleScreenshotProtection" in s
assert "screenshot_protection_v1" in code["ScreenPrivacy.java"] and "FLAG_SECURE" in code["ScreenPrivacy.java"]
assert all("ScreenPrivacy.apply(this)" in code[name] for name in ["MainActivity.java","RecordingActivity.java","NearbyMapActivity.java"])
assert "ScreenPrivacy.show(activity,dialog)" in code["PagedDialog.java"]
print("PASS recording repair source: real disk space only; explicit compatible recorder format; persistent ordinary screenshot flag")
