package santa;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * A mutable Secret Santa gift exchange for one group of people.
 *
 * <p>Abstract state:
 *
 * <ul>
 *   <li><b>participants</b>: a sequence of distinct, non-blank names, in the order the people
 *       joined.
 *   <li><b>wishlist(p)</b>: for each participant p, a sequence of gift ideas, each a non-blank
 *       string.
 *   <li><b>preferences</b>: a set of {@link Preference}s whose givers and receivers are both
 *       participants, with at most one preference for any (giver, receiver) pair.
 *   <li><b>assignment</b>: either "not drawn", or a one-to-one function from the participants
 *       onto the participants that maps nobody to themselves. If assignment(p) = q, then p
 *       gives a gift to q.
 * </ul>
 *
 * <p>Participants and preferences can only change while names are not drawn. Wishlists can
 * change at any time.
 */
public final class Exchange {

  // AF(this) =
  //   participants = the names in people, in list order
  //   wishlist(p)  = the items in wishlists.get(p), in list order
  //   preferences  = the set of elements of preferences
  //   assignment   = "not drawn" if assignment is empty;
  //                  otherwise the function that maps each p to assignment.get(p)
  //
  // RI:
  //   people, wishlists, preferences, and assignment are not null, and none of them
  //     contains null (as an element, key, or value)
  //   no name in people is blank, and people contains no duplicates
  //   wishlists.keySet() equals the set of names in people
  //   no wishlist item is blank
  //   for every pref in preferences, pref.giver() and pref.receiver() are in people
  //     (Preference itself guarantees that the giver and receiver are different)
  //   no two elements of preferences have the same giver and the same receiver
  //   either assignment is empty, or all of these hold:
  //     assignment.keySet() equals the set of names in people,
  //     the values of assignment are distinct and are all in people,
  //     assignment.get(p) does not equal p, for every p in people
  //   searchLimit >= 1
  //

  /** How many search steps {@link #drawNames} may take before it settles for its best so far. */
  public static final int DEFAULT_SEARCH_LIMIT = 200_000;

  private final List<String> people;
  private final Map<String, List<String>> wishlists;
  private final List<Preference> preferences;
  private final Map<String, String> assignment;
  private final int searchLimit; // not part of the abstract state; see drawNames

  /**
   * Creates an empty exchange whose draws search for up to {@link #DEFAULT_SEARCH_LIMIT}
   * steps.
   *
   * @effects makes a new exchange with no participants, no preferences, and names not drawn
   */
  public Exchange() {
    this(DEFAULT_SEARCH_LIMIT);
  }

  /**
   * Creates an empty exchange whose draws search for up to {@code searchLimit} steps. Tests
   * use a small limit to check what happens when a draw runs out of steps.
   *
   * @param searchLimit the most search steps a draw may take before settling; at least 1
   * @throws IllegalArgumentException if {@code searchLimit} is less than 1
   * @effects makes a new exchange with no participants, no preferences, and names not drawn
   */
  public Exchange(int searchLimit) {
    if (searchLimit < 1) {
      throw new IllegalArgumentException("searchLimit must be at least 1");
    }
    this.people = new ArrayList<>();
    this.wishlists = new HashMap<>();
    this.preferences = new ArrayList<>();
    this.assignment = new HashMap<>();
    this.searchLimit = searchLimit;
    checkRep();
  }

  /**
   * Returns the participants.
   *
   * @return a new, unmodifiable list of the participants' names in the order they joined;
   *     never null
   */
  public List<String> getPeople() {
    checkRep();
    return List.copyOf(people);
  }

  /**
   * Returns whether names have been drawn.
   *
   * @return true if assignment is not "not drawn", false otherwise
   */
  public boolean isDrawn() {
    checkRep();
    return !assignment.isEmpty();
  }

  /**
   * Adds a person to the group, with an empty wishlist.
   *
   * @param name the new person's name; not null
   * @throws IllegalArgumentException if {@code name} is blank or is already a participant
   * @throws IllegalStateException if names are drawn
   * @modifies this
   * @effects adds {@code name} to the end of participants and sets wishlist(name) to an
   *     empty sequence
   */
  public void addPerson(String name) {
    checkRep();
    if (name.isBlank()) {
      throw new IllegalArgumentException("Enter a name");
    }
    if (wishlists.containsKey(name)) {
      throw new IllegalArgumentException(name + " has already joined");
    }
    requireNotDrawn();
    people.add(name);
    wishlists.put(name, new ArrayList<>());
    checkRep();
  }

