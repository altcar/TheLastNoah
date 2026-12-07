package com.lastnoah.theapp;

import android.app.Activity;
import android.text.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import io.github.gohoski.notpipe.R;
import android.widget.TextView;
import android.widget.Toast;

/** Screen Mirror Mode — plays any HLS .m3u8 URL from phone. */
public class NoahMirrorActivity extends Activity {
    private static final String PREF = "noah_prefs";
    private EditText urlInput;
    private Button playBtn;
    private Button clipboardBtn;
    private TextView statusText;
    private ProgressBar loadingBar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.noah_mirror);

        urlInput = (EditText) findViewById(R.id.mirror_url_input);
        playBtn = (Button) findViewById(R.id.mirror_play_btn);
        clipboardBtn = (Button) findViewById(R.id.mirror_clipboard_btn);
        statusText = (TextView) findViewById(R.id.status_text);
        loadingBar = (ProgressBar) findViewById(R.id.loading_bar);

        SharedPreferences prefs = getSharedPreferences(PREF, MODE_PRIVATE);
        String last = prefs.getString("mirror_last_url", "");
        if (!last.isEmpty()) urlInput.setText(last);

        playBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { playUrl(); }
        });
        clipboardBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    if (cm != null && cm.hasText()) {
                        urlInput.setText(cm.getText().toString().trim());
                        playUrl();
                    } else {
                        Toast.makeText(NoahMirrorActivity.this, "Clipboard empty", Toast.LENGTH_SHORT).show();
                    }
                } catch (Exception e) {
                    Toast.makeText(NoahMirrorActivity.this, "Clipboard error", Toast.LENGTH_SHORT).show();
                }
            }
        });

        checkClipboard();
    }

    private void checkClipboard() {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null && cm.hasText()) {
                String text = cm.getText().toString().trim();
                if (text.contains(".m3u8") || text.contains(".mp4") || text.contains(".mkv")
                        || text.startsWith("http://") || text.startsWith("https://")
                        || text.startsWith("rtsp://")) {
                    urlInput.setText(text);
                }
            }
        } catch (Exception e) { /* ignore */ }
    }

    private void playUrl() {
        String url = urlInput.getText().toString().trim();
        if (url.isEmpty()) {
            statusText.setText("Enter an HLS stream URL first");
            statusText.setVisibility(View.VISIBLE);
            return;
        }
        // Accept HLS (.m3u8), direct MP4/WebM, RTSP, or any http(s) video URL
        if (!url.startsWith("http://") && !url.startsWith("https://") && !url.startsWith("rtsp://")) {
            statusText.setText("Enter an http(s), rtsp:// or .m3u8 video URL");
            statusText.setVisibility(View.VISIBLE);
            return;
        }
        statusText.setVisibility(View.GONE);
        loadingBar.setVisibility(View.VISIBLE);
        getSharedPreferences(PREF, MODE_PRIVATE).edit().putString("mirror_last_url", url).apply();
        Intent i = new Intent(this, NoahPlayerActivity.class);
        i.putExtra("stream_url", url);
        i.putExtra("title", "Screen Mirror");
        startActivity(i);
        loadingBar.setVisibility(View.GONE);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) { finish(); return true; }
        return super.onKeyDown(keyCode, event);
    }

    @Override protected void onResume() {
        super.onResume();
        checkClipboard();
    }
}