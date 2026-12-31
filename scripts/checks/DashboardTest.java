import com.ferdifir.linktok.LinkGoProfile;
import org.json.*;
public class DashboardTest {
 static LinkGoProfile parse(JSONObject j){return LinkGoProfile.Companion.parse(j,"owner");}
 static void rejected(JSONObject j){
  try {parse(j);throw new AssertionError();}catch(RuntimeException expected){}
 }
 static void ok(boolean value, String message){if(!value)throw new AssertionError(message);}
 public static void main(String[] args) throws Exception {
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

   // Kegagalan kontrak tidak boleh menjadi crash atau saldo nol palsu.
   payload.getJSONObject("affiliate").remove("balance");
   rejected(payload);

   payload.put("affiliate",JSONObject.NULL);
   ok(parse(payload).getAffiliate()==null, "affiliate null harus diterima");
   rejected(new JSONObject(payload.toString()).put("user_id","other"));

   // Saldo negatif, angka bukan angka bulat, tanggal rusak, kode referral kosong.
   var bad=new JSONObject(payload.toString());
   bad.put("user_id","owner");
   bad.put("affiliate",new JSONObject("""
   {"balance":-1,"referral_code":"CODE","total_sales":0,"sales":[],"payouts":[]}
   """));
   rejected(bad);
   bad.put("affiliate",new JSONObject("""
   {"balance":"12.5","referral_code":"CODE","total_sales":0,"sales":[],"payouts":[]}
   """));
   rejected(bad);
   bad.put("affiliate",new JSONObject("""
   {"balance":0,"referral_code":" ","total_sales":0,"sales":[],"payouts":[]}
   """));
   rejected(bad);
   bad.put("affiliate",JSONObject.NULL);
   bad.getJSONArray("apps").getJSONObject(0).put("created_at","bukan-tanggal");
   rejected(bad);

   // Tautan di luar linkgo.my.id tidak boleh diteruskan ke UI.
   var links=new JSONObject(payload.toString());
   links.getJSONArray("apps").getJSONObject(0).put("url","https://evil.example/app");
   links.getJSONArray("apps").getJSONObject(0).put("download_url"," javascript:alert(1)");
   var safe=parse(links).getApps().get(0);
   ok(safe.getUrl()==null && safe.getDownload()==null, "tautan asing harus dibuang");

   System.out.println("Dashboard checks passed");
 }
}
