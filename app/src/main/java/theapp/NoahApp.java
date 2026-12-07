package com.lastnoah.theapp;

import android.app.Application;
import android.content.SharedPreferences;
import android.preference.PreferenceManager;

import io.github.gohoski.notpipe.api.Manager;
import io.github.gohoski.notpipe.config.ConfigManager;

/** The Last Noah — Application singleton.
 *  Wraps notPipe's Application logic and adds our own. */
public class NoahApp extends android.support.multidex.MultiDexApplication {

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(base);
        android.support.multidex.MultiDex.install(this);
    }
    private static NoahApp instance;
    private SharedPreferences prefs;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        prefs = PreferenceManager.getDefaultSharedPreferences(this);

        // Initialize notPipe's APIs (Invidious, Piped, yt2009, YtApiLegacy)
        // These are required for the YouTube mode to work.
        try {
            ConfigManager.init(this);
            ConfigManager.getInstance().ensureInstancesConfigured();
            Manager.init();
            SSLDisabler.disable();
        } catch (Exception e) {
            android.util.Log.e("NoahApp", "notPipe init failed", e);
        }
    }

    public static NoahApp get() { return instance; }

    public SharedPreferences getPrefs() { return prefs; }
}