package io.ltr8.unicode.units;

import io.ltr8.unicode.units.Utf8SyntaxException.Reason;

/**
 * {@link Utf8Refusal#throwing()}: where a {@link Utf8SyntaxException} is built, so that its constructor stays out of
 * the public surface and a caller wanting one passes this refusal.
 */
final class ThrowingRefusal implements Utf8Refusal<Object, Object> {

    static final ThrowingRefusal INSTANCE = new ThrowingRefusal();

    private ThrowingRefusal() {
    }

    @Override
    public Object refuse(Object octets, int from, int to, Reason reason, int index, int length) {
        throw new Utf8SyntaxException(reason, index, length, Utf8Refusal.detail(reason, index, length));
    }
}
