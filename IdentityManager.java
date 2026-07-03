import javax.net.ssl.*;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.security.cert.X509Certificate;
import java.util.*;

public class IdentityManager {
    private static final String KEYSTORE_FILE = "chatapp.keystore";
    private static final String KEYSTORE_PASSWORD = "chatapp123";
    private static final String KEY_ALIAS = "chatapp";

    private SSLContext sslContext;
    private KeyStore keyStore;
    private String deviceFingerprint;
    private final TrustStore trustStore = new TrustStore();

    public IdentityManager() throws Exception {
        loadOrCreateKeyStore();
        buildSSLContext();
        computeDeviceFingerprint();
    }

    private void loadOrCreateKeyStore() throws Exception {
        Path ksPath = Paths.get(KEYSTORE_FILE);
        keyStore = KeyStore.getInstance("JKS");
        if (Files.exists(ksPath)) {
            try (FileInputStream fis = new FileInputStream(KEYSTORE_FILE)) {
                keyStore.load(fis, KEYSTORE_PASSWORD.toCharArray());
            }
        } else {
            String[] cmd = {"keytool", "-genkeypair", "-alias", KEY_ALIAS, "-keyalg", "EC",
                "-validity", "3650", "-keystore", KEYSTORE_FILE, "-storepass", KEYSTORE_PASSWORD,
                "-keypass", KEYSTORE_PASSWORD, "-dname", "CN=LANChat", "-storetype", "JKS"};
            Process p = Runtime.getRuntime().exec(cmd);
            int exit = p.waitFor();
            if (exit != 0) throw new RuntimeException("keytool failed");
            try (FileInputStream fis = new FileInputStream(KEYSTORE_FILE)) {
                keyStore.load(fis, KEYSTORE_PASSWORD.toCharArray());
            }
        }
    }

    private void buildSSLContext() throws Exception {
        KeyManagerFactory kmf = KeyManagerFactory.getInstance("SunX509");
        kmf.init(keyStore, KEYSTORE_PASSWORD.toCharArray());
        sslContext = SSLContext.getInstance("TLSv1.3");
        sslContext.init(kmf.getKeyManagers(), new TrustManager[]{new X509TrustAllManager()}, new SecureRandom());
    }

    private void computeDeviceFingerprint() throws Exception {
        PublicKey pubKey = keyStore.getCertificate(KEY_ALIAS).getPublicKey();
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(pubKey.getEncoded());
        String full = Base64.getEncoder().encodeToString(hash);
        deviceFingerprint = full.length() > 8 ? full.substring(0, 8) : full;
    }

    public SSLContext getSSLContext() { return sslContext; }
    public String getDeviceFingerprint() { return deviceFingerprint; }

    public static String computePeerFingerprint(SSLSession session) throws Exception {
        PublicKey pubKey = session.getPeerCertificates()[0].getPublicKey();
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(pubKey.getEncoded());
        String full = Base64.getEncoder().encodeToString(hash);
        return full.length() > 8 ? full.substring(0, 8) : full;
    }

    public boolean isTrusted(String name, String fp) { return trustStore.isTrusted(name, fp); }
    public boolean hasIdentityChanged(String name, String fp) { return trustStore.hasIdentityChanged(name, fp); }
    public void trustDevice(String name, String fp) { trustStore.trustDevice(name, fp); }

    private static class X509TrustAllManager implements X509TrustManager {
        public void checkClientTrusted(X509Certificate[] c, String a) {}
        public void checkServerTrusted(X509Certificate[] c, String a) {}
        public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
    }

    private static class TrustStore {
        private static final String TRUST_FILE = "trusted_devices.properties";
        private final Properties props = new Properties();

        TrustStore() {
            try {
                if (Files.exists(Paths.get(TRUST_FILE))) {
                    try (FileInputStream fis = new FileInputStream(TRUST_FILE)) { props.load(fis); }
                }
            } catch (IOException e) { e.printStackTrace(); }
        }

        boolean isTrusted(String deviceName, String fingerprint) {
            return fingerprint.equals(props.getProperty(deviceName));
        }

        void trustDevice(String deviceName, String fingerprint) {
            props.setProperty(deviceName, fingerprint);
            try (FileOutputStream fos = new FileOutputStream(TRUST_FILE)) {
                props.store(fos, "Trusted LAN Chat devices");
            } catch (IOException e) { e.printStackTrace(); }
        }

        boolean hasIdentityChanged(String deviceName, String fingerprint) {
            String stored = props.getProperty(deviceName);
            return stored != null && !stored.equals(fingerprint);
        }
    }
}