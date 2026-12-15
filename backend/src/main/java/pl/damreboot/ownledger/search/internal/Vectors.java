package pl.damreboot.ownledger.search.internal;

/** pgvector's text form of a vector, {@code [0.1,-0.2,…]}, so no driver extension is needed. */
final class Vectors {

    private Vectors() {}

    static String literal(float[] vector) {
        if (vector.length == 0) {
            throw new IllegalArgumentException("the model returned an empty vector");
        }
        var out = new StringBuilder(vector.length * 10).append('[');
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) {
                out.append(',');
            }
            var value = vector[i];
            if (!Float.isFinite(value)) {
                throw new IllegalArgumentException("the model returned a value that is not a number");
            }
            out.append(value);
        }
        return out.append(']').toString();
    }
}
