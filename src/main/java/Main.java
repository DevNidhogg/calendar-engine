import java.nio.file.*;
import java.time.*;
import java.util.*;
import com.sun.net.httpserver.*;

public final class Main {
    static final Set<String> COLORS=Set.of("blue","green","red","purple","yellow","teal");
    static Common.Store store;
    static Map<String,Object> view(List<String> r){return Common.obj("id",r.get(0),"title",r.get(1),"start",r.get(2),"end",r.get(3),"allDay",Boolean.parseBoolean(r.get(4)),"color",r.get(5),"location",r.get(6),"description",r.get(7));}
    static List<String> event(Map<String,String> f,String id){String title=Common.value(f,"title",180,true),start=Common.value(f,"start",32,true),end=Common.value(f,"end",32,true),color=Common.value(f,"color",20,true);boolean all=Boolean.parseBoolean(f.getOrDefault("allDay","false"));if(!COLORS.contains(color))throw Common.bad("Invalid color");try{LocalDateTime a=LocalDateTime.parse(start),b=LocalDateTime.parse(end);if(a.getYear()<1900||b.getYear()>2200||!b.isAfter(a)||Duration.between(a,b).toDays()>366)throw Common.bad("Invalid event interval");if(all&&(!a.toLocalTime().equals(LocalTime.MIDNIGHT)||!b.toLocalTime().equals(LocalTime.MIDNIGHT)))throw Common.bad("All-day events require midnight boundaries");start=a.toString();end=b.toString();}catch(java.time.DateTimeException x){throw Common.bad("Invalid date/time");}return List.of(id,title,start,end,Boolean.toString(all),color,Common.value(f,"location",250,false),Common.value(f,"description",4000,false));}
    static synchronized void api(HttpExchange e)throws Exception{String path=e.getRequestURI().getPath(),method=e.getRequestMethod();if(!path.equals("/api/events"))throw new Common.Error(404,"Not found");if(method.equals("GET")){Common.send(e,200,store.all().stream().map(Main::view).toList());return;}var f=Common.form(e);var rows=new ArrayList<>(store.all());switch(method){case "POST"->{var r=event(f,UUID.randomUUID().toString());rows.add(r);store.replace(rows);Common.send(e,201,view(r));}case "PUT"->{String id=Common.value(f,"id",50,true);int idx=Common.index(rows,id);var r=event(f,id);rows.set(idx,r);store.replace(rows);Common.send(e,200,view(r));}case "DELETE"->{int idx=Common.index(rows,Common.value(f,"id",50,true));rows.remove(idx);store.replace(rows);Common.send(e,200,Common.obj("deleted",true));}default->throw new Common.Error(405,"Method not allowed");}}
    public static void main(String[] args)throws Exception{store=new Common.Store(Path.of(System.getProperty("app.data","data/events.tsv")),8);Common.serve(Integer.getInteger("app.port",8781),Main::api);}
}
