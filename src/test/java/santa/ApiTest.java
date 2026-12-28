package santa;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Map;
import java.util.Random;
import org.junit.Before;
import org.junit.Test;

public class ApiTest {

  private static final String EMPTY_GROUP = "{\"people\":[],\"preferences\":[],\"drawn\":false}";

  private Exchange exchange;
  private Api api;

  @Before
  public void setUp() {
    exchange = new Exchange();
    api = new Api(exchange, new Random(331));
  }

  private Api.Response get(String path, Map<String, String> params) {
    return api.handle("GET", path, params);
  }

  private Api.Response post(String path, Map<String, String> params) {
    return api.handle("POST", path, params);
  }

  private static void assertResponse(int status, String body, Api.Response r) {
    assertEquals(status, r.status());
    assertEquals(body, r.body());
  }

  // ---------------------------------------------------------------- routing

  @Test
  public void testIsApiPath() {
    assertTrue(Api.isApiPath("/group"));
    assertTrue(Api.isApiPath("/removePreference"));
    assertFalse(Api.isApiPath("/"));
    assertFalse(Api.isApiPath("/index.html"));
  }

  @Test
  public void testUnknownPath() {
    assertResponse(404, "{\"error\":\"Unknown request /nope\"}", get("/nope", Map.of()));
    assertResponse(404, "{\"error\":\"Unknown request /\"}", post("/", Map.of()));
  }

  @Test
  public void testWrongMethod() {
    assertResponse(405, "{\"error\":\"/group must be a GET request\"}",
        post("/group", Map.of()));
    assertResponse(405, "{\"error\":\"/addPerson must be a POST request\"}",
        get("/addPerson", Map.of("name", "Alex")));
    assertEquals(405, post("/wishlist", Map.of()).status());
    assertEquals(405, post("/recipient", Map.of()).status());
    assertEquals(0, exchange.getPeople().size()); // the wrong-method request added nobody
  }

  // ---------------------------------------------------------------- group

  @Test
  public void testGroupEmptyAndWithData() {
    assertResponse(200, EMPTY_GROUP, get("/group", Map.of()));
    exchange.addPerson("Alex");
    exchange.addPerson("Sam");
    exchange.addPreference("Alex", "Sam", Preference.Kind.PREFER);
    assertResponse(200,
        "{\"people\":[\"Alex\",\"Sam\"],\"preferences\":"
            + "[{\"giver\":\"Alex\",\"receiver\":\"Sam\",\"kind\":\"prefer\"}],\"drawn\":false}",
        get("/group", Map.of()));
  }

  @Test
  public void testAddPerson() {
    assertResponse(200, "{\"people\":[\"Alex\"],\"preferences\":[],\"drawn\":false}",
        post("/addPerson", Map.of("name", "Alex")));
    assertResponse(200, "{\"people\":[\"Alex\",\"Sam\"],\"preferences\":[],\"drawn\":false}",
        post("/addPerson", Map.of("name", "  Sam  "))); // trimmed
  }

  @Test
  public void testAddPersonErrors() {
    assertResponse(400, "{\"error\":\"Missing parameter name\"}", post("/addPerson", Map.of()));
    post("/addPerson", Map.of("name", "Alex"));
    assertResponse(400, "{\"error\":\"Alex has already joined\"}",
        post("/addPerson", Map.of("name", "Alex")));
    assertResponse(400, "{\"error\":\"Enter a name\"}", post("/addPerson", Map.of("name", " ")));
  }

  @Test
  public void testRemovePerson() {
    post("/addPerson", Map.of("name", "Alex"));
    post("/addPerson", Map.of("name", "Sam"));
    assertResponse(200, "{\"people\":[\"Sam\"],\"preferences\":[],\"drawn\":false}",
        post("/removePerson", Map.of("name", "Alex")));
    assertResponse(400, "{\"error\":\"Alex isn't in the group\"}",
        post("/removePerson", Map.of("name", "Alex")));
  }

  @Test
  public void testAddAndRemovePreference() {
    post("/addPerson", Map.of("name", "Alex"));
    post("/addPerson", Map.of("name", "Sam"));
    post("/addPerson", Map.of("name", "Jordan"));
    post("/addPreference", Map.of("giver", "Alex", "receiver", "Sam", "kind", "prefer"));
    assertResponse(200,
        "{\"people\":[\"Alex\",\"Sam\",\"Jordan\"],\"preferences\":["
            + "{\"giver\":\"Alex\",\"receiver\":\"Sam\",\"kind\":\"prefer\"},"
            + "{\"giver\":\"Alex\",\"receiver\":\"Jordan\",\"kind\":\"avoid\"}],\"drawn\":false}",
        post("/addPreference", Map.of("giver", "Alex", "receiver", "Jordan", "kind", "avoid")));
    assertResponse(200,
        "{\"people\":[\"Alex\",\"Sam\",\"Jordan\"],\"preferences\":["
            + "{\"giver\":\"Alex\",\"receiver\":\"Jordan\",\"kind\":\"avoid\"}],\"drawn\":false}",
        post("/removePreference", Map.of("giver", "Alex", "receiver", "Sam")));
  }

