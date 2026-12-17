package ua.deyelive;
public class EventLabelTest {
public static void main(String[] a){
 java.time.ZonedDateTime now=java.time.ZonedDateTime.parse("2026-12-17T23:01:00+02:00");
 if(!EventLabel.from("Свет в 23:30").label.equals("Включение"))throw new AssertionError();
 if(!EventLabel.from("Отключение завтра в 07:00").countdown(now).equals("через 7 ч 59 мин"))throw new AssertionError();
 if(!EventLabel.from("Свет в 23:30").countdown(now).equals("через 29 мин"))throw new AssertionError();
 if(!EventLabel.from("Старый график: Свет в 23:30").countdown(now).isEmpty())throw new AssertionError();
 if(!EventLabel.from("Свет в 22:00").countdown(now).isEmpty())throw new AssertionError();
 if(!EventLabel.from("Без изменений до 24:00").time.equals("—"))throw new AssertionError();
 System.out.println("PASS event labels and countdown");
}}