package santa;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.junit.Test;
import santa.Preference.Kind;

public class ExchangeTest {

  // ---------------------------------------------------------------- helpers

  /** Returns a new exchange containing the given people, in order. */
  private static Exchange make(String... names) {
    Exchange e = new Exchange();
    for (String name : names) {
      e.addPerson(name);
    }
    return e;
  }

  /** Returns the current assignment, read through the public methods. */
  private static Map<String, String> assignmentOf(Exchange e) {
    Map<String, String> result = new HashMap<>();
    for (String p : e.getPeople()) {
      result.put(p, e.getRecipient(p));
    }
    return result;
  }

  /** Checks that everyone gives once, receives once, and nobody gives to themselves. */
  private static void assertValidAssignment(Exchange e) {
    Map<String, String> a = assignmentOf(e);
    Set<String> receivers = new HashSet<>(a.values());
    assertEquals(new HashSet<>(e.getPeople()), receivers);
    for (Map.Entry<String, String> entry : a.entrySet()) {
      assertNotEquals(entry.getKey(), entry.getValue());
    }
  }

  /** Returns how many preferences an assignment satisfies. */
  private static int satisfied(List<Preference> prefs, Map<String, String> a) {
    int count = 0;
    for (Preference p : prefs) {
      if (p.isSatisfiedBy(a.get(p.giver()))) {
        count++;
      }
    }
    return count;
  }

  /** Adds random preferences: each person gets up to `perPerson` preferences. */
  private static void addRandomPreferences(Exchange e, Random r, int perPerson) {
    List<String> people = e.getPeople();
    for (String giver : people) {
      for (int k = 0; k < perPerson; k++) {
        String receiver = people.get(r.nextInt(people.size()));
        if (!receiver.equals(giver)) {
          e.addPreference(giver, receiver, r.nextBoolean() ? Kind.PREFER : Kind.AVOID);
        }
      }
    }
  }

  // ---------------------------------------------------------------- constructors

  @Test
  public void testNewExchangeIsEmpty() {
    Exchange e = new Exchange();
    assertEquals(List.of(), e.getPeople());
    assertEquals(List.of(), e.getPreferences());
    assertFalse(e.isDrawn());
  }

  @Test
  public void testConstructorWithSearchLimit() {
    Exchange e = new Exchange(1);
    assertEquals(List.of(), e.getPeople());
    assertFalse(e.isDrawn());
    Exchange f = new Exchange(500);
    assertEquals(List.of(), f.getPreferences());
  }

  @Test
  public void testConstructorRejectsBadSearchLimit() {
    assertThrows(IllegalArgumentException.class, () -> new Exchange(0));
    assertThrows(IllegalArgumentException.class, () -> new Exchange(-5));
  }

  // ---------------------------------------------------------------- addPerson / getPeople

  @Test
  public void testAddOnePerson() {
    Exchange e = make("Sahana");
    assertEquals(List.of("Sahana"), e.getPeople());
    assertEquals(List.of(), e.getWishlist("Sahana"));
  }

  @Test
  public void testAddManyPeopleKeepsOrder() {
    Exchange e = make("Sahana", "Alex", "Sam", "Jordan");
    assertEquals(List.of("Sahana", "Alex", "Sam", "Jordan"), e.getPeople());
  }

  @Test
  public void testAddPersonRejectsBlankName() {
    Exchange e = make("Alex");
    assertThrows(IllegalArgumentException.class, () -> e.addPerson(""));
    assertThrows(IllegalArgumentException.class, () -> e.addPerson("   "));
    assertEquals(List.of("Alex"), e.getPeople());
  }

  @Test
  public void testAddPersonRejectsDuplicate() {
    Exchange e = make("Alex", "Sam");
    assertThrows(IllegalArgumentException.class, () -> e.addPerson("Alex"));
    assertThrows(IllegalArgumentException.class, () -> e.addPerson("Sam"));
    assertEquals(List.of("Alex", "Sam"), e.getPeople());
  }

  @Test
  public void testAddPersonAfterDrawFails() {
    Exchange e = make("Alex", "Sam");
    e.drawNames(new Random(1));
    assertThrows(IllegalStateException.class, () -> e.addPerson("Jordan"));
    assertEquals(List.of("Alex", "Sam"), e.getPeople());
  }


  // ---------------------------------------------------------------- removePerson

