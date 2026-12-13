package moe.susil.nizhal;

import java.io.*;
import java.util.*;

final class Places {
    private final List<String[]> rows=new ArrayList<>();
    Places(InputStream stream)throws IOException{
        try(BufferedReader in=new BufferedReader(new InputStreamReader(stream,"UTF-8"))){
            String line;
            while((line=in.readLine())!=null)rows.add(line.split("\t",-1));
        }
    }
    List<String[]> find(String query){
        String q=query.trim().toLowerCase(Locale.ROOT).replace(", ",",");
        List<String[]> exact=new ArrayList<>(),prefix=new ArrayList<>();
        for(String[] row:rows){
            String city=row[0].toLowerCase(Locale.ROOT);
            String label=city+","+row[1].toLowerCase(Locale.ROOT)+",india";
            String alias="|"+row[3].toLowerCase(Locale.ROOT)+"|";
            if(city.equals(q)||alias.contains("|"+q+"|"))exact.add(row);
            else if(prefix.size()<8&&(label.startsWith(q)||alias.contains("|"+q)))prefix.add(row);
        }
        exact.addAll(prefix);
        return exact.subList(0,Math.min(8,exact.size()));
    }
}
