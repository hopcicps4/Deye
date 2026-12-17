package ua.deyelive;
import java.time.*;
public class ScheduleTest {
 public static void main(String[] args){
  StringBuilder s=new StringBuilder("<div id='gsv_t'><b>17.12.2026</b><a href='?next'>18.12.2026</a></div><div data-id='4' id='inf4'>");
  for(int i=0;i<48;i++)s.append("<div><span>").append(i<20?"з":i<32?"в":"мз").append("</span></div>");s.append("</div>");
  String d=ScheduleParser.parse(s.toString(),4,LocalDate.of(2026,12,17));if(d.length()!=48||d.charAt(20)!='0'||!ScheduleParser.next(d,"",19).contains("10:00")||!ScheduleParser.next(d,"",47).contains("24:00"))throw new AssertionError();
  try{ScheduleParser.parse(s.toString(),4,LocalDate.of(2026,12,18));throw new AssertionError("wrong date");}catch(IllegalArgumentException expected){}
  try{ScheduleParser.parse(s.toString().replaceFirst("<span>з</span>",""),4,LocalDate.of(2026,12,17));throw new AssertionError("incomplete");}catch(IllegalArgumentException expected){}
  System.out.println("PASS schedule parser, date validation, incomplete schedule, transition");
 }
}