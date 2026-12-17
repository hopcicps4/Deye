package ua.deyelive;
import java.util.regex.*;
final class EventLabel {
 final String time,label;
 EventLabel(String t,String l){time=t;label=l;}
 static EventLabel from(String s){
  if(s==null||s.isEmpty())return new EventLabel("—","Нет графика");
  boolean stale=s.startsWith("Старый график:");
  Matcher m=Pattern.compile("^(Свет|Отключение|Возможно свет)( завтра)? в (\\d{2}:\\d{2})$").matcher(s.replaceFirst("^Старый график: ",""));
  if(m.matches()){String l=m.group(1).equals("Свет")?"Включение":m.group(1).equals("Отключение")?"Отключение":"Возможен свет";return new EventLabel(m.group(3),stale?"Старый график":l+(m.group(2)==null?"":" · завтра"));}
  if(s.contains("Без изменений"))return new EventLabel("—",stale?"Старый график":"Без изменений");
  return new EventLabel("—",s.contains("групп")?"Выберите группу":"Нет графика");
 }
}