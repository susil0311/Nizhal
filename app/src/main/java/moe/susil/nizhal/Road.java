package moe.susil.nizhal;

import android.location.*;
import org.json.*;
import java.net.*;
import java.io.*;
import java.util.*;

final class Road {
    static String city(String input){
        String key=input.toLowerCase(Locale.ROOT).replace(", india","").replace(", tamil nadu","").trim();
        switch(key){
            case "salem": case "சேலம்": return "salem";
            case "coimbatore": case "kovai": case "கோவை": case "கோயம்புத்தூர்": return "coimbatore";
            default: return "";
        }
    }
    static String asset(String a,String b){
        String x=city(a),y=city(b);
        return x.isEmpty()||y.isEmpty()||x.equals(y)?null:x+".json";
    }
    static final class PlaceError extends IOException {
        PlaceError(String place){super(place);}
    }
    static String locate(Geocoder geo,String input) throws IOException {
        if(city(input).equals("salem"))return "78.146,11.6643";
        if(city(input).equals("coimbatore"))return "76.9558,11.0168";
        String[] pair=input.split(",");
        if(pair.length==2) try {
            double y=Double.parseDouble(pair[0]),x=Double.parseDouble(pair[1]);
            if(Math.abs(y)<=90 && Math.abs(x)<=180) return x+","+y;
        } catch(NumberFormatException ignored){}
        List<Address> found;
        try { found=geo.getFromLocationName(input,1); }
        catch(IOException | RuntimeException e){throw new PlaceError(input);}
        if(found==null || found.isEmpty()) throw new PlaceError(input);
        Address a=found.get(0);
        return a.getLongitude()+","+a.getLatitude();
    }

    static String fetch(Geocoder geo,String from,String to) throws Exception {
        URL url=new URL("https://router.project-osrm.org/route/v1/driving/"+
            locate(geo,from)+";"+locate(geo,to)+"?alternatives=true&overview=full&geometries=geojson&annotations=duration");
        HttpURLConnection c=(HttpURLConnection)url.openConnection();
        c.setRequestProperty("User-Agent","Nizhal/0.1 (Android trip planner)");
        c.setConnectTimeout(12000);
        c.setReadTimeout(16000);
        try {return read(c.getInputStream());} finally { c.disconnect(); }
    }
    static String read(InputStream stream) throws IOException {
        try(BufferedReader in=new BufferedReader(new InputStreamReader(stream,"UTF-8"))){
            StringBuilder result=new StringBuilder();
            String line;
            while((line=in.readLine())!=null) result.append(line);
            return result.toString();
        }
    }

    static List<Solar.Leg> parse(String raw) throws JSONException {
        return parse(new JSONObject(raw).getJSONArray("routes").getJSONObject(0));
    }
    static List<Solar.Leg> parse(JSONObject r) throws JSONException {
        JSONArray p=r.getJSONObject("geometry").getJSONArray("coordinates");
        JSONArray d=r.getJSONArray("legs").getJSONObject(0).getJSONObject("annotation").getJSONArray("duration");
        if(p.length()!=d.length()+1) throw new JSONException("Geometry mismatch");
        List<Solar.Leg> out=new ArrayList<>();
        for(int i=0;i<d.length();i++){
            JSONArray a=p.getJSONArray(i), b=p.getJSONArray(i+1);
            if(d.getDouble(i)>0) out.add(new Solar.Leg(a.getDouble(1),a.getDouble(0),
                b.getDouble(1),b.getDouble(0),d.getDouble(i)));
        }
        return out;
    }
}
