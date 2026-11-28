package com.papersi.security;

import jakarta.annotation.PostConstruct;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * The single admin account this POC runs as. Per the user's request to host
 * the POC publicly, there is deliberately no self-service sign-up, no second
 * role, and no default password: the app refuses to start rather than come
 * up with a blank or guessable credential exposed to the internet.
 */
@Component
@ConfigurationProperties(prefix = "app.admin")
public class AdminUserProperties {

	private String username = "admin";
	private String password;

	public String getUsername() {
		return username;
	}

	public void setUsername(String username) {
		this.username = username;
	}

	public String getPassword() {
		return password;
	}

	public void setPassword(String password) {
		this.password = password;
	}

	@PostConstruct
	void validate() {
		if (password == null || password.isBlank()) {
			throw new IllegalStateException(
					"app.admin.password is not set. Start the app with the ADMIN_PASSWORD "
							+ "environment variable set to a strong password before exposing it publicly.");
		}
	}
}
