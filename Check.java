package moe.susil.nizhal;
import java.time.Instant;
import java.util.*;
class Check {
    public static void main(String[] args){
        long morning=Instant.parse("2026-03-21T02:30:00Z").getEpochSecond();
        Solar.Leg n=new Solar.Leg(12,80,13,80,3600);
        Solar.Leg s=new Solar.Leg(13,80,12,80,3600);
        assert new Solar(Arrays.asList(n),morning).seat()==0;
        assert new Solar(Arrays.asList(s),morning).seat()==1;
        assert new Solar(Arrays.asList(n),morning+8*3600).seat()==1;
        assert new Solar(Arrays.asList(n),morning+14*3600).seat()==2;
        Solar turn=new Solar(Arrays.asList(n,s),morning);
        Solar slow=new Solar(Arrays.asList(n,s),morning,180);
        assert slow.total==10800 && slow.segmentAt(0)==0 && slow.segmentAt(.5)==1 && slow.segmentAt(1)==1;
        assert slow.segmentSide[0]==1 && slow.segmentSide[1]==0;
        assert turn.seat()==2 && turn.timeline[0]==1 && turn.timeline[23]==0;
        assert Math.abs(Arrays.stream(turn.exposure).sum()-100)<.001;
        System.out.println("Solar checks passed");
    }
}
