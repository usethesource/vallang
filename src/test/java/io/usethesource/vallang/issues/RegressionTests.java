package io.usethesource.vallang.issues;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.Collections;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ArgumentsSource;

import io.usethesource.vallang.GivenValue;
import io.usethesource.vallang.IConstructor;
import io.usethesource.vallang.INode;
import io.usethesource.vallang.ISet;
import io.usethesource.vallang.ISourceLocation;
import io.usethesource.vallang.IString;
import io.usethesource.vallang.IValue;
import io.usethesource.vallang.IValueFactory;
import io.usethesource.vallang.ValueProvider;
import io.usethesource.vallang.io.StandardTextReader;
import io.usethesource.vallang.io.StandardTextWriter;
import io.usethesource.vallang.type.Type;
import io.usethesource.vallang.type.TypeFactory;
import io.usethesource.vallang.type.TypeStore;

public class RegressionTests {

    @ParameterizedTest @ArgumentsSource(ValueProvider.class)
    public void iTupleCastExceptionsInEquals(IValueFactory vf,
        @GivenValue("{<5,0>,<1330107671,7>,<0,0>}") ISet rel,
        @GivenValue("{6,-1426731573,0}") ISet set) {
        // these calls would throw ClassCastExceptions because the
        // receiver or the argument was specialized as a binary relation
        // and contained tuples, while the other was not. Still a cast to
        // ITuple was performed.

        // To trigger the bug both sets had to be of equal arity,
        // to avoid short-circuiting the equality check on that.

        if (!rel.isEmpty() && !set.isEmpty()) {
            assertTrue(!rel.equals(set));
            assertTrue(!set.equals(rel));
        }
    }

    @ParameterizedTest @ArgumentsSource(ValueProvider.class)
    void toStringSourceLocationEqualsTextWriter(IValueFactory vf, ISourceLocation loc) throws IOException {
        StandardTextWriter writer = new StandardTextWriter(false);
        StringWriter target = new StringWriter();
        writer.write(loc, target);
        assertEquals(target.toString(), loc.toString());
    }

    @ParameterizedTest @ArgumentsSource(ValueProvider.class)
    void keywordFieldsMakeConstructorsDifferent(IValueFactory vf, TypeFactory tf, TypeStore store)  {
        Type X = tf.abstractDataType(store, "X");
        Type cons = tf.constructor(store, X, "x");
        store.declareKeywordParameter(X, "name", tf.stringType());

        IConstructor cons1 = vf.constructor(cons).asWithKeywordParameters().setParameter("name", vf.string("paul"));
        IConstructor cons2 = vf.constructor(cons).asWithKeywordParameters().setParameter("name", vf.string("jurgen"));

        assertFalse(cons1.equals(cons2));
    }

    @ParameterizedTest @ArgumentsSource(ValueProvider.class)
    void keywordFieldNamesWithDashesAreEscaped(IValueFactory vf, TypeFactory tf, TypeStore store) throws IOException {
        // rascal#1786: `\hello-bye(\what-if=1)` was printed as `\hello-bye(what-if=1)`, which does not parse
        Type X = tf.abstractDataType(store, "X");
        Type cons = tf.constructor(store, X, "hello-bye");
        store.declareKeywordParameter(X, "what-if", tf.integerType());

        IConstructor constructor = vf.constructor(cons).asWithKeywordParameters().setParameter("what-if", vf.integer(1));
        INode node = vf.node("f", new IValue[0], Collections.singletonMap("what-if", vf.integer(1)));

        assertEquals("\\hello-bye(\\what-if=1)", writeValue(constructor));
        assertEquals("\"f\"(\\what-if=1)", writeValue(node));

        assertEquals(constructor, new StandardTextReader().read(vf, store, X, new StringReader(writeValue(constructor))));
        assertEquals(node, new StandardTextReader().read(vf, store, tf.nodeType(), new StringReader(writeValue(node))));
    }

    private static String writeValue(IValue value) throws IOException {
        StringWriter target = new StringWriter();
        new StandardTextWriter(false).write(value, target);
        return target.toString();
    }

    private IString readString(IValueFactory valueFactory, TypeStore typeStore, String s) throws IOException {
        Reader reader = new StringReader(s);
        StandardTextReader textReader = new StandardTextReader();
        return (IString) textReader.read(valueFactory, typeStore, TypeFactory.getInstance().stringType(), reader);

    }

    @ParameterizedTest @ArgumentsSource(ValueProvider.class)
    void escapeNormalCharacters(IValueFactory valueFactory, TypeStore typeStore) throws IOException {
        IString s = readString(valueFactory, typeStore, "\"\\$\"");
        assertEquals("$", s.getValue());
    }

    @ParameterizedTest
    @ArgumentsSource(ValueProvider.class)
    public void adtWithVoidTypedParameterIsNotReducedToPlain(TypeFactory tf) throws IOException {
        var store = new TypeStore();
        var type = tf.abstractDataType(store, "MyADT", tf.voidType());
        var parameterType = type.getTypeParameters();
        
        // See https://github.com/usethesource/vallang/pull/364
        assertNotEquals(parameterType, tf.voidType()); 
        
        // Cannot compare to `tf.tupleType(tf.voidType())` as that is reduced to `void`
        assertTrue(parameterType.isTuple());
        assertEquals(parameterType.getFieldType(0), tf.voidType());
    }
}
