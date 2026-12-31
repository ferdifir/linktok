import com.ferdifir.linktok.LinkGoProfile;
import org.json.*;
public class DashboardTest {
 static LinkGoProfile parse(JSONObject j){return LinkGoProfile.Companion.parse(j,"owner");}
 static void rejected(JSONObject j){
  try {parse(j);throw new AssertionError();}catch(RuntimeException expected){}
 }
 public static void main(String[] args){
   var payload=new JSONObject("""
   {"user_id":"owner","apps":[{"title":"Test","created_at":"2026-12-20","hidden":true,
     "url":"https://linkgo.my.id/app","thumbnail_url":"https://linkgo.my.id/test.jpg","download_url":"https://linkgo.my.id.fake/file"}],
    "affiliate":{"balance":26000,"referral_code":"CODE","total_sales":1,
     "sales":[{"amount":26000,"status":"paid","created_at":"2026-12-20"}],"payouts":[]}}
   """);
   var p=parse(payload);
   assert p.getApps().get(0).getHidden();
   assert p.getApps().get(0).getThumbnail().equals("https://linkgo.my.id/test.jpg");
   assert p.getApps().get(0).getDownload()==null;
   assert p.getApps().get(0).getUrl()!=null;
   assert p.getAffiliate().getBalance()==26000;
   assert p.getAffiliate().getSales().size()==1 && p.getAffiliate().getPayouts().isEmpty();
   payload.getJSONObject("affiliate").remove("balance");
   rejected(payload);
   payload.put("affiliate",JSONObject.NULL);
   assert parse(payload).getAffiliate()==null;
   rejected(payload.put("user_id","other"));
   System.out.println("Dashboard checks passed");
 }
}
