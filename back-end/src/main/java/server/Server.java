package server;

import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import handler.AuthFilter;
import handler.HandlerFactory;
import handler.GsonTool;
import handler.StatusCodes;
import request.ParsedRequest;
import response.HttpResponseBuilder;
import response.RestApiAppResponse;
import service.RoutineScheduler;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.ByteArrayOutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public class Server {

    static final int MAX_BODY_BYTES = 1024 * 1024;

    // Paths that do NOT require an authenticated session.
    private static final Set<String> PUBLIC_PATHS = Set.of(
            "/", "/health",
            "/login", "/auth/login",
            "/createUser", "/auth/createUser", "/auth/register",
            "/logout", "/auth/logout",
            "/auth/whoami", "/auth/me",
            "/plaid/webhook");

    public static void main(String[] args) throws IOException {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "1299"));
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        System.out.println("HTTP server started on port " + port);

        server.createContext("/", new GenericHandler());
        server.setExecutor(new ThreadPoolExecutor(16, 16, 0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(100), new ThreadPoolExecutor.CallerRunsPolicy()));
        server.start();

        // Apply recurring monthly "set aside" routines in the background.
        new RoutineScheduler().start();
        System.out.println("Routine scheduler started");
    }

    static class GenericHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            // Allow the deployed frontend origin to be configured; default to CRA dev.
            String origin = System.getenv().getOrDefault("APP_ORIGIN", "http://localhost:3000");
            addSecurityHeaders(exchange);

            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.getResponseHeaders().add("Access-Control-Allow-Origin", origin);
                exchange.getResponseHeaders().add("Access-Control-Allow-Credentials", "true");
                exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "GET,POST,PUT,DELETE,OPTIONS");
                exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type, Cookie, Authorization");
                exchange.getResponseHeaders().add("Vary", "Origin");
                exchange.sendResponseHeaders(204, -1);
                return;
            }

            String path = exchange.getRequestURI().getPath();
            String method = exchange.getRequestMethod();

            // Single-service deploy: anything that isn't an API path is the bundled SPA.
            if (!isApiPath(path)) {
                serveStatic(exchange, path);
                return;
            }

            Map<String, List<String>> headers = exchange.getRequestHeaders();

            // CORS headers go on first so a cross-origin SPA can read the 413 below.
            exchange.getResponseHeaders().add("Access-Control-Allow-Origin", origin);
            exchange.getResponseHeaders().add("Access-Control-Allow-Credentials", "true");
            exchange.getResponseHeaders().add("Vary", "Origin");

            long contentLength = -1;
            try {
                String value = exchange.getRequestHeaders().getFirst("Content-Length");
                if (value != null) contentLength = Long.parseLong(value);
            } catch (NumberFormatException ignore) { }
            String body;
            try {
                body = readRequestBody(exchange.getRequestBody(), contentLength);
            } catch (RequestBodyTooLargeException e) {
                sendJsonError(exchange, 413, "Request body too large");
                return;
            }

            ParsedRequest req = new ParsedRequest();
            req.setPath(path);
            req.setMethod(method);
            if (exchange.getRemoteAddress() != null) {
                if (exchange.getRemoteAddress().getAddress() != null) {
                    req.setRemoteAddress(exchange.getRemoteAddress().getAddress().getHostAddress());
                } else {
                    req.setRemoteAddress(exchange.getRemoteAddress().getHostString());
                }
            }
            headers.forEach((key, values) -> req.setHeaderValue(key, String.join(",", values)));
            req.setBody(body);

            HttpResponseBuilder respBuilder;
            try {
                respBuilder = route(path, req);
            } catch (Throwable t) {
                // Never drop the connection on an unexpected error — return a 500 JSON.
                t.printStackTrace();
                respBuilder = new HttpResponseBuilder().setStatus(StatusCodes.SERVER_ERROR)
                        .setBody(new RestApiAppResponse<>(false, null, "Server error"));
            }

            int statusCode = 200;
            try {
                statusCode = Integer.parseInt(respBuilder.getStatus().split(" ")[0]);
            } catch (Exception ignore) { }
            if (statusCode == 500) {
                respBuilder.setBody(new RestApiAppResponse<>(false, null, "Server error"));
            }
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
            String json = GsonTool.GSON.toJson(respBuilder.getBody());
            byte[] respBytes = json.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Length", String.valueOf(respBytes.length));
            exchange.getResponseHeaders().set("Connection", "close");
            respBuilder.getHeaders().forEach((k, v) -> exchange.getResponseHeaders().add(k, v));
            exchange.sendResponseHeaders(statusCode, respBytes.length);
            OutputStream os = exchange.getResponseBody();
            os.write(respBytes);
            os.flush();
            os.close();
        }

        /** Central routing + auth gate. Non-public paths require a valid session. */
        private HttpResponseBuilder route(String path, ParsedRequest req) {
            if ("/health".equals(path)) {
                return new HttpResponseBuilder().setStatus(StatusCodes.OK)
                        .setBody(new RestApiAppResponse<>(true, null, "ok"));
            }
            if (!PUBLIC_PATHS.contains(path)) {
                AuthFilter.AuthResult auth = AuthFilter.doFilter(req);
                if (!auth.isLoggedIn) {
                    return new HttpResponseBuilder().setStatus(StatusCodes.UNAUTHORIZED)
                            .setBody(new RestApiAppResponse<>(false, null, "Authentication required"));
                }
            }
            return HandlerFactory.getHandler(req).handleRequest(req);
        }

        // Exact API endpoints — a bare path that *is* the API.
        private static final Set<String> API_EXACT = Set.of(
                "/health", "/login", "/logout", "/createUser",
                "/getTransactions", "/transactions", "/deposit", "/withdraw",
                "/createDeposit", "/createWithdraw", "/transfer", "/transferGoals",
                "/savings", "/getSavings", "/balance", "/financing", "/repay");

        // Prefix groups — API only when followed by a sub-path. This is what lets
        // bare "/accounts" and "/goals" (which are ALSO client-side SPA routes)
        // fall through to index.html instead of 404-ing on the API. Without it, a
        // page refresh or nav to /accounts or /goals hits a non-existent handler.
        private static final String[] API_PREFIX_GROUPS = {
                "/auth", "/goals", "/accounts", "/routines", "/plaid", "/transactions", "/spend"
        };

        private static boolean isApiPath(String path) {
            if (API_EXACT.contains(path)) return true;
            for (String p : API_PREFIX_GROUPS) {
                if (path.startsWith(p + "/")) return true;
            }
            return false;
        }

        /** Serve the bundled React build (with SPA fallback to index.html). */
        private void serveStatic(HttpExchange exchange, String path) throws IOException {
            String staticDir = System.getenv().getOrDefault("STATIC_DIR", "");
            if (staticDir.isEmpty()) {
                byte[] b = "{\"status\":false,\"message\":\"Not found\"}"
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(404, b.length);
                try (OutputStream os = exchange.getResponseBody()) { os.write(b); }
                return;
            }
            java.nio.file.Path base = java.nio.file.Paths.get(staticDir).toAbsolutePath().normalize();
            String rel = (path == null || path.equals("/") || path.isBlank()) ? "index.html" : path.substring(1);
            java.nio.file.Path file = base.resolve(rel).normalize();
            // Path-traversal guard + SPA fallback for unknown routes.
            if (!file.startsWith(base) || !java.nio.file.Files.exists(file)
                    || java.nio.file.Files.isDirectory(file)) {
                file = base.resolve("index.html");
            }
            byte[] bytes = java.nio.file.Files.readAllBytes(file);
            String type = contentType(file.toString());
            exchange.getResponseHeaders().set("Content-Type", type);
            if (type.startsWith("text/html")) {
                exchange.getResponseHeaders().set("Content-Security-Policy",
                        "default-src 'self'; script-src 'self' https://cdn.plaid.com; "
                                + "frame-src https://cdn.plaid.com; connect-src 'self' https://*.plaid.com; "
                                + "img-src 'self' data:; style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; "
                                + "font-src 'self' https://fonts.gstatic.com; frame-ancestors 'none'");
            }
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) { os.write(bytes); }
        }

        private static String contentType(String name) {
            String n = name.toLowerCase();
            if (n.endsWith(".html")) return "text/html; charset=utf-8";
            if (n.endsWith(".js")) return "application/javascript";
            if (n.endsWith(".css")) return "text/css";
            if (n.endsWith(".json") || n.endsWith(".map")) return "application/json";
            if (n.endsWith(".svg")) return "image/svg+xml";
            if (n.endsWith(".png")) return "image/png";
            if (n.endsWith(".jpg") || n.endsWith(".jpeg")) return "image/jpeg";
            if (n.endsWith(".ico")) return "image/x-icon";
            if (n.endsWith(".woff2")) return "font/woff2";
            if (n.endsWith(".woff")) return "font/woff";
            if (n.endsWith(".txt")) return "text/plain; charset=utf-8";
            return "application/octet-stream";
        }

        private static void addSecurityHeaders(HttpExchange exchange) {
            exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
            exchange.getResponseHeaders().set("Referrer-Policy", "strict-origin-when-cross-origin");
            exchange.getResponseHeaders().set("X-Frame-Options", "DENY");
        }

        private static void sendJsonError(HttpExchange exchange, int status, String message) throws IOException {
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
            byte[] bytes = GsonTool.GSON.toJson(new RestApiAppResponse<>(false, null, message))
                    .getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        }
    }

    static String readRequestBody(InputStream input, long contentLength) throws IOException {
        if (contentLength > MAX_BODY_BYTES) throw new RequestBodyTooLargeException();
        int initialSize = contentLength > 0 ? (int) contentLength : 8192;
        ByteArrayOutputStream output = new ByteArrayOutputStream(initialSize);
        byte[] buffer = new byte[8192];
        int total = 0;
        int read;
        while ((read = input.read(buffer)) != -1) {
            total += read;
            if (total > MAX_BODY_BYTES) throw new RequestBodyTooLargeException();
            output.write(buffer, 0, read);
        }
        return output.toString(StandardCharsets.UTF_8);
    }

    static class RequestBodyTooLargeException extends IOException {
    }
}