  /**
   * Removes a person from the group, along with their wishlist and every preference that
   * involves them.
   *
   * @param name the name of the person to remove; not null
   * @throws IllegalArgumentException if {@code name} is not a participant
   * @throws IllegalStateException if names are drawn
   * @modifies this
   * @effects removes {@code name} from participants, removes wishlist(name), and removes
   *     every preference whose giver or receiver is {@code name}
   */
  public void removePerson(String name) {
    checkRep();
    requirePerson(name);
    requireNotDrawn();
    people.remove(name);
    wishlists.remove(name);
    preferences.removeIf(p -> p.giver().equals(name) || p.receiver().equals(name));
    checkRep();
  }

  /**
   * Returns the preferences.
   *
   * @return a new, unmodifiable list of all preferences, in the order they were added;
   *     never null
   */
  public List<Preference> getPreferences() {
    checkRep();
    return List.copyOf(preferences); // Preference is immutable, so sharing elements is safe
  }

  /**
   * Records that {@code giver} would like to give to {@code receiver}, or would rather not.
   * If the giver already has a preference about the receiver, the new one replaces it.
   *
   * @param giver the name of the person with the preference; not null
   * @param receiver the name of the person the preference is about; not null
   * @param kind whether the giver prefers or avoids the receiver; not null
   * @throws IllegalArgumentException if {@code giver} or {@code receiver} is not a
   *     participant, or if they are equal
   * @throws IllegalStateException if names are drawn
   * @modifies this
   * @effects removes any preference with this giver and receiver from preferences, then adds
   *     the preference (giver, receiver, kind)
   */
  public void addPreference(String giver, String receiver, Preference.Kind kind) {
    checkRep();
    requirePerson(giver);
    requirePerson(receiver);
    Preference pref = new Preference(giver, receiver, kind); // throws if giver = receiver
    requireNotDrawn();
    preferences.removeIf(p -> p.giver().equals(giver) && p.receiver().equals(receiver));
    preferences.add(pref);
    checkRep();
  }

  /**
   * Removes {@code giver}'s preference about {@code receiver}.
   *
   * @param giver the name of the person with the preference; not null
   * @param receiver the name of the person the preference is about; not null
   * @throws IllegalArgumentException if there is no preference with this giver and receiver
   * @throws IllegalStateException if names are drawn
   * @modifies this
   * @effects removes the preference with this giver and receiver from preferences
   */
  public void removePreference(String giver, String receiver) {
    checkRep();
    requireNotDrawn();
    boolean removed =
        preferences.removeIf(p -> p.giver().equals(giver) && p.receiver().equals(receiver));
    if (!removed) {
      throw new IllegalArgumentException(
          "There's no preference from " + giver + " about " + receiver);
    }
    checkRep();
  }

  /**
   * Returns a participant's wishlist.
   *
   * @param name the participant's name; not null
   * @return a new, unmodifiable list of the items in wishlist(name), in order; never null
   * @throws IllegalArgumentException if {@code name} is not a participant
   */
  public List<String> getWishlist(String name) {
    checkRep();
    requirePerson(name);
    return List.copyOf(wishlists.get(name));
  }

  /**
   * Adds a gift idea to the end of a participant's wishlist. This is allowed whether or not
   * names are drawn.
   *
   * @param name the participant's name; not null
   * @param item the gift idea; not null
   * @throws IllegalArgumentException if {@code name} is not a participant or {@code item} is
   *     blank
   * @modifies this
   * @effects adds {@code item} to the end of wishlist(name)
   */
  public void addWish(String name, String item) {
    checkRep();
    requirePerson(name);
    if (item.isBlank()) {
      throw new IllegalArgumentException("Enter a gift idea");
    }
    wishlists.get(name).add(item);
    checkRep();
  }

  /**
   * Removes one gift idea from a participant's wishlist. This is allowed whether or not names
   * are drawn.
   *
   * @param name the participant's name; not null
   * @param index the position of the item to remove, counting from 0
   * @throws IllegalArgumentException if {@code name} is not a participant, or if
   *     {@code index} is negative or at least the length of wishlist(name)
   * @modifies this
   * @effects removes the item at position {@code index} from wishlist(name); later items
   *     move up one position
   */
  public void removeWish(String name, int index) {
    checkRep();
    requirePerson(name);
    List<String> items = wishlists.get(name);
    if (index < 0 || index >= items.size()) {
      throw new IllegalArgumentException("There's no wishlist item number " + index);
    }
    items.remove(index);
    checkRep();
  }

