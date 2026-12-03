package com.astra.sirius.browser;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.UUID;

/** Local catalog of user-installed HTTPS website tools. */
public final class WebToolCatalog {
    private static final String PREFS = "liastralex_web_tools";
    private static final String KEY_TOOLS = "items";

    public static final class Tool {
        public final String id;
        public final String name;
        public final String url;
        public final String host;

        Tool(String id, String name, String url, String host) {
            this.id = id;
            this.name = name;
            this.url = url;
            this.host = host;
        }

        @Override public String toString() { return name + "  ·  " + host; }
    }

    private final SharedPreferences preferences;

    public WebToolCatalog(Context context) {
        preferences = context.getApplicationContext()
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public ArrayList<Tool> getAll() {
        ArrayList<Tool> result = new ArrayList<>();
        try {
            JSONArray items = new JSONArray(preferences.getString(KEY_TOOLS, "[]"));
            for (int i = 0; i < items.length(); i++) {
                JSONObject item = items.optJSONObject(i);
                if (item == null) continue;
                String id = item.optString("id", "");
                String name = item.optString("name", "");
                String url = item.optString("url", "");
                String host = item.optString("host", "");
                if (!id.isEmpty() && !name.isEmpty() && isAllowedUrl(url)) {
                    result.add(new Tool(id, name, url, host));
                }
            }
        } catch (Exception ignored) { }
        return result;
    }

    public boolean add(String name, String rawUrl) {
        String cleanName = name == null ? "" : name.trim();
        String cleanUrl = normalizeHttps(rawUrl);
        if (cleanName.isEmpty() || cleanName.length() > 48 || cleanUrl == null) return false;

        Uri uri = Uri.parse(cleanUrl);
        String host = uri.getHost();
        if (host == null) return false;

        ArrayList<Tool> tools = getAll();
        for (Tool tool : tools) {
            if (tool.url.equalsIgnoreCase(cleanUrl)) return false;
        }
        if (tools.size() >= 40) return false;

        try {
            JSONArray items = new JSONArray();
            for (Tool tool : tools) items.put(toJson(tool));
            JSONObject added = new JSONObject();
            added.put("id", UUID.randomUUID().toString());
            added.put("name", cleanName);
            added.put("url", cleanUrl);
            added.put("host", host);
            items.put(added);
            return preferences.edit().putString(KEY_TOOLS, items.toString()).commit();
        } catch (Exception e) {
            return false;
        }
    }

    public boolean remove(String id) {
        if (id == null || id.isEmpty()) return false;
        try {
            JSONArray items = new JSONArray();
            boolean removed = false;
            for (Tool tool : getAll()) {
                if (tool.id.equals(id)) {
                    removed = true;
                    continue;
                }
                items.put(toJson(tool));
            }
            return removed && preferences.edit().putString(KEY_TOOLS, items.toString()).commit();
        } catch (Exception e) {
            return false;
        }
    }

    private JSONObject toJson(Tool tool) throws Exception {
        JSONObject item = new JSONObject();
        item.put("id", tool.id);
        item.put("name", tool.name);
        item.put("url", tool.url);
        item.put("host", tool.host);
        return item;
    }

    private static String normalizeHttps(String raw) {
        if (raw == null) return null;
        String value = raw.trim();
        if (value.isEmpty()) return null;
        if (!value.contains("://")) value = "https://" + value;
        Uri uri = Uri.parse(value);
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null ||
            uri.getUserInfo() != null) return null;
        return uri.toString();
    }

    private static boolean isAllowedUrl(String url) {
        return normalizeHttps(url) != null;
    }
}
