package request;

import java.util.HashMap;
import java.util.Map;

public class ParsedRequest {

    private String path;
    private Map<String, String> queryMap = new HashMap<>();
    private Map<String, String> headerMap = new HashMap<>();
    private Map<String, String> cookieMap = new HashMap<>();

    private String method;
    private String body;
    private String remoteAddress;

    public String getQueryParam(String key) {
        return queryMap.get(key);
    }

    public String getHeaderValue(String key) {
        String direct = headerMap.get(key);
        if (direct != null) return direct;
        return headerMap.entrySet().stream()
                .filter(entry -> entry.getKey().equalsIgnoreCase(key))
                .map(Map.Entry::getValue)
                .findFirst().orElse(null);
    }

    public void setQueryParam(String key, String value) {
        this.queryMap.put(key, value);
    }

    public void setHeaderValue(String key, String value) {
        this.headerMap.put(key, value);
        // Keep the cookie map in sync whenever a Cookie header is set, so callers
        // can use getCookieValue regardless of how the request was constructed.
        if ("cookie".equalsIgnoreCase(key) && value != null) {
            for (String part : value.split(";")) {
                String p = part.trim();
                if (p.isEmpty()) {
                    continue;
                }
                String[] kv = p.split("=", 2); // split on first '=' only
                this.cookieMap.put(kv[0].trim(), kv.length > 1 ? kv[1].trim() : "");
            }
        }
    }

    public void setPath(String path) {
        this.path = path;
    }

    public void setMethod(String method) {
        this.method = method;
    }

    public String getPath() {
        return path;
    }

    public String getMethod() {
        return method;
    }

    public String getBody() {
        return body;
    }

    public void setBody(String body) {
        this.body = body;
    }

    public void setCookieValue(String key, String value) {
        this.cookieMap.put(key, value);
    }

    public String getCookieValue(String key) {
        return cookieMap.get(key);
    }

    public void setRemoteAddress(String remoteAddress) {
        this.remoteAddress = remoteAddress;
    }

    public String getClientIp() {
        String forwarded = getHeaderValue("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            String first = forwarded.split(",", 2)[0].trim();
            if (!first.isEmpty()) return first;
        }
        return remoteAddress == null || remoteAddress.isBlank() ? "unknown" : remoteAddress;
    }
}
