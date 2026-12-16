package io.ltr8.unicode.units;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.lang.module.ModuleDescriptor;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.StringJoiner;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The public surface is the one the hub's {@code docs/surface.md} gives the Java port, each question whole and over a
 * range, so that nothing is added to it, or taken from it, unnoticed.
 */
class PublicSurfaceTest {

    @Test
    void theOnlyPublicTypesAreTheSettled() throws Exception {
        String packageName = CodePoints.class.getPackageName();
        Set<String> exported = new TreeSet<>();
        try (Stream<Path> files = Files.list(root().resolve(packageName.replace('.', '/')))) {
            for (Path file : (Iterable<Path>) files::iterator) {
                String name = file.getFileName().toString();
                if (!name.endsWith(".class") || name.equals("package-info.class")) {
                    continue;
                }
                String binary = packageName + "." + name.substring(0, name.length() - ".class".length());
                if (accessible(Class.forName(binary))) {
                    exported.add(binary.substring(packageName.length() + 1));
                }
            }
        }
        assertEquals(Set.of("CodePoints", "Utf8", "Utf16", "Quote", "Utf8Exception", "Utf8SyntaxException",
                "Utf8SyntaxException$Reason", "Utf8Value", "Utf8Refusal"), exported);
    }

    @Test
    void codePointsCountsBoundsStepsIndexesAndNames() {
        assertEquals(Set.of("length(CharSequence)", "length(CharSequence,int,int)", "length(byte[])",
                "length(byte[],int,int)", "length(ByteBuffer)", "length(ByteBuffer,int,int)",
                "isLongerThan(CharSequence,long)", "isLongerThan(CharSequence,int,int,long)", "isLongerThan(byte[],long)",
                "isLongerThan(byte[],int,int,long)", "isLongerThan(ByteBuffer,long)",
                "isLongerThan(ByteBuffer,int,int,long)", "isShorterThan(CharSequence,long)",
                "isShorterThan(CharSequence,int,int,long)", "isShorterThan(byte[],long)",
                "isShorterThan(byte[],int,int,long)", "isShorterThan(ByteBuffer,long)",
                "isShorterThan(ByteBuffer,int,int,long)", "at(CharSequence,int)", "at(CharSequence,int,int)",
                "before(CharSequence,int)", "before(CharSequence,int,int)", "next(CharSequence,int)",
                "next(CharSequence,int,int)", "previous(CharSequence,int)", "previous(CharSequence,int,int)",
                "name(int)", "index(CharSequence,int)",
                "index(CharSequence,int,int,int)", "index(byte[],int)", "index(byte[],int,int,int)",
                "index(ByteBuffer,int)", "index(ByteBuffer,int,int,int)"), publicMembers(CodePoints.class));
    }

    @Test
    void utf8MeasuresJudgesDecodesReadsAndIndexes() {
        assertEquals(Set.of("length(CharSequence)", "length(CharSequence,int,int)", "isLongerThan(CharSequence,long)",
                "isLongerThan(CharSequence,int,int,long)", "isShorterThan(CharSequence,long)",
                "isShorterThan(CharSequence,int,int,long)", "isValid(byte[])", "isValid(byte[],int,int)",
                "isValid(ByteBuffer)", "isValid(ByteBuffer,int,int)", "check(byte[])", "check(byte[],int,int)",
                "check(ByteBuffer)", "check(ByteBuffer,int,int)", "decode(byte[])", "decode(byte[],int,int)",
                "decode(ByteBuffer)", "decode(ByteBuffer,int,int)", "read(byte[],Utf8Value,Utf8Refusal)",
                "read(byte[],int,int,Utf8Value,Utf8Refusal)", "read(ByteBuffer,Utf8Value,Utf8Refusal)",
                "read(ByteBuffer,int,int,Utf8Value,Utf8Refusal)", "index(byte[],int)", "index(byte[],int,int,int)",
                "index(ByteBuffer,int)", "index(ByteBuffer,int,int,int)"), publicMembers(Utf8.class));
    }

    @Test
    void utf16MeasuresFindsALoneSurrogateAndIndexes() {
        assertEquals(Set.of("length(byte[])", "length(byte[],int,int)", "length(ByteBuffer)",
                "length(ByteBuffer,int,int)", "loneSurrogateIndex(CharSequence)",
                "loneSurrogateIndex(CharSequence,int,int)", "index(CharSequence,int)", "index(CharSequence,int,int,int)"),
                publicMembers(Utf16.class));
    }

    @Test
    void quoteQuotesAndEscapes() {
        assertEquals(Set.of("of(CharSequence)", "of(CharSequence,int,int)", "of(byte[])", "of(byte[],int,int)",
                "of(ByteBuffer)", "of(ByteBuffer,int,int)", "escape(CharSequence)", "escape(CharSequence,int,int)",
                "escape(byte[])", "escape(byte[],int,int)", "escape(ByteBuffer)", "escape(ByteBuffer,int,int)"),
                publicMembers(Quote.class));
    }

