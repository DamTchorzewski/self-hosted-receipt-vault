package pl.damreboot.ownledger;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.util.Set;
import org.springframework.data.repository.Repository;
import pl.damreboot.ownledger.shared.SpaceId;

/** Rules Spring Modulith does not cover. */
@AnalyzeClasses(packages = "pl.damreboot.ownledger", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule SHARED_HAS_NO_FRAMEWORK_CODE = noClasses()
            .that()
            .resideInAPackage("..shared..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("org.springframework.web..", "jakarta.persistence..")
            .because("shared holds plain value types only (standards/java.md)");

    @ArchTest
    static final ArchRule NO_FIELD_INJECTION = noClasses()
            .should()
            .dependOnClassesThat()
            .haveFullyQualifiedName("org.springframework.beans.factory.annotation.Autowired")
            .because("dependencies are passed through constructors");

    /**
     * Tenant isolation by construction (docs/architecture.md, "Spaces"): outside the spaces module a repository
     * declares its own methods, each taking the {@link SpaceId}, and inherits none that could read across spaces
     * ({@code findAll}, {@code findById} of {@code CrudRepository} and friends).
     */
    @ArchTest
    static final ArchRule REPOSITORIES_ARE_SPACE_SCOPED = classes()
            .that()
            .areAssignableTo(Repository.class)
            .and()
            .areInterfaces()
            .and()
            .resideOutsideOfPackage("..spaces..")
            .should(new TakeASpaceId())
            .allowEmptyShould(true)
            .because("every query of space data is scoped to the space");

    private static final class TakeASpaceId extends ArchCondition<JavaClass> {

        /** Writing an entity that was loaded with its space, or built with one, is scoped already. */
        private static final Set<String> WRITES = Set.of("save", "saveAll", "delete");

        TakeASpaceId() {
            super("extend only Repository and take a SpaceId in every query method");
        }

        @Override
        public void check(JavaClass repository, ConditionEvents events) {
            for (var parent : repository.getRawInterfaces()) {
                if (!parent.isEquivalentTo(Repository.class)) {
                    var message = repository.getName() + " extends " + parent.getName();
                    events.add(SimpleConditionEvent.violated(repository, message));
                }
            }
            for (var method : repository.getMethods()) {
                var scoped =
                        method.getRawParameterTypes().stream().anyMatch(type -> type.isEquivalentTo(SpaceId.class));
                if (!scoped && !WRITES.contains(method.getName())) {
                    var message = method.getFullName() + " does not take a SpaceId";
                    events.add(SimpleConditionEvent.violated(method, message));
                }
            }
        }
    }
}
