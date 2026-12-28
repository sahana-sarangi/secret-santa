package santa;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/** Starts a real server on a free port and sends it HTTP requests. */
public class SantaServerTest {

  private Path outside;
  private Path web;
  private HttpServer server;
  private String base;
  private final HttpClient client = HttpClient.newHttpClient();

  @Before
  public void setUp() throws IOException {
    outside = Files.createTempDirectory("santa-test");
    web = Files.createDirectory(outside.resolve("web"));
    Files.writeString(web.resolve("index.html"), "<p>hello</p>");
    Files.writeString(web.resolve("app.js"), "var x = 1;");
    Files.writeString(web.resolve("style.css"), "p { color: red; }");
    Files.writeString(web.resolve("notes.txt"), "notes");
    Files.writeString(web.resolve("tree.png"), "png");
    Files.writeString(web.resolve("font.otf"), "font");
    Files.writeString(web.resolve("empty.html"), "");
    Files.createDirectory(web.resolve("sub"));
    Files.writeString(outside.resolve("secret.txt"), "do not serve");
    server = SantaServer.start(0, web, new Api(new Exchange(), new Random(1)));
    base = "http://localhost:" + server.getAddress().getPort();
  }

  @After
  public void tearDown() {
    server.stop(0);
  }

  private HttpResponse<String> get(String path) throws Exception {
    HttpRequest request = HttpRequest.newBuilder(URI.create(base + path)).GET().build();
    return client.send(request, HttpResponse.BodyHandlers.ofString());
  }

  private HttpResponse<String> post(String path, String body) throws Exception {
    HttpRequest request = HttpRequest.newBuilder(URI.create(base + path))
        .header("Content-Type", "application/x-www-form-urlencoded")
        .POST(HttpRequest.BodyPublishers.ofString(body))
        .build();
    return client.send(request, HttpResponse.BodyHandlers.ofString());
  }

  private static String contentType(HttpResponse<String> r) {
    return r.headers().firstValue("Content-Type").orElse("");
  }

  @Test
  public void testServesIndexForRoot() throws Exception {
    HttpResponse<String> r = get("/");
    assertEquals(200, r.statusCode());
    assertEquals("<p>hello</p>", r.body());
    assertEquals("text/html; charset=utf-8", contentType(r));
    assertEquals("<p>hello</p>", get("/index.html").body());
  }

  @Test
  public void testContentTypes() throws Exception {
    assertEquals("text/javascript; charset=utf-8", contentType(get("/app.js")));
    assertEquals("text/css; charset=utf-8", contentType(get("/style.css")));
    assertEquals("image/png", contentType(get("/tree.png")));
    assertEquals("font/otf", contentType(get("/font.otf")));
    HttpResponse<String> other = get("/notes.txt");
    assertEquals("application/octet-stream", contentType(other));
    assertEquals("notes", other.body());
  }

  @Test
  public void testEmptyFile() throws Exception {
    HttpResponse<String> r = get("/empty.html");
    assertEquals(200, r.statusCode());
    assertEquals("", r.body());
  }

  @Test
  public void testMissingFilesAndFolders() throws Exception {
    assertEquals(404, get("/missing.html").statusCode());
    assertEquals(404, get("/sub").statusCode());
    assertEquals("Not found", get("/missing.html").body());
  }

  @Test
  public void testDoesNotServeFilesOutsideWebFolder() throws Exception {
    HttpResponse<String> r = get("/%2E%2E/secret.txt");
    assertEquals(404, r.statusCode());
  }

  @Test
  public void testPostToFileIsNotAllowed() throws Exception {
    HttpResponse<String> r = post("/index.html", "");
    assertEquals(405, r.statusCode());
    assertEquals("Only GET requests are allowed for files", r.body());
  }

  @Test
  public void testApiRequestsWithBodyAndQuery() throws Exception {
    HttpResponse<String> r = post("/addPerson", "name=Sahana");
    assertEquals(200, r.statusCode());
    assertEquals("application/json; charset=utf-8", contentType(r));
    assertEquals("{\"people\":[\"Sahana\"],\"preferences\":[],\"drawn\":false}", r.body());
    post("/addWish", "name=Sahana&item=fuzzy+socks");
    HttpResponse<String> w = get("/wishlist?name=Sahana");
    assertEquals(200, w.statusCode());
    assertEquals("{\"items\":[\"fuzzy socks\"]}", w.body());
  }


  @Test
  public void testBadlyEncodedParameters() throws Exception {
    HttpResponse<String> r = post("/addPerson", "name=%zz");
    assertEquals(400, r.statusCode());
    assertEquals("{\"error\":\"Badly encoded parameters\"}", r.body());
  }

  @Test
  public void testPortFrom() {
    assertEquals(8080, SantaServer.portFrom(new String[0]));
    assertEquals(9000, SantaServer.portFrom(new String[] {"9000"}));
    assertThrows(NumberFormatException.class, () -> SantaServer.portFrom(new String[] {"x"}));
  }

  @Test
  public void testMainStartsServer() throws Exception {
    // Port 0 lets the system pick a free port. The server keeps running until the test
    // runner exits.
    java.io.PrintStream original = System.out;
    java.io.ByteArrayOutputStream captured = new java.io.ByteArrayOutputStream();
    System.setOut(new java.io.PrintStream(captured, true, "UTF-8"));
    try {
      SantaServer.main(new String[] {"0"});
    } finally {
      System.setOut(original);
    }
    assertTrue(captured.toString("UTF-8").startsWith("Secret Santa is running at http://localhost:"));
  }
}
