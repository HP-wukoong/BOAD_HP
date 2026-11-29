package vn.hp.bskey;
public class ReEditT {
  static int fail=0;
  static void eq(Object a,Object b){ if(!String.valueOf(a).equals(String.valueOf(b))){fail++;System.out.println("FAIL "+a+" != "+b);} }
  static String type(VnEngine e,String w,String keys){ for(char c:keys.toCharArray()){String n=e.apply(w,c); w=n!=null?n:w+c;} return w; }
  public static void main(String[] a){
    eq(VnEngine.reattachWord("xin chao Hue"),"Hue");
    eq(VnEngine.reattachWord("Hue"),"Hue");
    eq(VnEngine.reattachWord("abc "),null);
    eq(VnEngine.reattachWord("a@gmail"),null);
    eq(VnEngine.reattachWord("http://x.com/abc"),null);
    eq(VnEngine.reattachWord("Huế, "),null);
    eq(VnEngine.reattachWord("anhyeuemnhieu"),null);
    VnEngine e=new VnEngine(); e.method=VnEngine.TELEX; e.modernTone=true; e.checkSpelling=true;
    eq(type(e,"Hue","e"),"Huê"); eq(type(e,"Hue","es"),"Huế");
    eq(type(e,"duong","d"),"đuong"); eq(type(e,"đuong","w"),"đương"); eq(type(e,"đương","f"),"đường");
    eq(type(e,"Viet","ej"),"Việt"); eq(type(e,"tan","a"),"tân"); eq(type(e,"tan","w"),"tăn"); eq(type(e,"co","o"),"cô"); eq(type(e,"tu","w"),"tư");
    eq(type(e,"Huế","s"),"Huês");
    eq(type(e,"","zaayx"),"zẫy"); eq(type(e,"","was"),"wá"); eq(type(e,"","Zui"),"Zui"); eq(type(e,"","zuis"),"zúi"); eq(type(e,"","fanf"),"fàn");
    eq(type(e,"","tw"),"tư"); eq(type(e,"","truwowngf"),"trường"); eq(type(e,"","text"),"tẽt"); eq(type(e,"","windows"),"windows");
    System.out.println("fail="+fail);
  }
}
