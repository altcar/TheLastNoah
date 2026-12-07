package com.lastnoah.theapp;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Stream-based .m3u / .m3u8 playlist parser.
 *  Supports iptv.org community playlist format. */
public class PlaylistParser {
    private static final int CONNECT_TIMEOUT = 15000;
    private static final int READ_TIMEOUT = 20000;
    private static final int MAX_CHANNELS = 20000;

    public interface Progress { void onProgress(int loaded); }

    /** Default relay proxy — legacy Android has no TLS 1.2, so HTTPS
     *  playlists (iptv.org / GitHub) must be fetched via this HTTP relay. */
    private static String proxyBase = "http://the-last-noah-relay.hheylau.workers.dev/noah/relay";

    public static void setProxyBase(String base) {
        if (base != null && !base.trim().isEmpty()) {
            proxyBase = base.trim().replaceAll("/+$", "");
        }
    }

    public List<ChannelDB.Channel> parseUrl(String url, Progress cb) throws Exception {
        // Try direct connection first (works on API 16+)
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(CONNECT_TIMEOUT);
            conn.setReadTimeout(READ_TIMEOUT);
            conn.setRequestProperty("User-Agent", "VLC/2.2.8");
            conn.setRequestProperty("Accept", "*/*");
            int code = conn.getResponseCode();
            if (code != 200) throw new Exception("HTTP " + code);
            return parseStream(conn.getInputStream(), cb);
        } catch (Exception direct) {
            // API 10-13: SSL handshake fails (no TLS 1.2). Retry through relay.
            String proxyUrl = proxyBase + "/fetch?url="
                    + java.net.URLEncoder.encode(url, "UTF-8");
            HttpURLConnection pconn = (HttpURLConnection) new URL(proxyUrl).openConnection();
            pconn.setConnectTimeout(CONNECT_TIMEOUT);
            pconn.setReadTimeout(60000);
            pconn.setRequestProperty("User-Agent", "TheLastNoah/1.0");
            int pcode = pconn.getResponseCode();
            if (pcode != 200) throw new Exception("Relay HTTP " + pcode + " (direct: " + direct.getMessage() + ")");
            return parseStream(pconn.getInputStream(), cb);
        }
    }

    public List<ChannelDB.Channel> parseStream(InputStream in, Progress cb) {
        List<ChannelDB.Channel> out = new ArrayList<ChannelDB.Channel>(500);
        BufferedReader r = new BufferedReader(new InputStreamReader(in), 8192);
        String line;
        ChannelDB.Channel current = null;
        boolean inExtInf = false;
        try {
            while ((line = r.readLine()) != null) {
                String t = line.trim();
                if (t.startsWith("#EXTM3U")) continue;
                if (t.isEmpty()) { inExtInf = false; continue; }
                if (t.startsWith("#EXTINF")) {
                    current = parseExtInf(t);
                    inExtInf = true;
                    continue;
                }
                if (inExtInf && current != null && !t.startsWith("#")) {
                    current.url = t;
                    out.add(current);
                    if (cb != null && out.size() % 100 == 0) cb.onProgress(out.size());
                    if (out.size() >= MAX_CHANNELS) break;
                    current = null;
                    inExtInf = false;
                } else if (!t.startsWith("#")) {
                    inExtInf = false;
                }
            }
        } catch (Exception e) { /* partial results still useful */ }
        return out;
    }

    /** Generic attribute matcher — iptv.org playlists use arbitrary attribute order:
     *  tvg-id, tvg-name, tvg-logo, group-title, tvg-shift, etc. */
    private static final Pattern ATTR = Pattern.compile(
            "([a-zA-Z_-]+)=\"([^\"]*)\"");

    private ChannelDB.Channel parseExtInf(String line) {
        ChannelDB.Channel ch = new ChannelDB.Channel();
        ch.group = "Unknown";
        ch.name = "";

        // Channel name is everything after the LAST comma
        int comma = line.lastIndexOf(',');
        if (comma >= 0) {
            ch.name = decodeHtml(line.substring(comma + 1).trim());
        }

        Matcher m = ATTR.matcher(line.substring(0, comma >= 0 ? comma : line.length()));
        while (m.find()) {
            String key = m.group(1).toLowerCase();
            String val = decodeHtml(m.group(2));
            if ("group-title".equals(key)) {
                ch.group = val.isEmpty() ? "Unknown" : val;
            } else if ("tvg-logo".equals(key)) {
                ch.logo = m.group(2);
            } else if ("tvg-name".equals(key) && ch.name.isEmpty()) {
                ch.name = val;
            }
        }

        if (ch.name.isEmpty()) return null;
        return ch;
    }

    private static String decodeHtml(String s) {
        if (s == null) return "";
        return s.replace("&amp;", "&").replace("&lt;", "<")
                .replace("&gt;", ">").replace("&quot;", "\"")
                .replace("&apos;", "'").replace("&#39;", "'")
                .replace("&#58;", ":");
    }

    private static boolean empty(String s) { return s == null || s.trim().isEmpty(); }
}