  /**
   * Draws names: chooses an assignment that satisfies as many preferences as possible. A
   * {@link Preference.Kind#PREFER} preference is satisfied when the giver is assigned to the
   * receiver, and a {@link Preference.Kind#AVOID} preference is satisfied when the giver is
   * assigned to anyone else. When several assignments tie for the most satisfied preferences,
   * {@code random} decides which one is chosen, so the same seed always gives the same draw.
   *
   * <p>This searches through possible assignments, skipping any that can't beat the best one
   * found so far. For a large group with many conflicting preferences, the search could take
   * a very long time, so it stops after the exchange's search limit (see the constructors)
   * and uses the best assignment found by then. In that case, the result might not satisfy
   * the most preferences possible. Groups of about 15 or fewer usually finish well before
   * the limit.
   *
   * @param random the source of randomness used to break ties; not null
   * @return the number of preferences the new assignment satisfies; between 0 and the number
   *     of preferences, inclusive
   * @throws IllegalStateException if names are already drawn or there are fewer than 2
   *     participants
   * @modifies this, random
   * @effects sets assignment to a one-to-one function from participants onto participants
   *     that maps nobody to themselves. Unless the search limit is reached, no other such
   *     function satisfies more preferences.
   */
  public int drawNames(Random random) {
    checkRep();
    requireNotDrawn();
    if (people.size() < 2) {
      throw new IllegalStateException("At least 2 people need to join before drawing names");
    }
    Search search = new Search(random);
    search.run(0, 0);
    assignment.putAll(search.best);
    checkRep();
    return search.bestScore;
  }

  /**
   * Returns who a participant is giving a gift to.
   *
   * @param name the giver's name; not null
   * @return assignment(name); never null
   * @throws IllegalArgumentException if {@code name} is not a participant
   * @throws IllegalStateException if names are not drawn
   */
  public String getRecipient(String name) {
    checkRep();
    requirePerson(name);
    if (assignment.isEmpty()) {
      throw new IllegalStateException("Names haven't been drawn yet");
    }
    return assignment.get(name);
  }

  /**
   * Undoes the draw, so people and preferences can change again. Does nothing if names are
   * not drawn. Wishlists are kept.
   *
   * @modifies this
   * @effects sets assignment to "not drawn"
   */
  public void reset() {
    checkRep();
    assignment.clear();
    checkRep();
  }

  /** Throws IllegalArgumentException if name is not a participant. */
  private void requirePerson(String name) {
    if (!wishlists.containsKey(name)) {
      throw new IllegalArgumentException(name + " isn't in the group");
    }
  }

  /** Throws IllegalStateException if names are drawn. */
  private void requireNotDrawn() {
    if (!assignment.isEmpty()) {
      throw new IllegalStateException("Names have already been drawn. Reset to make changes.");
    }
  }

  /**
   * A backtracking search for the best assignment. It assigns receivers to givers in the
   * order of people, one giver per level of recursion, and remembers the best complete
   * assignment it has found. It skips any partial assignment that can't beat the best
   * complete one, and gives up after searchLimit steps.
   */
  private final class Search {
    private final Random random;
    private final Map<String, List<Preference>> prefsByGiver = new HashMap<>();
    private final Map<String, String> current = new HashMap<>();
    private final Set<String> used = new HashSet<>();
    private Map<String, String> best = null;
    private int bestScore = -1;
    private int steps = 0;

    Search(Random random) {
      this.random = random;
      for (String name : people) {
        prefsByGiver.put(name, new ArrayList<>());
      }
      for (Preference p : preferences) {
        prefsByGiver.get(p.giver()).add(p);
      }
    }

    /**
     * Tries the ways to assign receivers to givers people[index], people[index + 1], ...,
     * given that the earlier givers are assigned as in current and satisfy score
     * preferences.
     */
    void run(int index, int score) {
      steps++;
      if (bestScore == preferences.size() || (best != null && steps > searchLimit)) {
        return; // the best possible assignment is found, or the search has taken too long
      }
      if (index == people.size()) {
        // A complete assignment that gets here always beats the best so far: for the last
        // giver there is only one candidate, so upperBound was exact and the check below
        // let this branch through only because it improves on bestScore.
        bestScore = score;
        best = new HashMap<>(current);
        return;
      }
      if (score + upperBound(index) <= bestScore) {
        return; // nothing below this point can beat the best assignment so far
      }
      String giver = people.get(index);
      List<String> candidates = candidates(giver);
      Collections.shuffle(candidates, random);
      for (String receiver : candidates) {
        current.put(giver, receiver);
        used.add(receiver);
        run(index + 1, score + gain(giver, receiver));
        current.remove(giver);
        used.remove(receiver);
      }
    }

