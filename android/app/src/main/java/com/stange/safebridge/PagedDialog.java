package com.stange.safebridge;

import android.app.*;
import android.content.*;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.view.*;
import android.widget.*;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;

/** Native continuous disclosures. Back, Cancel and Calculator never trigger the forward action. */
final class PagedDialog {
    private static final WeakHashMap<Activity,WeakReference<Dialog>> active=new WeakHashMap<>();
    static boolean isShowing(Activity activity){WeakReference<Dialog> ref=active.get(activity);Dialog dialog=ref==null?null:ref.get();return dialog!=null && dialog.isShowing();}
    static void dismissFor(Activity activity){WeakReference<Dialog> ref=active.remove(activity);Dialog dialog=ref==null?null:ref.get();if(dialog!=null)dialog.dismiss();}
    static final class Builder {
        private final Activity activity;private String title="",message="",positive,negative,neutral;
        private DialogInterface.OnClickListener yes,no,escape;
        private boolean handled=false;private Runnable canceled;
        Builder(Activity a){activity=a;}
        Builder setOnCancel(Runnable action){canceled=action;return this;}
        Builder setTitle(String s){title=s;return this;} Builder setMessage(String s){message=s;return this;}
        Builder setPositiveButton(String s,DialogInterface.OnClickListener l){positive=s;yes=l;return this;}
        Builder setNegativeButton(String s,DialogInterface.OnClickListener l){negative=s;no=l;return this;}
        Builder setNeutralButton(String s,DialogInterface.OnClickListener l){neutral=s;escape=l;return this;}
        private int dp(int v){return (int)(v*activity.getResources().getDisplayMetrics().density+.5f);}
        private android.graphics.drawable.Drawable pill(int color,int stroke){return UtilityChrome.surface(activity,UtilityChrome.LIGHT,12);}
        private Button action(Dialog d,String label,int which,DialogInterface.OnClickListener listener){Button b=new Button(activity);b.setText(label);b.setAllCaps(false);b.setStateListAnimator(null);b.setElevation(0);b.setSingleLine(false);b.setTextSize(15);b.setMinHeight(dp(48));b.setMinWidth(0);b.setMinimumWidth(0);b.setTextColor(UtilityChrome.INK);b.setBackground(UtilityChrome.action(activity,which==-1?UtilityChrome.SELECT:UtilityChrome.LIGHT,10));b.setPadding(dp(10),dp(8),dp(10),dp(8));b.setOnClickListener(v->{if(handled || !d.isShowing())return;handled=true;b.setEnabled(false);d.dismiss();if(listener!=null)listener.onClick(d,which);});return b;}
        Dialog show(){
            WeakReference<Dialog> ref=active.get(activity);Dialog existing=ref==null?null:ref.get();if(existing!=null && existing.isShowing())return existing;
            Dialog dialog=new Dialog(activity);if(activity.isFinishing() || activity.isDestroyed())return dialog;
            if(neutral==null&&activity instanceof MainActivity&&!((MainActivity)activity).inCalculator()){
                neutral="Quick exit";escape=(d,w)->((MainActivity)activity).quickExit();
            }else if(neutral==null&&activity instanceof RecordingActivity){neutral="Quick exit";escape=(d,w)->MainActivity.returnToCalculator(activity);}
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);LinearLayout root=new LinearLayout(activity);root.setOrientation(1);root.setPadding(dp(8),dp(8),dp(8),dp(8));root.setBackground(pill(0xffeef8fb,1));
            ScrollView scroll=new ScrollView(activity);
            scroll.setFillViewport(true);
            LinearLayout source=new LinearLayout(activity);
            source.setOrientation(LinearLayout.VERTICAL);
            source.setPadding(dp(4),dp(8),dp(4),dp(8));
            scroll.addView(source,new ScrollView.LayoutParams(-1,-2));
            TextView heading=new TextView(activity);
            heading.setText(title);heading.setTextSize(23);heading.setTextColor(UtilityChrome.INK);heading.setTypeface(null,1);heading.setPadding(0,0,0,dp(10));
            if(Build.VERSION.SDK_INT>=28)heading.setAccessibilityHeading(true);
            source.addView(heading,new LinearLayout.LayoutParams(-1,-2));
            TextView body=new TextView(activity);
            body.setText(message);body.setTextSize(17);body.setTextColor(UtilityChrome.INK);body.setLineSpacing(dp(3),1);
            source.addView(body,new LinearLayout.LayoutParams(-1,-2));

