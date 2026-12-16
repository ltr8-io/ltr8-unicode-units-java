package io.ltr8.unicode.units;

import static io.ltr8.unicode.units.Utf8Test.octets;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.ltr8.unicode.units.Utf8SyntaxException.Reason;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

class Utf8ExceptionTest {

    @Test
    void everyRefusalOfOctetsIsAUtf8ExceptionThatASwitchWithNoDefaultCovers() {
        Set<Reason> reasons = EnumSet.noneOf(Reason.class);
        int refusals = 0;
        for (String hex : RefusalHoldsNothingOfTheInputTest.REFUSED) {
            for (Function<byte[], Executable> path : RefusalHoldsNothingOfTheInputTest.paths()) {
                Utf8Exception e = assertThrows(Utf8Exception.class, path.apply(octets(hex)), hex);
                // No default arm: this compiles only while Utf8Exception permits exactly the kinds named here.
                reasons.add(switch (e) {
                    case Utf8SyntaxException syntax -> syntax.reason();
                });
                refusals++;
            }
        }
        assertEquals(EnumSet.allOf(Reason.class), reasons);
        assertEquals(324, refusals);
    }

    @Test
    void theBasePermitsTheOneKind() {
        assertEquals(List.of(Utf8SyntaxException.class), List.of(Utf8Exception.class.getPermittedSubclasses()));
    }
}
