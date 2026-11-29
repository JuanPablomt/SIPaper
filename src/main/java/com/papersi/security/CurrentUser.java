package com.papersi.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Who a request is running as, for scoping owned data (saved workflows, run
 * history) per account. {@link #usernameOrNull()} is the normal entry
 * point: it returns {@code null} rather than throwing when there's no
 * authenticated user, so code paths also exercised outside a request (e.g.
 * {@code WorkflowLoader} loading classpath-fixture workflows in tests) don't
 * need a security context to work.
 */
public final class CurrentUser {

	private CurrentUser() {
	}

	public static String usernameOrNull() {
		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
			return null;
		}
		return auth.getName();
	}

	public static String requireUsername() {
		String username = usernameOrNull();
		if (username == null) {
			throw new IllegalStateException("No authenticated user in context");
		}
		return username;
	}
}