            LinearLayout safe=new LinearLayout(activity);
            boolean closeOnly=positive!=null&&yes==null&&negative==null&&neutral==null;
            if(negative!=null)safe.addView(action(dialog,negative,-2,no),new LinearLayout.LayoutParams(0,-2,1));
            if(neutral!=null)safe.addView(action(dialog,neutral,-3,escape),new LinearLayout.LayoutParams(0,-2,1));
            if(closeOnly)safe.addView(action(dialog,positive,-1,null),new LinearLayout.LayoutParams(0,-2,1));
            if(safe.getChildCount()>0)root.addView(safe,new LinearLayout.LayoutParams(-1,-2));
            root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
            // Keep confirmation after the words it confirms, not behind an artificial last-page gate.
            if(positive!=null&&!closeOnly){
                LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);params.topMargin=dp(12);
                source.addView(action(dialog,positive,-1,yes),params);
            }

            // Start at the warning, not at an auto-focused forward button at the end of a long scroll.
            root.setFocusableInTouchMode(true);
            dialog.setContentView(root);
            dialog.setCanceledOnTouchOutside(false);
            dialog.setOnCancelListener(d->{if(handled)return;handled=true;if(canceled!=null)canceled.run();});
            View owner=activity.getWindow().getDecorView();
            Runnable resize=()->{
                if(!dialog.isShowing())return;
                Rect bounds=new Rect();owner.getWindowVisibleDisplayFrame(bounds);
                if(bounds.width()<1||bounds.height()<1)return;
                int width=Math.max(1,Math.min(bounds.width()-dp(16),dp(560)));
                int height=Math.max(1,bounds.height()-dp(16));
                // On an unusually short or narrow viewport, put escape controls first inside
                // the same scroll surface so the header cannot starve the message of height.
                if(safe.getChildCount()>0){
                    int actionWidth=View.MeasureSpec.makeMeasureSpec(Math.max(1,width-dp(24)),View.MeasureSpec.EXACTLY);
                    safe.measure(actionWidth,View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
                    boolean compact=height-dp(16)-safe.getMeasuredHeight()<dp(72);
                    if(compact&&safe.getParent()==root){root.removeView(safe);source.addView(safe,0,new LinearLayout.LayoutParams(-1,-2));}
                    else if(!compact&&safe.getParent()==source){source.removeView(safe);root.addView(safe,0,new LinearLayout.LayoutParams(-1,-2));}
                }
                Window window=dialog.getWindow();
                if(window.getAttributes().width!=width||window.getAttributes().height!=height)window.setLayout(width,height);
            };
            View.OnLayoutChangeListener layout=(v,l,t,r,b,ol,ot,or,ob)->resize.run();owner.addOnLayoutChangeListener(layout);
            dialog.setOnDismissListener(d->{owner.removeOnLayoutChangeListener(layout);WeakReference<Dialog> current=active.get(activity);if(current!=null && current.get()==dialog)active.remove(activity);});
            ScreenPrivacy.show(activity,dialog);active.put(activity,new WeakReference<>(dialog));Window window=dialog.getWindow();window.setBackgroundDrawableResource(android.R.color.transparent);window.setTitle(title);resize.run();root.requestFocus();scroll.scrollTo(0,0);return dialog;
        }
    }
}
