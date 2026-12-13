package ir.farawebyar.gapane;

import android.app.*;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.graphics.Color;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.concurrent.*;
import ir.farawebyar.gapane.data.api.ApiClient;
import ir.farawebyar.gapane.data.model.Site;
import ir.farawebyar.gapane.security.SecureStorage;
import ir.farawebyar.gapane.ui.components.Ui;
import android.content.Intent;
import android.net.Uri;
import android.database.Cursor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import android.media.MediaRecorder;
import android.content.pm.PackageManager;
import android.Manifest;

public class MainActivity extends Activity {
    
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private final ApiClient api=new ApiClient();
    private SecureStorage storage;
    private JSONArray sites;
    private Site active;
    private LinearLayout root, body;
    private int screenToken=0;
    private static final int REQUEST_PICK_FILE = 2001;
    private int pendingConversationId;
    private String pendingConversationName;
    private Site pendingUploadSite;
    private static final int REQUEST_MIC_PERMISSION = 3001;
    private MediaRecorder mediaRecorder;
    private File voiceFile;
    private boolean isRecording = false;
    private Button voiceButton;
    private int currentConversationId = 0;
    private final Handler receiptHandler = new Handler(Looper.getMainLooper());

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        storage=new SecureStorage(this); sites=storage.load();
        getWindow().setStatusBarColor(Ui.DARK);
        getWindow().setNavigationBarColor(Color.WHITE);
        showSites();
    }
    private void shell(String title, boolean showBack) {
        screenToken++;
        root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(Ui.BG);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout top=new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL); top.setPadding(18,18,18,18);
        top.setBackgroundColor(Ui.BLUE);
        TextView heading=Ui.label(this,title,19,Color.WHITE,true);
        top.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        if(showBack){ Button back=Ui.button(this,"سایت‌ها"); back.setTextColor(Color.WHITE); back.setBackgroundColor(Color.TRANSPARENT); back.setOnClickListener(v->showSites()); top.addView(back); }
        root.addView(top);
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true);
        body=new LinearLayout(this); body.setOrientation(LinearLayout.VERTICAL); body.setPadding(16,16,16,24); body.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        scroll.addView(body); root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root);
        if(android.os.Build.VERSION.SDK_INT>=35) {
            root.setOnApplyWindowInsetsListener((v,insets)->{
                int topInset=insets.getSystemWindowInsetTop(), bottom=insets.getSystemWindowInsetBottom();
                v.setPadding(0,topInset,0,bottom); return insets;
            });
            root.requestApplyInsets();
        }
    }
    private TextView t(String s,int size,boolean bold){return Ui.text(this,s,size,bold);}
    private void save(){try{storage.save(sites);}catch(Exception e){toast("ذخیره اطلاعات امن انجام نشد");}}
    private String normalize(String s){s=s.trim().replaceAll("/+$",""); return s.matches("(?i)^https://.+")?s:"";}
    private void showSites(){
        active=null; shell("گپانه  |  مدیریت گفتگوها",false);
        body.addView(t("سایت‌های متصل",22,true));
        body.addView(Ui.label(this,"همه گفتگوهای سایت‌ها را از یک‌جا مدیریت کن.",14,Ui.MUTED,false));
        Ui.space(body,12);
        for(int i=0;i<sites.length();i++){
            JSONObject o=sites.optJSONObject(i); if(o==null)continue;
            Site site=Site.fromJson(o);
            LinearLayout card=Ui.card(this);
            TextView name=t(site.name,17,true); card.addView(name);
            card.addView(Ui.label(this,site.base,12,Ui.MUTED,false));
            Button open=Ui.button(this,"مشاهده گفتگوها  ←"); open.setOnClickListener(v->connect(site)); card.addView(open);
            Button remove=Ui.button(this,"حذف اتصال"); remove.setTextColor(Color.rgb(180,65,65));
            remove.setOnClickListener(v->new AlertDialog.Builder(this).setMessage("اتصال این سایت از اپ حذف شود؟").setNegativeButton("انصراف",null).setPositiveButton("حذف",(d,w)->removeSite(site.base)).show());
            card.addView(remove); body.addView(card); Ui.space(body,10);
        }
        Button add=Ui.button(this,"＋ افزودن سایت جدید"); add.setTextColor(Color.WHITE); add.setBackground(Ui.bg(Ui.BLUE,18));
        add.setOnClickListener(v->addSiteDialog()); body.addView(add);
        Ui.space(body,10);
        body.addView(Ui.label(this,"برای اتصال، از Application Password وردپرس استفاده کن؛ رمز اصلی حساب را وارد نکن.",13,Ui.MUTED,false));
    }
    private void removeSite(String base){
        JSONArray next=new JSONArray();
        for(int i=0;i<sites.length();i++){JSONObject o=sites.optJSONObject(i);if(o!=null&&!o.optString("base").equals(base))next.put(o);}
        sites=next;save();showSites();
    }
    private void addSiteDialog(){
        LinearLayout form=new LinearLayout(this);form.setOrientation(1);form.setPadding(8,8,8,8);
        EditText url=Ui.field(this,"آدرس سایت، مانند https://example.com",false);
        EditText user=Ui.field(this,"نام کاربری وردپرس",false);
        EditText pass=Ui.field(this,"Application Password",true);
        form.addView(url);Ui.space(form,8);form.addView(user);Ui.space(form,8);form.addView(pass);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("اتصال سایت جدید").setView(form)
            .setNegativeButton("انصراف",null).setPositiveButton("اتصال",null).create();
        dialog.setOnShowListener(x->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String base=normalize(url.getText().toString()), username=user.getText().toString().trim(), password=pass.getText().toString().trim();
            if(base.isEmpty()||username.isEmpty()||password.isEmpty()){toast("آدرس HTTPS، نام کاربری و Application Password را وارد کن.");return;}
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
            io.execute(()->{
                try{
                    JSONObject siteData=api.request(base,username,password,"GET","/wp-json/gapane/v1/site",null);
                    String siteName=siteData.optString("name",base);
                    Site newSite=new Site(siteName,base,username,password);
                    runOnUiThread(()->{
                        try{sites.put(newSite.toJson());save();dialog.dismiss();showSites();toast("سایت با موفقیت متصل شد.");}
                        catch(Exception e){dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);toast("ذخیره سایت انجام نشد.");}
                    });
                }catch(Exception e){runOnUiThread(()->{dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);toast("اتصال ناموفق: "+e.getMessage());});}
            });
        }));
        dialog.show();
    }
    private void connect(Site site){
        active=site; loadConversations(false);
    }
    private void loadConversations(boolean archived){
        currentConversationId = 0;
        receiptHandler.removeCallbacks(receiptRefresh);
        if(active==null)return;
        final Site site=active; final int token=screenToken+1;
        shell("گفتگوها  |  "+site.name,true);
        Button refresh=Ui.button(this,"به‌روزرسانی"); refresh.setOnClickListener(v->loadConversations(archived)); body.addView(refresh);
        body.addView(Ui.label(this,"در حال دریافت گفتگوها…",14,Ui.MUTED,false));
        io.execute(()->{
            try{
                JSONObject result=api.request(site.base,site.username,site.password,"GET","/wp-json/gapane/v1/conversations?page=1&per_page=50"+(archived?"&archived=1":""),null);
                android.util.Log.d("GAPANE_API", "RAW JSON = " + result.toString());
                android.util.Log.d("GAPANE_API", "ITEMS = " + result.opt("items"));
                android.util.Log.d("GAPANE_API", "KEYS = " + keys(result));
                Object raw = result.opt("items");
                
                final JSONArray items;
                
                if (raw instanceof JSONArray) {
                    items = (JSONArray) raw;
                } else if (raw instanceof JSONObject) {
                    items = ((JSONObject) raw).optJSONArray("items");
                } else {
                    items = null;
                }
                
                runOnUiThread(()->{
                    if(active!=site)return;
                    body.removeAllViews(); body.addView(refresh);

                    if(items==null){
                        Object rawItems = result.opt("items");
                        body.addView(t("پاسخ کامل: " + result.toString(), 12, false));
                        body.addView(Ui.label(this,
                            "نوع داده items: " +
                            (rawItems == null ? "null" : rawItems.getClass().getSimpleName()),
                            15, Color.rgb(180,75,60), true));
                    
                        body.addView(t(
                            "مقدار items: " +
                            (rawItems == null ? "null" : rawItems.toString()),
                            12, false));
                    
                        body.addView(t("کلیدهای دریافتی: "+keys(result),12,false));
                        return;
                    }

                    if(items.length()==0){body.addView(t(archived?"گفتگوی بایگانی‌شده‌ای وجود ندارد.":"گفتگویی در این فهرست وجود ندارد.",16,false));return;}
                    for(int i=0;i<items.length();i++){
                        JSONObject c=items.optJSONObject(i);if(c==null)continue;
                        int id=c.optInt("id");String name=c.optString("visitor_name","بازدیدکننده");
                        LinearLayout card=Ui.card(this);
                        LinearLayout line=new LinearLayout(this);line.setGravity(Gravity.CENTER_VERTICAL);
                        TextView title=t((c.optBoolean("unread")?"●  ":"")+name,17,true);
                        if(c.optBoolean("unread"))title.setTextColor(Ui.BLUE);
                        line.addView(title,new LinearLayout.LayoutParams(0,-2,1));
                        TextView status=Ui.label(this,c.optString("status","open").equals("closed")?"بسته":"باز",12,Ui.TEAL,true);line.addView(status);
                        card.addView(line);
                        card.addView(Ui.label(this,c.optString("last_message","بدون پیام"),14,Ui.MUTED,false));
                        card.addView(Ui.label(this,c.optString("updated_at",""),11,Ui.MUTED,false));
                        Button open=Ui.button(this,"باز کردن گفتگو");open.setOnClickListener(v->openConversation(id,name));card.addView(open);
                        body.addView(card);Ui.space(body,9);
                    }
                });
            }catch(Exception e){runOnUiThread(()->{if(active==site){body.removeAllViews();body.addView(t("خطا در دریافت گفتگوها",18,true));body.addView(Ui.label(this,e.getMessage(),14,Color.rgb(180,65,65),false));Button retry=Ui.button(this,"تلاش دوباره");retry.setOnClickListener(v->loadConversations(archived));body.addView(retry);}});}
        });
    }
    private String keys(JSONObject o){java.util.Iterator<String> it=o.keys();StringBuilder b=new StringBuilder();while(it.hasNext()){if(b.length()>0)b.append(", ");b.append(it.next());}return b.toString();}
    
