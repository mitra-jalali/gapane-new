package ir.farawebyar.gapane.data.model;

import org.json.JSONObject;

public class Site {
    public String name, base, username, password;
    public Site(String name, String base, String username, String password) {
        this.name=name; this.base=base; this.username=username; this.password=password;
    }
    public JSONObject toJson() throws Exception {
        JSONObject o=new JSONObject(); o.put("name",name); o.put("base",base); o.put("username",username); o.put("password",password); return o;
    }
    public static Site fromJson(JSONObject o) {
        return new Site(o.optString("name",o.optString("base")),o.optString("base"),o.optString("username"),o.optString("password"));
    }
}
