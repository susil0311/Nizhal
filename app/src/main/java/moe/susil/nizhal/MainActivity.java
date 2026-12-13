package moe.susil.nizhal;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.location.*;
import org.json.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class MainActivity extends Activity {
    final int ink=0xff18294a, cream=0xfffffcf6, mint=0xffe4efff, gold=0xffffcf54;
    LinearLayout body, output;


    SharedPreferences prefs;
    boolean tamil;
    LocalDateTime depart;
    volatile int generation;
    String t(String en,String ta){return tamil?ta:en;}
    int dp(int v){return Math.round(getResources().getDisplayMetrics().density*v);}
    GradientDrawable bg(int color){
        GradientDrawable d=new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(20));
        return d;
    }
    <T extends View> T add(LinearLayout parent,T v){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);
        p.topMargin=dp(10);
        parent.addView(v,p);
        return v;
    }
    TextView label(LinearLayout box,String s,int size,int color){
        TextView v=new TextView(this);
        v.setText(s);
        v.setTextSize(size);
        v.setTextColor(color);
        if(size>=20) v.setTypeface(Typeface.DEFAULT_BOLD);
        return add(box,v);
    }
    Button button(LinearLayout box,String text,int color,View.OnClickListener click){
        Button b=new Button(this);
        b.setText(text); b.setElevation(0); b.setStateListAnimator(null); b.setTextSize(16);
        b.setAllCaps(false);
        b.setTextColor(color==ink?cream:ink);
        b.setBackground(bg(color));
        b.setOnClickListener(click);
        b.setPadding(dp(12),dp(12),dp(12),dp(12));
        return add(box,b);
    }
    String[] names={"",""},points={"",""};
    boolean now=true;
    int screen,editing;
    final String permission="android.permission.ACCESS_COARSE_LOCATION";
    final DateTimeFormatter clock=DateTimeFormatter.ofPattern("h:mm a");
    final DateTimeFormatter date=DateTimeFormatter.ofPattern("EEE, d MMM  ·  h:mm a");
    LinearLayout row(LinearLayout box){
        return add(box,new LinearLayout(this));
    }
    void flex(View v){
        v.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
    }
    TextView center(String text,int size){
        TextView v=label(body,text,size,ink);
        v.setGravity(Gravity.CENTER);
        return v;
    }
    void page(int id){
        generation++;
        screen=id;
        ScrollView scroll=new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        scroll.setBackgroundColor(cream);
        body=new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(22),dp(12),dp(22),dp(42));
        scroll.addView(body);
        setContentView(scroll);
        LinearLayout head=row(body);
        flex(label(head,"◒  Nizhal",24,ink));
        Button action=button(head,id==0?t("தமிழ்","English"):"✕",mint,v->{
            if(id==0){tamil=!tamil;prefs.edit().putBoolean("ta",tamil).apply();}
            home();
        });
        action.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
        body.setAlpha(.3f);body.animate().alpha(1).setDuration(180).start();
    }
    public void onBackPressed(){if(screen!=0)home();else super.onBackPressed();}
    public void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        getWindow().setStatusBarColor(cream);getWindow().setNavigationBarColor(cream);
        prefs=getSharedPreferences("trip",MODE_PRIVATE);
        tamil=prefs.getBoolean("ta",false);
        depart=LocalDateTime.now();
        if(b!=null){
            names=b.getStringArray("names");points=b.getStringArray("points");
            depart=LocalDateTime.parse(b.getString("depart"));now=b.getBoolean("now");
        }else for(int i=0;i<2;i++){
            names[i]=prefs.getString("name"+i,"");points[i]=prefs.getString("point"+i,"");
        }
        home();
    }
    protected void onSaveInstanceState(Bundle b){
        super.onSaveInstanceState(b);
        b.putStringArray("names",names);b.putStringArray("points",points);
        b.putString("depart",depart.toString());b.putBoolean("now",now);
    }
    void sky(boolean moon){
        View art=new View(this){
            Paint p=new Paint(3);
            protected void onDraw(Canvas c){
                float x=getWidth()/2f,y=getHeight()/2f;
                p.setColor(moon?ink:gold);c.drawCircle(x,y,dp(34),p);
                if(moon){p.setColor(cream);c.drawCircle(x+dp(14),y-dp(9),dp(30),p);}
                else{
                    p.setStrokeWidth(dp(3));p.setStrokeCap(Paint.Cap.ROUND);
                    for(int i=0;i<12;i++){c.drawLine(x,y-dp(42),x,y-dp(49),p);c.rotate(30,x,y);}
                }
            }
        };
        body.addView(art,new LinearLayout.LayoutParams(-1,dp(126)));
        android.view.animation.Animation pulse=new android.view.animation.ScaleAnimation(.86f,1, .86f,1,1,.5f,1,.5f);
        pulse.setDuration(1350);pulse.setRepeatMode(2);pulse.setRepeatCount(-1);art.startAnimation(pulse);
    }
    void home(){
        page(0);
        int h=LocalTime.now().getHour();
        sky(h<6||h>=18);
        center(h<12?t("Good morning","காலை வணக்கம்"):h<17?t("Good afternoon","மதிய வணக்கம்"):t("Good evening","மாலை வணக்கம்"),29);
        center(t("Where are you headed?","எங்கே செல்கிறீர்கள்?"),16);
        LinearLayout panel=row(body);
        panel.setBackground(bg(Color.WHITE));panel.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout fields=new LinearLayout(this);fields.setOrientation(1);panel.addView(fields);flex(fields);
        for(int i=0;i<2;i++){
            int k=i;
            Button stop=button(fields,(i==0?t("●   From","●   புறப்படும் இடம்"):t("○   To","○   சேருமிடம்"))+"\n"+
                (names[i].isEmpty()?t("Choose place","இடத்தைத் தேர்வு செய்"):names[i]),Color.WHITE,v->search(k));
            stop.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
            if(i==0)fields.addView(new View(this){{setBackgroundColor(mint);}},-1,dp(1));
        }
        Button swap=button(panel,"⇅",mint,v->{Collections.swap(Arrays.asList(names),0,1);Collections.swap(Arrays.asList(points),0,1);home();});
        swap.setLayoutParams(new LinearLayout.LayoutParams(dp(52),dp(52)));swap.setContentDescription(t("Swap stops","இடங்களை மாற்று"));
        button(body,now?t("Leaving now   ›","இப்போது   ›"):date.format(depart),mint,v->pick());
        if(!now)button(body,t("Reset to now","இப்போது"),cream,v->{now=true;home();});
        button(body,t("Find my shade   →","நிழல் பக்கம் காட்டு   →"),ink,v->plan());
        button(body,t("Try Salem → Coimbatore offline","சேலம் → கோவை ஆஃப்லைன்"),cream,v->{
            names=new String[]{"Salem","Coimbatore"};points=names.clone();now=false;depart=LocalDateTime.now().plusDays(1).withHour(14).withMinute(20);home();
        });
        label(body,t("Indian places © GeoNames (CC BY 4.0). Android searches for additional places. OSRM receives route coordinates. The last trip stays on this device.","© GeoNames (CC BY 4.0) · Android இடங்களைத் தேடும். OSRM பாதை விவரங்களைப் பெறும். கடைசிப் பயணம் சாதனத்தில் சேமிக்கப்படும்."),13,ink);
        button(body,t("Clear saved trip","பயணத்தை அழி"),cream,v->{prefs.edit().clear().putBoolean("ta",tamil).apply();names=new String[]{"",""};points=names.clone();home();});
    }
    void pick(){
        if(now)depart=LocalDateTime.now();
        new DatePickerDialog(this,(p,y,m,d)->new TimePickerDialog(this,(q,h,min)->{
            depart=LocalDateTime.of(y,m+1,d,h,min);now=false;home();
        },depart.getHour(),depart.getMinute(),false).show(),depart.getYear(),depart.getMonthValue()-1,depart.getDayOfMonth()).show();
    }
    void select(String name,String point){
        names[editing]=name;points[editing]=point;home();
    }
    void search(int index){
        page(1);editing=index;
        label(body,index==0?t("Depart from","புறப்படும் இடம்"):t("Travel to","சேருமிடம்"),25,ink);
        EditText input=add(body,new EditText(this));
        input.setHint(t("City, address or lat,lon","நகரம் அல்லது முகவரி"));
        input.setSingleLine();input.setPadding(dp(16),dp(14),dp(16),dp(14));
        input.setBackground(bg(Color.WHITE));input.setTextColor(ink);input.setHintTextColor(0xff566781);
        button(body,t("◎  Use current location","◎  தற்போதைய இடம்"),mint,v->locate());
        output=add(body,new LinearLayout(this));output.setOrientation(1);
        for(int i=0;i<2;i++){
            String name=prefs.getString("name"+i,""),pt=prefs.getString("point"+i,"");
            if(!name.isEmpty())button(output,"↺  "+name,Color.WHITE,v->select(name,pt));
        }
        input.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence a,int b,int c,int d){}
            public void onTextChanged(CharSequence a,int b,int c,int d){}
            public void afterTextChanged(android.text.Editable e){
                int id=++generation;
                String q=e.toString().trim();
                output.removeAllViews();
                if(q.length()<2)return;
                if(q.matches("-?[0-9.]+, *-?[0-9.]+")){
                    try{
                        String[] parts=q.split(",");
                        if(Math.abs(Double.parseDouble(parts[0]))<=90 && Math.abs(Double.parseDouble(parts[1]))<=180){
                            button(output,q,mint,v->select(q,q));return;
                        }
                    }catch(Exception ignored){}
                }
                TextView progress=label(output,t("Searching…","தேடுகிறது…"),14,ink);
                input.postDelayed(()->{if(id==generation)new Thread(()->lookup(id,q,progress)).start();},180);
            }
        });
        input.requestFocus();
    }
    private Places places;
    synchronized List<String[]> localMatches(String q)throws Exception{
        if(places==null)places=new Places(getAssets().open("india.tsv"));
        return places.find(q);
    }
    void lookup(int id,String q,TextView progress){
        try{
            List<String[]> local=localMatches(q);
            runOnUiThread(()->{
                if(id!=generation||isDestroyed())return;
                if(!local.isEmpty())output.removeView(progress);
                for(String[] row:local){
                    String name=row[0]+", "+row[1]+", India";
                    String point=Road.city(name).isEmpty()?row[2]:row[0];
                    button(output,name,mint,v->select(name,point));
                }
            });
        }catch(Exception ignored){}
        boolean unavailable=false;
        List<Address> hits=new ArrayList<>();
        try{
            if(!Geocoder.isPresent())throw new java.io.IOException();
            List<Address> list=new Geocoder(this).getFromLocationName(q,10);
            if(list!=null)for(Address a:list)if(a.hasLatitude()&&a.hasLongitude())hits.add(a);
            hits.sort(Comparator.comparingInt(a->"IN".equals(a.getCountryCode())?0:1));
        }catch(Exception ignored){unavailable=true;}
        boolean failed=unavailable;
        runOnUiThread(()->{
            if(id!=generation||isDestroyed())return;
            output.removeView(progress);
            for(Address a:hits){
                String name=a.getAddressLine(0);
                if(name==null)name=a.getFeatureName()+", "+a.getCountryName();
                String title=name;
                button(output,title,Color.WHITE,v->select(title,a.getLatitude()+","+a.getLongitude()));
            }
            if(output.getChildCount()==0)label(output,failed?t("Online search unavailable. Try a city or coordinates.","இணையத் தேடல் கிடைக்கவில்லை. நகரத்தை உள்ளிடவும்."):t("No matches. Add the state or enter coordinates.","மாநிலம் அல்லது ஆயங்களை உள்ளிடவும்."),16,ink);
        });
    }
    void locate(){
        if(checkSelfPermission(permission)!=0){requestPermissions(new String[]{permission},5);return;}
        int id=++generation;
        try{
            LocationManager m=(LocationManager)getSystemService(LOCATION_SERVICE);
            LocationListener listener=new LocationListener(){
                public void onLocationChanged(Location l){
                    if(id==generation&&!isDestroyed())select(t("Current location","தற்போதைய இடம்"),l.getLatitude()+","+l.getLongitude());
                }
                public void onProviderEnabled(String p){}
                public void onProviderDisabled(String p){}
                public void onStatusChanged(String p,int s,Bundle b){}
            };
            m.requestSingleUpdate(LocationManager.NETWORK_PROVIDER,listener,null);
            output.removeAllViews();label(output,t("Locating…","தேடுகிறது…"),16,ink);
            output.postDelayed(()->{
                m.removeUpdates(listener);
                if(id==generation){generation++;output.removeAllViews();label(output,t("Location timed out. Search instead.","இடம் கிடைக்கவில்லை."),16,ink);}
            },12000);
        }catch(Exception e){Toast.makeText(this,t("Enable network location or search manually","இடத்தைத் தேடவும்"),1).show();}
    }
    public void onRequestPermissionsResult(int code,String[] p,int[] result){
        super.onRequestPermissionsResult(code,p,result);
        if(screen==1&&result.length>0&&result[0]==0)locate();
    }
    static class Route {
        List<Solar.Leg> legs;
        int scheduled;
        double km;
        String title;
        Solar sun;
        Route(JSONObject r,String title,long start)throws Exception{
            this.title=title;legs=Road.parse(r);km=r.getDouble("distance")/1000;
            sun=new Solar(legs,start);
        }
    }
    long stamp(){return depart.atZone(ZoneId.systemDefault()).toEpochSecond();}
    void plan(){
        if(points[0].isEmpty()||points[1].isEmpty()){search(points[0].isEmpty()?0:1);return;}
        if(points[0].equals(points[1])){Toast.makeText(this,t("Choose different places","வேறு இடங்களைத் தேர்வு செய்க"),0).show();return;}
        if(now)depart=LocalDateTime.now().withSecond(0).withNano(0);
        page(2);sky(false);center(t("Checking the route…","பாதையை ஆராய்கிறது…"),24);
        center(t("A turn in the road can move the sun to the other window.","சாலை திரும்பும் போது வெயில் பக்கம் மாறலாம்."),16);
        int id=generation;String a=points[0],b=points[1];long start=stamp();
        new Thread(()->{
            try{
                String file=Road.asset(a,b);
                boolean saved=a.equals(prefs.getString("a",""))&&b.equals(prefs.getString("b",""));
                String raw=file!=null?Road.read(getAssets().open(file)):saved?prefs.getString("road",""):Road.fetch(new Geocoder(this),a,b);
                JSONArray routes=new JSONObject(raw).getJSONArray("routes");
                List<Route> options=new ArrayList<>();
                for(int j=0;j<routes.length();j++){
                    JSONObject r=routes.getJSONObject(j);
                    String summary=r.getJSONArray("legs").getJSONObject(0).optString("summary","");
                    String title=summary.isEmpty()?t("Route ","பாதை ")+(j+1):t("Via ","வழி ")+summary;
                    options.add(new Route(r,title,start));
                }
                if(options.isEmpty())throw new Exception();
                runOnUiThread(()->{
                    if(id!=generation||isDestroyed())return;
                    SharedPreferences.Editor edit=prefs.edit();
                    for(int i=0;i<2;i++)edit.putString("name"+i,names[i]).putString("point"+i,points[i]);
                    edit.putString("a",a).putString("b",b).putString("road",file==null?raw:"").apply();
                    results(options,0);
                });
            }catch(Exception e){
                runOnUiThread(()->{
                    if(id!=generation||isDestroyed())return;
                    page(2);center(t("Route unavailable","பாதை கிடைக்கவில்லை"),24);
                    center(e instanceof java.io.IOException?t("Check your connection or try again later.","இணையத்தைச் சரிபார்க்கவும்."):t("Try different stops on connected roads.","வேறு இடங்களை முயற்சிக்கவும்."),16);
                    button(body,t("Retry","மீண்டும் முயற்சி"),ink,v->plan());
                    button(body,t("Edit trip","மாற்று"),mint,v->home());
                });
            }
        }).start();
    }
    String duration(double sec){
        long m=Math.round(sec/60);
        return (m>=60?m/60+t("h ","ம "):"")+m%60+t("m","நி");
    }
    String seat(Solar s){return new String[]{t("Sit left","இடப்பக்கம்"),t("Sit right","வலப்பக்கம்"),t("Either side","இரு பக்கமும்")}[s.seat()];}
    String details(Route r){return String.format(Locale.getDefault(),"%.1f km  ·  ",r.km)+duration(r.sun.total);}
    void preview(Route r){
        Solar s=r.sun;
        label(body,t("Sun along the route","பாதையில் வெயில்"),22,ink);
        label(body,t("Drag the time slider to follow your trip.","பயண நேரத்தை நகர்த்திப் பாருங்கள்."),15,ink);
        Trace map=add(body,new Trace(this,r.legs,s));
        map.getLayoutParams().height=dp(228);
        map.setContentDescription(t("Route outline, north up","பாதை வரைபடம்"));
        TextView status=center("",17);
        SeekBar bar=add(body,new SeekBar(this));
        bar.setMax(1000);
        bar.setMinimumHeight(dp(48));
        bar.setContentDescription(t("Journey progress","பயண முன்னேற்றம்"));
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(ink));
        bar.setThumbTintList(android.content.res.ColorStateList.valueOf(ink));
        String[] light={t("Sun on left","இடப்புற வெயில்"),t("Sun on right","வலப்புற வெயில்"),t("Little side sun","குறைந்த வெயில்")};
        java.util.function.IntConsumer update=value->{
            double f=value/1000.0;
            map.cursor=s.segmentAt(f);
            map.invalidate();
            status.setText(clock.format(depart.plusSeconds(Math.round(f*s.total)))+"   ·   "+light[s.segmentSide[map.cursor]]);
        };
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar b,int value,boolean user){update.accept(value);}
            public void onStartTrackingTouch(SeekBar b){}
            public void onStopTrackingTouch(SeekBar b){}
        });
        update.accept(0);
        label(body,t("Green start  ·  Navy finish  ·  Yellow marker","பச்சை தொடக்கம்  ·  நீலம் முடிவு  ·  மஞ்சள் இடம்"),13,ink);
    }
    void changeDuration(List<Route> routes,int index){
        Route r=routes.get(index);
        EditText field=new EditText(this);
        field.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        field.setText(String.valueOf(Math.max(1,Math.round(r.sun.total/60))));
        field.selectAll();
        AlertDialog dialog=new AlertDialog.Builder(this)
            .setTitle(t("Trip length in minutes","பயண நேரம் (நிமிடங்கள்)"))
            .setMessage(t("Enter your scheduled journey time. Extra time is spread across this route.","மொத்த நேரம் பாதை முழுவதும் பகிரப்படும்."))
            .setView(field).setPositiveButton(t("Apply","மாற்று"),null)
            .setNeutralButton(t("Use road estimate","சாலை மதிப்பீடு"),(d,w)->recalculate(routes,index,depart,0))
            .setNegativeButton(android.R.string.cancel,null).show();
        dialog.getButton(-1).setOnClickListener(v->{
            int minutes=0;
            try{minutes=Integer.parseInt(field.getText().toString());}catch(NumberFormatException ignored){}
            if(minutes<1||minutes>2880){field.setError("1 – 2880");return;}
            dialog.dismiss();recalculate(routes,index,depart,minutes);
        });
    }
    void recalculate(List<Route> routes,int index,LocalDateTime time,int minutes){
        page(2);sky(false);center(t("Updating sunlight…","கணக்கிடுகிறது…"),22);
        int ticket=generation;
        long start=time.atZone(ZoneId.systemDefault()).toEpochSecond();
        new Thread(()->{
            List<Solar> values=new ArrayList<>();
            for(int i=0;i<routes.size();i++){
                Route item=routes.get(i);
                values.add(new Solar(item.legs,start,i==index?minutes:item.scheduled));
            }
            runOnUiThread(()->{
                if(ticket!=generation||isDestroyed())return;
                for(int i=0;i<values.size();i++)routes.get(i).sun=values.get(i);
                routes.get(index).scheduled=minutes;
                depart=time;now=false;results(routes,index);
            });
        }).start();
    }
    void compare(List<Route> routes,int index){
        Route r=routes.get(index);
        label(body,t("When to leave","புறப்படும் நேரம்"),22,ink);
        label(body,t("Estimated sunlight on the cooler side, every 30 minutes for three hours.","மூன்று மணி நேரத்திற்கு ஒவ்வொரு 30 நிமிடமும் குறைந்த வெயில் நேரம்."),15,ink);
        TextView note=label(body,t("Comparing times…","ஒப்பிடுகிறது…"),16,ink);
        LinearLayout list=add(body,new LinearLayout(this));list.setOrientation(1);
        int ticket=generation;
        long start=stamp();
        new Thread(()->{
            Solar[] choices=new Solar[7];choices[0]=r.sun;
            for(int i=1;i<choices.length;i++){
                if(ticket!=generation)return;
                choices[i]=new Solar(r.legs,start+1800L*i,r.scheduled);
            }
            runOnUiThread(()->{
                if(ticket!=generation||isDestroyed())return;
                int best=0;
                for(int i=1;i<choices.length;i++)if(Math.round(choices[i].bestMinutes())<Math.round(choices[best].bestMinutes()))best=i;
                long saved=Math.round(choices[0].bestMinutes())-Math.round(choices[best].bestMinutes());
                note.setText(saved==0?t("Your departure is among the best.","தேர்ந்த நேரம் சிறந்தது."):
                    clock.format(depart.plusMinutes(best*30))+"  ·  "+duration(saved*60)+t(" less sun"," குறைவான வெயில்"));
                for(int i=0;i<choices.length;i++){
                    LocalDateTime at=depart.plusMinutes(i*30);
                    Solar alt=choices[i];
                    String label=clock.format(at)+(at.toLocalDate().equals(depart.toLocalDate())?"":" +1")+"  ·  "+seat(alt)+"  ·  "+duration(alt.bestMinutes()*60);
                    button(list,label,i==best?gold:mint,v->recalculate(routes,index,at,r.scheduled));
                }
            });
        }).start();
    }
    void results(List<Route> options,int index){
        page(3);
        Route r=options.get(index);Solar s=r.sun;
        String trip=names[0]+" → "+names[1];
        label(body,trip.replace(", Tamil Nadu, India",""),24,ink);
        label(body,date.format(depart)+"  ·  "+r.title,15,ink);
        Cabin bus=new Cabin(this,s);
        bus.setContentDescription(seat(s));
        add(body,bus).getLayoutParams().height=dp(184);
        center(seat(s),32);
        long left=Math.round(s.total*s.exposure[0]/6000),right=Math.round(s.total*s.exposure[1]/6000);
        String reason=s.seat()==2?(s.exposure[2]>99.99?t("No direct side sun expected","பக்கவாட்டு வெயில் இல்லை"):t("Similar exposure on both sides","இருபுறமும் ஒரே அளவு வெயில்")):
            duration(Math.abs(left-right)*60)+t(" less sun facing forward"," குறைவான வெயில்");
        center(reason,17);
        LinearLayout stats=add(body,new LinearLayout(this));stats.setOrientation(1);stats.setBackground(bg(mint));stats.setPadding(dp(16),0,dp(16),dp(16));
        label(stats,details(r),21,ink);
        String exposure=t("Left ","இடது ")+duration(left*60)+t("   /   Right ","   /   வலது ")+duration(right*60);
        label(stats,exposure,16,ink);
        label(stats,t("Direct sun as a share of travel time","பயணத்தில் வெயில் நேரம்"),14,ink);
        for(int j=0;j<2;j++){
            LinearLayout line=row(stats);
            TextView caption=label(line,(j==0?t("Left","இடது"):t("Right","வலது"))+"  "+Math.round(s.exposure[j])+"%",14,ink);
            caption.setLayoutParams(new LinearLayout.LayoutParams(dp(104),-2));
            line.setGravity(Gravity.CENTER_VERTICAL);
            ProgressBar progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
            line.addView(progress);flex(progress);
            progress.setProgress((int)Math.round(s.exposure[j]));
            progress.setProgressTintList(android.content.res.ColorStateList.valueOf(j==0?0xffbd6011:0xff2661c5));
        }
        label(stats,t("Sunlight timeline","வெயில் நேரம்"),14,ink);
        LinearLayout timeline=row(stats);
        for(int side:s.timeline){
            View bar=new View(this);bar.setBackgroundColor(new int[]{0xffbd7014,0xff346cc8,0xffb9c6d6}[side]);
            timeline.addView(bar,new LinearLayout.LayoutParams(0,dp(16),1));
        }
        label(stats,clock.format(depart)+" → "+date.format(depart.plusSeconds(Math.round(s.total))),14,ink);
        label(stats,t("Orange · left sun   Blue · right sun   Grey · little","ஆரஞ்சு · இடது   நீலம் · வலது   சாம்பல் · குறைவு"),13,ink);
        button(body,(r.scheduled==0?t("Adjust bus travel time","பேருந்து நேரத்தை மாற்று"):t("Custom duration","மாற்றிய நேரம்"))+"  ·  "+duration(s.total)+"  ›",mint,v->changeDuration(options,index));
        preview(r);
        if(options.size()>1){
            label(body,t("Compare routes","பாதைகளை ஒப்பிடு"),21,ink);
            Route coolest=Collections.min(options,Comparator.comparingDouble(item->item.sun.bestMinutes()));
            Route brightest=Collections.max(options,Comparator.comparingDouble(item->item.sun.bestMinutes()));
            for(int i=0;i<options.size();i++){
                int k=i;Route alt=options.get(i);
                button(body,(alt==coolest&&Math.round(coolest.sun.bestMinutes())<Math.round(brightest.sun.bestMinutes())?t("Least sun  ·  ","குறைந்த வெயில்  ·  "):"")+alt.title+"   ·   "+seat(alt.sun)+"\n"+details(alt)+"  ·  "+duration(alt.sun.bestMinutes()*60)+t(" sun"," வெயில்"),i==index?gold:mint,v->results(options,k));
            }
        }
        String report=trip+"\n"+date.format(depart)+" · "+r.title+"\n"+seat(s)+" · "+reason+"\n"+details(r)+"\n"+exposure+"\nNizhal";
        button(body,t("Share result","பகிர்"),ink,v->startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,report),null)));
        button(body,t("Edit trip","மாற்று"),mint,v->home());
        compare(options,index);
        label(body,t("Clear skies and driving times assumed. Bus stops and clouds can change exposure.","பேருந்து நிறுத்தங்கள் மற்றும் மேகங்கள் கணிப்பை மாற்றலாம்."),14,ink);
        button(body,"© OpenStreetMap contributors",cream,v->startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://www.openstreetmap.org/copyright"))));
    }
}
