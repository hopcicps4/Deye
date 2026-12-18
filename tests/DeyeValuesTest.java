package ua.deyelive;
final class DeyeValuesTest{
    static void check(boolean b,String reason){if(!b)throw new AssertionError(reason);}
    public static void main(String[] args){
        long now=1760000000000L;
        check(DeyeValues.timestamp("1759999999",now)==1759999999000L,"seconds");
        check(DeyeValues.timestamp("1759999999000",now)==1759999999000L,"milliseconds");
        check(DeyeValues.timestamp("2025-01-01T00:00:00Z",now)==1735689600000L,"ISO");
        check(DeyeValues.timestamp("0",now)==0,"no fabricated timestamp");
        check(DeyeValues.timestamp("1999999999",now)==0,"future data");
        check(DeyeValues.number("0")==0,"zero vs missing");
        check(DeyeValues.number("null")==DeyeValues.MISSING,"missing");
        check(DeyeValues.voltage("Grid Voltage L1","V","229.8")==229.8,"explicit grid voltage");
        check(DeyeValues.voltage("GridVoltage","V","0")==0,"zero voltage");
        check(Double.isNaN(DeyeValues.voltage("Load Voltage","V","230")),"not load voltage");
        check(Double.isNaN(DeyeValues.voltage("Grid Voltage","W","230")),"unit required");
        check(Double.isNaN(DeyeValues.voltage("Grid Voltage","V","999")),"voltage range");
        System.out.println("Deye cloud field validation passed");
    }
}