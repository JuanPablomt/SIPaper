package com.papersi.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Per-account auth backed by Postgres ({@link AppUser}/{@link AppUserDetailsService}),
 * so saved workflows and run history can be scoped per user (see
 * {@code CurrentUser}) instead of this POC's old single shared admin login.
 * The web UI gets a session-backed login form; the JSON API ({@code /api/**})
 * can additionally accept plain HTTP Basic on the same accounts, gated by
 * {@code httpBasicEnabled} below, for a scripted/curl client. Basic auth
 * sends the password on every request, so leave it off in the real deploy
 * ({@code HTTP_BASIC_ENABLED=false}) unless a script needs it.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

	private final boolean httpBasicEnabled;

	public SecurityConfig(@Value("${app.security.http-basic-enabled:true}") boolean httpBasicEnabled) {
		this.httpBasicEnabled = httpBasicEnabled;
	}

	@Bean
	public PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	@Bean
	public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
		http
				// No CSRF tokens exist yet in the plain HTML forms (login, register,
				// workflow builder, run form) — disabling CSRF protection matches that
				// instead of silently 403ing every one of them.
				.csrf(csrf -> csrf.disable())
				.authorizeHttpRequests(auth -> auth
						.requestMatchers("/login", "/register", "/css/**", "/js/**").permitAll()
						.anyRequest().authenticated())
				.formLogin(form -> form
						.loginPage("/login")
						.defaultSuccessUrl("/", false)
						.permitAll())
				.logout(logout -> logout
						.logoutUrl("/logout")
						.logoutSuccessUrl("/login?logout")
						.permitAll());
		if (httpBasicEnabled) {
			http.httpBasic(Customizer.withDefaults());
		}
		return http.build();
	}
}
