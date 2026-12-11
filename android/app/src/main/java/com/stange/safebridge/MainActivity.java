package com.stange.safebridge;

import android.app.*;
import android.os.Bundle;
import android.os.SystemClock;
import android.Manifest;
import android.location.Location;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.StateListDrawable;
import android.view.*;
import android.widget.*;

/** Separate live-location laboratory. Guidance is offline; live sharing is disabled until an HTTPS service is approved. */
public class MainActivity extends Activity {
    private final int ink=UtilityChrome.INK, teal=UtilityChrome.TAB_ACTIVE;
    private static final String HOTLINE_POLICY="Your name and identifying details are optional. The hotline generally needs consent to share identifying information, with exceptions for child abuse, potential harm and legal reporting duties. Its policy applies.";
    private static final String CYBERTIP_POLICY="Opening this page does not submit a report. If you submit, NCMEC makes every report available to law enforcement. Submitted reports cannot be canceled. Your name and contact details are optional.";
    private static final String PEER_POLICY="Peer groups are not emergency response. Other participants may copy what you share. Browser, email and call activity may be monitored or leave traces. Review the service rules and privacy terms.";
    private LinearLayout page,actionGroup; private String section="home";
    private ContinuousScroll document;
    private LinearLayout sessionStrip;
    private Button compactStop;
    private final java.util.ArrayList<String> compactStopLabels=new java.util.ArrayList<>();
    private final java.util.ArrayList<Runnable> compactStopActions=new java.util.ArrayList<>();
    private String sessionSignature;
    private boolean stateReceiverRegistered;
    private final BroadcastReceiver stateReceiver=new BroadcastReceiver(){@Override public void onReceive(Context context,Intent intent){refreshLocation();}};
    private final NavigationState navigation=new NavigationState();
    private LocationSnapshot locationRequest;
    private LocationFix locationFix;
    private String locationMessage="No location requested. Nothing is being sent.";
    private String liveMessage="";
    private int permissionPurpose=0, sessionMinutes=15;
    private long liveEndAtMs=0;
    private boolean preparedReady,preparationLoading,chooserOutstanding;
    private String preparationMessage="No setup file has been imported.";
    private final java.util.concurrent.ExecutorService preparationWorker=java.util.concurrent.Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"safe-bridge-prepare");t.setDaemon(true);return t;});
    private final java.util.concurrent.atomic.AtomicLong preparationEpoch=new java.util.concurrent.atomic.AtomicLong();
    private android.os.CancellationSignal preparationSignal;
    private static final int PREPARE_FILE=203;
    private Dialog setupDialog;
    private final Calculator calculator=new Calculator();
    static final String ACTION_CALCULATOR="com.stange.safebridge.action.OPEN_CALCULATOR";
    private boolean modalShowing(){return PagedDialog.isShowing(this) || (setupDialog!=null && setupDialog.isShowing());}
    private void openRecorder(String action){startActivity(new Intent(this,RecordingActivity.class).setAction(action));}

    private void setup(Dialog dialog){if(setupDialog!=null && setupDialog.isShowing())setupDialog.dismiss();setupDialog=dialog;dialog.setOnDismissListener(d->{if(setupDialog==d)setupDialog=null;});ScreenPrivacy.show(this,dialog);}
    private boolean isCloaked(){return getPackageManager().getComponentEnabledSetting(new ComponentName(this,"com.stange.safebridge.CalculatorLauncher"))==PackageManager.COMPONENT_ENABLED_STATE_ENABLED;}
    // The calculator is a real utility. The user explicitly chooses its launcher mode.
    private void cloak(boolean enabled){
        if(enabled){switchLauncher(true);quickExitScreen();}
        else {switchLauncher(false);openHelp();}
    }
    private void switchLauncher(boolean enabled){
        if(isCloaked()==enabled)return;
        PackageManager pm=getPackageManager();
        pm.setComponentEnabledSetting(new ComponentName(this,enabled?"com.stange.safebridge.CalculatorLauncher":"com.stange.safebridge.SafeLauncher"),PackageManager.COMPONENT_ENABLED_STATE_ENABLED,PackageManager.DONT_KILL_APP);
        pm.setComponentEnabledSetting(new ComponentName(this,enabled?"com.stange.safebridge.SafeLauncher":"com.stange.safebridge.CalculatorLauncher"),PackageManager.COMPONENT_ENABLED_STATE_DISABLED,PackageManager.DONT_KILL_APP);
    }
    static void returnToCalculator(Activity child){
        Intent intent=new Intent(child,MainActivity.class).setAction(ACTION_CALCULATOR).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        child.startActivity(intent);child.finish();
    }
    private void quickExitScreen(){
        PagedDialog.dismissFor(this);if(setupDialog!=null)setupDialog.dismiss();
        cancelPreparation();permissionPurpose=0;
        if(locationRequest!=null){locationRequest.cancel();locationRequest=null;}
        // Transient UI state only. Never delete saved captures or silently stop/revoke an explicitly started sharing session.
        locationFix=null;locationMessage="No location requested.";liveMessage="";
        calculator.reset();navigation.reset();render("calculator",0);
    }
    private void openHelp(){calculator.reset();navigation.reset();render("home",0);}
    boolean inCalculator(){return section.equals("calculator");}
    void quickExit(){cloak(true);}
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);if(ACTION_CALCULATOR.equals(intent.getAction()))quickExit();}
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    @Override public void onCreate(Bundle state){super.onCreate(state);ScreenPrivacy.apply(this);getWindow().setStatusBarColor(UtilityChrome.SURFACE);getWindow().setNavigationBarColor(UtilityChrome.BOTTOM);
        if(ACTION_CALCULATOR.equals(getIntent().getAction())){quickExit();return;}
        if(state!=null&&!isCloaked())navigation.restore(state.getStringArray("routes"),state.getIntArray("scroll_positions"));
        render(isCloaked()?"calculator":navigation.route(),navigation.scrollPosition());
    }
    @Override protected void onResume(){super.onResume();ScreenPrivacy.apply(this);if(!LocationSnapshot.hasPermission(this))locationFix=null;
        try{LiveLocationService.initialize(this);}catch(java.io.IOException unavailable){locationMessage="Live session management could not be read. Remote revocation is not confirmed.";}
        IntentFilter filter=new IntentFilter(LocalLocationService.ACTION_STATE);filter.addAction(LiveLocationService.ACTION_STATE);
        if(!stateReceiverRegistered){if(android.os.Build.VERSION.SDK_INT>=33)registerReceiver(stateReceiver,filter,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(stateReceiver,filter);stateReceiverRegistered=true;}
        getWindow().getDecorView().post(this::refreshLocation);if(!inCalculator()&&!chooserOutstanding && !preparationLoading && !modalShowing())refreshPreparedStatus();
    }
    @Override protected void onPause(){if(stateReceiverRegistered){unregisterReceiver(stateReceiver);stateReceiverRegistered=false;}if(locationRequest!=null){if(locationRequest.isRequesting())locationMessage="The pending location request was canceled on leaving this screen. Tap Get a location fix to try again.";locationRequest.cancel();}super.onPause();}
    @Override protected void onStop(){super.onStop();if(isCloaked()&&!inCalculator()&&!isFinishing()&&!chooserOutstanding&&permissionPurpose==0)quickExitScreen();}
    @Override protected void onDestroy(){cancelPreparation();if(setupDialog!=null)setupDialog.dismiss();if(locationRequest!=null)locationRequest.cancel();preparationWorker.shutdownNow();PagedDialog.dismissFor(this);super.onDestroy();}
    @Override protected void onSaveInstanceState(Bundle state){if(!inCalculator()&&!isCloaked()){navigation.updateScroll(document.scrollPosition());state.putStringArray("routes",navigation.routes());state.putIntArray("scroll_positions",navigation.scrollPositions());}super.onSaveInstanceState(state);}
    private void show(String name){if(modalShowing())return;navigation.go(name,document==null?0:document.scrollPosition());render(navigation.route(),navigation.scrollPosition());}

    private void toggleScreenshotProtection(){
        boolean enabled=ScreenPrivacy.enabled(this);
        if(!enabled){saveScreenshotProtection(true);return;}
        new PagedDialog.Builder(this).setTitle("Allow screenshots in SafeBridge?")
            .setMessage("Turning screenshot protection off permits ordinary Android screenshots and supported screen recordings of SafeBridge, including sensitive data. Only change this when safe. Other applications and device monitoring are outside SafeBridge’s control.")
            .setNegativeButton("Keep protection on",null)
            .setPositiveButton("Allow screenshots",(d,w)->saveScreenshotProtection(false)).show();
    }
    private void saveScreenshotProtection(boolean protect){
        if(!ScreenPrivacy.set(this,protect)){
            Toast.makeText(this,"Could not save screenshot setting. Existing protection retained.",Toast.LENGTH_LONG).show();
        }
        ScreenPrivacy.apply(this);render(section,document.scrollPosition());
    }
    private void showFindMeFromTop(){
        if(modalShowing())return;
        if(section.equals("findme")){navigation.updateScroll(0);document.restoreScroll(0);}
        else show("findme");
    }
    private TextView text(String s,int size,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(ink);t.setLineSpacing(dp(3),1);if(bold)t.setTypeface(null,Typeface.BOLD);t.setPadding(0,dp(5),0,dp(8));return t;}
    private TextView add(String s){TextView view=text(s,16,false);page.addView(view);return view;}
    private void title(String s){TextView t=text(s,24,true);if(android.os.Build.VERSION.SDK_INT>=28)t.setAccessibilityHeading(true);page.addView(t);}
    private TextView note(String s){TextView t=text(s,14,false);t.setTextColor(UtilityChrome.MUTED);t.setPadding(0,dp(9),0,dp(10));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,dp(8),0,dp(8));page.addView(t,p);return t;}
    private Button control(String s,Runnable action){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setStateListAnimator(null);b.setElevation(0);b.setTextSize(14);b.setTextColor(ink);b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(dp(48));b.setPadding(dp(14),dp(10),dp(14),dp(10));b.setBackground(UtilityChrome.action(this,UtilityChrome.LIGHT,10));b.setOnClickListener(v->{if(!modalShowing())action.run();});return b;}
    private void button(String s,Runnable action,boolean primary){Button b=control(s,action);b.setTextSize(16);b.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);b.setPadding(dp(14),dp(12),dp(14),dp(12));b.setMinHeight(dp(52));if(primary){b.setTextColor(Color.WHITE);b.setBackground(UtilityChrome.action(this,UtilityChrome.PRIMARY,10));}LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,dp(4),0,dp(4));page.addView(b,p);}
    private void route(String label,String dest){button(label,()->show(dest),false);}
    private void choices(String a,String targetA,String b,String targetB){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);
        Button left=control(a,()->show(targetA)),right=control(b,()->show(targetB));left.setTextSize(16);right.setTextSize(16);left.setMinHeight(dp(52));right.setMinHeight(dp(52));
        LinearLayout.LayoutParams l=new LinearLayout.LayoutParams(0,-2,1);l.setMargins(0,dp(4),dp(5),dp(4));row.addView(left,l);
        LinearLayout.LayoutParams r=new LinearLayout.LayoutParams(0,-2,1);r.setMargins(dp(5),dp(4),0,dp(4));row.addView(right,r);page.addView(row);
    }
    private void detail(String label,String message){button(label,()->new PagedDialog.Builder(this).setTitle(label).setMessage(message).setNegativeButton("Close",null).setNeutralButton("Quick exit",(d,w)->cloak(true)).show(),false);}
    private void link(String label,String url){button(label,()->external(label,url),false);}
    private void external(String label,String url){
        if(modalShowing())return;
        boolean dial=url.startsWith("tel:"),sms=url.startsWith("smsto:");
        if(url.equals("tel:911")){emergency();return;}
        if(sms&&!url.equals("smsto:233733")&&!url.equals("smsto:88788"))return;
        String disclosure="";
        if(url.equals("tel:18883737888") || url.equals("smsto:233733") || url.startsWith("https://humantraffickinghotline.org/")) disclosure=HOTLINE_POLICY+"\n\n";
        if(url.startsWith("https://report.cybertip.org/") || url.startsWith("https://www.missingkids.org/gethelpnow/cybertipline")) disclosure=CYBERTIP_POLICY+"\n\n";
        if(url.startsWith("https://rainn.org/") || url.startsWith("https://1in6.org/") || url.startsWith("https://www.aftersilence.org/") || url.contains("/teamhope"))disclosure=PEER_POLICY+"\n\n";
        if(url.startsWith("https://rainn.org/"))disclosure+="RAINN Youth HelpRoom is for ages 14–24. Current sessions are unverified. Moderators are mandatory reporters; identifying details may lead to a report to authorities.\n\n";
        if(url.startsWith("https://www.aftersilence.org/"))disclosure+="After Silence is 18+. Joining needs birth date, email validation and moderator approval. Communications are not private.\n\n";
        if(url.startsWith("https://1in6.org/"))disclosure+="1in6 groups are for male-identifying survivors 18+. Third-party JotCast terms apply; chats are not fully confidential.\n\n";
        if(url.startsWith("https://takeitdown.ncmec.org/"))disclosure="Do not download or ask someone to send an image to use this tool. Use the device where it was originally taken. Images remain on your device; matching is limited to participating public or unencrypted services.\n\n";
        new PagedDialog.Builder(this).setTitle(dial?"Open phone dialer?":sms?"Open text composer?":"Leave Safe Bridge?")
        .setMessage(disclosure+(dial?"The dialer opens with this number. You choose whether to place the call. Calls may appear in phone or carrier records.\n\n":sms?"Your messaging app opens with the hotline number. You choose what to write and whether to send. Texts and replies may appear in messaging, carrier or account records. Safe Bridge sends nothing automatically.\n\n":"Your browser opens an independent service with its own privacy rules. Device activity, links and browsing may be monitored or leave records. Safe Bridge sends no report.\n\n")+url)
        .setNeutralButton("Quick exit",(d,w)->cloak(true)).setNegativeButton("Cancel",null).setPositiveButton(dial?"Open dialer":sms?"Open text composer":"Open website",(d,w)->{
            try{startActivity(new Intent(dial?Intent.ACTION_DIAL:sms?Intent.ACTION_SENDTO:Intent.ACTION_VIEW,Uri.parse(url)));}
            catch(ActivityNotFoundException e){new PagedDialog.Builder(this).setTitle("No compatible app found").setMessage("Use another safe device or compatible browser/phone app. Address or number:\n"+url).setNeutralButton("Quick exit",(dialog,which)->cloak(true)).setNegativeButton("Close",null).show();}
        }).show();
    }
    private void emergency(){
        if(modalShowing())return;
        try{startActivity(new Intent(Intent.ACTION_DIAL,Uri.parse("tel:911")));}
        catch(ActivityNotFoundException e){new PagedDialog.Builder(this).setTitle("Phone dialer unavailable").setMessage("This device cannot open a phone dialer. Use a phone to call 911 in the U.S. if safe. SafeBridge never places the call.").setNeutralButton("Quick exit",(d,w)->quickExit()).setNegativeButton("Close",null).show();}
    }
    private LocationFix availableFix(){
        if(!LocationSnapshot.hasPermission(this)){locationFix=null;return null;}
        boolean fine=checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED;
        if(locationFix!=null && !locationFix.approximatePermission && !fine)locationFix=null;
        Location recent=LocalLocationService.latest();
        LocationFix updating=recent==null?null:LocationSnapshot.fromLocation(recent,checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED,LocationFix.Source.DEVICE_SESSION);
        if(updating!=null && (locationFix==null || updating.fixElapsedRealtimeNanos>locationFix.fixElapsedRealtimeNanos))return updating;
        return locationFix;
    }
    private void updateSessionStrip(){
        if(sessionStrip==null)return;
        boolean live=LiveLocationService.isRunning(),ack=LiveLocationService.isActive(),unverified=LiveLocationService.connectionUnverified(),local=LocalLocationService.isActive(),paused=LiveLocationService.resumeAvailable();
        com.stange.safebridge.live.LiveCoordinator.Status status=LiveLocationService.status();
        String signature=live+":"+ack+":"+unverified+":"+local+":"+paused+":"+(status!=null && status.pendingRevocation)+":"+(status==null?"":status.failureCode);
        if(signature.equals(sessionSignature))return;sessionSignature=signature;sessionStrip.removeAllViews();compactStopLabels.clear();compactStopActions.clear();
        if(live)sessionRow(unverified?"Connection unverified · retrying":ack?"Sharing update confirmed":"Waiting for a location","Stop sharing",this::stopLive);
        if(!live && paused)sessionRow("Sharing paused · link may remain open","Stop link",this::stopLive);
        if(local)sessionRow("On-device updates active","Stop updates",this::stopLocation);
        if(status!=null && status.pendingRevocation){boolean cleanup="local_cleanup_pending".equals(status.failureCode);sessionRow(cleanup?"Server ended; cleanup pending":"Stopped here; revocation pending",cleanup?"Retry cleanup":"Retry revoke",this::retryRevocation);}
        sessionStrip.setVisibility(sessionStrip.getChildCount()==0?View.GONE:View.VISIBLE);
        if(compactStop!=null)compactStop.setVisibility(compactStopActions.isEmpty()?View.GONE:View.VISIBLE);
    }
    private void sessionRow(String label,String action,Runnable run){LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);TextView state=text(label,13,true);row.addView(state,new LinearLayout.LayoutParams(0,-2,1));row.addView(control(action,run));sessionStrip.addView(row);
        if(action.startsWith("Stop ")){compactStopLabels.add(action);compactStopActions.add(run);}
    }
    private void stopFromCompactBar(){
        if(compactStopActions.size()==1){compactStopActions.get(0).run();return;}
        if(compactStopActions.isEmpty())return;
        String[] labels=compactStopLabels.toArray(new String[0]);
        Runnable[] actions=compactStopActions.toArray(new Runnable[0]);
        setup(new AlertDialog.Builder(this).setTitle("What do you want to stop?").setItems(labels,(d,i)->actions[i].run()).setNegativeButton("Cancel",null).setNeutralButton("Quick exit",(d,i)->cloak(true)).create());
    }
    private void refreshLocation(){
        if(isFinishing() || isDestroyed())return;updateSessionStrip();
        if((section.equals("findme") || section.equals("live") || section.equals("prepare")) && !modalShowing()){FocusBookmark focus=FocusBookmark.capture(getWindow().getDecorView());render(section,document.scrollPosition());ContinuousScroll current=document;current.post(()->{if(document==current && !isFinishing() && !isDestroyed())focus.restore(getWindow().getDecorView());});}
    }
    private void obtainFix(boolean cached){
        if(locationRequest!=null)locationRequest.cancel();
        locationMessage=cached?"Checking last-known location; it may be old.":"Requesting a location fix. This may take up to 20 seconds.";
        locationRequest=new LocationSnapshot(this,new LocationSnapshot.Callback(){
            public void onSnapshot(LocationFix fix){locationFix=fix;locationMessage="Snapshot available. Nobody has received it from Safe Bridge.";refreshLocation();}
            public void onFailure(String reason){locationMessage=reason;refreshLocation();}
        });
        if(cached)locationRequest.lastKnown();else locationRequest.request();refreshLocation();
    }
    private void featureMessage(String value){if(section.equals("live"))liveMessage=value;else locationMessage=value;}
    private void locationPermission(int purpose){
        if(permissionPurpose!=0)return;
        if(!LocationSnapshot.hasPermission(this)){permissionPurpose=purpose;requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.ACCESS_FINE_LOCATION},101);return;}
        if(purpose==1 || purpose==3){obtainFix(purpose==3);return;}
        if(android.os.Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){permissionPurpose=purpose;requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},102);return;}
        if(purpose==4)launchLiveSession();else if(purpose==5)launchResume();else launchLocalSession();
    }
    @Override public void onRequestPermissionsResult(int request,String[] names,int[] results){super.onRequestPermissionsResult(request,names,results);if(request!=101 && request!=102)return;int purpose=permissionPurpose;permissionPurpose=0;
        if(purpose<1 || purpose>5){featureMessage("No active location request was restored. Choose a Find Me action to continue.");refreshLocation();return;}
        if(!section.equals("findme") && !section.equals("live")){cancelPreparation();locationMessage="Permission returned after leaving Find Me. No session started.";return;}
        if(!LocationSnapshot.hasPermission(this)){cancelPreparation();featureMessage("Location permission was not granted. Guidance still works. You can change permission in Android app settings if safe.");refreshLocation();return;}
        if(request==102 && android.os.Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){cancelPreparation();featureMessage("Notifications were not allowed. Location updating or sharing was not started; one-time snapshots remain available.");refreshLocation();return;}
        locationPermission(purpose);
    }
    private void confirmLocalSession(int minutes){sessionMinutes=minutes;
        new PagedDialog.Builder(this).setTitle("Keep location updated on this device?").setMessage("This does not share live location. It keeps the latest fix on this device only, for up to "+minutes+" minutes. A visible location notification and system indicators may reveal use. Calculator and Close do not stop it; use Stop updates. Android can stop the app, and fixes or expiry cleanup can be delayed. No background-location permission or automatic restart is used.").setNegativeButton("Cancel",null).setNeutralButton("Quick exit",(d,w)->cloak(true)).setPositiveButton("Start "+minutes+" minutes",(d,w)->locationPermission(2)).show();
    }
    private void launchLocalSession(){
        if(!section.equals("findme"))return;
        if(LiveLocationService.isRunning()){locationMessage="Stop live sharing before starting an on-device-only session.";refreshLocation();return;}
        try{Intent service=new Intent(this,LocalLocationService.class).setAction(LocalLocationService.ACTION_START);service.putExtra(LocalLocationService.EXTRA_DURATION_MINUTES,sessionMinutes);startForegroundService(service);locationMessage="Starting on-device updates. No live link and no automatic sharing.";}
        catch(RuntimeException e){locationMessage="Android could not start on-device updates. Nothing is being shared. Check location and notification settings if safe.";}
        refreshLocation();getWindow().getDecorView().postDelayed(this::refreshLocation,500);
    }
    private void stopLocation(){stopService(new Intent(this,LocalLocationService.class));locationFix=null;locationMessage="On-device updates stopped. Already copied or shared snapshots cannot be recalled.";
        getWindow().getDecorView().postDelayed(()->{if(isFinishing() || isDestroyed())return;if(section.equals("calculator"))render("calculator",0);else refreshLocation();},100);
    }
    private void chooseLiveEnd(){
        java.util.Calendar now=java.util.Calendar.getInstance();
        DatePickerDialog date=new DatePickerDialog(this,(picker,year,month,day)->{
            TimePickerDialog time=new TimePickerDialog(this,(clock,hour,minute)->{
                try{java.util.Calendar chosen=java.util.Calendar.getInstance();chosen.clear();chosen.setLenient(false);chosen.set(year,month,day,hour,minute,0);long end=chosen.getTimeInMillis();LiveSessionChoice.durationSeconds(end,System.currentTimeMillis());prepareLiveStart(end);}
                catch(IllegalArgumentException invalid){liveMessage="Choose a valid future end time using this device’s clock.";refreshLocation();}
            },now.get(java.util.Calendar.HOUR_OF_DAY),now.get(java.util.Calendar.MINUTE),android.text.format.DateFormat.is24HourFormat(this));
            time.setButton(DialogInterface.BUTTON_NEUTRAL,"Calculator",(d,w)->{d.dismiss();cloak(true);});setup(time);
        },now.get(java.util.Calendar.YEAR),now.get(java.util.Calendar.MONTH),now.get(java.util.Calendar.DAY_OF_MONTH));
        date.getDatePicker().setMinDate(System.currentTimeMillis());date.setButton(DialogInterface.BUTTON_NEUTRAL,"Calculator",(d,w)->{d.dismiss();cloak(true);});setup(date);
    }
    private void prepareLiveStart(long endAt){
        if(!LiveConfig.configured()){liveMessage="No live service is configured in this test build.";refreshLocation();return;}
        if(!preparedReady){show("prepare");return;}
        if(LocalLocationService.isActive()){liveMessage="Stop on-device-only updates before starting live sharing.";refreshLocation();return;}
        liveEndAtMs=endAt;confirmLiveChoice();
    }
    private void cancelPreparation(){preparationEpoch.incrementAndGet();if(preparationSignal!=null){preparationSignal.cancel();preparationSignal=null;}preparationLoading=false;chooserOutstanding=false;}
    private void cancelPreparedImport(){cancelPreparation();preparationMessage="Setup was not saved.";refreshLocation();}
    private void refreshPreparedStatus(){
        if(preparationLoading||chooserOutstanding||isFinishing()||isDestroyed()||preparationWorker.isShutdown())return;
        final long ticket=preparationEpoch.get();preparationLoading=true;
        preparationWorker.execute(()->{
            boolean ready=false;String message="No preparation is saved on this phone.";
            try{ready=new PreparedAccessStore(getApplicationContext()).load()!=null;message=ready?"Private preparation is saved on this phone. It does not start location sharing.":message;}
            catch(java.io.IOException unavailable){message="Private preparation could not be read. Live sharing stays unavailable; snapshots and guidance are separate.";}
            final boolean result=ready;final String detail=message;
            runOnUiThread(()->{if(isFinishing()||isDestroyed()||ticket!=preparationEpoch.get())return;preparedReady=result;preparationLoading=false;preparationMessage=detail;refreshLocation();});
        });
    }
    private void importPreparedFile(){
        if(!LiveConfig.configured())return;
        new PagedDialog.Builder(this).setTitle("Choose a private setup file?").setMessage("Preparation is a separate step for a service you have already chosen to trust. The file permits starting and ending its reserved sharing slot. Never send it to a recipient or post it in a group. File-provider, download and device records may reveal it. Only the selected file is read; saving it will need another confirmation. A rotated key for the same saved slot can replace preparation without ending its link; a different slot cannot replace an unresolved one. This does not start location sharing or contact anyone.").setNegativeButton("Cancel",null).setNeutralButton("Quick exit",(d,w)->cloak(true)).setPositiveButton("Choose setup file",(d,w)->{
            cancelPreparation();chooserOutstanding=true;
            try{Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_LOCAL_ONLY,true);startActivityForResult(pick,PREPARE_FILE);}
            catch(ActivityNotFoundException|SecurityException unavailable){chooserOutstanding=false;preparationMessage="No compatible file picker opened. Preparation was not changed.";refreshLocation();}
        }).show();
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);if(request!=PREPARE_FILE)return;
        boolean expected=chooserOutstanding;chooserOutstanding=false;
        if(!expected || !section.equals("prepare") || result!=RESULT_OK || data==null || data.getData()==null || !"content".equals(data.getData().getScheme())){preparationMessage="Setup selection canceled or no longer active. Preparation was not changed.";refreshLocation();return;}
        final Uri uri=data.getData();final long ticket=preparationEpoch.incrementAndGet();final android.os.CancellationSignal signal=new android.os.CancellationSignal();preparationSignal=signal;preparationLoading=true;preparationMessage="Reading the selected private setup file. Nothing has been saved.";refreshLocation();
        preparationWorker.execute(()->{
            PreparedSetupFile.Details parsed=null;
            try(android.content.res.AssetFileDescriptor asset=getContentResolver().openAssetFileDescriptor(uri,"r",signal)){
                if(asset==null || asset.getDeclaredLength()>PreparedSetupFile.MAX_BYTES)throw new java.io.IOException();
                try(java.io.InputStream input=asset.createInputStream()){parsed=PreparedSetupFile.read(input,LiveConfig.endpoint());}
                if(!LiveLocationService.canReplacePrepared(parsed.endpoint,parsed.slotId))parsed=null;
            }catch(java.io.IOException|RuntimeException invalid){/* No selected content, path or credential appears in messages. */}
            final PreparedSetupFile.Details ready=parsed;
            runOnUiThread(()->{
                if(isFinishing()||isDestroyed()||ticket!=preparationEpoch.get()||!section.equals("prepare"))return;
                preparationLoading=false;preparationSignal=null;
                if(ready==null){preparationMessage="That setup file could not be read, is invalid, or conflicts with the configured service or an unresolved sharing slot. Nothing was saved.";refreshLocation();return;}
                new PagedDialog.Builder(this).setTitle("Save private preparation?").setMessage("Configured service: "+ready.endpoint+". This phone will store its private preparation key encrypted and excluded from app backup. Anyone who obtains that key can request or end sessions in its reserved slot. The service operator can process shared positions and link activity from this prepared slot across sessions. Replacing the same slot’s preparation does not end its current link. Saving does not collect location, start a session, send a link, or establish that this operator is safe. Keep the original file private; Safe Bridge cannot erase its other copies.").setOnCancel(this::cancelPreparedImport).setNegativeButton("Cancel",(d,w)->cancelPreparedImport()).setNeutralButton("Quick exit",(d,w)->cloak(true)).setPositiveButton("Save setup",(d,w)->savePreparedFile(ready,ticket)).show();
            });
        });
    }
    private void savePreparedFile(PreparedSetupFile.Details details,long ticket){
        preparationLoading=true;
        preparationWorker.execute(()->{
            boolean saved=false;if(ticket!=preparationEpoch.get())return;
            try{if(!LiveLocationService.canReplacePrepared(details.endpoint,details.slotId))throw new java.io.IOException();new PreparedAccessStore(getApplicationContext()).save(new PreparedAccessStore.Descriptor(details.endpoint,details.slotId,details.preparedToken));saved=true;}catch(java.io.IOException unavailable){}
            final boolean result=saved;
            runOnUiThread(()->{if(isFinishing()||isDestroyed()||ticket!=preparationEpoch.get())return;preparationLoading=false;preparedReady=result;preparationMessage=result?"Private preparation saved. No location sharing was started.":"Private preparation could not be saved. No live session was started.";refreshLocation();});
        });
    }
    private void forgetPrepared(){
        if(LiveLocationService.isRunning()||LiveLocationService.resumeAvailable()||(LiveLocationService.status()!=null&&LiveLocationService.status().pendingRevocation)){preparationMessage="End or resolve the earlier link before forgetting preparation.";refreshLocation();return;}
        new PagedDialog.Builder(this).setTitle("Forget preparation on this phone?").setMessage("This removes the local private preparation key. It does not erase the original setup file or its copies, revoke a server grant, or stop a remote link. End any old link explicitly first. You would need the private file again to prepare this phone.").setNegativeButton("Cancel",null).setNeutralButton("Quick exit",(d,w)->cloak(true)).setPositiveButton("Forget local setup",(d,w)->{
            final long ticket=preparationEpoch.incrementAndGet();preparationLoading=true;
            preparationWorker.execute(()->{boolean done=false;try{new PreparedAccessStore(getApplicationContext()).clear();done=true;}catch(java.io.IOException unavailable){}final boolean result=done;runOnUiThread(()->{if(isFinishing()||isDestroyed()||ticket!=preparationEpoch.get())return;preparationLoading=false;if(result)preparedReady=false;preparationMessage=result?"Local preparation forgotten. Server grants, old links and exported files were not changed.":"Could not confirm local preparation was removed.";refreshLocation();});});
        }).show();
    }
    private void resetPreparedLink(){
        if(!preparedReady)return;
        new PagedDialog.Builder(this).setTitle("End this prepared slot’s earlier link?").setMessage("This explicitly ends the service session belonging to this private preparation, including an orphaned link whose management keys were lost. It does not affect other prepared senders. Local collection stops first; an offline request cannot confirm remote Stop. People may retain old positions or copies, and may notice that the old link stops. Start a new link only after the service confirms this slot was cleared.").setNegativeButton("Cancel",null).setNeutralButton("Quick exit",(d,w)->cloak(true)).setPositiveButton("End earlier link",(d,w)->{LiveLocationService.resetPrepared(this);liveMessage="Ending the prepared slot was requested. Check service status; remote completion is not yet confirmed.";refreshLocation();}).show();
    }
    private void confirmResume(){
        if(LocalLocationService.isActive()){liveMessage="Stop on-device-only updates before resuming live sharing.";refreshLocation();return;}
        new PagedDialog.Builder(this).setTitle("Resume the earlier recipient link?").setMessage("This explicitly starts foreground collection again for the same link and original chosen end. Anyone who already has that link may receive new estimates. The service must confirm that it is still open; stopped or expired links cannot resume. A visible location notification and system indicators may reveal use. Android can interrupt sending again. This does not contact recipients or dispatch help.").setNegativeButton("Cancel",null).setNeutralButton("Quick exit",(d,w)->cloak(true)).setPositiveButton("Resume earlier link",(d,w)->locationPermission(5)).show();
    }
    private void launchResume(){
        if(!section.equals("live") || !LiveConfig.configured())return;
        try{startForegroundService(new Intent(this,LiveLocationService.class).setAction(LiveLocationService.ACTION_RESUME));liveMessage="Resume requested. Check whether the same server session is confirmed; no recipient was contacted.";}
        catch(RuntimeException denied){liveMessage="Android did not allow resuming. No current sharing is confirmed.";}
        refreshLocation();getWindow().getDecorView().postDelayed(this::refreshLocation,500);
    }
    private void confirmLiveChoice(){
        String duration=liveEndAtMs==0?"until you stop it":"until "+java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM,java.text.DateFormat.LONG).format(new java.util.Date(liveEndAtMs));
        new PagedDialog.Builder(this).setTitle("Start live location sharing?").setMessage("Share estimates with "+LiveConfig.endpoint()+" "+duration+". A connection loss will retry while this foreground session is still consented; Android can still end it. A visible location notification and system indicators may reveal use. Chosen times rely on device and server clocks. Your saved preparation supplies access without typing a code for each session. The operator processes coordinates and can link sessions in this prepared slot. Anyone with the read link can forward it, and offline recipients may retain a last-known position and timestamp. Calculator and Close keep sharing running. Stop stops collection first; remote revocation may be pending offline. Android Active apps Stop or a permission change can kill the process without sending a final revoke; reopen and explicitly Stop the earlier link when safe. Copies and dispatched requests cannot be recalled. This does not dispatch help.").setNegativeButton("Cancel",null).setNeutralButton("Quick exit",(d,w)->cloak(true)).setPositiveButton("Start sharing",(d,w)->locationPermission(4)).show();
    }
    private void liveStartButton(String label,Runnable run){Button b=control(label,run);boolean enabled=LiveConfig.configured() && preparedReady && !preparationLoading && !LiveLocationService.isRunning() && !LiveLocationService.resumeAvailable();b.setEnabled(enabled);b.setAlpha(enabled?1f:.5f);page.addView(b,new LinearLayout.LayoutParams(-1,-2));}
    private void launchLiveSession(){
        if(!section.equals("live") || !LiveConfig.configured())return;
        if(LocalLocationService.isActive()){liveMessage="Stop the on-device-only session before live sharing.";refreshLocation();return;}
        try{Intent intent=new Intent(this,LiveLocationService.class).setAction(LiveLocationService.ACTION_START).putExtra(LiveLocationService.EXTRA_END_AT_MS,liveEndAtMs);startForegroundService(intent);cancelPreparation();liveMessage="Start requested. The service status above shows whether the server acknowledged it. No recipient has been contacted.";}
        catch(RuntimeException denied){cancelPreparation();liveMessage="Android did not allow live sharing to start. No active session is confirmed.";}
        refreshLocation();getWindow().getDecorView().postDelayed(this::refreshLocation,500);
    }
    private void stopLive(){try{LiveLocationService.stopSession(this);}catch(Exception unavailable){liveMessage="Could not confirm local stop or remote revocation. Use the notification Stop or Android Active apps Stop; remote expiry remains separate.";}refreshLocation();}
    private void retryRevocation(){try{LiveLocationService.retryPending(this);}catch(Exception unavailable){liveMessage="Remote revocation is not confirmed. No new location collection was requested.";}refreshLocation();}
    private void exportLiveLink(boolean copy){
        String candidate=LiveLocationService.readLink();if(candidate==null){liveMessage="No active recipient link is available.";refreshLocation();return;}
        new PagedDialog.Builder(this).setTitle(copy?"Copy recipient link?":"Share recipient link?").setMessage("Anyone with this link may view location estimates while the session remains active and may forward it. Browser, clipboard and message records can reveal it. Selecting an app or opening the sharing screen does not prove sending or receipt. Stops and expiry cannot recall positions already copied. Only the read link is exported; sender and revocation credentials stay private.").setNegativeButton("Cancel",null).setNeutralButton("Quick exit",(d,w)->cloak(true)).setPositiveButton(copy?"Copy link":"Choose app & recipient",(d,w)->{
            String link=LiveLocationService.readLink();if(link==null || !candidate.equals(link)){liveMessage="The sharing session changed. No link exported.";refreshLocation();return;}
            String value="Temporary location link — device estimates, not emergency response. Anyone with this link can view or forward it while available.\n"+link;
            if(copy){ClipData clip=ClipData.newPlainText("Temporary recipient link",value);if(android.os.Build.VERSION.SDK_INT>=33){android.os.PersistableBundle extras=new android.os.PersistableBundle();extras.putBoolean("android.content.extra.IS_SENSITIVE",true);clip.getDescription().setExtras(extras);}((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(clip);liveMessage="Recipient link copied. Clipboard and synced records may retain it.";}
            else try{Intent intent=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,value);startActivity(Intent.createChooser(intent,"Choose app and recipient"));liveMessage="Sharing screen opened; sending and receipt are not confirmed.";}catch(ActivityNotFoundException unavailable){liveMessage="No compatible sharing app opened. No receipt is confirmed.";}
            refreshLocation();
        }).show();
    }
    private void liveLinkButton(String label,boolean copy){Button b=control(label,()->exportLiveLink(copy));boolean ready=LiveLocationService.readLink()!=null;b.setEnabled(ready);b.setAlpha(ready?1f:.5f);page.addView(b,new LinearLayout.LayoutParams(-1,-2));}
    private void exportSnapshot(boolean copy){
        final LocationFix fix=availableFix();if(fix==null){locationMessage="Get a fix before copying or sharing.";refreshLocation();return;}
        if(!copy){shareSnapshotNow(fix);return;}
        String warning="This exports one snapshot, not live tracking. "+(fix.isStale(SystemClock.elapsedRealtimeNanos())?"This fix is stale. ":"")+"The clipboard or recipient may retain or forward it. Safe Bridge cannot recall copies.";
        new PagedDialog.Builder(this).setTitle("Copy location snapshot?").setMessage(fix.summary(SystemClock.elapsedRealtimeNanos())+"\n\n"+warning).setNegativeButton("Cancel",null).setNeutralButton("Quick exit",(d,w)->cloak(true)).setPositiveButton("Copy snapshot",(d,w)->{
            if(!snapshotPermissionValid(fix))return;
            String value=fix.shareText(SystemClock.elapsedRealtimeNanos());
            android.content.ClipData clip=android.content.ClipData.newPlainText("Location snapshot",value);if(android.os.Build.VERSION.SDK_INT>=33){android.os.PersistableBundle extras=new android.os.PersistableBundle();extras.putBoolean("android.content.extra.IS_SENSITIVE",true);clip.getDescription().setExtras(extras);}((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(clip);locationMessage="Snapshot copied to Android clipboard. Clipboard/sync records may retain it.";
            refreshLocation();
        }).show();
    }
    private boolean snapshotPermissionValid(LocationFix fix){
        if(!LocationSnapshot.hasPermission(this) || (!fix.approximatePermission && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED)){locationFix=null;locationMessage="Location permission changed. No snapshot exported.";refreshLocation();return false;}
        return true;
    }
    private void shareSnapshotNow(LocationFix fix){
        if(!snapshotPermissionValid(fix))return;
        String value=fix.shareText(SystemClock.elapsedRealtimeNanos());
        try{Intent send=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,value);startActivity(Intent.createChooser(send,"Choose app and recipient"));locationMessage="Android sharing screen opened. Sending and receipt are not confirmed.";}catch(ActivityNotFoundException e){locationMessage="No compatible sharing app opened. No receipt is confirmed.";}
        refreshLocation();
    }
    private void snapshotButton(String label,boolean copy){Button b=control(label,()->exportSnapshot(copy));boolean ready=availableFix()!=null;b.setEnabled(ready);b.setAlpha(ready?1f:.5f);page.addView(b,new LinearLayout.LayoutParams(-1,-2));}
    private TextView designText(String value,int size,boolean bold,int color){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);
        t.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));t.setIncludeFontPadding(false);return t;
    }
    private void strongWeight(TextView view,int weight){if(android.os.Build.VERSION.SDK_INT>=28)view.setTypeface(Typeface.create(Typeface.create("sans-serif",Typeface.NORMAL),weight,false));else view.setTypeface(Typeface.create("sans-serif-black",Typeface.NORMAL));}
    private LinearLayout designHeader(String heading,String subtitle,boolean compact){
        LinearLayout header=new LinearLayout(this);header.setOrientation(LinearLayout.HORIZONTAL);header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(20),dp(compact?7:14),dp(20),dp(compact?8:13));
        LinearLayout head=new LinearLayout(this);head.setOrientation(LinearLayout.VERTICAL);head.setGravity(Gravity.CENTER_VERTICAL);head.setMinimumHeight(dp(compact?0:68));
        TextView h=designText(heading,compact?30:39,true,ink);strongWeight(h,800);h.setLetterSpacing(-.035f);if(android.os.Build.VERSION.SDK_INT>=28)h.setAccessibilityHeading(true);head.addView(h);
        if(!subtitle.isEmpty()){TextView sub=designText(subtitle,14,false,UtilityChrome.MUTED);sub.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);params.topMargin=dp(2);head.addView(sub,params);}
        LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(0,-2,1);if(!compact)hp.rightMargin=dp(4);header.addView(head,hp);
        if(!compact){ActionTile q=actionTile("Quick exit","Calculator",UtilityChrome.GLASS,60,15,22,this::quickExit);header.addView(q,new LinearLayout.LayoutParams(dp(108),-2));}
        return header;
    }
    private final class ActionTile extends LinearLayout {
        ActionTile(){super(MainActivity.this);setOrientation(VERTICAL);}
        @Override public CharSequence getAccessibilityClassName(){return "android.widget.Button";}
    }
    private void activate(ActionTile card,String label,String detail,Runnable action){
        card.setClickable(true);card.setFocusable(true);card.setContentDescription(label+", "+detail);
        card.setOnClickListener(v->{if(!modalShowing()){v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);action.run();}});
    }
    private ActionTile actionTile(String label,String detail,int kind,int height,int titleSize,float radius,Runnable action){
        ActionTile card=new ActionTile();card.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);card.setMinimumHeight(dp(height));
        card.setBackground(UtilityChrome.action(this,kind,radius));card.setPadding(dp(13),dp(8),dp(9),dp(8));
        int foreground=kind==UtilityChrome.EMERGENCY?Color.WHITE:UtilityChrome.INK;
        int secondary=kind==UtilityChrome.EMERGENCY?Color.WHITE:UtilityChrome.MUTED;
        TextView title=designText(label,titleSize,true,foreground), sub=designText(detail,12,false,secondary);sub.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        title.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);sub.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        card.addView(title,new LinearLayout.LayoutParams(-1,-2));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(2);card.addView(sub,lp);
        activate(card,label,detail,action);return card;
    }
    private ActionTile emergencyHero(){
        ActionTile card=new ActionTile();card.setOrientation(LinearLayout.HORIZONTAL);card.setGravity(Gravity.CENTER_VERTICAL);card.setMinimumHeight(dp(98));card.setBackground(UtilityChrome.action(this,UtilityChrome.EMERGENCY,25));card.setPadding(dp(20),dp(10),dp(15),dp(10));
        TextView number=designText("911",50,true,Color.WHITE);strongWeight(number,900);number.setLetterSpacing(-.036f);number.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams num=new LinearLayout.LayoutParams(-2,-2);num.rightMargin=dp(24);card.addView(number,num);
        LinearLayout words=new LinearLayout(this);words.setOrientation(LinearLayout.VERTICAL);
        TextView title=designText("Emergency",22,true,Color.WHITE);title.setLetterSpacing(-.014f);
        TextView detail=designText("Open phone dialer",15,false,Color.WHITE);detail.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        title.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);detail.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        words.addView(title,new LinearLayout.LayoutParams(-1,-2));LinearLayout.LayoutParams line=new LinearLayout.LayoutParams(-1,-2);line.topMargin=dp(2);words.addView(detail,line);card.addView(words,new LinearLayout.LayoutParams(0,-2,1));
        TextView arrow=designText("›",30,true,Color.WHITE);arrow.setGravity(Gravity.CENTER);arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);card.addView(arrow,new LinearLayout.LayoutParams(dp(18),-2));
        activate(card,"911","Open emergency dialer",this::emergency);return card;
    }
    private LinearLayout actionPair(ActionTile left,ActionTile right){
        LinearLayout line=new LinearLayout(this);line.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams l=new LinearLayout.LayoutParams(0,-2,1);l.rightMargin=dp(12);line.addView(left,l);
        line.addView(right,new LinearLayout.LayoutParams(0,-2,1));return line;
    }
    private void sectionLabel(String value,boolean first){
        TextView label=designText(value,24,true,UtilityChrome.INK);strongWeight(label,800);label.setLetterSpacing(-.029f);
        if(android.os.Build.VERSION.SDK_INT>=28)label.setAccessibilityHeading(true);
        label.setGravity(Gravity.CENTER_VERTICAL);label.setMinimumHeight(dp(30));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);if(!first)lp.topMargin=dp(19);lp.bottomMargin=dp(10);page.addView(label,lp);
        actionGroup=new LinearLayout(this);actionGroup.setOrientation(LinearLayout.VERTICAL);actionGroup.setBackground(UtilityChrome.group(this));actionGroup.setClipToOutline(true);page.addView(actionGroup,new LinearLayout.LayoutParams(-1,-2));
    }
    private void rowAction(String title,String detail,Runnable action){
        if(actionGroup.getChildCount()>0){View divider=new View(this);divider.setBackgroundColor(UtilityChrome.LINE);divider.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);LinearLayout.LayoutParams d=new LinearLayout.LayoutParams(-1,1);d.leftMargin=dp(19);d.rightMargin=dp(19);actionGroup.addView(divider,d);}
        ActionTile outer=new ActionTile();outer.setBackground(UtilityChrome.row(this));
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setMinimumHeight(dp(64));row.setPadding(dp(19),dp(7),dp(17),dp(7));
        LinearLayout labels=new LinearLayout(this);labels.setOrientation(LinearLayout.VERTICAL);labels.setGravity(Gravity.CENTER_VERTICAL);
        TextView name=designText(title,19,true,UtilityChrome.INK);name.setLetterSpacing(-.013f);
        TextView more=designText(detail,14,false,UtilityChrome.MUTED);
        name.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);more.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        labels.addView(name,new LinearLayout.LayoutParams(-1,-2));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(2);labels.addView(more,lp);
        row.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
        TextView arrow=designText("›",26,false,UtilityChrome.CHEVRON);arrow.setGravity(Gravity.CENTER);arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(dp(18),-2);ap.leftMargin=dp(8);row.addView(arrow,ap);
        outer.addView(row,new LinearLayout.LayoutParams(-1,-2));
        activate(outer,title,detail,action);actionGroup.addView(outer,new LinearLayout.LayoutParams(-1,-2));
    }
    private void footerNote(String value){TextView t=designText(value,13,false,UtilityChrome.MUTED);t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(14);page.addView(t,lp);}
    private void supportTile(String title,String detail,String route){rowAction(title,detail,()->show(route));}
    /** A label-only action with a large native touch target and the existing material palette. */
    private ActionTile homeTile(String label,String detail,int kind,int height,int titleSize,Runnable action){
        ActionTile tile=new ActionTile();tile.setGravity(Gravity.CENTER);tile.setMinimumHeight(dp(height));
        tile.setBackground(UtilityChrome.action(this,kind,23));tile.setPadding(dp(9),dp(6),dp(9),dp(6));
        TextView name=designText(label,titleSize,true,kind==UtilityChrome.EMERGENCY?Color.WHITE:UtilityChrome.INK);
        name.setGravity(Gravity.CENTER);name.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        tile.addView(name,new LinearLayout.LayoutParams(-1,-2));activate(tile,label,detail,action);return tile;
    }
    private LinearLayout homeHeader(boolean compact){
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(20),dp(8),dp(20),dp(9));
        TextView title=designText("SafeBridge",compact?27:30,true,ink);
        strongWeight(title,800);title.setLetterSpacing(-.035f);if(android.os.Build.VERSION.SDK_INT>=28)title.setAccessibilityHeading(true);
        header.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        if(!compact){
            ActionTile exit=homeTile("Quick exit","Calculator",UtilityChrome.GLASS,48,15,this::quickExit);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(108),-2);lp.leftMargin=dp(8);header.addView(exit,lp);
        }
        return header;
    }
    private ActionTile homeEmergency(){
        ActionTile tile=new ActionTile();tile.setOrientation(LinearLayout.HORIZONTAL);tile.setGravity(Gravity.CENTER_VERTICAL);
        tile.setMinimumHeight(dp(80));tile.setBackground(UtilityChrome.action(this,UtilityChrome.EMERGENCY,24));tile.setPadding(dp(20),dp(8),dp(16),dp(8));
        TextView number=designText("911",42,true,Color.WHITE);strongWeight(number,900);number.setLetterSpacing(-.036f);
        number.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams n=new LinearLayout.LayoutParams(-2,-2);n.rightMargin=dp(18);tile.addView(number,n);
        TextView open=designText("Open dialer",19,true,Color.WHITE);open.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        tile.addView(open,new LinearLayout.LayoutParams(0,-2,1));
        activate(tile,"911","Open phone dialer. You decide whether to call.",this::emergency);return tile;
    }
    private void homeRow(ActionTile left,ActionTile right,boolean first){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams l=new LinearLayout.LayoutParams(0,-1,1);l.rightMargin=dp(10);row.addView(left,l);
        row.addView(right,new LinearLayout.LayoutParams(0,-1,1));
        LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);if(!first)rp.topMargin=dp(10);page.addView(row,rp);
    }
    private void showHomeActions(boolean compact){
        final int height=compact?62:76;
        final int size=compact?16:17;
        homeRow(homeTile("Record video","Camera and microphone",UtilityChrome.GLASS,height,size,()->openRecorder(RecordingActivity.ACTION_VIDEO)),
            homeTile("Record audio","Microphone",UtilityChrome.GLASS,height,size,()->openRecorder(RecordingActivity.ACTION_AUDIO)),true);
        homeRow(homeTile("Take photo","Camera",UtilityChrome.GLASS,height,size,()->openRecorder(RecordingActivity.ACTION_PHOTO)),
            homeTile("Find me","Location tools and sharing",UtilityChrome.GLASS,height,size,this::showFindMeFromTop),false);
        homeRow(homeTile("Saved media","Review and share recordings",UtilityChrome.GLASS,height,size,()->openRecorder(null)),
            homeTile("Can’t speak","Open offline quiet help options",UtilityChrome.GLASS,height,size,()->show("quiet")),false);
    }
    private void showSupportActions(){
        sectionLabel("Get help",true);
        supportTile("Talk to an advocate","Official crisis services","help");
        supportTile("Can’t speak","Quiet help options","quiet");
        supportTile("Find local help","Find services near you","resources");
        sectionLabel("More support",false);
        supportTile("Can’t leave","Safety planning","staying");
        supportTile("For someone","Help a person you know","someone");
        supportTile("More resources","Learn and find support","more_resources");
        footerNote("911 opens your phone dialer. You decide whether to call. If you’re in immediate danger, use 911 if safe. Device activity may be monitored. Independent services; SafeBridge does not dispatch help.");
    }
    private String tabFor(String name){if(name.equals("home")||name.equals("findme")||name.equals("live")||name.equals("prepare"))return "Home";if(name.equals("safety")||name.equals("intro"))return "Privacy";return "Support";}
    private LinearLayout designDock(String name){
        LinearLayout dock=new LinearLayout(this);dock.setOrientation(LinearLayout.HORIZONTAL);dock.setGravity(Gravity.CENTER_VERTICAL);dock.setBackground(UtilityChrome.dock(this));dock.setPadding(dp(8),dp(8),dp(8),dp(8));
        String[] labels={"Home","Support","Privacy"},targets={"home","supportmenu","safety"};
        for(int i=0;i<labels.length;i++){final String target=targets[i];boolean selected=labels[i].equals(tabFor(name));
            Button b=new Button(this);b.setText(labels[i]);b.setAllCaps(false);b.setStateListAnimator(null);b.setElevation(0);b.setTextSize(15);b.setTextColor(selected?Color.WHITE:UtilityChrome.MUTED);b.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));b.setSelected(selected);b.setContentDescription(labels[i]+(selected?", selected":""));b.setMinimumHeight(dp(48));b.setMinHeight(dp(49));b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(5),dp(6),dp(5),dp(6));b.setBackground(selected?UtilityChrome.action(this,UtilityChrome.PRIMARY,22):UtilityChrome.quietTab(this));
            b.setOnClickListener(v->{if(!modalShowing())show(target);});
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);if(i<2)lp.rightMargin=dp(8);dock.addView(b,lp);
        }
        return dock;
    }
    private void render(String name,int scrollPosition){if(section.equals("prepare") && !name.equals("prepare")){cancelPreparation();}if(section.equals("findme") && !name.equals("findme") && locationRequest!=null){if(locationRequest.isRequesting())locationMessage="Location request canceled on leaving Find Me.";locationRequest.cancel();}section=name;
        if(inCalculator()){
            getWindow().setStatusBarColor(0xff13171e);getWindow().setNavigationBarColor(0xff13171e);
            getWindow().getDecorView().setSystemUiVisibility(0);
            document=null;sessionStrip=null;compactStop=null;compactStopLabels.clear();compactStopActions.clear();
            setContentView(new CalculatorPanel(this,calculator,this::openHelp).view());getWindow().getDecorView().requestApplyInsets();return;
        }
        getWindow().setStatusBarColor(UtilityChrome.SURFACE);getWindow().setNavigationBarColor(UtilityChrome.BOTTOM);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        page=new LinearLayout(this);page.setOrientation(LinearLayout.VERTICAL);actionGroup=null;
        document=new ContinuousScroll(this);
        android.content.res.Configuration size=getResources().getConfiguration();
        boolean compact=size.screenHeightDp<620 || size.screenWidthDp<340 || size.fontScale>=1.25f;
        page.setPadding(dp(20),0,dp(20),dp(12));document.setVerticalScrollBarEnabled(name.equals("home"));
        LinearLayout flow=new LinearLayout(this);flow.setOrientation(LinearLayout.VERTICAL);
        LinearLayout frame=new LinearLayout(this);frame.setOrientation(LinearLayout.VERTICAL);
        frame.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
        FrameLayout shell=UtilityChrome.stage(this,frame);setContentView(shell);frame.requestApplyInsets();
        boolean home=name.equals("home"),support=name.equals("supportmenu");
        LinearLayout top=home?homeHeader(compact):designHeader(support?"Support":tabFor(name).equals("Privacy")?"Privacy":"SafeBridge",support?"Trusted places to turn":"",compact);
        if(!compact)frame.addView(top);else flow.addView(top);
        compactStop=null;
        LinearLayout controls=new LinearLayout(this);controls.setOrientation(LinearLayout.VERTICAL);
        if(home){
            if(compact)controls.addView(actionPair(homeTile("911 · Dialer","Open phone dialer. You decide whether to call.",UtilityChrome.EMERGENCY,58,19,this::emergency),
                homeTile("Quick exit","Calculator",UtilityChrome.GLASS,58,16,this::quickExit)),new LinearLayout.LayoutParams(-1,-2));
            else controls.addView(homeEmergency(),new LinearLayout.LayoutParams(-1,-2));
        }else if(compact)controls.addView(actionPair(actionTile("911","Open phone dialer",UtilityChrome.EMERGENCY,60,25,18,this::emergency),actionTile("Quick exit","Calculator",UtilityChrome.GLASS,60,19,18,this::quickExit)),new LinearLayout.LayoutParams(-1,-2));
        else controls.addView(emergencyHero(),new LinearLayout.LayoutParams(-1,-2));
        controls.setPadding(dp(20),0,dp(20),dp(home?10:compact?12:21));frame.addView(controls);
        if(compact){
            compactStop=control("Stop active location session",this::stopFromCompactBar);compactStop.setContentDescription("Stop active location updates or sharing");compactStop.setVisibility(View.GONE);
            LinearLayout.LayoutParams sl=new LinearLayout.LayoutParams(-1,-2);sl.setMargins(dp(20),0,dp(20),dp(5));frame.addView(compactStop,sl);
        }
        sessionSignature=null;sessionStrip=new LinearLayout(this);sessionStrip.setOrientation(LinearLayout.VERTICAL);sessionStrip.setPadding(dp(20),0,dp(20),0);
        if(compact)flow.addView(sessionStrip);else frame.addView(sessionStrip);updateSessionStrip();
        flow.addView(page,new LinearLayout.LayoutParams(-1,-2));
        frame.addView(document,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout dock=designDock(name);LinearLayout.LayoutParams dockParams=new LinearLayout.LayoutParams(-1,-2);dockParams.setMargins(dp(16),dp(5),dp(16),dp(8));frame.addView(dock,dockParams);
        switch(name){
        case "home":
            showHomeActions(compact);break;
        case "urgent":
            title("Choose what fits right now");
            route("I cannot speak or I am hiding","quiet");route("I cannot leave right now","staying");route("I feel overwhelmed","distress");route("Find Me · location snapshot","findme");route("Reach a trained advocate","help");break;
        case "quiet":
            title("If speaking is not safe");
            note("Immediate danger in the U.S.? Call 911 if you safely can. If you can’t call, text 911 in your phone’s Messages app where available.");
            add("In the first text, give your location and briefly say what’s happening. Use plain text without attachments or a group chat. Follow the dispatcher’s instructions.");
            add("Text-to-911 is not available everywhere. If the text fails or no dispatcher replies, use another safe way to reach 911. Don’t assume help is coming or send a test text. This screen does not send messages or your location. Texts and notifications can leave traces.");
            title("Trafficking hotline · separate from 911");
            add("For trafficking support in the U.S., you can text 233733. This is not emergency dispatch. Texts, browsing and notifications can reveal use. Chat may be unavailable.");
            link("Text trafficking hotline · 233733","smsto:233733");
            link("Open hotline text/chat options · internet needed","https://humantraffickinghotline.org/en/get-help");
            route("Find Me · copy/share a snapshot","findme");button("Quick exit to calculator",this::quickExit,false);
            add("If you are hiding, you do not have to reveal where you are in this app. Consider whether another device or a safe person’s help is possible.");route("Options while unable to leave","staying");break;
        case "staying":
            title("You can seek support while staying");
            route("Text/chat or advocate options","help");route("Consider a safe contact or signal","plan");route("Find Me · location snapshot","findme");
            add("Leaving or confronting someone may increase danger. You do not need to leave, report, or decide everything now to ask for support. You know your situation best.");
            add("If safe, consider a trusted contact, a signal and the response you want. Think about communication, medication and important numbers only if doing so will not increase risk. No plan details are collected here.");break;
        case "distress":
            title("One small choice is enough");
            route("Reach a trained advocate","help");route("Connect with peers","peers");button("Quick exit to calculator",this::quickExit,false);
            add("You do not have to explain everything or decide now. If it feels comfortable, pause and notice something around you. Skip this if it makes you feel worse. A safe person or advocate may help you choose your next step.");
            add("This app is not crisis care or a monitored service. If someone is in immediate danger in the U.S., use 911 if safe.");break;
        case "supportmenu":
            showSupportActions();break;
        case "more_resources":
            title("More resources");
            route("I feel overwhelmed","distress");route("Warning signs & prevention","signs");route("Peer groups","peers");
            route("Safety tools","tools");route("Child exploitation reporting","child");route("Intimate-image tools","images");
            route("About, sources & close","about");break;
        case "resources":
            title("Find practical support");
            link("Search official trafficking referral directory","https://humantraffickinghotline.org/en/find-local-services");link("Find local domestic violence providers","https://www.thehotline.org/get-help/directory-of-local-providers/");link("Find your local 211","https://211.org/about-us/your-local-211");route("Ask an advocate for referrals","help");
            add("The hotline directory can be searched by city, state or service. Ask about shelter, medical care, legal support or other needs that fit your situation. Listings are a selection; they do not guarantee openings, eligibility or a safe placement.");
            add("Searching or contacting a provider can leave records. Safe Bridge does not send your location to this directory or arrange services.");break;
        case "findme":
            title("Find Me · snapshots");
            button("Nearby help map · lab",()->startActivity(new Intent(this,NearbyMapActivity.class)),false);
            choices("Snapshots","findme","Live links · lab","live");
            if(LocalLocationService.isActive())add("On-device-only updates are active. Stop is above this page. No recipient receives updates.");
            button("Get a location fix",()->locationPermission(1),true);snapshotButton("Share snapshot · choose recipient",false);snapshotButton("Copy snapshot",true);
            if(availableFix()==null)add("Get a fix to enable copy/share. Location access is optional; guidance works without it.");
            else add("Shares one location snapshot, not live tracking. Recipients may keep or forward it.");
            add(locationMessage);
            LocationFix fix=availableFix();if(fix!=null)note(fix.description(SystemClock.elapsedRealtimeNanos())).setTag("focus:fix-readout");
            button("Refresh location status",this::refreshLocation,false);button("Try last-known location · may be old",()->locationPermission(3),false);
            if(LocalLocationService.isActive()){add(LocalLocationService.fixDescription());note("On-device updates active. No live recipient feed. Requested time remaining: "+Math.max(0,(LocalLocationService.endsAtElapsed()-SystemClock.elapsedRealtime())/60000)+" minutes. Fixes/cleanup can be delayed. Calculator and Close keep this session running.");button("Stop on-device updates",this::stopLocation,true);}
            else{add(LocalLocationService.lastProblem());button("Keep updated on device · 15 minutes",()->confirmLocalSession(15),false);button("Keep updated on device · 60 minutes",()->confirmLocalSession(60),false);}
            note(LiveConfig.configured()?"Snapshots and live recipient links are different. Sharing a snapshot never starts live tracking.":"No hosted live service is configured. Snapshot sharing still works independently; it never becomes live tracking. Recipients can read plain text without Safe Bridge.");
            add("Location can be approximate, old, inaccurate or unavailable indoors/offline. Accuracy is an estimate, not a guaranteed boundary. Permissions, battery, Android Stop or device conditions can end updates. A visible notification and system location indicators may reveal use, including in calculator mode.");break;
        case "live":
            title("Live recipient links · lab");
            add(LiveLocationService.statusText()).setTag("focus:live-status");
            if(LiveLocationService.isRunning())button("Stop sharing on this phone",this::stopLive,true);
            if(!LiveConfig.configured()){note("Live sharing is not set up in this test build. No location is sent to a server. Snapshots remain available.");}
            if(LiveLocationService.resumeAvailable())button("Resume earlier recipient link",this::confirmResume,true);
            if(!preparedReady)route("Prepare live sharing ahead of time","prepare");else route("Review private preparation","prepare");
            if(!LiveLocationService.isRunning() && !LiveLocationService.resumeAvailable()){liveStartButton("Share until I stop",()->prepareLiveStart(0));liveStartButton("Choose an end date & time",this::chooseLiveEnd);}
            liveLinkButton("Share recipient link",false);liveLinkButton("Copy recipient link",true);
            button("Retry pending remote revocation",this::retryRevocation,false);button("Refresh sharing status",this::refreshLocation,false);
            if(!liveMessage.isEmpty())add(liveMessage);add(LiveLocationService.lastProblem());
            note("Calculator and Close do not stop an active sharing session. Stop clears local collection first; if offline, remote revocation remains pending. Previously dispatched updates may arrive before server Stop is acknowledged. Old server points are removed after their data deadline; a recipient may retain a labeled last-known copy in tab memory. Copies already exported cannot be recalled.");
            add("Location estimates can be old or unavailable. A foreground notification and system location indicators remain discoverable. Android Stop, permissions, battery, network or device conditions may interrupt the session. This is not emergency monitoring or guaranteed tracking. The recipient needs only a supported browser, but actual public availability requires deployment and independent testing.");break;
        case "prepare":
            title("Prepare live sharing ahead");
            add(preparationLoading?"Reading private preparation status…":preparationMessage);
            if(!LiveConfig.configured())note("No live service is configured in this test build. Preparation cannot make a public link available. Snapshots and guidance remain separate.");
            Button importSetup=control("Import private setup file",this::importPreparedFile);importSetup.setEnabled(LiveConfig.configured()&&!preparationLoading);page.addView(importSetup);
            if(preparedReady){Button reset=control("End earlier link for this setup",this::resetPreparedLink),forget=control("Forget setup from this phone",this::forgetPrepared);reset.setEnabled(!preparationLoading);forget.setEnabled(!preparationLoading);page.addView(reset);page.addView(forget);}
            Button refreshSetup=control("Refresh preparation status",this::refreshPreparedStatus);refreshSetup.setEnabled(!preparationLoading);page.addView(refreshSetup);
            route("Return to live-link choices","live");route("Use a location snapshot instead","findme");
            add("A chosen operator must privately prepare access before it can be used here. Preparation reserves one ongoing session slot; a paused link does not silently expire. No account, name or recipient list is requested by Safe Bridge. Setup-file distribution and the operator’s privacy practices still matter.");
            add("Someone without prepared access cannot start an instant public live link in this design. There is no hidden code, emergency override, hotline operation or guaranteed tracking. Do not delay an immediate safety choice to prepare this feature.");break;
        case "help":
            title("Support at your pace");
            link("Call trafficking hotline · U.S.","tel:18883737888");
            link("Hotline chat, text & referrals","https://humantraffickinghotline.org/en/get-help");
            choices("Quiet options","quiet","Overwhelmed","distress");route("Connect with peers","peers");
            add("National Human Trafficking Hotline: 1-888-373-7888, advertised 24/7. Text 233733; see the official site for options. Chat may be unavailable; response time is not guaranteed.");
            detail("Privacy before contacting",HOTLINE_POLICY);
            add("You deserve support even if you are unsure what to call your experience. A trained advocate can discuss options; you do not have to decide everything now.");
            link("Official confidentiality policy","https://humantraffickinghotline.org/en/confidentiality-policy");
            link("Text trafficking hotline · 233733","smsto:233733");
            title("Domestic violence · trained advocates");
            add("National Domestic Violence Hotline: 1-800-799-7233. Text START to 88788. Official chat and confidential support are available 24/7; use a safe device if possible. Not emergency dispatch.");
            link("Open domestic violence hotline dialer","tel:18007997233");
            link("Text domestic violence hotline · 88788","smsto:88788");
            link("Chat with an advocate","https://www.thehotline.org/get-help/");
            link("Find local domestic violence providers","https://www.thehotline.org/get-help/directory-of-local-providers/");
            title("Local services · 211");
            add("Call 211 in the U.S. for local referrals including housing, shelter, food and assistance. Availability and services vary. SafeBridge does not receive messages or access a private shelter database.");
            link("Open 211 dialer","tel:211");
            link("Find your local 211","https://211.org/about-us/your-local-211");
            break;
        case "signs":
            title("Recognize pressure & control");
            route("Work, relationships & recruitment","control");route("Online pressure & warning signs","online");route("Support someone safely","someone");
            note("Warning signs are not proof or a diagnosis. Exploitation can involve a partner, family member, employer or stranger. Responsibility belongs to the person causing harm.");
            link("Official trafficking warning signs","https://humantraffickinghotline.org/en/human-trafficking/recognizing-signs");break;
        case "control":
            title("Notice control, not stereotypes");
            choices("Get support","help","Safety plan","plan");
            add("Threats, violence, withheld pay, controlled identity documents, isolation or constant monitoring can be warning signs. Someone may feel unable to leave work or sexual activity because of threats, debt or dependence.");
            add("Recruitment may begin with trust, romance, a job or help with housing. Pressure to decide immediately, unclear pay or duties, and changing conditions deserve attention.");
            add("You do not need proof to ask for support. For a job offer, if safe, ask about duties, pay, location and conditions and review the offer with someone you trust.");
            link("Read official warning signs","https://humantraffickinghotline.org/en/human-trafficking/recognizing-signs");break;
        case "online":
            title("Online pressure is a warning");
            choices("Image tools","images","Child report","child");
            add("Someone may build trust in a game, social feed or messaging app, then push sexual conversations, images or an in-person meeting. Gifts, secrecy, threats or blackmail can be used to gain control, even by someone familiar.");
            add("If someone threatens to share an image, it is not your fault. You can ask a safe adult or advocate for help. You do not need to investigate or confront the person.");
            link("NCMEC online-enticement guidance","https://www.missingkids.org/netsmartz/topics/online-enticement");break;
        case "someone":
            title("Listen. Offer choices.");
            choices("Find support","help","Child reporting","child");
            add("Listen calmly, believe their experience and avoid blame. Ask what feels safe and what support they want. Avoid pressuring someone to leave, confront a person or share details they do not want to share.");
            add("If a child shares exploitation, let them know it is not their fault. A safe adult or trained advocate can help. Do not investigate, lure a suspect or search for abuse material.");
            link("NCMEC guidance for safe conversations","https://www.missingkids.org/netsmartz/topics/online-enticement");break;
        case "tools":
            button("Record audio",()->openRecorder(RecordingActivity.ACTION_AUDIO),true);button("Record video",()->openRecorder(RecordingActivity.ACTION_VIDEO),true);button("Take a photo",()->openRecorder(RecordingActivity.ACTION_PHOTO),true);
            title("Useful choices, at your pace");
            route("Find Me · location snapshot","findme");route("Think through a safety plan","plan");route("Find local services","resources");route("Device safety & traces","safety");route("Online pressure & prevention","online");route("Intimate-image tools","images");route("Disguise & exit controls","intro");break;
        case "plan":
            title("A plan that fits your situation");
            choices("Get support","help","Device safety","safety");
            add("You know your situation best. Leaving or confronting someone may increase danger. You can consider options with an advocate without committing to a decision.");
            add("Who feels safe to contact? If useful and safe, agree on a signal and what response you want. Consider whether someone else could see your messages or overhear a call.");
            add("If safe, think about access to medication, identification, important numbers and communication. Choose only steps that fit your circumstances. This app asks for and saves no planning details.");
            link("Official safety-planning guidance","https://humantraffickinghotline.org/en/safety-planning-information");break;
        case "peers":
            title("Connect with people who understand");
            route("RAINN Youth HelpRoom · 14–24","rainn");route("After Silence forum · 18+","forum");route("1in6 groups · male-identifying 18+","oneinsix");route("Team HOPE · phone peer support","hope");
            note(PEER_POLICY);link("NNEDV safer online-group guidance","https://www.techsafety.org/online-groups");break;
        case "rainn":
            title("RAINN Youth HelpRoom");add("The provider describes moderated text groups for survivors aged 14–24, with separate rooms for 14–17 and 18–24. Current session availability and schedule are unverified; check with RAINN. This is not emergency response.");
            link("View HelpRoom rules & schedule","https://rainn.org/help-and-healing/hotline/youth-helproom/");
            note("Moderators are mandatory reporters. Sharing identifying details may require a report to authorities. No online safety or confidentiality guarantee is possible.");route("Other peer options","peers");break;
        case "forum":
            title("After Silence forum");add("For survivors of sexual violence aged 18+. Moderated peer forums; public sections are visible without membership.");
            link("View current registration guidance","https://www.aftersilence.org/forum/index.php?/topic/151788-attention-new-survivors-registering-at-after-silence/");
            note("Joining requires birth date, a valid non-disposable email, email validation and moderator approval. Approval is not immediate. Communications are not private; this is not professional or emergency help.");
            link("Read forum terms","https://www.aftersilence.org/forum/index.php?/topic/2390-terms-of-service/");break;
        case "oneinsix":
            title("1in6 online groups");add("For male-identifying survivors aged 18+ with unwanted sexual experiences. Free, facilitated text groups run on a schedule with limited places; sessions can be canceled.");
            link("View 1in6 groups & schedule","https://1in6.org/support-group-chat");
            note("Not crisis response or therapy. Eligibility cannot be fully verified, and participants may copy conversations. Chats are not fully anonymous or confidential. Third-party JotCast privacy terms apply.");
            link("Read group terms (PDF)","https://1in6.org/1in6/documents/OSGs-terms-of-service.pdf");break;
        case "hope":
            title("NCMEC Team HOPE");add("Free phone peer support with trained volunteers for families of missing or exploited children and eligible adult survivors of childhood exploitation. This is matched support, not an online forum.");
            link("Read Team HOPE eligibility & contact","https://www.missingkids.org/gethelpnow/support/teamhope");
            note("Check eligibility with the service. No response time or availability is promised here. Calls can leave records. NCMEC privacy practices apply.");
            link("Read NCMEC privacy policy","https://www.missingkids.org/footer/privacypolicy");break;
        case "child":
            title("Child exploitation reporting");
            link("Open official CyberTipline","https://report.cybertip.org/");
            detail("Before submitting a report",CYBERTIP_POLICY);
            route("Image support for under-18 images","images");
            add("Anyone can report suspected child sexual exploitation, including experiences from childhood if you are now an adult. You do not need to investigate or prove a crime. Describe what you know and separate observations from guesses.");
            note("Do not download or forward sexual images of children, search for abuse material or confront a suspected exploiter. Safe Bridge collects no reports, identifying details or images.");
            link("Read CyberTipline FAQ","https://report.cybertip.org/faqs");break;
        case "images":
            title("Image threats are not your fault");
            route("Taken before age 18 · Take It Down","takeitdown");route("Adult images · StopNCII","stopncii");route("Report child exploitation","child");
            add("A safe adult or advocate can help you consider options. Safe Bridge never accepts images. These independent tools cannot guarantee removal everywhere.");break;
        case "takeitdown":
            title("NCMEC Take It Down");add("For qualifying intimate images of you taken before age 18, even if you are an adult now. Available beyond the U.S. Read eligibility before using it.");
            link("Read Take It Down eligibility & FAQ","https://takeitdown.ncmec.org/faq/");link("Open Take It Down","https://takeitdown.ncmec.org/");
            note("Do not download or ask someone to forward an image to submit it. Use the device where the image was originally taken. If you no longer have that device, NCMEC directs you to CyberTipline for assistance.");
            add("Images stay on your device during hashing. Hashes are shared with participating services for matching on public or unencrypted areas. It does not cover all websites or encrypted messaging; removal is not guaranteed.");break;
        case "stopncii":
            title("StopNCII adult-image tool");add("For adult intimate images of yourself that you already have, review StopNCII eligibility. The tool is available worldwide; the official service decides eligibility.");
            link("Read StopNCII eligibility & FAQ","https://stopncii.org/faq/");link("Open StopNCII information","https://stopncii.org/");
            add("The image remains on your device while a hash is created. Participating platforms use hashes under their policies; this does not remove content from the whole internet or encrypted messages. Privacy terms apply, including technical records.");break;
        case "safety":
            title("Your device may leave traces");
            button("Screenshot protection: "+(ScreenPrivacy.enabled(this)?"ON":"OFF"),this::toggleScreenshotProtection,true);
            note("Blocks ordinary Android screenshots and supported screen recording while on. Other apps, external cameras and compromised or monitored devices are not controlled.");
            button("Quick exit to calculator",this::quickExit,true);
            if(isCloaked())button("Use normal SafeBridge launcher",()->new PagedDialog.Builder(this).setTitle("Use normal launcher?").setMessage("This restores SafeBridge’s ordinary launcher name and icon. Only change it when safe.").setNegativeButton("Cancel",null).setPositiveButton("Use normal launcher",(d,w)->cloak(false)).show(),false);
            route("Calculator mode & exit limits","intro");
            add("Someone with access to this device, accounts or network may see installed apps, links, calls or browsing. Safe Bridge cannot detect monitoring or make a compromised device safe.");
            note("Changing passwords, tracking settings or account access may alert an abusive person and increase danger. Consider planning changes with an advocate. If possible, seek help on a device and account they cannot access.");
            detail("What Safe Bridge stores", "Offline guidance has no accounts or analytics. Snapshots/latest fixes stay in memory unless you copy or share them. If live sharing is configured and explicitly started, coordinates go to its server and minimal management credentials and optional preparation keys are encrypted in private, backup-excluded storage for Stop and explicit resume/recovery. No chat or local message history, account, analytics, or planning answers are stored by the app. Intentional saved recordings and their metadata stay until you choose to remove them or uninstall (external copies are separate). No SafeBridge push notifications; calls, texts and website replies can leave external notifications. Android requires visible controls and may display system indicators for active location services. The server operator can process coordinates. Browser, destination apps, OS records and device monitoring are outside this app’s control. This lab has no hosted service configured.");
            link("NNEDV technology safety planning","https://www.techsafety.org/resources-survivors/technology-safety-plan");
            link("NNEDV safer app guidance","https://www.techsafety.org/choosingapps");break;
        case "intro":
            title("Disguise has limits");
            add("Quick exit opens a working calculator and selects calculator launcher mode. Long-press equals to open the help view. Normal taps still calculate. The calculator remains the selected launch view until you explicitly choose the normal launcher in Privacy. Back in the calculator closes the app. Try this only when safe.");
            note("Calculator and Close do not stop active location updating or sharing; use the visible Stop control or notification Stop action. A required active-session notification and system indicators may remain visible; notification lock-screen visibility is restricted where Android permits; device settings and system indicators still apply. This is a visual disguise, not protection from discovery. Settings, app info, download/account records, monitoring and launcher caches can reveal Safe Bridge. Try controls only when safe.");
            add("Close removes this task from Recents. It does not erase traces, uninstall the app or clear browser/call records. Installation, store, browser, text, call and monitoring records may remain. Calculations and private help navigation are not retained. Intentionally saved recordings remain on device.");break;
        default:
            title("Independent resource guide");
            route("Disguise & exit controls","intro");route("Device privacy & traces","safety");
            detail("Close this app", "Close removes the task from Recents but does not erase activity, browser/call records or installation records.");button("Close Safe Bridge",()->finishAndRemoveTask(),false);
            add("Safe Bridge 0.11.12 action-first test • U.S.-focused. No one receives messages here. Support providers are independent links: no partnerships, provider integrations, hotline operation, case tracking or report submission. Optional Find Me provides snapshots. This lab adds a gated live client and backend/recipient source; no public live service is configured or deployed.");
            note("Not for public deployment yet. Survivor, child-safety, privacy and accessibility review are still needed. Emergency 911 is U.S.-only. Outside the U.S., seek appropriate local services; no verified international emergency directory is included.");
            add("Crisis handoff links and numbers checked December 11, 2026. Links, capacity and policies can change. Source details and limits are included in the accompanying source artifact.");
            link("Hotline safety planning source","https://humantraffickinghotline.org/en/safety-planning-information");link("NCMEC online-safety source","https://www.missingkids.org/netsmartz/topics/online-enticement");break;
        }
        document.setSource(flow);document.restoreScroll(scrollPosition);
    }
    @Override public void onBackPressed(){if(section.equals("calculator")){finishAndRemoveTask();return;}if(navigation.back(document.scrollPosition())){render(navigation.route(),navigation.scrollPosition());}else finishAndRemoveTask();}
}
