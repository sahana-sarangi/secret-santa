package santa;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Random;

/**
 * The web server for the Secret Santa app. It answers the API requests described in
 * {@link Api} and serves the frontend's files (HTML, JavaScript, CSS) from a folder.
 */
public final class SantaServer {

  private SantaServer() {} // not meant to be instantiated

  /**
   * Starts the app on port 8080, or on the port given as the first argument, serving the
   * frontend from the folder "web" in the current directory.
   *
   * @param args optionally, a port number as the first element; not null
   * @throws IOException if the server can't be started, for example because the port is in
   *     use
   */
  public static void main(String[] args) throws IOException {
    int port = portFrom(args);
    Api api = new Api(new Exchange(), new Random());
    HttpServer server = start(port, Path.of("web"), api);
    System.out.println(
        "Secret Santa is running at http://localhost:" + server.getAddress().getPort());
  }

  /**
   * Returns the port the server should use.
   *
   * @param args the command-line arguments; not null
   * @return the first argument as a number if there is one, otherwise 8080
   * @throws NumberFormatException if the first argument is not a whole number
   */
  public static int portFrom(String[] args) {
    return args.length > 0 ? Integer.parseInt(args[0]) : 8080;
  }

  /**
   * Starts a server in the background.
   *
   * @param port the port to listen on, or 0 to let the system choose a free port
   * @param webDir the folder holding the frontend's files; not null
   * @param api the API that handles requests to the paths it knows; not null
   * @return the running server, which the caller can stop with {@code stop(0)}; never null
   * @throws IOException if the server can't be started
   * @effects starts a server that sends requests for API paths to {@code api} and answers
   *     other GET requests with the matching file in {@code webDir} ("/" means index.html),
   *     or a 404 response if there is no such file inside {@code webDir}
   */
  public static HttpServer start(int port, Path webDir, Api api) throws IOException {
    HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
    Path root = webDir.toAbsolutePath().normalize();
    server.createContext("/", http -> handle(http, root, api));
    // The default executor handles one request at a time, so the Exchange (which is not
    // thread-safe) is never used by two requests at once.
    server.setExecutor(null);
    server.start();
    return server;
  }

  /** Answers one HTTP request. */
  private static void handle(HttpExchange http, Path root, Api api) throws IOException {
    try {
      String method = http.getRequestMethod();
      String path = http.getRequestURI().getPath();
      if (Api.isApiPath(path)) {
        Api.Response response;
        try {
          Map<String, String> params = Api.parseParams(http.getRequestURI().getRawQuery());
          String body = new String(http.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
          params.putAll(Api.parseParams(body));
          response = api.handle(method, path, params);
        } catch (IllegalArgumentException e) { // badly encoded parameters
          response = new Api.Response(400, "{\"error\":\"Badly encoded parameters\"}");
        }
        send(http, response.status(), "application/json; charset=utf-8",
            response.body().getBytes(StandardCharsets.UTF_8));
      } else if (!method.equals("GET")) {
        sendText(http, 405, "Only GET requests are allowed for files");
      } else {
        Path file = root.resolve(path.equals("/") ? "index.html" : path.substring(1)).normalize();
        if (file.startsWith(root) && Files.isRegularFile(file)) {
          send(http, 200, contentType(file), Files.readAllBytes(file));
        } else {
          sendText(http, 404, "Not found");
        }
      }
    } finally {
      http.close();
    }
  }

  /** Returns the content type to send for a file, based on its extension. */
  private static String contentType(Path file) {
    String name = file.getFileName().toString();
    if (name.endsWith(".html")) {
      return "text/html; charset=utf-8";
    } else if (name.endsWith(".js")) {
      return "text/javascript; charset=utf-8";
    } else if (name.endsWith(".css")) {
      return "text/css; charset=utf-8";
    } else if (name.endsWith(".png")) {
      return "image/png";
    } else if (name.endsWith(".otf")) {
      return "font/otf";
    } else {
      return "application/octet-stream";
    }
  }

  /** Sends a plain-text response. */
  private static void sendText(HttpExchange http, int status, String text) throws IOException {
    send(http, status, "text/plain; charset=utf-8", text.getBytes(StandardCharsets.UTF_8));
  }

  /** Sends a response with the given status, content type, and body. */
  private static void send(HttpExchange http, int status, String type, byte[] body)
      throws IOException {
    http.getResponseHeaders().set("Content-Type", type);
    // For HttpServer, a length of 0 means "unknown length", and -1 means "no body".
    http.sendResponseHeaders(status, body.length == 0 ? -1 : body.length);
    try (OutputStream out = http.getResponseBody()) {
      out.write(body);
    }
  }
}