  @Test
  public void testRemovePerson() {
    Exchange e = make("Alex", "Sam", "Jordan");
    e.removePerson("Sam");
    assertEquals(List.of("Alex", "Jordan"), e.getPeople());
    assertThrows(IllegalArgumentException.class, () -> e.getWishlist("Sam"));
    e.removePerson("Alex");
    assertEquals(List.of("Jordan"), e.getPeople());
  }


  @Test
  public void testRemovePersonUnknown() {
    Exchange e = make("Alex");
    assertThrows(IllegalArgumentException.class, () -> e.removePerson("Sam"));
    Exchange empty = new Exchange();
    assertThrows(IllegalArgumentException.class, () -> empty.removePerson("Sam"));
  }

  @Test
  public void testRemovePersonAfterDrawFails() {
    Exchange e = make("Alex", "Sam");
    e.drawNames(new Random(1));
    assertThrows(IllegalStateException.class, () -> e.removePerson("Alex"));
    assertEquals(List.of("Alex", "Sam"), e.getPeople());
  }


  @Test
  public void testRemovePersonRemovesTheirPreferences() {
    Exchange e = make("Alex", "Sam", "Jordan", "Riley");
    e.addPreference("Alex", "Sam", Kind.PREFER);    // Alex is giver
    e.addPreference("Sam", "Alex", Kind.AVOID);     // Alex is receiver
    e.addPreference("Jordan", "Riley", Kind.PREFER); // doesn't involve Alex
    e.removePerson("Alex");
    assertEquals(List.of(new Preference("Jordan", "Riley", Kind.PREFER)), e.getPreferences());
  }


  // ---------------------------------------------------------------- preferences

  @Test
  public void testAddPreferences() {
    Exchange e = make("Alex", "Sam", "Jordan");
    e.addPreference("Alex", "Sam", Kind.PREFER);
    assertEquals(List.of(new Preference("Alex", "Sam", Kind.PREFER)), e.getPreferences());
    e.addPreference("Alex", "Jordan", Kind.AVOID);
    e.addPreference("Sam", "Alex", Kind.PREFER);
    assertEquals(
        List.of(
            new Preference("Alex", "Sam", Kind.PREFER),
            new Preference("Alex", "Jordan", Kind.AVOID),
            new Preference("Sam", "Alex", Kind.PREFER)),
        e.getPreferences());
  }

  @Test
  public void testAddPreferenceReplacesSamePair() {
    Exchange e = make("Alex", "Sam", "Jordan");
    e.addPreference("Alex", "Sam", Kind.PREFER);
    e.addPreference("Jordan", "Sam", Kind.PREFER);
    e.addPreference("Alex", "Sam", Kind.AVOID);
    assertEquals(
        List.of(
            new Preference("Jordan", "Sam", Kind.PREFER),
            new Preference("Alex", "Sam", Kind.AVOID)),
        e.getPreferences());
  }

  @Test
  public void testAddPreferenceUnknownNames() {
    Exchange e = make("Alex", "Sam");
    assertThrows(IllegalArgumentException.class,
        () -> e.addPreference("Mallory", "Sam", Kind.PREFER));
    assertThrows(IllegalArgumentException.class,
        () -> e.addPreference("Alex", "Mallory", Kind.AVOID));
    assertEquals(List.of(), e.getPreferences());
  }

  @Test
  public void testAddPreferenceAboutSelf() {
    Exchange e = make("Alex", "Sam");
    assertThrows(IllegalArgumentException.class,
        () -> e.addPreference("Alex", "Alex", Kind.PREFER));
    assertThrows(IllegalArgumentException.class,
        () -> e.addPreference("Sam", "Sam", Kind.AVOID));
  }

  @Test
  public void testAddPreferenceAfterDrawFails() {
    Exchange e = make("Alex", "Sam");
    e.drawNames(new Random(1));
    assertThrows(IllegalStateException.class,
        () -> e.addPreference("Alex", "Sam", Kind.PREFER));
    assertEquals(List.of(), e.getPreferences());
  }


  @Test
  public void testRemovePreference() {
    Exchange e = make("Alex", "Sam", "Jordan");
    e.addPreference("Alex", "Sam", Kind.PREFER);
    e.addPreference("Alex", "Jordan", Kind.AVOID);
    e.removePreference("Alex", "Sam");
    assertEquals(List.of(new Preference("Alex", "Jordan", Kind.AVOID)), e.getPreferences());
    e.removePreference("Alex", "Jordan");
    assertEquals(List.of(), e.getPreferences());
  }

