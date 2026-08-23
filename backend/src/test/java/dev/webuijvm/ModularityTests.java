package dev.webuijvm;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

/**
 * Fails the build if a module reaches into another module's internals
 * (anything not exposed from the module's root package) — the boundary
 * is enforced here, not just by convention.
 */
class ModularityTests {

	static final ApplicationModules MODULES = ApplicationModules.of(BackendApplication.class);

	@Test
	void verifiesModularStructure() {
		MODULES.verify();
	}

	@Test
	void writesModuleDocumentation() {
		new Documenter(MODULES).writeDocumentation();
	}
}
