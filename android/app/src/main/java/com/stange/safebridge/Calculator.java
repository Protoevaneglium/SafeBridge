package com.stange.safebridge;
import java.math.BigDecimal;
import java.math.MathContext;
/** Ordinary basic calculator. In-memory immediate execution; no history, eval, network or storage. */
public final class Calculator {
    private static final MathContext MC=MathContext.DECIMAL64;
    private String display="0", operator="", repeatOperator="", expression="";
    private BigDecimal left, repeated;
    private boolean fresh=true,resultShown=false;
    public String display(){return display;}
    public String expression(){return expression;}
    public void reset(){display="0";operator="";repeatOperator="";expression="";left=null;repeated=null;fresh=true;resultShown=false;}
    private void error(){reset();display="Error";}
    public void key(String k){
        if(k==null)return;
        if(k.equals("AC")){reset();return;}
        if(k.matches("[0-9.]")){
            if(display.equals("Error"))reset();
            if(fresh){
                display="0";fresh=false;
                if(resultShown){expression="";repeatOperator="";repeated=null;resultShown=false;}
            }
            if(k.equals(".")){if(!display.contains("."))display+=".";}
            else if(display.equals("0"))display=k;
            else if(display.equals("-0"))display="-"+k;
            else if(display.length()<18)display+=k;
            return;
        }
        if(display.equals("Error")){reset();return;}
        try{
            if(k.equals("⌫")){
                if(!fresh)display=display.length()>1?display.substring(0,display.length()-1):"0";
                if(display.equals("-"))display="0";return;
            }
            if(k.equals("±")){
                if(fresh&&!operator.isEmpty()){display="-0";fresh=false;}
                else if(!display.equals("0")){display=display.startsWith("-")?display.substring(1):"-"+display;fresh=false;}
                return;
            }
            if(k.equals("%")){
                BigDecimal value=new BigDecimal(display).divide(BigDecimal.valueOf(100),MC);
                if(left!=null&&(operator.equals("+")||operator.equals("−")))value=left.multiply(value,MC);
                display=format(value);fresh=false;resultShown=false;return;
            }
            if(!k.equals("=")&&!k.equals("+")&&!k.equals("−")&&!k.equals("×")&&!k.equals("÷"))return;
            BigDecimal right=new BigDecimal(display);
            if(k.equals("=")){
                if(left!=null&&!operator.isEmpty()){
                    expression=format(left)+" "+operator+" "+format(right)+" =";
                    repeated=right;repeatOperator=operator;display=format(apply(left,operator,right));
                    left=null;operator="";fresh=true;resultShown=true;
                }else if(resultShown&&repeated!=null&&!repeatOperator.isEmpty()){
                    expression=format(right)+" "+repeatOperator+" "+format(repeated)+" =";
                    display=format(apply(right,repeatOperator,repeated));fresh=true;
                }else {expression="";fresh=true;resultShown=true;}
                return;
            }
            if(left!=null&&!operator.isEmpty()&&!fresh){right=apply(left,operator,right);display=format(right);}
            left=new BigDecimal(display);operator=k;expression=format(left)+" "+operator;fresh=true;resultShown=false;
            repeated=null;repeatOperator="";
        }catch(ArithmeticException|NumberFormatException e){error();}
    }
    private static BigDecimal apply(BigDecimal a,String op,BigDecimal b){
        switch(op){case "+":return a.add(b,MC);case "−":return a.subtract(b,MC);case "×":return a.multiply(b,MC);case "÷":return a.divide(b,MC);default:throw new ArithmeticException("Unknown operation");}
    }
    private String format(BigDecimal n){
        BigDecimal v=n.round(MC).stripTrailingZeros();
        if((long)v.precision()+Math.abs((long)v.scale())>24)return v.toEngineeringString();
        return v.toPlainString();
    }
}
