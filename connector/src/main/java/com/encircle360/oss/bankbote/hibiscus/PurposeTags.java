package com.encircle360.oss.bankbote.hibiscus;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The SEPA identifiers that the purpose of a booking carries as tags when the bank sent them in the
 * text of field 86 of MT940 rather than in fields of their own (docs/hibiscus.md, "SEPA tags in the
 * purpose"). Hibiscus keeps every subfield of the text as a purpose line of its own, trimmed. The
 * format puts every tag at the start of a subfield, in a fixed order, and goes on with a value that
 * does not fit in the next subfield without repeating the tag; a purpose that does not keep to this
 * names nothing, and a value that could be read in more than one way is not read.
 */
final class PurposeTags {

  /** The tags of the format, in the order in which they follow each other. */
  enum Tag {
    EREF,
    KREF,
    MREF,
    CRED,
    DEBT,
    COAM,
    OAMT,
    SVWZ,
    ABWA,
    ABWE;

    String prefix() {
      return name() + "+";
    }
  }

  /**
   * Tags Hibiscus knows beyond the format ({@code VerwendungszweckUtil.Tag}). Hibiscus ends a value
   * before them, the format does not know them; where one starts a line, the two read different
   * values.
   */
  private static final List<String> HIBISCUS_ONLY =
      List.of("DBET+", "IBAN+", "BIC+", "TAN1+", "TAN+");

  /** Every tag either knows, as it starts a value. */
  private static final List<String> ALL_TAGS =
      Stream.concat(Arrays.stream(Tag.values()).map(Tag::prefix), HIBISCUS_ONLY.stream()).toList();

  /** The length of a subfield {@code ?20} to {@code ?29} and {@code ?60} to {@code ?63}. */
  static final int SUBFIELD_LENGTH = 27;

  /** End-to-end reference, mandate reference and creditor identifier are {@code Max35Text}. */
  static final int MAX_LENGTH = 35;

  /** The characters of SEPA's Latin character set. */
  private static final Pattern SEPA_TEXT = Pattern.compile("[A-Za-z0-9/?:().,'+ -]+");

  /** Country, check digits, business code, national identifier. */
  private static final Pattern CREDITOR_ID =
      Pattern.compile("[A-Z]{2}[0-9]{2}[A-Z0-9]{3}[A-Z0-9]{1,28}");

  private static final Set<String> NO_REFERENCE = Set.of("NOTPROVIDED", "NONREF");

  private static final BigInteger NINETY_SEVEN = BigInteger.valueOf(97);

  /**
   * What the purpose names, each empty when it names none that can be read without doubt.
   *
   * <p>{@link #toString()} shows nothing: a mandate reference can name a person.
   */
  record Found(String endToEndId, String mandateReference, String creditorId) {

    static final Found NONE = new Found("", "", "");

    @Override
    public String toString() {
      return "Found[]";
    }
  }

  private record Segment(Tag tag, List<String> lines) {}

  private PurposeTags() {}

  /** The identifiers in the purpose columns {@code zweck}, {@code zweck2} and {@code zweck3}. */
  static Found read(String zweck, String zweck2, String zweck3) {
    List<String> lines = new ArrayList<>();
    for (String part : new String[] {zweck, zweck2, zweck3}) {
      if (part != null) {
        part.lines().map(String::strip).filter(line -> !line.isEmpty()).forEach(lines::add);
      }
    }
    List<Segment> segments = segments(lines);
    if (segments.isEmpty()) {
      return Found.NONE;
    }
    String text = String.join("\n", lines);
    return new Found(
        value(segments, Tag.EREF, text),
        value(segments, Tag.MREF, text),
        creditorId(value(segments, Tag.CRED, text)));
  }

  /**
   * The lines grouped by the tag that starts them, or none when the purpose does not begin with a
   * tag, names a tag twice or out of order, or has a line that starts with a tag only Hibiscus
   * knows.
   */
  private static List<Segment> segments(List<String> lines) {
    List<Segment> segments = new ArrayList<>();
    for (String line : lines) {
      if (HIBISCUS_ONLY.stream().anyMatch(line::startsWith)) {
        return List.of();
      }
      Tag tag = tagAt(line);
      if (tag != null) {
        if (!segments.isEmpty() && segments.getLast().tag().compareTo(tag) >= 0) {
          return List.of();
        }
        segments.add(new Segment(tag, new ArrayList<>()));
      } else if (segments.isEmpty()) {
        return List.of();
      }
      segments.getLast().lines().add(line);
    }
    return segments;
  }

  private static Tag tagAt(String line) {
    for (Tag tag : Tag.values()) {
      if (line.startsWith(tag.prefix())) {
        return tag;
      }
    }
    return null;
  }

  /**
   * The value of a tag: its lines joined, every one but the last a full subfield, since a value
   * goes on in the next line only when it fills its line and Hibiscus strips each line, so after a
   * shorter line it is not known what stood between. Not read when the tag stands anywhere else in
   * the text, also with a colon, which Hibiscus reads as a tag too, or when the value holds another
   * tag.
   */
  private static String value(List<Segment> segments, Tag tag, String text) {
    Segment segment = segments.stream().filter(s -> s.tag() == tag).findFirst().orElse(null);
    if (segment == null) {
      return "";
    }
    List<String> lines = segment.lines();
    for (int i = 0; i < lines.size(); i++) {
      int length = lines.get(i).length();
      if (length > SUBFIELD_LENGTH || (i < lines.size() - 1 && length < SUBFIELD_LENGTH)) {
        return "";
      }
    }
    if (occurrences(text, tag.prefix()) != 1 || text.contains(tag.name() + ":")) {
      return "";
    }
    String value = String.join("", lines).substring(tag.prefix().length()).strip();
    if (ALL_TAGS.stream().anyMatch(value::contains)
        || value.isEmpty()
        || value.length() > MAX_LENGTH
        || !SEPA_TEXT.matcher(value).matches()
        || NO_REFERENCE.contains(value.toUpperCase(Locale.ROOT))) {
      return "";
    }
    return value;
  }

  private static int occurrences(String text, String part) {
    int count = 0;
    for (int at = text.indexOf(part); at >= 0; at = text.indexOf(part, at + 1)) {
      count++;
    }
    return count;
  }

  /**
   * A creditor identifier in its format and with its check digits: ISO 7064 MOD 97-10 over the
   * national identifier followed by the country code and {@code 00}, the business code left out.
   */
  private static String creditorId(String value) {
    if (!CREDITOR_ID.matcher(value).matches()) {
      return "";
    }
    StringBuilder digits = new StringBuilder();
    for (char c : (value.substring(7) + value.substring(0, 2) + "00").toCharArray()) {
      digits.append(Character.digit(c, 36));
    }
    int check = 98 - new BigInteger(digits.toString()).mod(NINETY_SEVEN).intValue();
    return Integer.parseInt(value.substring(2, 4)) == check ? value : "";
  }
}
