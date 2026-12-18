package ua.deyelive;
import java.time.*;
import java.util.Locale;

/** Parsing for the documented Deye API. Missing measurements are never zero. */
final class DeyeValues {
    static final int MISSING=Integer.MIN_VALUE;
    static int number(String value){
        try{double v=Double.parseDouble(value);return Double.isFinite(v)&&Math.abs(v)<=100000000?(int)Math.round(v):MISSING;}
        catch(Exception e){return MISSING;}
    }
    static long timestamp(String value,long now){
        try{
            long t;
            try{double n=Double.parseDouble(value);if(!Double.isFinite(n))return 0;t=(long)(n>=100000000000L?n:n*1000);}
            catch(NumberFormatException ex){t=OffsetDateTime.parse(value).toInstant().toEpochMilli();}
            return t>=1000000000000L&&t<=now+300000L?t:0;
        }catch(Exception e){return 0;}
    }
    static double voltage(String key,String unit,String value){
        if(!"V".equalsIgnoreCase(unit.trim()))return Double.NaN;
        String k=key.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]","");
        // Only explicit grid-side voltage, never inverter/load output voltage.
        if(!k.matches("grid(voltage(1|l1|r|phase1|phasel1)?|(l1|1|r|phase1|phasel1)voltage)"))return Double.NaN;
        try{double v=Double.parseDouble(value);return Double.isFinite(v)&&v>=0&&v<=350?v:Double.NaN;}
        catch(Exception e){return Double.NaN;}
    }
}