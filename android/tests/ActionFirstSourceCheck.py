from pathlib import Path
root=Path(__file__).resolve().parents[1]
j=root/'app/src/main/java/com/stange/safebridge'
s=(j/'MainActivity.java').read_text();g=(j/'UtilityChrome.java').read_text()
home=s.split('private void showHomeActions(',1)[1].split('private void showSupportActions()',1)[0]
support=s.split('private void showSupportActions()',1)[1].split('private String tabFor(',1)[0]
emergency=s.split('private void emergency(){',1)[1].split('private LocationFix availableFix()',1)[0]
assert 'try{startActivity(new Intent(Intent.ACTION_DIAL,Uri.parse("tel:911")))' in emergency and emergency.index('startActivity')<emergency.index('catch(ActivityNotFoundException')
assert 'ACTION_CALL' not in s and 'SmsManager' not in s
assert 'RecordingActivity.ACTION_VIDEO' in home and 'RecordingActivity.ACTION_AUDIO' in home and 'RecordingActivity.ACTION_PHOTO' in home
assert '()->openRecorder(null)' in home and 'this::showFindMeFromTop' in home
assert 'supportTile(' not in home and 'supportTile("Talk to an advocate"' in support
for route in ('help','quiet','resources','staying','someone','more_resources'):assert '"'+route+'"' in support
assert 'String[] labels={"Home","Support","Privacy"},targets={"home","supportmenu","safety"}' in s
assert s.index('frame.addView(controls)')<s.index('frame.addView(document,')
assert 'this::emergency' in s and 'this::quickExit' in s
assert 'UtilityChrome.stage(this,frame)' in s and 'setContentView(shell)' in s
assert 'setMinimumHeight(dp(height))' in s and 'setMinimumHeight(dp(64))' in s and 'setMinimumHeight(dp(48))' in s and 'setMinimumHeight(dp(98))' in s
assert 'getAccessibilityClassName(){return "android.widget.Button";}' in s
assert 'sectionLabel("Get help",true)' in support
assert home.count('homeTile(')==6 and home.count('homeRow(')==3
for old in ('sectionLabel(', 'rowAction(', 'footerNote(', 'note(', 'add('):assert old not in home,old
assert 'homeTile("Can’t speak","Open offline quiet help options"' in home
assert 'home?homeHeader(compact)' in s and 'else controls.addView(homeEmergency()' in s
assert 'homeTile("911 · Dialer","Open phone dialer. You decide whether to call."' in s
assert 'document.setVerticalScrollBarEnabled(name.equals("home"))' in s
assert 'new LinearLayout.LayoutParams(0,-1,1)' in s
assert 'tile.setMinimumHeight(dp(height))' in s
assert 'final int height=compact?62:76;' in home
assert 'title=designText("SafeBridge",compact?27:30' in s
assert 'tile.setMinimumHeight(dp(80))' in s
# Estimated dp budget using native minimum heights plus conservative screen/inset allowance.
# Normal portrait has no overflow at S24-like dimensions; larger text/active sessions may need real scroll.
for screen in (620,640,720,780,800,850):
    normal=65+90+(3*76+20+12)+78+70
    assert normal<=screen,(screen,normal)
assert 58+10+50+3*62+20+12+78+70<=570

assert 'setElevation(dp(' not in s and 'setStateListAnimator(null)' in s
assert 'new LinearGradient' in g and 'drawRoundRect' in g and 'shell.setBackground(gradient(c,SURFACE,BOTTOM,0))' in g
assert 'setRenderEffect(' not in g and 'BitmapFactory' not in g
assert 'actionGroup.setBackground(UtilityChrome.group(this))' in s and 'actionGroup.setClipToOutline(true)' in s
assert 'actionGroup.addView(divider,d)' in s and 'd.leftMargin=dp(19);d.rightMargin=dp(19)' in s
assert 'designText(heading,compact?30:39,true,ink)' in s and 'strongWeight(h,800)' in s
assert 'designText(value,24,true,UtilityChrome.INK)' in s and 'strongWeight(label,800)' in s
assert 'designText("911",50,true,Color.WHITE)' in s and 'strongWeight(number,900)' in s
assert 'if(!compact){ActionTile q=actionTile("Quick exit"' in s
assert 'if(compact)controls.addView(actionPair(actionTile("911"' in s and 'else controls.addView(emergencyHero()' in s
assert 'activate(card,"911","Open emergency dialer",this::emergency)' in s
assert 'screenWidthDp<340' in s and 'fontScale>=1.25f' in s
assert 'dock.setBackground(UtilityChrome.dock(this))' in s and 'dockParams.setMargins(dp(16),dp(5),dp(16),dp(8))' in s
assert 'selected?Color.WHITE:UtilityChrome.MUTED' in s and 'selected?UtilityChrome.action(this,UtilityChrome.PRIMARY,22)' in s
assert not list((root/'app/src/main/res').rglob('glass_ambient_*'))
# WCAG reference ratios for extreme stops and worst-case glass composites, not a device measurement.
def lum(v):
    x=[int(v[i:i+2],16)/255 for i in (0,2,4)]
    return sum(c*w for c,w in zip([y/12.92 if y<=.04045 else ((y+.055)/1.055)**2.4 for y in x],[.2126,.7152,.0722]))
def cr(a,b):return (max(lum(a),lum(b))+.05)/(min(lum(a),lum(b))+.05)
def composite(fg,bg,alpha):
    return ''.join(f'{round(int(fg[i:i+2],16)*alpha+int(bg[i:i+2],16)*(1-alpha)):02X}' for i in (0,2,4))
backgrounds=['F2F6FC','C8D7E7','FCFDFF','F3F7FC','D7E4F1','E4EBF3','E4EDF7','E6EFF8']
pairs=[(f,b) for f in ['172B40','40566D'] for b in backgrounds]
pairs += [('FFFFFF',b) for b in ['B63242','922332','244E79','1E436A','812330','173C64']]
for bg in ['F2F6FC','C8D7E7']:
    for fg,a in [('FFFFFF',.94),('DBE7F3',.82),('FFFFFF',.95),('E6EDF6',.81)]:
        pairs.append(('40566D',composite(fg,bg,a)))
for a,b in pairs:assert cr(a,b)>=4.5,(a,b,cr(a,b))
for b in ['FCFDFF','F3F7FC','E4EDF7','E6EFF8']:assert cr('617C97',b)>=3.0
print(f'PASS Figma V4 Millennium palette: {len(pairs)} normal text contrast pairs, minimum {min(cr(a,b) for a,b in pairs):.2f}:1; grouped native rows, stronger typography, label-only Home and compact fallback, fixed navigation and dialer-only wiring.')
