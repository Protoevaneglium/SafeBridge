package com.stange.safebridge;
import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Real, accessible calculator UI; uses the user's existing opt-in return control. */
final class CalculatorPanel {
    private final Activity owner;
    private final Calculator calc;
    private final Runnable openHelp;
    private TextView value,expression;
    private static final int BG=0xff13171e, DIGIT=0xff2c323d, FUNCTION=0xff3c4552, OPERATOR=0xffdce9fa, ACCENT=0xff7eb4ff;
    CalculatorPanel(Activity owner,Calculator calc,Runnable openHelp){this.owner=owner;this.calc=calc;this.openHelp=openHelp;}
    private int dp(float n){return Math.round(n*owner.getResources().getDisplayMetrics().density);}
    private GradientDrawable rounded(int color,float radius){GradientDrawable shape=new GradientDrawable();shape.setColor(color);shape.setCornerRadius(dp(radius));return shape;}
    View view(){
        ScrollView sc=new ScrollView(owner);sc.setFillViewport(true);sc.setHorizontalScrollBarEnabled(false);sc.setBackgroundColor(BG);
        sc.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
        LinearLayout body=new LinearLayout(owner);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(16),dp(8),dp(16),dp(12));
        TextView heading=new TextView(owner);heading.setText("Calculator");heading.setTextSize(22);heading.setTypeface(null,Typeface.BOLD);heading.setTextColor(0xffe8edf7);heading.setPadding(dp(8),dp(5),dp(8),dp(10));
        body.addView(heading,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout display=new LinearLayout(owner);display.setOrientation(LinearLayout.VERTICAL);display.setGravity(Gravity.BOTTOM);display.setPadding(dp(14),dp(8),dp(14),dp(12));display.setBackground(rounded(0xff1d232c,20));
        expression=new TextView(owner);expression.setTextSize(18);expression.setTextColor(0xffb5c1cf);expression.setGravity(Gravity.END);expression.setMaxLines(2);expression.setMinHeight(dp(30));
        value=new TextView(owner);value.setTextColor(Color.WHITE);value.setTextSize(44);value.setGravity(Gravity.END);value.setMaxLines(1);value.setAutoSizeTextTypeUniformWithConfiguration(18,44,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        value.setContentDescription("Calculator result");
        display.addView(expression,new LinearLayout.LayoutParams(-1,-2));display.addView(value,new LinearLayout.LayoutParams(-1,dp(67)));
        LinearLayout.LayoutParams displayParams=new LinearLayout.LayoutParams(-1,-2);displayParams.bottomMargin=dp(12);body.addView(display,displayParams);
        String[][] rows={{"AC","±","%","÷"},{"7","8","9","×"},{"4","5","6","−"},{"1","2","3","+"},{"⌫","0",".","="}};
        for(String[] line:rows){
            LinearLayout row=new LinearLayout(owner);row.setGravity(Gravity.CENTER);
            for(String key:line){
                Button b=new Button(owner);b.setAllCaps(false);b.setText(key);b.setTextSize(26);b.setTypeface(null,Typeface.NORMAL);b.setPadding(0,0,0,0);b.setMinimumHeight(dp(56));b.setMinimumWidth(0);
                int fill=key.equals("=")?ACCENT:"÷×−+".contains(key)?OPERATOR:key.equals("AC")||key.equals("±")||key.equals("%")||key.equals("⌫")?FUNCTION:DIGIT;
                b.setTextColor(fill==ACCENT||fill==OPERATOR?0xff151d29:Color.WHITE);
                b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x407b93b4),rounded(fill,18),null));
                b.setContentDescription(label(key));
                b.setOnClickListener(v->{calc.key(key);refresh();});
                if(key.equals("="))b.setOnLongClickListener(v->{openHelp.run();return true;});
                LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-1,1);p.setMargins(dp(4),dp(4),dp(4),dp(4));row.addView(b,p);
            }
            body.addView(row,new LinearLayout.LayoutParams(-1,dp(owner.getResources().getConfiguration().screenHeightDp<500?57:70)));
        }
        sc.addView(body,new ScrollView.LayoutParams(-1,-2));refresh();return sc;
    }
    private String label(String k){switch(k){case "AC":return "All clear";case "±":return "Change sign";case "%":return "Percent";case "÷":return "Divide";case "×":return "Multiply";case "−":return "Subtract";case "+":return "Add";case "⌫":return "Delete digit";case ".":return "Decimal point";case "=":return "Equals";default:return k;}}
    private void refresh(){value.setText(calc.display());value.setContentDescription("Result "+calc.display());expression.setText(calc.expression());}
}
