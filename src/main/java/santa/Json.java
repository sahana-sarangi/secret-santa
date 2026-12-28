package santa;

import java.util.List;

/** Helpers for writing the small JSON responses the server sends. */
public final class Json {

  private Json() {} // not meant to be instantiated

  /**
   * Converts a string into a JSON string literal.
   *
   * @param text the string to convert; not null
   * @return {@code text} surrounded by double quotes, with double quotes, backslashes, and
   *     control characters (code points below 0x20) escaped so that the result is valid JSON;
   *     never null
   */
  public static String quote(String text) {
    StringBuilder sb = new StringBuilder("\"");
    for (int i = 0; i < text.length(); i++) {
      char c = text.charAt(i);
      if (c == '"') {
        sb.append("\\\"");
      } else if (c == '\\') {
        sb.append("\\\\");
      } else if (c == '\n') {
        sb.append("\\n");
      } else if (c < 0x20) {
        sb.append(String.format("\\u%04x", (int) c));
      } else {
        sb.append(c);
      }
    }
    return sb.append('"').toString();
  }

  /**
   * Converts a list of strings into a JSON array of strings.
   *
   * @param items the strings to convert; not null and containing no nulls
   * @return a JSON array containing {@code quote(s)} for each s in {@code items}, in order;
   *     never null
   */
  public static String array(List<String> items) {
    StringBuilder sb = new StringBuilder("[");
    for (int i = 0; i < items.size(); i++) {
      if (i > 0) {
        sb.append(',');
      }
      sb.append(quote(items.get(i)));
    }
    return sb.append(']').toString();
  }
}
