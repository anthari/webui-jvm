package dev.webuijvm.core.auth;

import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import dev.webuijvm.TestcontainersConfiguration;
import dev.webuijvm.core.user.Role;
import dev.webuijvm.core.user.User;
import dev.webuijvm.core.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Exercises the real HTTP + security filter chain end to end — register or
 * seed a user, obtain a real signed JWT, then use it as a Bearer token
 * against a protected endpoint. Runs against a real Postgres (see
 * {@link TestcontainersConfiguration}), same as UserRepositoryIT.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AuthFlowIT {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Test
	void registerCreatesUserAndReturnsToken() throws Exception {
		mockMvc.perform(post("/api/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(
								"""
								{"email":"ada@example.com","displayName":"Ada Lovelace","password":"correct-horse"}
								"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.accessToken", notNullValue()))
				.andExpect(jsonPath("$.tokenType").value("Bearer"));
	}

	@Test
	void registeringTheSameEmailTwiceConflicts() throws Exception {
		String body =
				"""
				{"email":"grace@example.com","displayName":"Grace Hopper","password":"correct-horse"}
				""";

		mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().isCreated());

		mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().isConflict());
	}

	@Test
	void loginWithCorrectPasswordReturnsUsableToken() throws Exception {
		mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content(
						"""
						{"email":"margaret@example.com","displayName":"Margaret Hamilton","password":"correct-horse"}
						"""));

		mockMvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(
								"""
								{"email":"margaret@example.com","password":"correct-horse"}
								"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.accessToken", notNullValue()));
	}

	@Test
	void loginWithWrongPasswordIsUnauthorized() throws Exception {
		mockMvc.perform(post("/api/auth/register")
				.contentType(MediaType.APPLICATION_JSON)
				.content(
						"""
						{"email":"katherine@example.com","displayName":"Katherine Johnson","password":"correct-horse"}
						"""));

		mockMvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(
								"""
								{"email":"katherine@example.com","password":"wrong-password"}
								"""))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void adminEndpointRejectsRequestsWithoutAToken() throws Exception {
		mockMvc.perform(get("/api/admin/users")).andExpect(status().isUnauthorized());
	}

	@Test
	void adminEndpointRejectsARegularUsersToken() throws Exception {
		String token = registerAndGetToken("regular-user@example.com", "Regular User");

		mockMvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + token))
				.andExpect(status().isForbidden());
	}

	@Test
	void adminEndpointAcceptsAnAdminsToken() throws Exception {
		User admin = new User("admin@example.com", "Site Admin", passwordEncoder.encode("correct-horse"), Role.ADMIN);
		userRepository.save(admin);

		String loginResponse = mockMvc.perform(post("/api/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(
								"""
								{"email":"admin@example.com","password":"correct-horse"}
								"""))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		String token = JsonPath.read(loginResponse, "$.accessToken");

		mockMvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk());
	}

	private String registerAndGetToken(String email, String displayName) throws Exception {
		String response = mockMvc.perform(post("/api/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\":\"%s\",\"displayName\":\"%s\",\"password\":\"correct-horse\"}"
								.formatted(email, displayName)))
				.andReturn()
				.getResponse()
				.getContentAsString();
		return JsonPath.read(response, "$.accessToken");
	}
}
