package com.lastnoah.theapp;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.text.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import io.github.gohoski.notpipe.R;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/** IPTV Mode — paginated .m3u player.
 *  Supports modern iptv.org community playlists. */
public class NoahIPTVActivity extends Activity {
    private static final String PREF = "noah_prefs";
    private static final String KEY_LAST_URL = "iptv_last_url";
    private static final int PAGE_SIZE = 30;

    private ListView channelList;
    private TextView statusText;
    private ProgressBar loadingBar;
    private TextView pageIndicator;
    private EditText playlistInput;
    private Button loadBtn;
    private Button clipboardBtn;
    private Button listsBtn;
    private final java.util.Set<String> healthyUrls = new java.util.HashSet<String>();

    private ChannelAdapter adapter;
    private ChannelDB db;
    private Handler handler;
    private String currentFilter = "";
    private int currentPage = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.noah_iptv);
        handler = new Handler();
        db = new ChannelDB(this);
        adapter = new ChannelAdapter();

        channelList = (ListView) findViewById(R.id.channel_list);
        statusText = (TextView) findViewById(R.id.status_text);
        loadingBar = (ProgressBar) findViewById(R.id.loading_bar);
        pageIndicator = (TextView) findViewById(R.id.page_indicator);
        playlistInput = (EditText) findViewById(R.id.playlist_input);
        loadBtn = (Button) findViewById(R.id.load_btn);
        clipboardBtn = (Button) findViewById(R.id.clipboard_btn);
        listsBtn = (Button) findViewById(R.id.lists_btn);

        SharedPreferences prefs = getSharedPreferences(PREF, MODE_PRIVATE);
        String last = prefs.getString(KEY_LAST_URL, "");
        if (!last.isEmpty()) playlistInput.setText(last);

        channelList.setAdapter(adapter);
        channelList.setItemsCanFocus(true);
        channelList.setFocusable(true);
        channelList.requestFocus();
        listsBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showPresetLists(); }
        });
        channelList.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View v, int pos, long id) {
                ChannelDB.Channel ch = adapter.getItem(pos);
                if (ch != null && ch.url != null && !ch.url.isEmpty()) {
                    openPlayer(ch);
                }
            }
        });
        channelList.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override public boolean onItemLongClick(AdapterView<?> p, View v, int pos, long id) {
                showGroupFilter();
                return true;
            }
        });

        loadBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String url = playlistInput.getText().toString().trim();
                if (!url.isEmpty()) loadPlaylist(url);
            }
        });
        clipboardBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    if (cm != null && cm.hasText()) {
                        playlistInput.setText(cm.getText().toString().trim());
                        loadPlaylist(cm.getText().toString().trim());
                    } else {
                        Toast.makeText(NoahIPTVActivity.this, "Clipboard empty", Toast.LENGTH_SHORT).show();
                    }
                } catch (Exception e) {
                    Toast.makeText(NoahIPTVActivity.this, "Clipboard error", Toast.LENGTH_SHORT).show();
                }
            }
        });

        // Remote-controlled deep link: am start -e playlist_url <url> / goto?mode=iptv&param=<url>
        String proxy = getIntent().getStringExtra("proxy_url");
        if (proxy != null && !proxy.trim().isEmpty()) {
            PlaylistParser.setProxyBase(proxy);
        }
        String deepLink = getIntent().getStringExtra("playlist_url");
        if (deepLink != null && !deepLink.trim().isEmpty()) {
            playlistInput.setText(deepLink.trim());
            loadPlaylist(deepLink.trim());
        } else {
            checkClipboard();
        }
        loadPage(0);
    }

    private void checkClipboard() {
        try {
            final ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null && cm.hasText()) {
                final String text = cm.getText().toString().trim();
                if (text.endsWith(".m3u") || text.endsWith(".m3u8") || text.startsWith("http")) {
                    new AlertDialog.Builder(this)
                            .setTitle("Load Playlist?")
                            .setMessage("Clipboard has a playlist URL. Load it?")
                            .setPositiveButton("Yes", new DialogInterface.OnClickListener() {
                                @Override public void onClick(DialogInterface d, int w) {
                                    if (cm != null) cm.setText("");
                                    loadPlaylist(text);
                                }
                            })
                            .setNegativeButton("No", null)
                            .show();
                }
            }
        } catch (Exception e) { /* ignore */ }
    }

    private void loadPage(final int page) {
        currentPage = page;
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    final int total = db.count(currentFilter);
                    final List<ChannelDB.Channel> chs = db.getPage(currentFilter, page);
                    handler.post(new Runnable() {
                        @Override public void run() {
                            loadingBar.setVisibility(View.GONE);
                            adapter.set(chs);
                            channelList.setVisibility(View.VISIBLE);
                            int totalPages = db.totalPages(currentFilter);
                            pageIndicator.setText("Page " + (currentPage + 1) + " of " + Math.max(1, totalPages)
                                    + "  |  " + total + " channels");
                            if (!chs.isEmpty()) {
                                channelList.requestFocus();
                                channelList.setSelection(0);
                            }
                        }
                    });
                } catch (final Exception e) {
                    handler.post(new Runnable() {
                        @Override public void run() {
                            loadingBar.setVisibility(View.GONE);
                            statusText.setText("Error: " + e.getMessage());
                            statusText.setVisibility(View.VISIBLE);
                        }
                    });
                }
            }
        }).start();
    }

    private void loadPlaylist(String url) {
        if (url.isEmpty()) return;
        loadingBar.setVisibility(View.VISIBLE);
        statusText.setText("Downloading playlist…");
        statusText.setVisibility(View.VISIBLE);
        playlistInput.setText(url);

        final ProgressDialog pd = new ProgressDialog(this);
        pd.setMessage("Parsing…");
        pd.setCancelable(false);
        pd.show();

        final String finalUrl = url;
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    PlaylistParser parser = new PlaylistParser();
                    final List<ChannelDB.Channel> chs = parser.parseUrl(finalUrl,
                            new PlaylistParser.Progress() {
                                @Override public void onProgress(final int loaded) {
                                    handler.post(new Runnable() {
                                        @Override public void run() {
                                            pd.setMessage("Loaded " + loaded + " channels…");
                                        }
                                    });
                                }
                            });
                    db.clearAll();
                    db.insertBatch(chs);
                    getSharedPreferences(PREF, MODE_PRIVATE).edit()
                            .putString(KEY_LAST_URL, finalUrl).apply();
                    handler.post(new Runnable() {
                        @Override public void run() {
                            pd.dismiss();
                            loadingBar.setVisibility(View.GONE);
                            Toast.makeText(NoahIPTVActivity.this,
                                    "Loaded " + chs.size() + " channels", Toast.LENGTH_SHORT).show();
                            loadPage(0);
                            if (!chs.isEmpty()) healthCheck(chs.subList(0, Math.min(20, chs.size())));
                        }
                    });
                } catch (final Exception e) {
                    handler.post(new Runnable() {
                        @Override public void run() {
                            pd.dismiss();
                            loadingBar.setVisibility(View.GONE);
                            statusText.setText("Failed: " + e.getMessage());
                            statusText.setVisibility(View.VISIBLE);
                        }
                    });
                }
            }
        }).start();
    }

    private void openPlayer(ChannelDB.Channel ch) {
        Intent i = new Intent(NoahIPTVActivity.this, NoahPlayerActivity.class);
        i.putExtra("stream_url", ch.url);
        i.putExtra("title", ch.name);
        startActivity(i);
    }

    private void showGroupFilter() {
        final List<String> groups = db.getGroups();
        if (groups.isEmpty()) {
            Toast.makeText(this, "No groups", Toast.LENGTH_SHORT).show();
            return;
        }
        final String[] all = new String[groups.size() + 1];
        all[0] = "All Channels";
        for (int i = 0; i < groups.size(); i++) all[i + 1] = groups.get(i);
        new AlertDialog.Builder(this)
                .setTitle("Filter by Group")
                .setItems(all, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        currentFilter = (which == 0) ? "" : all[which];
                        loadPage(0);
                    }
                })
                .show();
    }

    /** iptv.org preset playlist picker (22 GitHub lists). */
    private void showPresetLists() {
        final String[] names = {
            "All channels", "All (m3u)", "Arabic", "Chinese", "English", "French", "German",
            "Hebrew", "Hindi", "Italian", "Japanese", "Korean", "Portuguese", "Russian",
            "Spanish", "Turkish", "News", "Sports", "Movies", "Kids", "Music", "Documentary"
        };
        new AlertDialog.Builder(this)
            .setTitle("iptv.org playlists")
            .setItems(names, new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    String base = "https://iptv-org.github.io/iptv/";
                    String url;
                    if (w == 0) url = base + "index.m3u8";
                    else if (w == 1) url = base + "index.m3u";
                    else if (w <= 16) url = base + "languages/" + new String[]{
                        "ara","zho","eng","fra","deu","heb","hin","ita","jpn","kor","por","rus","spa","tur"}[w-2] + ".m3u";
                    else url = base + "categories/" + new String[]{
                        "news","sports","movies","kids","music","documentary"}[w-17] + ".m3u";
                    playlistInput.setText(url);
                    loadPlaylist(url);
                }
            }).show();
    }

    /** Sample health-check of the first visible streams via the Worker /health endpoint. */
    private void healthCheck(final List<ChannelDB.Channel> sample) {
        new Thread(new Runnable() {
            @Override public void run() {
                for (ChannelDB.Channel ch : sample) {
                    if (ch.url == null || !ch.url.startsWith("http")) continue;
                    try {
                        String probe = "http://the-last-noah-relay.hheylau.workers.dev/health?url="
                                + java.net.URLEncoder.encode(ch.url, "UTF-8");
                        HttpURLConnection c = (HttpURLConnection) new URL(probe).openConnection();
                        c.setConnectTimeout(4000);
                        c.setReadTimeout(6000);
                        String body = readAll(c.getInputStream());
                        if (body.contains("\"healthy\":true")) healthyUrls.add(ch.url);
                    } catch (Exception e) { /* mark unhealthy */ }
                }
                handler.post(new Runnable() {
                    @Override public void run() { adapter.notifyDataSetChanged(); }
                });
            }
        }).start();
    }

    private static String readAll(java.io.InputStream in) throws Exception {
        java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
        byte[] d = new byte[2048]; int n;
        while ((n = in.read(d)) != -1) b.write(d, 0, n);
        in.close();
        return b.toString("UTF-8");
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (channelList != null && channelList.hasFocus()) {
                channelList.clearFocus();
                listsBtn.requestFocus();
                return true;
            }
            finish(); return true;
        }
        if (channelList != null && channelList.hasFocus()) {
            if (keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                return super.onKeyDown(keyCode, event); // ListView moves selection
            }
            if (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_CENTER) {
                int pos = channelList.getSelectedItemPosition();
                if (pos >= 0 && pos < adapter.getCount()) {
                    ChannelDB.Channel ch = adapter.getItem(pos);
                if (ch != null && ch.url != null) openPlayer(ch);
                    return true;
                }
            }
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override protected void onResume() {
        super.onResume();
        checkClipboard();
    }

    class ChannelAdapter extends BaseAdapter {
        private List<ChannelDB.Channel> items = new ArrayList<ChannelDB.Channel>();
        void set(List<ChannelDB.Channel> list) { items = list; notifyDataSetChanged(); }
        @Override public int getCount() { return items.size(); }
        @Override public ChannelDB.Channel getItem(int pos) {
            return (pos >= 0 && pos < items.size()) ? items.get(pos) : null;
        }
        @Override public long getItemId(int pos) { return pos; }
        @Override
        public View getView(int pos, View convertView, ViewGroup parent) {
            ViewHolder h;
            if (convertView == null) {
                convertView = getLayoutInflater().inflate(R.layout.noah_channel, parent, false);
                h = new ViewHolder();
                h.name = (TextView) convertView.findViewById(R.id.ch_name);
                h.group = (TextView) convertView.findViewById(R.id.ch_group);
                h.health = (TextView) convertView.findViewById(R.id.ch_health);
                convertView.setTag(h);
            } else {
                h = (ViewHolder) convertView.getTag();
            }
            ChannelDB.Channel ch = items.get(pos);
            h.name.setText(ch.name);
            h.group.setText(ch.group);
            if (h.health != null) {
                boolean ok = ch.url != null && healthyUrls.contains(ch.url);
                h.health.setText(ok ? "●" : "○");
                h.health.setTextColor(ok ? 0xFF44FF44 : 0xFF555555);
            }
            return convertView;
        }
        class ViewHolder { TextView name, group, health; }
    }
}