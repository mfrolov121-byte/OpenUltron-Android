package ru.max.openultron;

import android.text.Html;
import android.util.Xml;
import org.xmlpull.v1.XmlPullParser;
import java.io.*;
import java.net.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

final class MarketNews {
 private static final String[] NAMES={"Банк Англии","Банк Японии","ЕЦБ","ФРС США"};
 private static final String[] URLS={
  "https://www.bankofengland.co.uk/rss/news",
  "https://www.boj.or.jp/en/rss/whatsnew.xml",
  "https://www.ecb.europa.eu/rss/press.html",
  "https://www.federalreserve.gov/feeds/press_monetary.xml"
 };
 static final class Report {
  final String text,facts;
  final boolean canAnalyze;
  Report(String text,String facts,boolean canAnalyze){this.text=text;this.facts=facts;this.canAnalyze=canAnalyze;}
 }
 private static final class Item {
  String title="",description="",link="",date="";
  Instant when;
 }
 static Report load(String pair,boolean compact){
  int[] ids=pair.equals("GBP/JPY")?new int[]{0,1}:pair.equals("EUR/USD")?new int[]{2,3}:new int[]{3,1};
  Instant now=Instant.now(),cutoff=now.minus(Duration.ofDays(14));
  StringBuilder display=new StringBuilder(pair+" · публикации центральных банков");
  StringBuilder facts=new StringBuilder();
  int n=0,sources=0;
  for(int id:ids){
   display.append("\n\n").append(NAMES[id]).append("\n").append(URLS[id]);
   List<Item> items;
   try{items=fetch(URLS[id]);}catch(Exception e){display.append("\nИсточник недоступен.");continue;}
   if(items.isEmpty()){display.append("\nЛента не вернула заголовки.");continue;}
   int found=0;
   for(Item item:items){
    if(item.when==null||item.when.isBefore(cutoff)||item.when.isAfter(now.plus(Duration.ofHours(24))))continue;
    int number=++n;
    display.append("\n").append(number).append(". ").append(item.when.atOffset(ZoneOffset.UTC).toLocalDate())
      .append(" · ").append(item.title);
    if(!item.link.isEmpty())display.append("\n").append(item.link);
    facts.append(number).append(". ").append(NAMES[id]).append(" | ").append(item.when)
      .append(" | ").append(item.title).append(" | ").append(item.description).append("\n");
    if(++found==(compact?3:6))break;
   }
   if(found==0)display.append("\nНет публикаций с подтверждённой датой за последние 14 дней.");
   else sources++;
  }
  display.append("\n\n").append(sources==2?"Контекст: сравни решения и риторику двух центробанков.":"Данных для сравнения двух центробанков не хватает.");
  display.append(" Сами новости не показывают реакцию рынка. Котировки, ожидания рынка и данные брокера не загружаются.");
  return new Report(display.toString(),facts.toString(),n>0);
 }
 private static List<Item> fetch(String endpoint)throws Exception{
  HttpURLConnection c=(HttpURLConnection)new URL(endpoint).openConnection();
  c.setInstanceFollowRedirects(false);c.setConnectTimeout(5000);c.setReadTimeout(5000);
  c.setRequestProperty("Accept","application/rss+xml, application/atom+xml, application/xml, text/xml");
  try{
   if(c.getResponseCode()!=200)throw new IOException("Unexpected feed response");
   try(InputStream in=c.getInputStream();ByteArrayOutputStream data=new ByteArrayOutputStream()){
    byte[] buffer=new byte[8192];int count;
    while((count=in.read(buffer))!=-1){if(data.size()+count>1_048_576)throw new IOException("Feed too large");data.write(buffer,0,count);}
    return parse(data.toByteArray());
   }
  }finally{c.disconnect();}
 }
 private static List<Item> parse(byte[] input)throws Exception{
  // Reject DTDs before handing an external feed to the parser.
  String xml=new String(input,java.nio.charset.StandardCharsets.UTF_8);
  if(xml.contains("<!DOCTYPE"))throw new IOException("DOCTYPE not allowed");
  if(xml.startsWith("\uFEFF"))xml=xml.substring(1);
  XmlPullParser p=Xml.newPullParser();
  p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES,true);
  p.setInput(new StringReader(xml));
  ArrayList<Item> items=new ArrayList<>();
  Item item=null;int entryDepth=0,fieldDepth=0;
  String field="";
  StringBuilder value=new StringBuilder();
  for(int event=p.nextToken();event!=XmlPullParser.END_DOCUMENT;event=p.nextToken()){
   if(event==XmlPullParser.DOCDECL)throw new IOException("DOCTYPE not allowed");
   if(event==XmlPullParser.START_TAG){
    String name=p.getName().toLowerCase(Locale.ROOT);
    if(item==null&&(name.equals("item")||name.equals("entry"))){
     item=new Item();entryDepth=p.getDepth();
    }else if(item!=null&&p.getDepth()==entryDepth+1){
     field=name;fieldDepth=p.getDepth();value.setLength(0);
     if(name.equals("link")){
      String href=p.getAttributeValue(null,"href"),rel=p.getAttributeValue(null,"rel");
      if(href!=null&&(rel==null||rel.equals("alternate")))item.link=url(href);
     }
    }
   }else if(item!=null&&fieldDepth>0&&(event==XmlPullParser.TEXT||event==XmlPullParser.CDSECT||event==XmlPullParser.ENTITY_REF)){
    String text=p.getText();if(text!=null&&value.length()<2500)value.append(text,0,Math.min(text.length(),2500-value.length()));
   }else if(event==XmlPullParser.END_TAG&&item!=null){
    if(p.getDepth()==fieldDepth){
     String s=clean(value.toString(),field.equals("title")?230:420);
     if(field.equals("title"))item.title=s;
     else if(field.equals("description")||field.equals("summary"))item.description=s;
     else if(field.equals("link")&&item.link.isEmpty())item.link=url(s);
     else if(field.equals("pubdate")||field.equals("date")||field.equals("published")||(field.equals("updated")&&item.date.isEmpty()))item.date=s;
     fieldDepth=0;
    }
    if(p.getDepth()==entryDepth){
     item.when=timestamp(item.date);
     if(!item.title.isEmpty())items.add(item);
     if(items.size()>=60)break;
     item=null;
    }
   }
  }
  items.sort(Comparator.comparing((Item entry)->entry.when,Comparator.nullsLast(Comparator.reverseOrder())));
  return items;
 }
 private static String clean(String s,int max){
  String t=Html.fromHtml(s,Html.FROM_HTML_MODE_LEGACY).toString().replaceAll("\\s+"," ").trim();
  return t.substring(0,Math.min(t.length(),max));
 }
 private static String url(String s){
  try{
   URI u=new URI(s.trim());String host=u.getHost();
   if("http".equals(u.getScheme())&&"www.boj.or.jp".equals(host))u=new URI("https"+s.trim().substring(4));
   if("https".equals(u.getScheme())&&u.getUserInfo()==null&&host!=null&&
    (host.equals("www.bankofengland.co.uk")||host.equals("www.boj.or.jp")||
     host.equals("www.ecb.europa.eu")||host.equals("www.federalreserve.gov")))return u.toString();
  }catch(URISyntaxException ignored){}
  return "";
 }
 private static Instant timestamp(String s){
  try{return OffsetDateTime.parse(s).toInstant();}catch(Exception ignored){}
  try{return ZonedDateTime.parse(s.endsWith(" Z")?s.substring(0,s.length()-1)+"GMT":s,DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();}catch(Exception ignored){}
  try{return LocalDate.parse(s).atStartOfDay().toInstant(ZoneOffset.UTC);}catch(Exception ignored){}
  return null;
 }
}
