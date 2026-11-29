package vn.hp.bskey;
import java.util.*;
public class SwipeT {
  static float[][] C = new float[26][];
  static void lay(){ String[] rows={"qwertyuiop","asdfghjkl","zxcvbnm"}; float kw=100;
    for(int r=0;r<3;r++) for(int i=0;i<rows[r].length();i++){ float x=kw*i+kw/2+(r==1?kw/2:r==2?kw*1.5f:0); C[rows[r].charAt(i)-'a']=new float[]{x, r*150+75}; } }
  static List<float[]> path(String w, Random rnd){ List<float[]> p=new ArrayList<float[]>(); float[] prev=null;
    for(char ch: w.toCharArray()){ float[] c=C[ch-'a']; float[] t={c[0]+(rnd.nextFloat()-.5f)*45, c[1]+(rnd.nextFloat()-.5f)*45};
      if(prev!=null) for(int k=1;k<=8;k++){ float u=k/8f; p.add(new float[]{prev[0]+(t[0]-prev[0])*u, prev[1]+(t[1]-prev[1])*u}); } else p.add(t); prev=t; }
    return p; }
  public static void main(String[] a) throws Exception {
    lay(); Lexicon lex=Lexicon.fromDir(new java.io.File(a[0]), true); Random rnd=new Random(1);
    String[][] tests={{"khong","không","1"},{"duoc","được","1"},{"nguoi","người","1"},{"viet","việt","1"},{"chao","chào","1"},{"hello","hello","0"},{"the","the","0"},{"keyboard","keyboard","0"},{"thanks","thanks","0"},{"nhung","những","1"},{"truong","trường","1"},{"minh","mình","1"}};
    int ok=0; long t0=System.currentTimeMillis();
    for(String[] t: tests){ List<String> r=SwipeDecoder.decode(path(t[0],rnd),C,100,t[2].equals("1"),"",lex,null,4); boolean g=!r.isEmpty()&&r.get(0).equals(t[1]); if(g)ok++; System.out.println(t[0]+" -> "+r+(g?"":"   <-- want "+t[1])); }
    System.out.println(ok+"/"+tests.length+" in "+(System.currentTimeMillis()-t0)+"ms");
  }
}
