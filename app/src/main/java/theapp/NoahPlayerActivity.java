package com.lastnoah.theapp;

import android.app.Activity;
import android.content.pm.ActivityInfo;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.MediaController;
import android.widget.ProgressBar;
import io.github.gohoski.notpipe.R;
import android.widget.TextView;
import android.widget.VideoView;

/** Player for IPTV and Screen Mirror streams. */
public class NoahPlayerActivity extends Activity {
    private VideoView videoView;
    private ProgressBar loadingSpinner;
    private TextView errorText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        setContentView(R.layout.noah_player);

        videoView = (VideoView) findViewById(R.id.video_view);
        loadingSpinner = (ProgressBar) findViewById(R.id.loading_spinner);
        errorText = (TextView) findViewById(R.id.error_text);

        videoView.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
            @Override public void onPrepared(MediaPlayer mp) {
                loadingSpinner.setVisibility(View.GONE);
                errorText.setVisibility(View.GONE);
            }
        });

        videoView.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            @Override public boolean onError(MediaPlayer mp, int what, int extra) {
                loadingSpinner.setVisibility(View.GONE);
                errorText.setText("Cannot play this stream (error " + what + "/" + extra + ")");
                errorText.setVisibility(View.VISIBLE);
                return true;
            }
        });

        videoView.setMediaController(new MediaController(this));

        String url = getIntent().getStringExtra("stream_url");
        if (url != null && !url.isEmpty()) {
            try {
                videoView.setVideoURI(Uri.parse(url));
                videoView.start();
            } catch (Exception e) {
                loadingSpinner.setVisibility(View.GONE);
                errorText.setText("Invalid URL: " + e.getMessage());
                errorText.setVisibility(View.VISIBLE);
            }
        } else {
            errorText.setText("No stream URL provided");
            errorText.setVisibility(View.VISIBLE);
        }
    }

    @Override protected void onPause() {
        super.onPause();
        if (videoView != null) videoView.pause();
    }
    @Override protected void onResume() {
        super.onResume();
        if (videoView != null) videoView.resume();
    }
    @Override protected void onDestroy() {
        if (videoView != null) try { videoView.stopPlayback(); } catch (Exception e) {}
        System.gc();
        super.onDestroy();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) { finish(); return true; }
        if (videoView != null) {
            switch (keyCode) {
                case KeyEvent.KEYCODE_MEDIA_PLAY: videoView.start(); return true;
                case KeyEvent.KEYCODE_MEDIA_PAUSE: videoView.pause(); return true;
                case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                    if (videoView.isPlaying()) videoView.pause(); else videoView.start();
                    return true;
                case KeyEvent.KEYCODE_DPAD_CENTER:
                case KeyEvent.KEYCODE_ENTER:
                    if (videoView.isPlaying()) videoView.pause(); else videoView.start();
                    return true;
            }
        }
        return super.onKeyDown(keyCode, event);
    }
}