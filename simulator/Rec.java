import java.util.*;
public class Rec {
    public interface H { Object h(String o,String n,Object s,Object[] a); }
    public static H handler=(o,n,s,a)->null; public static final Map<String,Integer> zahl=new TreeMap<>();
    public static Object call(String o,String n,Object s,Object[] a,String r){ synchronized(zahl){ zahl.merge(o.substring(o.lastIndexOf('/')+1)+"."+n,1,Integer::sum); } Object x=handler.h(o,n,s,a); if(x!=null) return x;
        return switch(r){ case "I"->0; case "Z"->false; case "J"->0L; case "F"->0f; case "D"->0d; case "B"->(byte)0; case "S"->(short)0; case "C"->(char)0; default->null; }; }
}
