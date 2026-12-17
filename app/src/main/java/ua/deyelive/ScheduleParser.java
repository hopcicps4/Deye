package ua.deyelive;
import java.util.regex.*;
import java.time.*;
final class ScheduleParser {
    static String div(String html,String id){
        Matcher m=Pattern.compile("(?is)<div\\b[^>]*\\bid\\s*=\\s*(['\"]?)"+Pattern.quote(id)+"\\1(?=\\s|>)[^>]*>").matcher(html);
        if(!m.find())throw new IllegalArgumentException("Группа или дата не найдена");
        int start=m.end(),depth=1;
        Matcher tags=Pattern.compile("(?is)</?div\\b[^>]*>").matcher(html);tags.region(start,html.length());
        while(tags.find()){if(tags.group().startsWith("</"))depth--;else depth++;if(depth==0)return html.substring(start,tags.start());}
        throw new IllegalArgumentException("Неполная страница графика");
    }
    static String parse(String html,int group,LocalDate expected){
        String heading=div(html,"gsv_t");
        heading=heading.replaceAll("(?is)<a\\b[^>]*>.*?</a>","");
        Matcher date=Pattern.compile("\\b(\\d{2})\\.(\\d{2})\\.(\\d{4})\\b").matcher(heading);
        if(!date.find())throw new IllegalArgumentException("Нет даты графика");
        LocalDate actual=LocalDate.of(Integer.parseInt(date.group(3)),Integer.parseInt(date.group(2)),Integer.parseInt(date.group(1)));
        if(!actual.equals(expected)||date.find())throw new IllegalArgumentException("Дата графика не совпадает");
        String row=div(html,"inf"+group);
        row=row.replaceAll("(?is)<!--.*?-->|<script\\b[^>]*>.*?</script>|<style\\b[^>]*>.*?</style>","");
        Matcher cells=Pattern.compile("(?iu)>\\s*(мз|з|в)\\s*<").matcher(">"+row+"<");
        StringBuilder data=new StringBuilder();
        while(cells.find()){String v=cells.group(1).toLowerCase(java.util.Locale.ROOT);data.append(v.equals("з")?'1':v.equals("в")?'0':'3');}
        if(data.length()!=48)throw new IllegalArgumentException("Ожидалось 48 получасовых интервалов, получено "+data.length());
        return data.toString();
    }
    static String next(String today,String tomorrow,int slot){
        char state=today.charAt(slot);
        for(int i=slot+1;i<48;i++)if(today.charAt(i)!=state)return label(today.charAt(i))+" в "+clock(i);
        if(tomorrow.length()==48)for(int i=0;i<48;i++)if(tomorrow.charAt(i)!=state)return label(tomorrow.charAt(i))+" завтра в "+clock(i);
        return "Без изменений до "+(tomorrow.length()==48?"завтра 24:00":"24:00");
    }
    static String label(char state){return state=='1'?"Свет":state=='0'?"Отключение":"Возможно свет";}
    static String clock(int slot){return String.format(java.util.Locale.ROOT,"%02d:%02d",slot/2,slot%2*30);}
}