    /** Returns the receivers that giver could still be assigned to. */
    List<String> candidates(String giver) {
      List<String> result = new ArrayList<>();
      for (String receiver : people) {
        if (!receiver.equals(giver) && !used.contains(receiver)) {
          result.add(receiver);
        }
      }
      return result;
    }

    /** Returns how many of giver's preferences are satisfied if they give to receiver. */
    int gain(String giver, String receiver) {
      int count = 0;
      for (Preference p : prefsByGiver.get(giver)) {
        if (p.isSatisfiedBy(receiver)) {
          count++;
        }
      }
      return count;
    }

    /**
     * Returns an upper bound on how many more preferences the givers people[index], ...
     * can satisfy. It is the smaller of two bounds:
     * (1) each of those givers satisfies at most the most preferences that any one of their
     *     still-unused candidates would satisfy, and
     * (2) each of those givers satisfies at most all of their AVOID preferences plus one
     *     PREFER preference, and each unused receiver can satisfy the PREFER preference of
     *     at most one giver.
     */
    int upperBound(int index) {
      int bestEach = 0;
      int avoids = 0;
      int giversWithPrefer = 0;
      Set<String> preferredReceivers = new HashSet<>();
      for (String giver : people.subList(index, people.size())) {
        int most = 0;
        for (String receiver : candidates(giver)) {
          most = Math.max(most, gain(giver, receiver));
        }
        bestEach += most;
        boolean hasPrefer = false;
        for (Preference p : prefsByGiver.get(giver)) {
          if (p.kind() == Preference.Kind.AVOID) {
            avoids++;
          } else if (!used.contains(p.receiver())) {
            hasPrefer = true;
            preferredReceivers.add(p.receiver());
          }
        }
        if (hasPrefer) {
          giversWithPrefer++;
        }
      }
      int conflicts = avoids + Math.min(giversWithPrefer, preferredReceivers.size());
      return Math.min(bestEach, conflicts);
    }
  }

  /** Throws an exception if the rep invariant is broken. */
  private void checkRep() {
    if (people == null || wishlists == null || preferences == null || assignment == null) {
      throw new AssertionError("a field is null");
    }
    if (searchLimit < 1) {
      throw new AssertionError("searchLimit must be at least 1");
    }
    Set<String> names = new HashSet<>();
    for (String name : people) {
      if (name == null || name.isBlank()) {
        throw new AssertionError("null or blank name");
      }
      if (!names.add(name)) {
        throw new AssertionError("duplicate name " + name);
      }
    }
    if (!wishlists.keySet().equals(names)) {
      throw new AssertionError("wishlists don't match people");
    }
    for (List<String> items : wishlists.values()) {
      if (items == null) {
        throw new AssertionError("null wishlist");
      }
      for (String item : items) {
        if (item == null || item.isBlank()) {
          throw new AssertionError("null or blank wishlist item");
        }
      }
    }
    Set<List<String>> pairs = new HashSet<>();
    for (Preference p : preferences) {
      if (p == null || !names.contains(p.giver()) || !names.contains(p.receiver())) {
        throw new AssertionError("bad preference " + p);
      }
      if (!pairs.add(List.of(p.giver(), p.receiver()))) {
        throw new AssertionError("two preferences for the same pair " + p);
      }
    }
    if (!assignment.isEmpty()) {
      if (!assignment.keySet().equals(names)) {
        throw new AssertionError("assignment givers don't match people");
      }
      Set<String> receivers = new HashSet<>();
      for (Map.Entry<String, String> e : assignment.entrySet()) {
        if (e.getValue() == null || !names.contains(e.getValue())) {
          throw new AssertionError("bad receiver for " + e.getKey());
        }
        if (e.getValue().equals(e.getKey())) {
          throw new AssertionError(e.getKey() + " is giving to themselves");
        }
        if (!receivers.add(e.getValue())) {
          throw new AssertionError(e.getValue() + " receives twice");
        }
      }
    }
  }
}
