package santa;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Turns HTTP requests into calls on an {@link Exchange} and turns the results into JSON
 * responses. This class does no networking itself ({@link SantaServer} does that), so it can
 * be tested directly.
 *
 * <p>Requests ({@code name}, {@code giver}, {@code receiver}, and {@code item} are strings;
 * {@code index} is a whole number; {@code kind} is "prefer" or "avoid"):
 *
 * <ul>
 *   <li>GET /group &rarr; the group state
 *   <li>POST /addPerson (name) &rarr; the group state
 *   <li>POST /removePerson (name) &rarr; the group state
 *   <li>POST /addPreference (giver, receiver, kind) &rarr; the group state
 *   <li>POST /removePreference (giver, receiver) &rarr; the group state
 *   <li>GET /wishlist (name) &rarr; {"items": [...]}
 *   <li>POST /addWish (name, item) &rarr; {"items": [...]}
 *   <li>POST /removeWish (name, index) &rarr; {"items": [...]}
 *   <li>POST /draw &rarr; {"satisfied": n, "total": m}
 *   <li>GET /recipient (name) &rarr; {"receiver": "...", "wishlist": [...]}
 *   <li>POST /reset &rarr; the group state
 * </ul>
 *
 * <p>The group state is {"people": [...], "preferences": [{"giver": "...", "receiver":
 * "...", "kind": "prefer"}, ...], "drawn": true/false}. Errors have the form {"error":
 * "message"}, with status 400 for a bad request, 404 for an unknown path, and 405 for the
 * wrong method.
 */
public final class Api {

  // Api is not an ADT with abstract state of its own: it just forwards to exchange.
  // RI: exchange and random are not null.

  /**
   * An HTTP response.
   *
   * @param status the HTTP status code
   * @param body the JSON body; not null
   */
  public record Response(int status, String body) {}

  private static final Set<String> PATHS =
      Set.of(
          "/group",
          "/addPerson",
          "/removePerson",
          "/addPreference",
          "/removePreference",
          "/wishlist",
          "/addWish",
          "/removeWish",
          "/draw",
          "/recipient",
          "/reset");

  private final Exchange exchange;
  private final Random random;

  /**
   * Creates an API for an exchange.
   *
   * @param exchange the exchange that requests read and change; not null
   * @param random the randomness used when drawing names; not null
   */
  public Api(Exchange exchange, Random random) {
    this.exchange = exchange;
    this.random = random;
  }

  /**
   * Returns whether a path is one of the API's requests.
   *
   * @param path the path part of a URL, such as "/group"; not null
   * @return true if {@code path} is one of the paths listed in the class documentation
   */
  public static boolean isApiPath(String path) {
    return PATHS.contains(path);
  }

  /**
   * Handles one request.
   *
   * @param method the HTTP method, such as "GET" or "POST"; not null
   * @param path the path part of the URL, such as "/group"; not null
   * @param params the request's parameters; not null
   * @return the response described in the class documentation; never null
   * @modifies the exchange, for POST requests that succeed
   * @effects carries out the request on the exchange, as described in the class documentation
   */
  public Response handle(String method, String path, Map<String, String> params) {
    if (!isApiPath(path)) {
      return new Response(404, error("Unknown request " + path));
    }
    String expected = path.equals("/group") || path.equals("/wishlist")
        || path.equals("/recipient") ? "GET" : "POST";
    if (!method.equals(expected)) {
      return new Response(405, error(path + " must be a " + expected + " request"));
    }
    try {
      return new Response(200, perform(path, params));
    } catch (IllegalArgumentException | IllegalStateException e) {
      return new Response(400, error(e.getMessage()));
    }
  }

