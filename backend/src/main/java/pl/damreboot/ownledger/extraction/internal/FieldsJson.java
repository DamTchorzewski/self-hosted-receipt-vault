package pl.damreboot.ownledger.extraction.internal;

import tools.jackson.databind.json.JsonMapper;

/** {@link Fields} as the JSON stored in {@code extraction.fields}. */
final class FieldsJson {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private FieldsJson() {}

    static String write(Fields fields) {
        return JSON.writeValueAsString(fields);
    }

    static Fields read(String json) {
        return JSON.readValue(json, Fields.class);
    }
}