private void openConversation(int id, String name) {
    if (active == null) return;
    currentConversationId = id;
    receiptHandler.removeCallbacks(receiptRefresh);

    final Site site = active;

    shell("گفتگو با " + name, true);
    body.addView(Ui.label(
        this, "در حال دریافت پیام‌ها…", 14, Ui.MUTED, false
    ));

    io.execute(() -> {
        try {
            JSONObject data = api.request(
                site.base,
                site.username,
                site.password,
                "GET",
                "/wp-json/gapane/v1/conversations/" + id + "/messages",
                null
            );

            JSONArray msgs = data.optJSONArray("messages");
            JSONObject conversation = data.optJSONObject("conversation");

            runOnUiThread(() -> {
                if (active != site) return;

                body.removeAllViews();

                if (conversation != null) {
                    addPageInfo("صفحه شروع گفتگو", conversation.optString("source_title", ""), conversation.optString("source_url", ""));
                    addPageInfo("صفحه فعلی کاربر", conversation.optString("current_title", ""), conversation.optString("current_url", ""));
                }

                if (msgs == null) {
                    body.addView(t("فهرست پیام‌ها دریافت نشد.", 15, true));
                    return;
                }

                for (int i = 0; i < msgs.length(); i++) {
                    JSONObject m = msgs.optJSONObject(i);
                    if (m == null) continue;

                    boolean admin = m.optString("sender").equals("admin");

                    LinearLayout bubble = Ui.card(this);
                    bubble.setBackground(Ui.bg(
                        admin ? 0xFFE0F4FA : Color.WHITE, 18
                    ));

                    bubble.addView(Ui.label(
                        this,
                        admin ? "شما" : "بازدیدکننده",
                        12,
                        admin ? Ui.BLUE : Ui.MUTED,
                        true
                    ));

                    String message = m.optString("message", "");
                    if (!message.isEmpty()) {
                        bubble.addView(t(message, 15, false));
                    }

                    String attachmentUrl = m.optString("attachment_url", "");
                    String attachmentName = m.optString("attachment_name", "فایل پیوست");
                    String attachmentMime = m.optString("attachment_mime", "");

                    if (!attachmentUrl.isEmpty()) {
                        Button attachment = Ui.button(
                            this, "📎 " + attachmentName + "  |  باز کردن"
                        );

                        attachment.setOnClickListener(v -> {
                            try {
                                Intent intent = new Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse(attachmentUrl)
                                );

                                if (!attachmentMime.isEmpty()) {
                                    intent.setDataAndType(
                                        Uri.parse(attachmentUrl),
                                        attachmentMime
                                    );
                                }

                                startActivity(intent);

                            } catch (Exception e) {
                                toast("باز کردن فایل ممکن نیست.");
                            }
                        });

                        bubble.addView(attachment);
                    }

                    LinearLayout meta = new LinearLayout(this);
                    meta.setGravity(Gravity.CENTER_VERTICAL);
                    meta.setOrientation(LinearLayout.HORIZONTAL);
                    meta.addView(Ui.label(this, m.optString("created_at", ""), 10, Ui.MUTED, false));
                    if (admin) {
                        boolean read = m.optInt("read_by_visitor", 0) == 1;
                        TextView ticks = Ui.label(this, read ? "✓✓" : "✓", 12,
                            read ? 0xFF1686C7 : 0xFF8997A5, true);
                        ticks.setPadding(8, 0, 0, 0);
                        ticks.setTag(m.optInt("id"));
                        ticks.setContentDescription(read ? "کاربر پیام را دیده است" : "کاربر هنوز پیام را ندیده است");
                        meta.addView(ticks);
                        Button delete = Ui.button(this, "حذف");
                        delete.setTextSize(11);
                        delete.setOnClickListener(v -> new AlertDialog.Builder(this)
                            .setMessage("این پیام و فایل پیوست آن حذف شود؟")
                            .setNegativeButton("انصراف", null)
                            .setPositiveButton("حذف", (dialog, which) -> deleteAdminMessage(site, id, m.optInt("id"), name))
                            .show());
                        meta.addView(delete);
                    }
                    bubble.addView(meta);

                    LinearLayout.LayoutParams lp =
                        new LinearLayout.LayoutParams(-1, -2);

                    lp.setMargins(0, 0, 0, 10);
                    body.addView(bubble, lp);
                }

                EditText reply = new EditText(this);
                reply.setHint("پاسخ خود را بنویسید…");
                reply.setMinLines(2);
                reply.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
                reply.setBackground(Ui.bg(Color.WHITE, 16));
                body.addView(reply);

                Button send = Ui.button(this, "ارسال پاسخ");
                send.setTextColor(Color.WHITE);
                send.setBackground(Ui.bg(Ui.BLUE, 16));
                body.addView(send);

                send.setOnClickListener(v -> {
                    String msg = reply.getText().toString().trim();
                    if (msg.isEmpty()) return;

                    send.setEnabled(false);

                    io.execute(() -> {
                        try {
                            JSONObject p = new JSONObject();
                            p.put("message", msg);

                            api.request(
                                site.base,
                                site.username,
                                site.password,
                                "POST",
                                "/wp-json/gapane/v1/conversations/" + id + "/reply",
                                p
                            );

                            runOnUiThread(() -> {
                                toast("پاسخ ارسال شد");
                                openConversation(id, name);
                            });

                        } catch (Exception e) {
                            runOnUiThread(() -> {
                                send.setEnabled(true);
                                toast("ارسال ناموفق: " + e.getMessage());
                            });
                        }
                    });
                });

                Button pickFile = Ui.button(
                    this, "📎 انتخاب و ارسال فایل"
                );

                pickFile.setTextColor(Color.WHITE);
                pickFile.setBackground(Ui.bg(Ui.TEAL, 16));

                pickFile.setOnClickListener(v -> {
                    pendingConversationId = id;
                    pendingConversationName = name;
                    pendingUploadSite = site;

                    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    intent.setType("*/*");

                    startActivityForResult(intent, REQUEST_PICK_FILE);
                });

                body.addView(pickFile);

                Button voice = Ui.button(this, "🎙 ضبط و ارسال پیام صوتی");
                voice.setTextColor(Color.WHITE);
                voice.setBackground(Ui.bg(0xFF229ED9, 16));
                voice.setOnClickListener(v -> {
                    pendingConversationId = id;
                    pendingConversationName = name;
                    pendingUploadSite = site;
                    beginVoiceCapture(site, id, name);
                });
                body.addView(voice);

                LinearLayout stickers = new LinearLayout(this);
                stickers.setGravity(Gravity.CENTER);
                String[] stickerSet = {"😀", "😂", "🥰", "👍", "❤️", "🙏", "🎉", "🔥"};
                for (String symbol : stickerSet) {
                    Button sticker = Ui.button(this, symbol);
                    sticker.setTextSize(20);
                    sticker.setOnClickListener(v -> sendSticker(site, id, name, symbol));
                    stickers.addView(sticker, new LinearLayout.LayoutParams(0, -2, 1));
                }
                body.addView(stickers);

                Button close = Ui.button(this, "بستن گفتگو");
                close.setOnClickListener(v -> setStatus(id, "closed"));
                body.addView(close);

                Button reopen = Ui.button(this, "بازگشایی گفتگو");
                reopen.setOnClickListener(v -> setStatus(id, "open"));
                body.addView(reopen);

                Button archive = Ui.button(this, "بایگانی گفتگو");
                archive.setOnClickListener(v -> archive(id));
                body.addView(archive);
                receiptHandler.postDelayed(receiptRefresh, 5000);
            });

        } catch (Exception e) {
            runOnUiThread(() -> {
                body.removeAllViews();
                body.addView(Ui.label(
                    this,
                    "خطا در دریافت پیام‌ها: " + e.getMessage(),
                    14,
                    Color.RED,
                    false
                ));
            });
        }
    });
}

