package com.papersi.security;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Ensures the operator-configured admin account ({@code ADMIN_USERNAME}/
 * {@code ADMIN_PASSWORD}) exists as a real {@link AppUser} row, now that
 * accounts are backed by Postgres instead of the old single in-memory user
 * — so an existing deploy keeps its login after this change, and a fresh
 * one still has an account to log in with on first boot.
 */
@Component
public class AdminSeeder implements ApplicationRunner {

	private final UserRepository userRepository;
	private final AdminUserProperties adminUserProperties;
	private final PasswordEncoder passwordEncoder;

	public AdminSeeder(UserRepository userRepository, AdminUserProperties adminUserProperties,
			PasswordEncoder passwordEncoder) {
		this.userRepository = userRepository;
		this.adminUserProperties = adminUserProperties;
		this.passwordEncoder = passwordEncoder;
	}

	@Override
	public void run(ApplicationArguments args) {
		String username = adminUserProperties.getUsername();
		if (!userRepository.existsByUsername(username)) {
			userRepository.save(new AppUser(username, passwordEncoder.encode(adminUserProperties.getPassword()), "ADMIN"));
		}
	}
}
