/**
 * Shared kernel: small, stable types used by several modules (money, common errors).
 * <p>
 * This is an OPEN module: other modules may use any type in it, including types in sub-packages.
 * Keep it small. If something here starts carrying business rules, it belongs in a domain module.
 */
@ApplicationModule(displayName = "Shared kernel", type = ApplicationModule.Type.OPEN)
package dev.study.shopping.shared;

import org.springframework.modulith.ApplicationModule;
