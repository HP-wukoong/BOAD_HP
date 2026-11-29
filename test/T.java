import vn.hp.bskey.VnEngine;
public class T {
  static int fail=0;
  static void t(VnEngine e,String raw,String exp){ String g=e.convertWord(raw); if(!g.equals(exp)){fail++;System.out.println("FAIL "+raw+" -> "+g+" (want "+exp+")");} }
  public static void main(String[] a){
    VnEngine e=new VnEngine();
    String[][] c={{"vieetj","việt"},{"Vieetj","Việt"},{"duowcj","dược"},{"nguowif","người"},{"nguoiwf","người"},{"hoaf","hoà"},{"hoanf","hoàn"},{"hoafn","hoàn"},
      {"thuys","thuý"},{"quas","quá"},{"gias","giá"},{"gif","gì"},{"tieengs","tiếng"},{"tiengse","tiếng"},{"muaw","mưa"},{"quawn","quăn"},{"tuw","tư"},{"khoer","khoẻ"},
      {"aw","ă"},{"aww","aw"},{"ass","as"},{"dd","đ"},{"ddi","đi"},{"ddd","dd"},{"chuwa","chưa"},{"cuar","của"},{"nawm","năm"},{"truwowngf","trường"},
      {"hocj","học"},{"sinh","sinh"},{"class","class"},{"hello","hello"},{"window","window"},{"nhw","như"},{"w","w"},{"Tooi","Tôi"},{"yeeu","yêu"},{"khuyeenr","khuyển"},
      {"giaor","giảo"},{"ddoongf","đồng"},{"huowu","hươu"},{"mowis","mới"},{"uoonsg","uống"},{"oong","ông"},{"xooong","xoong"},{"thuow","thươ"},{"quowr","quở"},{"Uw","Ư"},{"uw","ư"},{"wwindow","wwindow"},{"text","tẽt"},{"DDaij","Đại"},{"z","z"},{"asz","a"},
      {"lowps","lớp"},{"Nguyeenx","Nguyễn"},{"quoocs","quốc"},{"gioongs","giống"},{"cuooij","cuội"},{"thiees","thiế"},{"kyx","kỹ"},{"ruouwj","rượu"}};
    for(String[] x:c) t(e,x[0],x[1]);
    e.modernTone=false; t(e,"hoaf","hòa"); t(e,"thuys","thúy"); t(e,"hoafn","hoàn");
    e.modernTone=true; e.method=VnEngine.VNI;
    t(e,"vie6t5","việt"); t(e,"duo7c5","dược"); t(e,"d9i","đi"); t(e,"a8","ă"); t(e,"ngu7o7i2","người"); t(e,"tie6ng1","tiếng"); t(e,"123","123");
    System.out.println("fail="+fail);
  }
}
