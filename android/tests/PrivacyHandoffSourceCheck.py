from pathlib import Path
import xml.etree.ElementTree as ET
root=Path(__file__).resolve().parents[1]
java=root/'app/src/main/java/com/stange/safebridge'
main=(java/'MainActivity.java').read_text()
panel=(java/'CalculatorPanel.java').read_text()
rec=(java/'RecordingActivity.java').read_text()
near=(java/'NearbyMapActivity.java').read_text()
dialog=(java/'PagedDialog.java').read_text()
manifest=ET.parse(root/'app/src/main/AndroidManifest.xml').getroot()
a='{http://schemas.android.com/apk/res/android}'
assert 'setContentView(new CalculatorPanel(this,calculator,this::openHelp).view())' in main
assert panel.index('b.setOnClickListener')<panel.index('b.setOnLongClickListener')
assert 'calc.key(key);refresh()' in panel and 'calc.expression()' in panel
assert 'setFillViewport(true)' in panel and 'LinearLayout' in panel
assert 'File' not in panel and 'Http' not in panel and 'SharedPreferences' not in panel
exit=main.split('private void quickExitScreen()',1)[1].split('private void openHelp()',1)[0]
for text in ['PagedDialog.dismissFor(this)','cancelPreparation()','permissionPurpose=0','locationRequest.cancel()','locationFix=null','calculator.reset()','navigation.reset()','render("calculator",0)']:
    assert text in exit,text
assert 'delete(' not in exit and 'stopLive(' not in exit and 'stopLocation(' not in exit
assert 'actionTile("Quick exit"' in main and 'this::quickExit' in main
assert 'MainActivity.returnToCalculator(this)' in rec and 'MainActivity.returnToCalculator(this)' in near
assert 'Quick exit' in dialog and 'inCalculator()' in dialog
assert 'if(state!=null&&!isCloaked())' in main and 'if(!inCalculator()&&!isCloaked())' in main
assert 'onStop()' in main and '!chooserOutstanding&&permissionPurpose==0' in main
for activity in manifest.find('application').findall('activity'):
    assert activity.get(a+'exported')=='false' and activity.get(a+'excludeFromRecents')=='true'
assert all(x.get(a+'exported')=='true' for x in manifest.find('application').findall('activity-alias'))
assert manifest.find('application').get(a+'allowBackup')=='false'
for name in ['LocalLocationService.java','LiveLocationService.java']:
    text=(java/name).read_text()
    assert 'setLockscreenVisibility(Notification.VISIBILITY_SECRET)' in text
    assert 'setVisibility(Notification.VISIBILITY_SECRET)' in text
    assert 'startForeground(' in text and '.addAction(' in text and '"Stop"' in text
assert 'Intent.ACTION_DIAL:sms?Intent.ACTION_SENDTO:Intent.ACTION_VIEW' in main
assert 'smsto:233733' in main and 'smsto:88788' in main and 'tel:18007997233' in main and 'tel:211' in main
assert 'https://www.thehotline.org/get-help/' in main
assert 'https://www.thehotline.org/get-help/directory-of-local-providers/' in main
assert 'https://211.org/about-us/your-local-211' in main
assert 'Safe Bridge sends nothing automatically' in main
assert 'ACTION_CALL' not in main and 'SmsManager' not in main
print('PASS privacy mode native calculator, user-entered help, quick exit, explicit child exits, state minimization, required FGS visibility and trusted handoff wiring.')
