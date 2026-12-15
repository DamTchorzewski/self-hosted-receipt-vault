package pl.damreboot.ownledger.search.internal;

/** Turns a text into a vector with the local model; off when no model is set up. */
interface Embedder {

    boolean enabled();

    /** The model's name, kept with each vector: vectors of different models are never compared. */
    String model();

    float[] embed(String text);
}
