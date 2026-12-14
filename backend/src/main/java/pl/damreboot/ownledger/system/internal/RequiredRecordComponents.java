package pl.damreboot.ownledger.system.internal;

import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverter;
import io.swagger.v3.core.converter.ModelConverterContext;
import io.swagger.v3.core.util.Json;
import io.swagger.v3.oas.models.media.Schema;
import java.util.Iterator;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * Marks every component of a record {@code required} in the OpenAPI contract unless it is {@code @Nullable}, so the
 * generated TypeScript types say exactly what the API promises (the packages are {@code @NullMarked}).
 */
@Component
class RequiredRecordComponents implements ModelConverter {

    @Override
    @SuppressWarnings("rawtypes")
    public @Nullable Schema resolve(AnnotatedType type, ModelConverterContext context, Iterator<ModelConverter> chain) {
        if (!chain.hasNext()) {
            return null;
        }
        var schema = chain.next().resolve(type, context, chain);
        var raw = Json.mapper().constructType(type.getType()).getRawClass();
        if (schema == null || !raw.isRecord()) {
            return schema;
        }
        var target = schema;
        var ref = schema.get$ref();
        if (ref != null) {
            var defined = context.getDefinedModels().get(ref.substring(ref.lastIndexOf('/') + 1));
            if (defined == null) {
                return schema;
            }
            target = defined;
        }
        for (var component : raw.getRecordComponents()) {
            var nullable = component.getAnnotatedType().isAnnotationPresent(Nullable.class);
            var required = target.getRequired();
            if (!nullable && (required == null || !required.contains(component.getName()))) {
                target.addRequiredItem(component.getName());
            }
        }
        return schema;
    }
}
