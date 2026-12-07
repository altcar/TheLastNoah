package com.lastnoah.theapp;

import java.lang.reflect.Method;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;

import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSession;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;

/** SSL disabler — allows self-signed certs from Invidious/Piped instances.
 *  Falls back to direct implementation if notPipe's SSLDisabler isn't accessible. */
public class SSLDisabler {
    public static void disable() {
        // First try calling notPipe's SSLDisabler via reflection
        try {
            Class<?> cls = Class.forName("io.github.gohoski.notpipe.SSLDisabler");
            Method m = cls.getDeclaredMethod("disableSSLCertificateChecking");
            m.setAccessible(true);
            m.invoke(null);
            return;
        } catch (Exception e) {
            // Fall back to local implementation
        }

        try {
            TrustManager[] trustAll = new TrustManager[] {
                new X509TrustManager() {
                    public X509Certificate[] getAcceptedIssuers() { return null; }
                    public void checkClientTrusted(X509Certificate[] certs, String authType) {}
                    public void checkServerTrusted(X509Certificate[] certs, String authType) {}
                }
            };
            SSLContext sc = SSLContext.getInstance("TLSv1");
            sc.init(null, trustAll, new SecureRandom());
            HttpsURLConnection.setDefaultSSLSocketFactory(sc.getSocketFactory());
            HttpsURLConnection.setDefaultHostnameVerifier(new HostnameVerifier() {
                public boolean verify(String hostname, SSLSession session) { return true; }
            });
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}