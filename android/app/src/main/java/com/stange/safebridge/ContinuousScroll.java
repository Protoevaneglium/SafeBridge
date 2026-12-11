package com.stange.safebridge;

import android.content.Context;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/** Native vertical scrolling. Every original control remains in one accessibility tree. */
final class ContinuousScroll extends ScrollView {
    private int pendingScroll=-1;
    ContinuousScroll(Context context) {
        super(context);
        setFillViewport(true);
        setVerticalScrollBarEnabled(true);
        setHorizontalScrollBarEnabled(false);
        setSaveEnabled(false); // Caller owns the non-sensitive route scroll position.
    }
    void setSource(LinearLayout content) {
        removeAllViews();
        content.setOrientation(LinearLayout.VERTICAL);
        addView(content,new LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT));
    }
    int scrollPosition(){return pendingScroll>=0?pendingScroll:getScrollY();}
    void restoreScroll(int position){
        pendingScroll=Math.max(0,position);
        requestLayout(); // Apply only after children are measured; ScrollView clamps to its range.
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        super.onLayout(changed,l,t,r,b);
        if(pendingScroll>=0&&getHeight()>0&&getChildCount()>0){
            int position=pendingScroll;pendingScroll=-1;
            scrollTo(0,position);
        }
    }
}
