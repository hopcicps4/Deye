package ua.deyelive;
import java.util.regex.*;
final class EventLabel {
 final String time,label;
 EventLabel(String t,String l){time=t;label=l;}
 String countdown(java.time.ZonedDateTime now){
  if(time.equals("—")||label.equals("Старый график"))return "";
  try{
   java.time.LocalTime clock=java.time.LocalTime.parse(time);
   java.time.LocalDate day=now.toLocalDate().plusDays(label.contains("завтра")?1:0);
   java.time.ZonedDateTime target=day.atTime(clock).atZone(now.getZone());
   long secs=java.time.Duration.between(now,target).getSeconds();
   if(secs<0)return "";
   long mins=(secs+59)/60;
   return mins>=60?"через "+(mins/60)+" ч "+(mins%60)+" мин":"через "+mins+" мин";
  }catch(java.time.DateTimeException ex){return "";}
 }
 static EventLabel from(String s){
  if(s==null||s.isEmpty())return new EventLabel("—","Нет графика");
  boolean stale=s.startsWith("Старый график:");
  Matcher m=Pattern.compile("^(Свет|Отключение|Возможно свет)( завтра)? в (\\d{2}:\\d{2})$").matcher(s.replaceFirst("^Старый график: ",""));
  if(m.matches()){String l=m.group(1).equals("Свет")?"Включение":m.group(1).equals("Отключение")?"Отключение":"Возможен свет";return new EventLabel(m.group(3),stale?"Старый график":l+(m.group(2)==null?"":" · завтра"));}
  if(s.contains("Без изменений"))return new EventLabel("—",stale?"Старый график":"Без изменений");
  return new EventLabel("—",s.contains("групп")?"Выберите группу":"Нет графика");
 }
}