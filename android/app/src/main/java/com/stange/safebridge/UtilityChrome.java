package com.stange.safebridge;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.View;
import android.widget.FrameLayout;

/** Millennium — editable Figma V4; native tonal materials, no bitmap UI or blurred foreground text. */
final class UtilityChrome {
    static final int SURFACE=0xfff2f6fc,BOTTOM=0xffc8d7e7,PAPER=0xfffcfdff,PAPER_END=0xfff3f7fc,
        INK=0xff172b40,MUTED=0xff40566d,CHEVRON=0xff617c97,LINE=0xffdde5ee,
        TAB_ACTIVE=0xff244e79,TAB_END=0xff1e436a,SELECTED=0xffe0eaf5,RED=0xffb63242,RED_END=0xff922332;
    static final int LIGHT=0,SELECT=1,EMERGENCY=2,PRIMARY=3,GLASS=4;
    private UtilityChrome(){}
    static int dp(Context c,float x){return Math.round(x*c.getResources().getDisplayMetrics().density);}
    static FrameLayout stage(Context c,View content){
        FrameLayout shell=new FrameLayout(c);shell.setBackground(gradient(c,SURFACE,BOTTOM,0));
        shell.addView(content,new FrameLayout.LayoutParams(-1,-1));return shell;
    }
    private static GradientDrawable gradient(Context c,int top,int end,float radius){
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{top,end});
        d.setCornerRadius(dp(c,radius));return d;
    }
    private static Drawable shape(Context c,int f,float radius,int border,int width){
        GradientDrawable d=new GradientDrawable();d.setColor(f);d.setCornerRadius(dp(c,radius));
        if(width>0)d.setStroke(width,border);return d;
    }
    /** Optical edge shading is drawn behind sharp, accessible text. The underlying stage is a
     * smooth gradient, so its blur is analytically represented by the translucent tonal fill;
     * no whole-view RenderEffect, continuous capture, heavy shaders or raster screenshots. */
    private static final class MaterialSurface extends Drawable {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF box=new RectF();
        final float radius,edge;
        final int top,bottom,highlight,rim;
        LinearGradient fill,stroke;
        int alpha=255;
        ColorFilter filter;
        MaterialSurface(Context c,int top,int bottom,int highlight,int rim,float r){
            this.top=top;this.bottom=bottom;this.highlight=highlight;this.rim=rim;
            this.radius=dp(c,r);this.edge=Math.max(1,dp(c,1));
        }
        @Override protected void onBoundsChange(Rect b){
            super.onBoundsChange(b);
            box.set(b.left,b.top,b.right,b.bottom);
            if(b.width()>0&&b.height()>0){
                fill=new LinearGradient(b.left,b.top,b.left,b.bottom,top,bottom,Shader.TileMode.CLAMP);
                stroke=new LinearGradient(b.left,b.top,b.right,b.bottom,highlight,rim,Shader.TileMode.CLAMP);
            }else{fill=null;stroke=null;}
        }
        @Override public void draw(Canvas c){
            if(fill==null)return;
            paint.setColor(Color.WHITE);paint.setAlpha(alpha);paint.setColorFilter(filter);
            paint.setStyle(Paint.Style.FILL);paint.setShader(fill);c.drawRoundRect(box,radius,radius,paint);
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(edge);paint.setShader(stroke);
            box.inset(edge/2,edge/2);c.drawRoundRect(box,Math.max(0,radius-edge/2),Math.max(0,radius-edge/2),paint);box.inset(-edge/2,-edge/2);
            paint.setShader(null);
        }
        @Override public void getOutline(Outline outline){outline.setRoundRect(getBounds(),radius);}
        @Override public void setAlpha(int value){alpha=value;invalidateSelf();}
        @Override public void setColorFilter(ColorFilter value){filter=value;invalidateSelf();}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
    static Drawable group(Context c){return new MaterialSurface(c,PAPER,PAPER_END,Color.WHITE,0xf3ffffff,25);}
    static Drawable dock(Context c){return new MaterialSurface(c,0xf0ffffff,0xd1dbe7f3,Color.WHITE,0xadacc3da,30);}
    private static int color(int kind){return kind==EMERGENCY?RED_END:kind==PRIMARY?TAB_ACTIVE:kind==SELECT?SELECTED:PAPER;}
    static Drawable surface(Context c,int kind,float radius){
        if(kind==EMERGENCY)return gradient(c,RED,RED_END,radius);
        if(kind==GLASS)return new MaterialSurface(c,0xf2ffffff,0xcfe6edf6,Color.WHITE,0xccc6d5e4,radius);
        if(kind==PRIMARY)return new MaterialSurface(c,TAB_ACTIVE,TAB_END,0xbf6d93b4,0x4c234c72,radius);
        if(kind==SELECT)return shape(c,SELECTED,radius,LINE,1);
        return new MaterialSurface(c,PAPER,PAPER_END,Color.WHITE,LINE,radius);
    }
    static Drawable action(Context c,int kind,float radius){
        StateListDrawable s=new StateListDrawable();
        s.addState(new int[]{-android.R.attr.state_enabled},shape(c,0xffe4ebf3,radius,LINE,1));
        int pressed=kind==EMERGENCY?0xff812330:kind==PRIMARY?0xff173c64:0xffd7e4f1;
        s.addState(new int[]{android.R.attr.state_pressed},shape(c,pressed,radius,LINE,kind==LIGHT||kind==GLASS?1:0));
        s.addState(new int[]{android.R.attr.state_focused},shape(c,color(kind),radius,kind==EMERGENCY||kind==PRIMARY?Color.WHITE:TAB_ACTIVE,dp(c,2)));
        s.addState(new int[]{},surface(c,kind,radius));return s;
    }
    static Drawable row(Context c){
        StateListDrawable s=new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed},shape(c,0xffe4edf7,10,0,0));
        s.addState(new int[]{android.R.attr.state_focused},shape(c,0xffe6eff8,10,TAB_ACTIVE,dp(c,2)));
        s.addState(new int[]{},shape(c,Color.TRANSPARENT,10,0,0));return s;
    }
    static Drawable quietTab(Context c){
        StateListDrawable s=new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed},shape(c,0xffe1eaf4,22,0,0));
        s.addState(new int[]{android.R.attr.state_focused},shape(c,PAPER,22,TAB_ACTIVE,dp(c,2)));
        s.addState(new int[]{},shape(c,Color.TRANSPARENT,22,0,0));return s;
    }
}