  @Test
  public void testRemovePreferenceMissing() {
    Exchange e = make("Alex", "Sam");
    assertThrows(IllegalArgumentException.class, () -> e.removePreference("Alex", "Sam"));
    e.addPreference("Sam", "Alex", Kind.PREFER);
    assertThrows(IllegalArgumentException.class, () -> e.removePreference("Alex", "Sam"));
    assertEquals(1, e.getPreferences().size());
  }

  @Test
  public void testRemovePreferenceAfterDrawFails() {
    Exchange e = make("Alex", "Sam");
    e.addPreference("Alex", "Sam", Kind.PREFER);
    e.drawNames(new Random(1));
    assertThrows(IllegalStateException.class, () -> e.removePreference("Alex", "Sam"));
    assertEquals(1, e.getPreferences().size());
  }

  // ---------------------------------------------------------------- wishlists

  @Test
  public void testAddWishes() {
    Exchange e = make("Alex", "Sam");
    e.addWish("Alex", "fuzzy socks");
    assertEquals(List.of("fuzzy socks"), e.getWishlist("Alex"));
    e.addWish("Alex", "a mystery novel");
    e.addWish("Alex", "fuzzy socks"); // duplicates are allowed
    assertEquals(List.of("fuzzy socks", "a mystery novel", "fuzzy socks"), e.getWishlist("Alex"));
    assertEquals(List.of(), e.getWishlist("Sam"));
  }

  @Test
  public void testAddWishRejectsBlankItem() {
    Exchange e = make("Alex");
    assertThrows(IllegalArgumentException.class, () -> e.addWish("Alex", ""));
    assertThrows(IllegalArgumentException.class, () -> e.addWish("Alex", "  "));
    assertEquals(List.of(), e.getWishlist("Alex"));
  }

  @Test
  public void testWishlistUnknownPerson() {
    Exchange e = make("Alex");
    assertThrows(IllegalArgumentException.class, () -> e.getWishlist("Sam"));
    assertThrows(IllegalArgumentException.class, () -> e.addWish("Sam", "socks"));
    assertThrows(IllegalArgumentException.class, () -> e.removeWish("Sam", 0));
  }

  @Test
  public void testWishlistChangesAllowedAfterDraw() {
    Exchange e = make("Alex", "Sam");
    e.drawNames(new Random(1));
    e.addWish("Sam", "board game");
    e.addWish("Sam", "cocoa");
    e.removeWish("Sam", 0);
    assertEquals(List.of("cocoa"), e.getWishlist("Sam"));
  }

  @Test
  public void testRemoveWishFirstMiddleLast() {
    Exchange e = make("Alex");
    for (String item : List.of("a", "b", "c", "d", "e")) {
      e.addWish("Alex", item);
    }
    e.removeWish("Alex", 0);
    assertEquals(List.of("b", "c", "d", "e"), e.getWishlist("Alex"));
    e.removeWish("Alex", 1);
    assertEquals(List.of("b", "d", "e"), e.getWishlist("Alex"));
    e.removeWish("Alex", 2);
    assertEquals(List.of("b", "d"), e.getWishlist("Alex"));
  }

  @Test
  public void testRemoveWishBadIndex() {
    Exchange e = make("Alex");
    assertThrows(IllegalArgumentException.class, () -> e.removeWish("Alex", 0)); // empty list
    e.addWish("Alex", "socks");
    assertThrows(IllegalArgumentException.class, () -> e.removeWish("Alex", -1));
    assertThrows(IllegalArgumentException.class, () -> e.removeWish("Alex", 1));
    assertEquals(List.of("socks"), e.getWishlist("Alex"));
  }


  // ---------------------------------------------------------------- drawNames errors

  @Test
  public void testDrawNeedsTwoPeople() {
    Exchange empty = new Exchange();
    assertThrows(IllegalStateException.class, () -> empty.drawNames(new Random(1)));
    Exchange one = make("Alex");
    assertThrows(IllegalStateException.class, () -> one.drawNames(new Random(1)));
    assertFalse(one.isDrawn());
  }

  @Test
  public void testDrawTwiceFails() {
    Exchange e = make("Alex", "Sam", "Jordan");
    e.drawNames(new Random(1));
    Map<String, String> first = assignmentOf(e);
    assertThrows(IllegalStateException.class, () -> e.drawNames(new Random(2)));
    assertEquals(first, assignmentOf(e)); // unchanged
  }

