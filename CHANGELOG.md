# Changelog

What each version of `ltr8-unicode-units-java` changed. The versions are the project's, the same in
every port.

## Unreleased

The first release. It measures a text, or the text UTF-8 octets encode, in code points, UTF-8
octets and UTF-16 units and against a bound, finds a text's first lone surrogate, judges and
decodes UTF-8 strictly, converts an index between code points and UTF-16 units or octets, steps
through a text's UTF-16 units a code point at a time (`CodePoints.at`, `before`, `next` and
`previous`, each whole or over the side of a range it reads toward), names a code point `U+` and
at least four upper-case hexadecimal digits (`CodePoints.name`), and quotes a refused text for a
message (`Quote.of`) or writes its escapes alone, unquoted and unbounded (`Quote.escape`).
