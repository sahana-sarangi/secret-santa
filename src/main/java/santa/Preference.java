package santa;

/**
 * An immutable preference that one participant has about who they give a gift to.
 *
 * <p>Abstract state: a triple (giver, receiver, kind). The giver and receiver are two
 * different participant names. The kind says whether the giver would like to give to the
 * receiver ({@link Kind#PREFER}) or would rather not ({@link Kind#AVOID}).
 *
 * @param giver the name of the person who has this preference; not null
 * @param receiver the name of the person the preference is about; not null and not equal
 *     to {@code giver}
 * @param kind whether the giver prefers or avoids the receiver; not null
 */
public record Preference(String giver, String receiver, Kind kind) {

  // AF(this) = the triple (giver, receiver, kind)
  //
  // RI: giver, receiver, and kind are not null, and !giver.equals(receiver).
  // The record's fields are final and Strings and enums are immutable, so the compact
  // constructor's checks are enough to keep the RI true forever.

  /** Whether a giver would like to give to someone or would rather not. */
  public enum Kind {
    /** The giver would like to give to the receiver. */
    PREFER,
    /** The giver would rather not give to the receiver. */
    AVOID;

    /**
     * Converts the text used by the frontend into a kind.
     *
     * @param text "prefer" or "avoid", in any mix of upper and lower case; may be null
     * @return {@link #PREFER} for "prefer" and {@link #AVOID} for "avoid"; never null
     * @throws IllegalArgumentException if {@code text} is null or is neither "prefer" nor
     *     "avoid"
     */
    public static Kind parse(String text) {
      if (text != null) {
        if (text.equalsIgnoreCase("prefer")) {
          return PREFER;
        }
        if (text.equalsIgnoreCase("avoid")) {
          return AVOID;
        }
      }
      throw new IllegalArgumentException("Preference kind must be \"prefer\" or \"avoid\"");
    }

    /**
     * Returns the text the frontend uses for this kind.
     *
     * @return "prefer" for {@link #PREFER} and "avoid" for {@link #AVOID}; never null
     */
    public String label() {
      return this == PREFER ? "prefer" : "avoid";
    }
  }

  /**
   * Creates a preference.
   *
   * @throws IllegalArgumentException if {@code giver}, {@code receiver}, or {@code kind} is
   *     null, or if {@code giver} equals {@code receiver}
   */
  public Preference {
    if (giver == null || receiver == null || kind == null) {
      throw new IllegalArgumentException("A preference needs a giver, a receiver, and a kind");
    }
    if (giver.equals(receiver)) {
      throw new IllegalArgumentException("You can't have a preference about yourself");
    }
  }

  /**
   * Returns whether this preference is satisfied if the giver gives to {@code actual}.
   *
   * @param actual the name of the person the giver is actually giving to; not null
   * @return for {@link Kind#PREFER}, true exactly when {@code actual} equals the receiver;
   *     for {@link Kind#AVOID}, true exactly when {@code actual} does not equal the receiver
   */
  public boolean isSatisfiedBy(String actual) {
    boolean givesToReceiver = receiver.equals(actual);
    return kind == Kind.PREFER ? givesToReceiver : !givesToReceiver;
  }
}
