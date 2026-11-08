package bd.affairs.offline;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

final class ReleaseUpdate {
    private static final String REPOSITORY = "AscendesShady/Bangladesh-Affairs";
    private static final String API = "https://api.github.com/repos/" + REPOSITORY + "/releases?per_page=20";
    private static final String PREFIX = "android-v";
    private static final String APK = "Bangladesh-Affairs.apk";
    private static final Pattern VERSION = Pattern.compile("(?:0|[1-9][0-9]{0,5})(?:\\.(?:0|[1-9][0-9]{0,5})){1,2}");
    private static final int MAX_BYTES = 512 * 1024;

    final String version;
    final String downloadUrl;

    private ReleaseUpdate(String version, String downloadUrl) {
        this.version = version;
        this.downloadUrl = downloadUrl;
    }

    static ReleaseUpdate fetchLatest() throws IOException, JSONException {
        HttpsURLConnection connection = (HttpsURLConnection) new URL(API).openConnection();
        try {
            connection.setConnectTimeout(4500);
            connection.setReadTimeout(5000);
            connection.setInstanceFollowRedirects(false);
            connection.setUseCaches(false);
            connection.setRequestProperty("Accept", "application/vnd.github+json");
            connection.setRequestProperty("User-Agent", "Bangladesh-Affairs-Android");
            if (connection.getResponseCode() != 200) throw new IOException("Release metadata unavailable");
            try (InputStream input = connection.getInputStream(); ByteArrayOutputStream data = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[4096];
                for (int read; (read = input.read(buffer)) != -1;) {
                    if (data.size() + read > MAX_BYTES) throw new IOException("Release metadata exceeds limit");
                    data.write(buffer, 0, read);
                }
                return latestFrom(new String(data.toByteArray(), StandardCharsets.UTF_8));
            }
        } finally {
            connection.disconnect();
        }
    }

    static long versionRank(String version) {
        if (version == null || !VERSION.matcher(version).matches()) return -1;
        String[] parts = version.split("\\.");
        long result = 0;
        for (int i = 0; i < 3; i++) result = result * 1_000_000 + (i < parts.length ? Integer.parseInt(parts[i]) : 0);
        return result;
    }

    static ReleaseUpdate latestFrom(String response) throws JSONException {
        JSONArray releases = new JSONArray(response);
        ReleaseUpdate latest = null;
        long best = -1;
        for (int i = 0; i < releases.length(); i++) {
            JSONObject release = releases.optJSONObject(i);
            if (release == null || release.optBoolean("draft", true) || release.optBoolean("prerelease", true)) continue;
            String tag = release.optString("tag_name");
            if (!tag.startsWith(PREFIX)) continue;
            String version = tag.substring(PREFIX.length());
            long rank = versionRank(version);
            if (rank <= best) continue;
            String download = "https://github.com/" + REPOSITORY + "/releases/download/" + tag + "/" + APK;
            JSONArray assets = release.optJSONArray("assets");
            if (assets == null) continue;
            for (int j = 0; j < assets.length(); j++) {
                JSONObject asset = assets.optJSONObject(j);
                if (asset != null && APK.equals(asset.optString("name")) && "uploaded".equals(asset.optString("state"))
                        && asset.optLong("size", 0) > 0 && download.equals(asset.optString("browser_download_url"))) {
                    latest = new ReleaseUpdate(version, download);
                    best = rank;
                    break;
                }
            }
        }
        return latest;
    }
}
