package ua.deyelive;
public class EventLabelTest {
public static void main(String[] a){
 if(!EventLabel.from("Свет в 23:00").label.equals("Включение"))throw new AssertionError();
 if(!EventLabel.from("Отключение завтра в 04:00").label.equals("Отключение · завтра"))throw new AssertionError();
 if(!EventLabel.from("Старый график: Свет в 23:00").label.equals("Старый график"))throw new AssertionError();
 if(!EventLabel.from("Без изменений до 24:00").time.equals("—"))throw new AssertionError();
 System.out.println("PASS event labels");
}}