    @Test
    void theRefusalIsAUtf8ExceptionOfItsReasonIndexAndLength() {
        assertEquals(Set.of("reason()", "index()", "length()"), publicMembers(Utf8SyntaxException.class));
        assertEquals(Utf8Exception.class, Utf8SyntaxException.class.getSuperclass());
        assertEquals(List.of("INVALID_START", "INVALID_CONTINUATION", "TRUNCATED"),
                Arrays.stream(Utf8SyntaxException.Reason.values()).map(Enum::name).toList());
    }

    @Test
    void theBaseOfTheRefusalsIsSealedAbstractAndDeclaresNoPublicMember() {
        assertEquals(Set.of(), publicMembers(Utf8Exception.class));
        assertEquals(IllegalArgumentException.class, Utf8Exception.class.getSuperclass());
        assertTrue(Utf8Exception.class.isSealed());
        assertTrue(Modifier.isAbstract(Utf8Exception.class.getModifiers()));
        for (Constructor<?> constructor : Utf8Exception.class.getDeclaredConstructors()) {
            assertFalse(Modifier.isPublic(constructor.getModifiers())
                    || Modifier.isProtected(constructor.getModifiers()), constructor::toString);
        }
    }

    @Test
    void theFunctionsAReadTakesAreFunctionalOnTheirOneMethod() {
        assertEquals(Set.of("value(Object,int,int)"), publicMembers(Utf8Value.class));
        assertEquals(Set.of("refuse(Object,int,int,Reason,int,int)", "throwing()", "detail(Reason,int,int)"),
                publicMembers(Utf8Refusal.class));
        assertTrue(Utf8Value.class.isAnnotationPresent(FunctionalInterface.class));
        assertTrue(Utf8Refusal.class.isAnnotationPresent(FunctionalInterface.class));
    }

    @Test
    void nothingCanBeMadeOutsideThePackageAndNothingExtended() {
        for (Class<?> type : List.of(CodePoints.class, Utf8.class, Utf16.class, Quote.class,
                Utf8SyntaxException.class)) {
            assertTrue(Modifier.isFinal(type.getModifiers()), type::toString);
            for (Constructor<?> constructor : type.getDeclaredConstructors()) {
                assertFalse(Modifier.isPublic(constructor.getModifiers())
                        || Modifier.isProtected(constructor.getModifiers()), constructor::toString);
            }
        }
    }

    @Test
    void theModuleExportsTheOnePackageAndRequiresOnlyTheBase() throws Exception {
        ModuleDescriptor module;
        try (InputStream in = Files.newInputStream(root().resolve("module-info.class"))) {
            module = ModuleDescriptor.read(in);
        }
        assertEquals("io.ltr8.unicode.units", module.name());
        assertEquals(Set.of("io.ltr8.unicode.units"),
                module.exports().stream().map(ModuleDescriptor.Exports::source).collect(Collectors.toSet()));
        assertEquals(Set.of("java.base"),
                module.requires().stream().map(ModuleDescriptor.Requires::name).collect(Collectors.toSet()));
    }

    private static Path root() throws Exception {
        return Path.of(CodePoints.class.getProtectionDomain().getCodeSource().getLocation().toURI());
    }

    /** Public, and public all the way out, so that code outside the package can name it. */
    private static boolean accessible(Class<?> type) {
        for (Class<?> c = type; c != null; c = c.getEnclosingClass()) {
            if (!Modifier.isPublic(c.getModifiers())) {
                return false;
            }
        }
        return true;
    }

    /** The public members {@code type} declares, constructors and fields included, as name and parameter types. */
    private static Set<String> publicMembers(Class<?> type) {
        Set<String> members = new TreeSet<>();
        for (Method method : type.getDeclaredMethods()) {
            if (Modifier.isPublic(method.getModifiers()) && !method.isSynthetic() && !method.isBridge()) {
                StringJoiner parameters = new StringJoiner(",", method.getName() + "(", ")");
                for (Class<?> parameter : method.getParameterTypes()) {
                    parameters.add(parameter.getSimpleName());
                }
                members.add(parameters.toString());
            }
        }
        for (Constructor<?> constructor : type.getDeclaredConstructors()) {
            if (Modifier.isPublic(constructor.getModifiers())) {
                members.add("new " + constructor);
            }
        }
        for (Field field : type.getDeclaredFields()) {
            if (Modifier.isPublic(field.getModifiers())) {
                members.add("field " + field.getName());
            }
        }
        return members;
    }
}
