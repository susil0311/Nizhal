package moe.susil.nizhal;
import java.io.*;
class PlaceCheck {
    public static void main(String[] args)throws Exception {
        Places p=new Places(new FileInputStream("app/src/main/assets/india.tsv"));
        for(String q:new String[]{"ch","Chenn","chennai"," Chennai ","சென்னை","Madras","Chennai, Tamil Nadu"}){
            String[] row=p.find(q).get(0);
            System.out.println(q+" -> "+row[0]);
            assert row[0].equals("Chennai") && row[2].equals("13.08784,80.27847");
        }
        for(String q:new String[]{"Madurai","Salem","Coimbatore"})assert p.find(q).get(0)[0].equals(q);
    }
}
