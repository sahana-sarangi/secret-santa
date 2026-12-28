package santa;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import santa.Preference.Kind;

public class PreferenceTest {

  @Test
  public void testConstructorStoresFields() {
    Preference p = new Preference("Alex", "Sam", Kind.PREFER);
    assertEquals("Alex", p.giver());
    assertEquals("Sam", p.receiver());
    assertEquals(Kind.PREFER, p.kind());

    Preference q = new Preference("Sam", "Alex", Kind.AVOID);
    assertEquals("Sam", q.giver());
    assertEquals("Alex", q.receiver());
    assertEquals(Kind.AVOID, q.kind());
  }

  @Test
  public void testConstructorRejectsNulls() {
    assertThrows(IllegalArgumentException.class, () -> new Preference(null, "Sam", Kind.PREFER));
    assertThrows(IllegalArgumentException.class, () -> new Preference("Alex", null, Kind.AVOID));
    assertThrows(IllegalArgumentException.class, () -> new Preference("Alex", "Sam", null));
  }

  @Test
  public void testConstructorRejectsSamePerson() {
    assertThrows(IllegalArgumentException.class,
        () -> new Preference("Alex", "Alex", Kind.PREFER));
    assertThrows(IllegalArgumentException.class,
        () -> new Preference("Sam", "Sam", Kind.AVOID));
  }

  @Test
  public void testIsSatisfiedByPrefer() {
    Preference p = new Preference("Alex", "Sam", Kind.PREFER);
    assertTrue(p.isSatisfiedBy("Sam"));
    assertFalse(p.isSatisfiedBy("Jordan"));
  }

  @Test
  public void testIsSatisfiedByAvoid() {
    Preference p = new Preference("Alex", "Sam", Kind.AVOID);
    assertFalse(p.isSatisfiedBy("Sam"));
    assertTrue(p.isSatisfiedBy("Jordan"));
  }

  @Test
  public void testParseValid() {
    assertEquals(Kind.PREFER, Kind.parse("prefer"));
    assertEquals(Kind.PREFER, Kind.parse("PREFER"));
    assertEquals(Kind.AVOID, Kind.parse("avoid"));
    assertEquals(Kind.AVOID, Kind.parse("Avoid"));
  }

  @Test
  public void testParseInvalid() {
    assertThrows(IllegalArgumentException.class, () -> Kind.parse(null));
    assertThrows(IllegalArgumentException.class, () -> Kind.parse("maybe"));
    assertThrows(IllegalArgumentException.class, () -> Kind.parse(""));
  }

  @Test
  public void testLabel() {
    assertEquals("prefer", Kind.PREFER.label());
    assertEquals("avoid", Kind.AVOID.label());
  }

}
