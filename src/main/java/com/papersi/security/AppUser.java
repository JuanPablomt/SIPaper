package com.papersi.security;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

/**
 * A real account, stored in Postgres — each one owns its own saved
 * workflows and run history (see {@code WorkflowEntity}/{@code RunEntity}).
 * Replaces the old single in-memory admin account
 * ({@link AdminUserProperties}); {@link AdminSeeder} still seeds that
 * operator-configured account as a row here so an existing deploy keeps its
 * login after this change.
 */
@Entity
@Table(name = "app_user", uniqueConstraints = @UniqueConstraint(columnNames = "username"))
public class AppUser {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, unique = true)
	private String username;

	@Column(nullable = false)
	private String passwordHash;

	/** Plain role name, no "ROLE_" prefix — matches what {@code UserDetails.roles(...)} expects. */
	@Column(nullable = false)
	private String role = "USER";

	@Column(nullable = false)
	private Instant createdAt = Instant.now();

	protected AppUser() {
		// JPA
	}

	public AppUser(String username, String passwordHash, String role) {
		this.username = username;
		this.passwordHash = passwordHash;
		this.role = role;
	}

	public Long getId() {
		return id;
	}

	public String getUsername() {
		return username;
	}

	public String getPasswordHash() {
		return passwordHash;
	}

	public String getRole() {
		return role;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