  /** Carries out a request whose path and method are valid, and returns the JSON body. */
  private String perform(String path, Map<String, String> params) {
    switch (path) {
      case "/addPerson":
        exchange.addPerson(param(params, "name"));
        return groupJson();
      case "/removePerson":
        exchange.removePerson(param(params, "name"));
        return groupJson();
      case "/addPreference":
        exchange.addPreference(
            param(params, "giver"),
            param(params, "receiver"),
            Preference.Kind.parse(param(params, "kind")));
        return groupJson();
      case "/removePreference":
        exchange.removePreference(param(params, "giver"), param(params, "receiver"));
        return groupJson();
      case "/wishlist":
        return wishlistJson(param(params, "name"));
      case "/addWish": {
        String name = param(params, "name");
        exchange.addWish(name, param(params, "item"));
        return wishlistJson(name);
      }
      case "/removeWish": {
        String name = param(params, "name");
        exchange.removeWish(name, indexParam(params));
        return wishlistJson(name);
      }
      case "/draw": {
        int satisfied = exchange.drawNames(random);
        int total = exchange.getPreferences().size();
        return "{\"satisfied\":" + satisfied + ",\"total\":" + total + "}";
      }
      case "/recipient": {
        String receiver = exchange.getRecipient(param(params, "name"));
        return "{\"receiver\":" + Json.quote(receiver)
            + ",\"wishlist\":" + Json.array(exchange.getWishlist(receiver)) + "}";
      }
      case "/reset":
        exchange.reset();
        return groupJson();
      default: // "/group", the only remaining path
        return groupJson();
    }
  }

  /** Returns the trimmed value of a parameter, or throws if it is missing. */
  private static String param(Map<String, String> params, String key) {
    String value = params.get(key);
    if (value == null) {
      throw new IllegalArgumentException("Missing parameter " + key);
    }
    return value.trim();
  }

  /** Returns the "index" parameter as a number, or throws if it is missing or not a number. */
  private static int indexParam(Map<String, String> params) {
    String text = param(params, "index");
    try {
      return Integer.parseInt(text);
    } catch (NumberFormatException e) {
      throw new IllegalArgumentException("index must be a whole number");
    }
  }

  /** Returns the group state as JSON. */
  private String groupJson() {
    StringBuilder prefs = new StringBuilder("[");
    List<Preference> all = exchange.getPreferences();
    for (int i = 0; i < all.size(); i++) {
      Preference p = all.get(i);
      if (i > 0) {
        prefs.append(',');
      }
      prefs.append("{\"giver\":").append(Json.quote(p.giver()))
          .append(",\"receiver\":").append(Json.quote(p.receiver()))
          .append(",\"kind\":").append(Json.quote(p.kind().label())).append('}');
    }
    prefs.append(']');
    return "{\"people\":" + Json.array(exchange.getPeople())
        + ",\"preferences\":" + prefs
        + ",\"drawn\":" + exchange.isDrawn() + "}";
  }

  /** Returns a wishlist as JSON. */
  private String wishlistJson(String name) {
    return "{\"items\":" + Json.array(exchange.getWishlist(name)) + "}";
  }

  /** Returns an error body as JSON. */
  private static String error(String message) {
    return "{\"error\":" + Json.quote(message) + "}";
  }

  /**
   * Parses URL-encoded parameters, the format used both in a URL's query string and in the
   * body of a form POST.
   *
   * @param encoded text such as "name=Sahana&amp;item=fuzzy+socks"; may be null or empty
   * @return a new map from each parameter name to its decoded value. A piece with no "="
   *     maps to the empty string, empty pieces are ignored, and if a name appears more than
   *     once the last value wins. Never null.
   */
  public static Map<String, String> parseParams(String encoded) {
    Map<String, String> result = new HashMap<>();
    if (encoded == null) {
      return result;
    }
    for (String piece : encoded.split("&")) {
      if (piece.isEmpty()) {
        continue;
      }
      int eq = piece.indexOf('=');
      String key = eq < 0 ? piece : piece.substring(0, eq);
      String value = eq < 0 ? "" : piece.substring(eq + 1);
      result.put(decode(key), decode(value));
    }
    return result;
  }

  /** Decodes one URL-encoded string. */
  private static String decode(String text) {
    return URLDecoder.decode(text, StandardCharsets.UTF_8);
  }
}
