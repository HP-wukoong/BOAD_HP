package vn.hp.bskey;
import java.util.*;
/** Do chinh xac go vuot tren nhieu tu pho bien (so dang khong dau: hinh dang vet). */
public class SwipeBench {
  public static void main(String[] a) throws Exception {
    SwipeT.lay(); Lexicon lex=Lexicon.fromDir(new java.io.File(a[0]), true);
    int n=a.length>1?Integer.parseInt(a[1]):250;
    List<Map.Entry<String,Integer>> vi=new ArrayList<Map.Entry<String,Integer>>(lex.vi.entrySet()), en=new ArrayList<Map.Entry<String,Integer>>(lex.en.entrySet());
    Comparator<Map.Entry<String,Integer>> cmp=new Comparator<Map.Entry<String,Integer>>(){public int compare(Map.Entry<String,Integer> x,Map.Entry<String,Integer> y){return y.getValue()-x.getValue();}};
    Collections.sort(vi,cmp); Collections.sort(en,cmp);
    int ok=0,tot=0,ok3=0; Random rnd=new Random(7);
    for(int pass=0;pass<2;pass++){ List<Map.Entry<String,Integer>> L=pass==0?vi:en; int c=0;
      for(Map.Entry<String,Integer> e: L){ String w=e.getKey(); String p=pass==0?Lexicon.strip(w):w; if(p.length()<3||!p.matches("[a-z]+")) continue; if(++c>n) break;
        List<String> r=SwipeDecoder.decode(SwipeT.path(p,rnd),SwipeT.C,100,pass==0,"",lex,null,3); tot++;
        if(!r.isEmpty()&&Lexicon.strip(r.get(0)).equals(p)) ok++;
        for(String x:r) if(Lexicon.strip(x).equals(p)){ok3++;break;} } }
    System.out.println("top1 "+ok+"/"+tot+" ("+(100*ok/tot)+"%)  top3 "+ok3+"/"+tot+" ("+(100*ok3/tot)+"%)");
  }
}
