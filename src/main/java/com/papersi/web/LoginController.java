package com.papersi.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Renders the login form at the URL {@code SecurityConfig} configures as the login page. */
@Controller
public class LoginController {

	@GetMapping("/login")
	public String form() {
		return "login";
	}
}
