package moe.susil.nizhal;

import java.time.*;
import java.util.*;
import static java.lang.Math.*;

final class Solar {
    // Signed horizontal sun component normal to travel, positive on the right.
    static double component(double lat, double lon, double heading, long epoch) {
        ZonedDateTime t = Instant.ofEpochSecond(epoch).atZone(ZoneOffset.UTC);
        double hour = t.toLocalTime().toSecondOfDay()/3600.0;
        double g = 2*PI/t.toLocalDate().lengthOfYear()*(t.getDayOfYear()-1+(hour-12)/24);
        double eq = 229.18*(.000075+.001868*cos(g)-.032077*sin(g)
                         -.014615*cos(2*g)-.040849*sin(2*g));
        double dec = .006918-.399912*cos(g)+.070257*sin(g)-.006758*cos(2*g)
                     +.000907*sin(2*g)-.002697*cos(3*g)+.00148*sin(3*g);
        double h = toRadians(hour*15+lon+eq/4-180), p = toRadians(lat);
        if (sin(p)*sin(dec)+cos(p)*cos(dec)*cos(h)<=0) return 0;
        double east = -cos(dec)*sin(h);
        double north = cos(p)*sin(dec)-sin(p)*cos(dec)*cos(h);
        return east*cos(heading)-north*sin(heading);
    }

    static final class Leg {
        final double lat, lon, heading, seconds;
        Leg(double y, double x, double endY, double endX, double duration) {
            lat=(y+endY)/2;
            lon=(x+endX)/2;
            heading=atan2((endX-x)*cos(toRadians(lat)),endY-y);
            seconds=duration;
        }
    }

    final double[] exposure = new double[3];
    final int[] timeline = new int[24];
    double total;
    final int[] segmentSide;
    final double[] endTime;

    int segmentAt(double fraction){
        int i=Arrays.binarySearch(endTime, fraction*total);
        return Math.min(endTime.length-1,i<0?-i-1:i+1);
    }
    double minutes(int side){return total*exposure[side]/6000;}
    double bestMinutes(){return min(minutes(0),minutes(1));}


    Solar(List<Leg> legs,long start) {
        this(legs,start,0);
    }

    Solar(List<Leg> legs,long start,int scheduledMinutes) {
        segmentSide=new int[legs.size()];
        endTime=new double[legs.size()];
        for (Leg leg:legs) total+=leg.seconds;
        double factor=scheduledMinutes>0?scheduledMinutes*60.0/total:1;
        total*=factor;
        if(!(total>0)) throw new IllegalArgumentException("Empty route");
        double[][] bins=new double[timeline.length][3];
        double elapsed=0;
        int index=0;
        for (Leg leg:legs) {
            int count=max(1,(int)ceil(leg.seconds*factor/min(60,total/96)));
            double dt=leg.seconds*factor/count;
            for(int i=0;i<count;i++){
                double mid=elapsed+dt/2;
                double v=component(leg.lat,leg.lon,leg.heading,start+round(mid));
                int side=abs(v)<.08 ? 2 : v<0 ? 0 : 1;
                if(i==count/2)segmentSide[index]=side;
                exposure[side]+=100*dt/total;
                bins[min(23,(int)(24*mid/total))][side]+=dt;
                elapsed+=dt;
            }
            endTime[index++]=elapsed;
        }
        for(int i=0;i<24;i++){
            double[] b=bins[i];
            timeline[i]=b[2]>=max(b[0],b[1])?2:b[0]>b[1]?0:1;
        }
    }
    int seat(){
        return abs(exposure[0]-exposure[1])<3?2:exposure[0]<exposure[1]?0:1;
    }
}