private final Runnable receiptRefresh = new Runnable() {
    @Override public void run() {
        if (active == null || currentConversationId <= 0) return;
        final Site site = active;
        final int conversationId = currentConversationId;
        io.execute(() -> {
            try {
                JSONObject data = api.request(site.base, site.username, site.password, "GET",
                    "/wp-json/gapane/v1/conversations/" + conversationId + "/messages", null);
                int readId = data.optInt("visitor_last_read_message_id", 0);
                runOnUiThread(() -> {
                    if (active == site && currentConversationId == conversationId) {
                        updateReceiptViews(body, readId);
                        receiptHandler.postDelayed(receiptRefresh, 5000);
                    }
                });
            } catch (Exception ignored) {
                runOnUiThread(() -> {
                    if (active == site && currentConversationId == conversationId)
                        receiptHandler.postDelayed(receiptRefresh, 10000);
                });
            }
        });
    }
};

private void updateReceiptViews(View view, int readId) {
    if (view instanceof TextView && view.getTag() instanceof Integer) {
        int messageId = (Integer) view.getTag();
        if (messageId > 0) {
            boolean read = messageId <= readId;
            ((TextView) view).setText(read ? "✓✓" : "✓");
            ((TextView) view).setTextColor(read ? 0xFF1686C7 : 0xFF8997A5);
            ((TextView) view).setContentDescription(read ? "کاربر پیام را دیده است" : "کاربر هنوز پیام را ندیده است");
        }
    }
    if (view instanceof android.view.ViewGroup) {
        android.view.ViewGroup group = (android.view.ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) updateReceiptViews(group.getChildAt(i), readId);
    }
}

