/** Small cross-cutting types (ids, money, time) with no business logic; every module may use them. */
@NullMarked
@ApplicationModule(type = ApplicationModule.Type.OPEN)
package pl.damreboot.ownledger.shared;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
