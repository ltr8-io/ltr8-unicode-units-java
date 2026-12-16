package io.ltr8.unicode.units;

/**
 * Every refusal of octets that are not UTF-8, of each kind this library throws. A caller catches this one type and
 * switches over it, with no {@code default} arm, and the compiler checks the switch covers every kind; or catches
 * {@code IllegalArgumentException}, which this extends. Each kind carries its own accessors, and this none.
 *
 * <p>The one kind is {@link Utf8SyntaxException}: the octets themselves are wrong, and no option admits them. A new
 * kind is a change a caller sees, since it breaks a switch with no {@code default} arm.
 */
public sealed abstract class Utf8Exception extends IllegalArgumentException permits Utf8SyntaxException {

    private static final long serialVersionUID = 1L;

    Utf8Exception(String message) {
        super(message);
    }
}