  @Test
  public void testPreferenceErrors() {
    post("/addPerson", Map.of("name", "Alex"));
    post("/addPerson", Map.of("name", "Sam"));
    assertResponse(400, "{\"error\":\"Preference kind must be \\\"prefer\\\" or \\\"avoid\\\"\"}",
        post("/addPreference", Map.of("giver", "Alex", "receiver", "Sam", "kind", "love")));
    assertResponse(400, "{\"error\":\"Missing parameter kind\"}",
        post("/addPreference", Map.of("giver", "Alex", "receiver", "Sam")));
    assertResponse(400, "{\"error\":\"You can't have a preference about yourself\"}",
        post("/addPreference", Map.of("giver", "Alex", "receiver", "Alex", "kind", "prefer")));
    assertResponse(400, "{\"error\":\"There's no preference from Alex about Sam\"}",
        post("/removePreference", Map.of("giver", "Alex", "receiver", "Sam")));
  }

  // ---------------------------------------------------------------- wishlists

  @Test
  public void testWishlistRequests() {
    post("/addPerson", Map.of("name", "Alex"));
    assertResponse(200, "{\"items\":[]}", get("/wishlist", Map.of("name", "Alex")));
    assertResponse(200, "{\"items\":[\"socks\"]}",
        post("/addWish", Map.of("name", "Alex", "item", "socks")));
    assertResponse(200, "{\"items\":[\"socks\",\"cocoa\"]}",
        post("/addWish", Map.of("name", "Alex", "item", " cocoa ")));
    assertResponse(200, "{\"items\":[\"cocoa\"]}",
        post("/removeWish", Map.of("name", "Alex", "index", "0")));
    assertResponse(200, "{\"items\":[\"cocoa\"]}", get("/wishlist", Map.of("name", "Alex")));
  }

  @Test
  public void testWishlistErrors() {
    post("/addPerson", Map.of("name", "Alex"));
    assertResponse(400, "{\"error\":\"Sam isn't in the group\"}",
        get("/wishlist", Map.of("name", "Sam")));
    assertResponse(400, "{\"error\":\"Enter a gift idea\"}",
        post("/addWish", Map.of("name", "Alex", "item", "")));
    assertResponse(400, "{\"error\":\"index must be a whole number\"}",
        post("/removeWish", Map.of("name", "Alex", "index", "first")));
    assertResponse(400, "{\"error\":\"Missing parameter index\"}",
        post("/removeWish", Map.of("name", "Alex")));
    assertResponse(400, "{\"error\":\"There's no wishlist item number 3\"}",
        post("/removeWish", Map.of("name", "Alex", "index", "3")));
  }

  // ---------------------------------------------------------------- draw / recipient / reset

  @Test
  public void testDrawRecipientReset() {
    post("/addPerson", Map.of("name", "Alex"));
    post("/addPerson", Map.of("name", "Sam"));
    post("/addWish", Map.of("name", "Sam", "item", "socks"));
    post("/addPreference", Map.of("giver", "Alex", "receiver", "Sam", "kind", "prefer"));
    assertResponse(200, "{\"satisfied\":1,\"total\":1}", post("/draw", Map.of()));
    assertResponse(200, "{\"receiver\":\"Sam\",\"wishlist\":[\"socks\"]}",
        get("/recipient", Map.of("name", "Alex")));
    assertResponse(200, "{\"receiver\":\"Alex\",\"wishlist\":[]}",
        get("/recipient", Map.of("name", "Sam")));
    assertTrue(get("/group", Map.of()).body().endsWith("\"drawn\":true}"));
    assertResponse(200,
        "{\"people\":[\"Alex\",\"Sam\"],\"preferences\":"
            + "[{\"giver\":\"Alex\",\"receiver\":\"Sam\",\"kind\":\"prefer\"}],\"drawn\":false}",
        post("/reset", Map.of()));
  }


  @Test
  public void testDrawAndRecipientErrors() {
    assertResponse(400, "{\"error\":\"At least 2 people need to join before drawing names\"}",
        post("/draw", Map.of()));
    post("/addPerson", Map.of("name", "Alex"));
    post("/addPerson", Map.of("name", "Sam"));
    assertResponse(400, "{\"error\":\"Names haven't been drawn yet\"}",
        get("/recipient", Map.of("name", "Alex")));
    post("/draw", Map.of());
    assertResponse(400,
        "{\"error\":\"Names have already been drawn. Reset to make changes.\"}",
        post("/draw", Map.of()));
    assertResponse(400, "{\"error\":\"Missing parameter name\"}", get("/recipient", Map.of()));
  }



  // ---------------------------------------------------------------- parseParams

  @Test
  public void testParseParamsEmpty() {
    assertEquals(Map.of(), Api.parseParams(null));
    assertEquals(Map.of(), Api.parseParams(""));
    assertEquals(Map.of(), Api.parseParams("&&"));
  }

  @Test
  public void testParseParamsOne() {
    assertEquals(Map.of("name", "Sahana"), Api.parseParams("name=Sahana"));
    assertEquals(Map.of("flag", ""), Api.parseParams("flag"));
    assertEquals(Map.of("", "x"), Api.parseParams("=x"));
  }

  @Test
  public void testParseParamsMany() {
    assertEquals(Map.of("name", "Sahana", "item", "fuzzy socks!"),
        Api.parseParams("name=Sahana&item=fuzzy+socks%21"));
    assertEquals(Map.of("a", "1", "b", "2"), Api.parseParams("a=1&&b=2"));
    assertEquals(Map.of("a", "2"), Api.parseParams("a=1&a=2")); // last value wins
    assertEquals(Map.of("x", "a=b"), Api.parseParams("x=a%3Db"));
  }

  @Test
  public void testParseParamsBadEncoding() {
    assertThrows(IllegalArgumentException.class, () -> Api.parseParams("name=%zz"));
  }
}
