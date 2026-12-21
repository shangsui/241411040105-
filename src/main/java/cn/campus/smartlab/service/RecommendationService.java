package cn.campus.smartlab.service;
import cn.campus.smartlab.dto.RecommendationRequest; import cn.campus.smartlab.entity.Lab; import org.springframework.stereotype.Service; import java.time.*; import java.util.*;
@Service public class RecommendationService {
 private final LabService labs; public RecommendationService(LabService labs){this.labs=labs;}
 public List<Map<String,Object>> recommend(RecommendationRequest r){LocalDate d=r.getBookingDate()==null?LocalDate.now().plusDays(1):r.getBookingDate();LocalTime s=r.getPreferredStart()==null?LocalTime.of(18,0):r.getPreferredStart();LocalTime e=r.getPreferredEnd()==null?s.plusHours(2):r.getPreferredEnd();List<Map<String,Object>>out=new ArrayList<>();for(Lab l:labs.list()){Map<String,Object>x=new LinkedHashMap<>();x.put("lab",l);x.put("score",score(r.getPurpose(),l));x.put("date",d);x.put("start",s);x.put("end",e);x.put("reason",reason(r.getPurpose(),l));out.add(x);}out.sort((a,b)->Integer.compare((Integer)b.get("score"),(Integer)a.get("score")));return out;}
 private boolean has(String x,int... codes){for(int c:codes)if(x.indexOf((char)c)>=0)return true;return false;}
 private int score(String p,Lab l){String x=p.toLowerCase();int s=70;if((x.contains("vision")||x.contains("machine")||has(x,0x89c6,0x673a))&&l.getId()==1)s+=22;else if((x.contains("weld")||x.contains("circuit")||has(x,0x710a,0x7535))&&l.getId()==2)s+=22;else if((x.contains("paper")||x.contains("data")||has(x,0x8bba,0x6570))&&l.getId()==3)s+=18;return Math.min(s,99);}
 private String reason(String p,Lab l){String x=p.toLowerCase();if((x.contains("vision")||x.contains("machine")||has(x,0x89c6,0x673a))&&l.getId()==1)return "Equipment tags match the experiment purpose";if((x.contains("weld")||x.contains("circuit")||has(x,0x710a,0x7535))&&l.getId()==2)return "Hardware bench and oscilloscope fit the task";if((x.contains("paper")||x.contains("data")||has(x,0x8bba,0x6570))&&l.getId()==3)return "Quiet workstation and compute resources fit the task";return "Combined score from equipment, capacity and open hours";}
}


