package com.papersi.web;

import com.papersi.security.AppUser;
import com.papersi.security.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Self-service account creation — every account gets its own saved workflows and run history. */
@Controller
public class RegistrationController {

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;

	public RegistrationController(UserRepository userRepository, PasswordEncoder passwordEncoder) {
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
	}

	@GetMapping("/register")
	public String form() {
		return "register";
	}

	@PostMapping("/register")
	public String register(@RequestParam String username, @RequestParam String password, Model model) {
		String trimmed = username == null ? "" : username.trim();
		if (trimmed.isEmpty() || password == null || password.isBlank()) {
			model.addAttribute("error", "Username and password are required.");
			return "register";
		}
		if (userRepository.existsByUsername(trimmed)) {
			model.addAttribute("error", "That username is already taken.");
			return "register";
		}
		userRepository.save(new AppUser(trimmed, passwordEncoder.encode(password), "USER"));
		return "redirect:/login?registered";
	}
}
