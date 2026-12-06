package com.logitrack;

import com.jayway.jsonpath.JsonPath;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

final class SessionClient implements AutoCloseable {
    private final int port;
    private final CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
    private final HttpClient http = HttpClient.newBuilder().cookieHandler(cookies).build();
    private String csrf;

    SessionClient(int port) { this.port = port; }

    HttpResponse<String> refreshCsrf() throws Exception {
        var r = request("GET", "/api/auth/csrf", null, "application/json", false);
        csrf = JsonPath.parse(r.body()).read("$.token", String.class);
        return r;
    }
    String csrf() { return csrf; }
    String sessionId() {
        return cookies.getCookieStore().getCookies().stream()
                .filter(c -> c.getName().equals("JSESSIONID")).map(HttpCookie::getValue).findFirst().orElse(null);
    }
    HttpResponse<String> login(String username, String password) throws Exception {
        refreshCsrf();
        var r = request("POST", "/api/auth/login", "username=" + URLEncoder.encode(username, StandardCharsets.UTF_8)
                + "&password=" + URLEncoder.encode(password, StandardCharsets.UTF_8),
                "application/x-www-form-urlencoded", true);
        if (r.statusCode() == 204) refreshCsrf();
        return r;
    }
    HttpResponse<String> call(String method, String path, String body) throws Exception {
        return request(method, path, body, "application/json", true);
    }
    HttpResponse<String> withoutCsrf(String method, String path, String body) throws Exception {
        return request(method, path, body, "application/json", false);
    }
    HttpResponse<String> withCsrf(String token, String method, String path, String body) throws Exception {
        String current = csrf;
        try { csrf = token; return call(method, path, body); }
        finally { csrf = current; }
    }
    private HttpResponse<String> request(String method, String path, String body, String type, boolean token) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(10)).header("Content-Type", type);
        if (token && csrf != null) request.header("X-CSRF-TOKEN", csrf);
        return http.send(request.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }
    @Override public void close() { http.close(); }
}