  // ---------------------------------------------------------------- drawNames results

  @Test
  public void testDrawTwoPeopleSwap() {
    Exchange e = make("Alex", "Sam");
    assertEquals(0, e.drawNames(new Random(1)));
    assertTrue(e.isDrawn());
    assertEquals("Sam", e.getRecipient("Alex"));
    assertEquals("Alex", e.getRecipient("Sam"));
  }

  @Test
  public void testDrawThreePeopleIsValid() {
    for (int seed = 0; seed < 10; seed++) {
      Exchange e = make("Alex", "Sam", "Jordan");
      assertEquals(0, e.drawNames(new Random(seed)));
      assertValidAssignment(e);
    }
  }




  @Test
  public void testDrawOnePreferSatisfied() {
    Exchange e = make("Alex", "Sam", "Jordan");
    e.addPreference("Alex", "Jordan", Kind.PREFER);
    assertEquals(1, e.drawNames(new Random(3)));
    assertEquals("Jordan", e.getRecipient("Alex"));
    assertValidAssignment(e);
  }



  @Test
  public void testDrawAllPreferencesSatisfiable() {
    Exchange e = make("A", "B", "C", "D");
    e.addPreference("A", "B", Kind.PREFER);
    e.addPreference("B", "C", Kind.PREFER);
    e.addPreference("C", "D", Kind.PREFER);
    e.addPreference("D", "A", Kind.PREFER);
    e.addPreference("A", "C", Kind.AVOID);
    assertEquals(5, e.drawNames(new Random(9)));
    assertEquals(Map.of("A", "B", "B", "C", "C", "D", "D", "A"), assignmentOf(e));
  }

  @Test
  public void testDrawConflictingPreferences() {
    // Everyone wants to give to D, but only one person can.
    Exchange e = make("A", "B", "C", "D");
    e.addPreference("A", "D", Kind.PREFER);
    e.addPreference("B", "D", Kind.PREFER);
    e.addPreference("C", "D", Kind.PREFER);
    assertEquals(1, e.drawNames(new Random(5)));
    assertValidAssignment(e);
  }



  @Test
  public void testDrawStopsAtSearchLimit() {
    // With a limit of 1 step, the draw settles for the first complete assignment it finds,
    // which must still be valid, and whose count must be correct.
    for (int seed = 0; seed < 10; seed++) {
      Exchange e = new Exchange(1);
      for (String name : List.of("A", "B", "C", "D", "E", "F")) {
        e.addPerson(name);
      }
      addRandomPreferences(e, new Random(seed), 3);
      int result = e.drawNames(new Random(seed));
      assertValidAssignment(e);
      assertEquals(satisfied(e.getPreferences(), assignmentOf(e)), result);
    }
  }


  // ---------------------------------------------------------------- getRecipient / reset

  @Test
  public void testGetRecipientBeforeDraw() {
    Exchange e = make("Alex", "Sam");
    assertThrows(IllegalStateException.class, () -> e.getRecipient("Alex"));
    assertThrows(IllegalStateException.class, () -> e.getRecipient("Sam"));
  }

  @Test
  public void testGetRecipientUnknown() {
    Exchange e = make("Alex", "Sam");
    e.drawNames(new Random(1));
    assertThrows(IllegalArgumentException.class, () -> e.getRecipient("Mallory"));
    assertThrows(IllegalArgumentException.class, () -> new Exchange().getRecipient("Alex"));
  }

  @Test
  public void testResetBeforeDrawDoesNothing() {
    Exchange e = make("Alex", "Sam");
    e.addPreference("Alex", "Sam", Kind.PREFER);
    e.reset();
    assertFalse(e.isDrawn());
    assertEquals(List.of("Alex", "Sam"), e.getPeople());
    assertEquals(1, e.getPreferences().size());
  }

  @Test
  public void testResetAfterDraw() {
    Exchange e = make("Alex", "Sam");
    e.addWish("Sam", "socks");
    e.drawNames(new Random(1));
    e.reset();
    assertFalse(e.isDrawn());
    assertThrows(IllegalStateException.class, () -> e.getRecipient("Alex"));
    assertEquals(List.of("socks"), e.getWishlist("Sam")); // wishlists are kept
    e.addPerson("Jordan"); // the group can change again
    e.drawNames(new Random(2));
    assertValidAssignment(e);
  }
}