private void sendSticker(Site site, int conversationId, String name, String symbol) {
    io.execute(() -> {
        try {
            JSONObject payload = new JSONObject();
            payload.put("message", "[[sticker]]" + symbol);
            api.request(site.base, site.username, site.password, "POST",
                "/wp-json/gapane/v1/conversations/" + conversationId + "/reply", payload);
            runOnUiThread(() -> openConversation(conversationId, name));
        } catch (Exception e) {
            runOnUiThread(() -> toast("ارسال استیکر ناموفق بود: " + e.getMessage()));
        }
    });
}

private void beginVoiceCapture(Site site, int conversationId, String name) {
    if (android.os.Build.VERSION.SDK_INT >= 23 &&
        checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQUEST_MIC_PERMISSION);
        toast("پس از تأیید دسترسی میکروفون، دوباره دکمه ضبط را بزنید.");
        return;
    }
    try {
        if (isRecording) {
            mediaRecorder.stop();
            mediaRecorder.release();
            mediaRecorder = null;
            isRecording = false;
            File recorded = voiceFile;
            voiceFile = null;
            if (recorded == null || !recorded.exists() || recorded.length() < 500) {
                toast("صدای ضبط‌شده معتبر نیست.");
                return;
            }
            toast("در حال ارسال پیام صوتی…");
            io.execute(() -> {
                try {
                    api.uploadFile(site.base, site.username, site.password,
                        "/wp-json/gapane/v1/conversations/" + conversationId + "/upload",
                        recorded, "audio/mp4", "");
                    runOnUiThread(() -> {
                        recorded.delete();
                        toast("پیام صوتی ارسال شد.");
                        openConversation(conversationId, name);
                    });
                } catch (Exception e) {
                    runOnUiThread(() -> toast("ارسال ویس ناموفق بود: " + e.getMessage()));
                }
            });
            return;
        }
        voiceFile = File.createTempFile("gapane_voice_", ".m4a", getCacheDir());
        mediaRecorder = new MediaRecorder();
        mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC);
        mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
        mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
        mediaRecorder.setAudioEncodingBitRate(64000);
        mediaRecorder.setAudioSamplingRate(44100);
        mediaRecorder.setOutputFile(voiceFile.getAbsolutePath());
        mediaRecorder.prepare();
        mediaRecorder.start();
        isRecording = true;
        toast("در حال ضبط… برای پایان، دوباره دکمه ضبط را بزنید.");
    } catch (Exception e) {
        isRecording = false;
        if (mediaRecorder != null) {
            try { mediaRecorder.release(); } catch (Exception ignored) {}
            mediaRecorder = null;
        }
        toast("شروع ضبط ممکن نشد: " + e.getMessage());
    }
}

