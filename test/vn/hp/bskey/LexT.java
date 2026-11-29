package vn.hp.bskey;
import java.io.File;
public class LexT {
  public static void main(String[] a) throws Exception {
    long t=System.currentTimeMillis();
    Lexicon l = Lexicon.fromDir(new File(a[0]), true);
    System.out.println("load ms "+(System.currentTimeMillis()-t));
    String[][] q={{"","viet"},{"","vie"},{"học","si"},{"","khong"},{"","ng"},{"","đươ"},{"việt","n"},{"","hoa"},{"","tôi"}};
    for(String[] x:q){ t=System.nanoTime(); System.out.println(x[1]+" -> "+l.suggest(x[0],x[1],true,null,3)+" "+(System.nanoTime()-t)/1000+"us"); }
    for(String w:new String[]{"khong","ma","dc","nguoi","tieng","viet","nhunwg","hco","toi","banj"}) System.out.println("AC vi "+w+" -> "+l.autocorrect("",w,true,true,null));
    for(String w:new String[]{"teh","recieve","hello","wrold","thsi"}) System.out.println("AC en "+w+" -> "+l.autocorrect("",w,false,true,null)+"  sug "+l.suggest("",w,false,null,3));
    System.out.println("next việt "+l.predict("việt",true,null,3)+" | học "+l.predict("học",true,null,3)+" | xin "+l.predict("xin",true,null,3));
  }
}
