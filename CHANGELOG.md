# Changelog

What each version of `io.ltr8:ltr8-unicode-units` changed. The versions are the project's, the same in every port.

## Unreleased

`Utf8SyntaxException` extends a new sealed base, `Utf8Exception`, an `IllegalArgumentException` that permits it
alone, so a caller catches the one base and switches over its kinds with no `default` arm, and the compiler checks
the switch is complete. A new kind of refusal is a change a caller sees, since it breaks such a switch. The change is
source- and binary-compatible for 1.0 callers: `Utf8SyntaxException` keeps its name, reasons, accessors, messages and
`serialVersionUID`, and is still an `IllegalArgumentException`
([#37](https://github.com/ltr8-io/ltr8-unicode-units/issues/37)).

## 1.0.0 - 2026-12-15

The first release. It measures a text, or the text UTF-8 octets encode, in code points, UTF-8
octets and UTF-16 units and against a bound, finds a text's first lone surrogate, judges and
decodes UTF-8 strictly, converts an index between code points and UTF-16 units or octets, steps
through a text's UTF-16 units a code point at a time (`CodePoints.at`, `before`, `next` and
`previous`, each whole or over the side of a range it reads toward), names a code point `U+` and
at least four upper-case hexadecimal digits (`CodePoints.name`), and quotes a text for a caller's
own message (`Quote.of`) or writes its escapes alone, unquoted and unbounded (`Quote.escape`)
([#9](https://github.com/ltr8-io/ltr8-unicode-units/issues/9)).

A refusal holds nothing of the input, and is safe to log: its message states the reason, the
index and a length or count, and holds no character or octet of what it refused, and no refusal
has a cause. `Utf8Refusal.detail(reason, index, length)` words a refusal of UTF-8 from those three
alone; a caller that shows the input quotes it with `Quote.of`
([#22](https://github.com/ltr8-io/ltr8-unicode-units/issues/22)).