private void addPageInfo(String label, String title, String url) {
    if (url == null || url.trim().isEmpty()) return;
    LinearLayout card = Ui.card(this);
    card.addView(Ui.label(this, label, 12, Ui.MUTED, true));
    TextView link = Ui.label(this, (title == null || title.trim().isEmpty()) ? url : title, 13, Ui.BLUE, false);
    link.setText((title == null || title.trim().isEmpty()) ? url : title + "\n" + url);
    link.setPaintFlags(link.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
    link.setOnClickListener(v -> {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
        catch (Exception e) { toast("باز کردن صفحه ممکن نیست."); }
    });
    card.addView(link);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
    lp.setMargins(0, 0, 0, 8);
    body.addView(card, lp);
}

private void deleteAdminMessage(Site site, int conversationId, int messageId, String name) {
    io.execute(() -> {
        try {
            api.request(site.base, site.username, site.password, "DELETE",
                "/wp-json/gapane/v1/conversations/" + conversationId + "/messages/" + messageId, null);
            runOnUiThread(() -> {
                toast("پیام حذف شد.");
                openConversation(conversationId, name);
            });
        } catch (Exception e) {
            runOnUiThread(() -> toast("حذف پیام ناموفق بود: " + e.getMessage()));
        }
    });
}

@Override
protected void onActivityResult(int requestCode, int resultCode, Intent data) {
    super.onActivityResult(requestCode, resultCode, data);

    if (requestCode != REQUEST_PICK_FILE || resultCode != RESULT_OK || data == null) {
        return;
    }

    Uri uri = data.getData();
    if (uri == null || pendingUploadSite == null) return;

    final Site site = pendingUploadSite;
    final int conversationId = pendingConversationId;
    final String conversationName = pendingConversationName;

    toast("در حال آماده‌سازی فایل…");

    io.execute(() -> {
        File tempFile = null;

        try {
            String fileName = getFileName(uri);
            String mimeType = getContentResolver().getType(uri);

            if (mimeType == null || mimeType.isEmpty()) {
                mimeType = "application/octet-stream";
            }

            String suffix = ".tmp";
            int dot = fileName.lastIndexOf(".");
            if (dot >= 0 && dot < fileName.length() - 1) {
                suffix = fileName.substring(dot);
                if (suffix.length() > 10) suffix = ".tmp";
            }

            tempFile = File.createTempFile("gapane_upload_", suffix, getCacheDir());

            try (
                InputStream input = getContentResolver().openInputStream(uri);
                FileOutputStream output = new FileOutputStream(tempFile)
            ) {
                if (input == null) {
                    throw new Exception("خواندن فایل امکان‌پذیر نیست.");
                }

                byte[] buffer = new byte[8192];
                int count;
                long total = 0;

                while ((count = input.read(buffer)) != -1) {
                    total += count;

                    if (total > 10L * 1024 * 1024) {
                        throw new Exception("حجم فایل نباید بیشتر از ۱۰ مگابایت باشد.");
                    }

                    output.write(buffer, 0, count);
                }
            }

            String path = "/wp-json/gapane/v1/conversations/"
                + conversationId + "/upload";

            api.uploadFile(
                site.base,
                site.username,
                site.password,
                path,
                tempFile,
                mimeType,
                ""
            );

            runOnUiThread(() -> {
                if (active == site) {
                    toast("فایل با موفقیت ارسال شد.");
                    openConversation(conversationId, conversationName);
                }
            });

        } catch (Exception e) {
            String error = e.getMessage();
            runOnUiThread(() -> toast("ارسال فایل ناموفق: " + error));

        } finally {
            if (tempFile != null && tempFile.exists()) {
                tempFile.delete();
            }
        }
    });
}

private String getFileName(Uri uri) {
    String result = "attachment";

    try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
        if (cursor != null && cursor.moveToFirst()) {
            int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);

            if (index >= 0) {
                String name = cursor.getString(index);
                if (name != null && !name.trim().isEmpty()) {
                    result = name;
                }
            }
        }
    } catch (Exception ignored) {
    }

    return result;
}

    private void setStatus(int id,String status){
        Site site=active;if(site==null)return;
        io.execute(()->{try{JSONObject p=new JSONObject();p.put("status",status);api.request(site.base,site.username,site.password,"POST","/wp-json/gapane/v1/conversations/"+id+"/status",p);
            runOnUiThread(()->{toast("وضعیت گفتگو به‌روزرسانی شد");loadConversations(false);});
        }catch(Exception e){runOnUiThread(()->toast(e.getMessage()));}});
    }
    private void archive(int id){
        Site site=active;if(site==null)return;
        io.execute(()->{try{api.request(site.base,site.username,site.password,"POST","/wp-json/gapane/v1/conversations/"+id+"/archive",new JSONObject());
            runOnUiThread(()->{toast("گفتگو بایگانی شد");loadConversations(false);});
        }catch(Exception e){runOnUiThread(()->toast("بایگانی ناموفق: "+e.getMessage()));}});
    }
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    @Override protected void onDestroy(){receiptHandler.removeCallbacks(receiptRefresh);super.onDestroy();io.shutdown();}
}
