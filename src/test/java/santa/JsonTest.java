package santa;

import static org.junit.Assert.assertEquals;

import java.util.List;
import org.junit.Test;

public class JsonTest {

  @Test
  public void testQuotePlainText() {
    assertEquals("\"\"", Json.quote(""));
    assertEquals("\"a\"", Json.quote("a"));
    assertEquals("\"fuzzy socks\"", Json.quote("fuzzy socks"));
  }

  @Test
  public void testQuoteEscapesQuoteAndBackslash() {
    assertEquals("\"say \\\"hi\\\"\"", Json.quote("say \"hi\""));
    assertEquals("\"a\\\\b\"", Json.quote("a\\b"));
  }

  @Test
  public void testQuoteEscapesControlCharacters() {
    assertEquals("\"line1\\nline2\"", Json.quote("line1\nline2"));
    assertEquals("\"a\\u0009b\"", Json.quote("a\tb"));
    assertEquals("\"\\u0001\"", Json.quote("\u0001"));
  }


  @Test
  public void testArrayEmpty() {
    assertEquals("[]", Json.array(List.of()));
  }

  @Test
  public void testArrayOne() {
    assertEquals("[\"socks\"]", Json.array(List.of("socks")));
  }

  @Test
  public void testArrayMany() {
    assertEquals("[\"a\",\"b\",\"c\"]", Json.array(List.of("a", "b", "c")));
    assertEquals("[\"x\\\"y\",\"z\"]", Json.array(List.of("x\"y", "z")));
  }
}
