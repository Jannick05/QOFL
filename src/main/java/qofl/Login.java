package qofl;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.authlib.exceptions.AuthenticationException;
import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.yggdrasil.YggdrasilAuthenticationService;
import com.mojang.util.UndashedUuid;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.screens.social.PlayerSocialManager;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import net.minecraft.client.multiplayer.chat.report.ReportEnvironment;
import net.minecraft.client.multiplayer.chat.report.ReportingContext;
import net.minecraft.client.telemetry.ClientTelemetryManager;
import net.minecraft.server.Services;

/** Microsoft login and account switching. Every method except apply blocks, so call them off the render thread. */
final class Login {
	/** Shown to the user, so it must never contain a token. */
	static class LoginException extends IOException {
		LoginException(String message) {
			super(message);
		}
	}

	record DeviceCode(String userCode, String url, String deviceCode, int interval, long expiresAt) {
	}

	record Session(Accounts.Account account, String accessToken) {
	}

	// In-Game Account Switcher's Microsoft app id: Mojang only lets approved apps log in to Minecraft.
	private static final String CLIENT = "client_id=54fd49e4-2103-4044-9603-2b028c814ec3";
	private static final String SCOPE = "&scope=XboxLive.signin%20XboxLive.offline_access";
	private static final String MICROSOFT = "https://login.microsoftonline.com/consumers/oauth2/v2.0/";
	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();

	private Login() {
	}

	static DeviceCode start() throws IOException, InterruptedException {
		JsonObject json = ok(form(MICROSOFT + "devicecode", CLIENT + SCOPE), "Microsoft");
		return new DeviceCode(json.get("user_code").getAsString(), json.get("verification_uri").getAsString(),
			json.get("device_code").getAsString(), json.get("interval").getAsInt(),
			System.currentTimeMillis() + json.get("expires_in").getAsLong() * 1000);
	}

	/** Waits until the user has logged in in the browser. Null when cancelled. */
	static Session finish(DeviceCode code, BooleanSupplier cancelled) throws IOException, InterruptedException {
		int interval = code.interval;
		while (System.currentTimeMillis() < code.expiresAt) {
			Thread.sleep(interval * 1000L);
			if (cancelled.getAsBoolean()) return null;
			HttpResponse<String> response = form(MICROSOFT + "token",
				CLIENT + "&grant_type=urn:ietf:params:oauth:grant-type:device_code&device_code=" + encode(code.deviceCode));
			if (response.statusCode() == 200) return minecraft(json(response, "Microsoft"));
			String error = json(response, "Microsoft").get("error").getAsString();
			if (error.equals("slow_down")) interval += 5;
			else if (!error.equals("authorization_pending")) throw new LoginException("Microsoft: " + error);
		}
		throw new LoginException("The code expired, try again");
	}

	static Session refresh(Accounts.Account account) throws IOException, InterruptedException {
		HttpResponse<String> response = form(MICROSOFT + "token", CLIENT + SCOPE + "&grant_type=refresh_token&refresh_token=" + encode(account.refreshToken()));
		if (response.statusCode() == 400) throw new LoginException("The login has expired, add " + account.name() + " again");
		return minecraft(ok(response, "Microsoft"));
	}

	/** Microsoft token -> Xbox Live -> XSTS -> Minecraft. */
	private static Session minecraft(JsonObject microsoft) throws IOException, InterruptedException {
		JsonObject xbox = ok(postJson("https://user.auth.xboxlive.com/user/authenticate", """
			{"Properties":{"AuthMethod":"RPS","SiteName":"user.auth.xboxlive.com","RpsTicket":"d=%s"},"RelyingParty":"http://auth.xboxlive.com","TokenType":"JWT"}"""
			.formatted(microsoft.get("access_token").getAsString())), "Xbox");
		HttpResponse<String> response = postJson("https://xsts.auth.xboxlive.com/xsts/authorize", """
			{"Properties":{"SandboxId":"RETAIL","UserTokens":["%s"]},"RelyingParty":"rp://api.minecraftservices.com/","TokenType":"JWT"}"""
			.formatted(xbox.get("Token").getAsString()));
		if (response.statusCode() == 401) {
			// 2148916233 means no Xbox profile, 2148916238 a child account.
			throw new LoginException("Xbox refused the account, error " + json(response, "Xbox").get("XErr"));
		}
		JsonObject xsts = ok(response, "Xbox");
		String hash = xsts.getAsJsonObject("DisplayClaims").getAsJsonArray("xui").get(0).getAsJsonObject().get("uhs").getAsString();
		String token = ok(postJson("https://api.minecraftservices.com/authentication/login_with_xbox",
			"{\"identityToken\":\"XBL3.0 x=%s;%s\"}".formatted(hash, xsts.get("Token").getAsString())), "Minecraft").get("access_token").getAsString();

		response = send(HttpRequest.newBuilder(URI.create("https://api.minecraftservices.com/minecraft/profile")).header("Authorization", "Bearer " + token));
		if (response.statusCode() == 404) throw new LoginException("This account does not own Minecraft");
		JsonObject profile = ok(response, "Minecraft");
		return new Session(new Accounts.Account(profile.get("name").getAsString(), UndashedUuid.fromStringLenient(profile.get("id").getAsString()),
			microsoft.get("refresh_token").getAsString()), token);
	}

	/** Rebuilds everything Minecraft made from the old session at startup, then swaps it in on the render thread. */
	static CompletableFuture<Void> apply(Minecraft client, Session session) {
		User user = new User(session.account.name(), session.account.uuid(), session.accessToken, Optional.empty(), Optional.empty());
		YggdrasilAuthenticationService authentication = new YggdrasilAuthenticationService(client.getProxy());
		Services services = Services.create(authentication, client.gameDirectory);
		UserApiService api = authentication.createUserApiService(session.accessToken);
		UserApiService.UserProperties properties;
		try {
			properties = api.fetchProperties();
		} catch (AuthenticationException e) {
			// Same fallback as Minecraft's own startup.
			properties = UserApiService.OFFLINE_PROPERTIES;
		}
		var profile = services.sessionService().fetchProfile(user.getProfileId(), true);
		var fetched = properties;
		return client.submit(() -> {
			if (client.level != null || client.getConnection() != null) throw new IllegalStateException("Leave the world before switching account");
			client.telemetryManager.close();
			client.user = user;
			client.services = services;
			client.profileFuture = CompletableFuture.completedFuture(profile);
			client.userApiService = api;
			client.userPropertiesFuture = CompletableFuture.completedFuture(fetched);
			client.playerSocialManager = new PlayerSocialManager(client, api);
			client.telemetryManager = new ClientTelemetryManager(client, api, user);
			client.profileKeyPairManager = ProfileKeyPairManager.create(api, user, client.gameDirectory.toPath());
			client.reportingContext = ReportingContext.create(ReportEnvironment.local(), api);
			client.updateTitle();
		});
	}

	/** Runs a login step off the render thread and reports a readable error on it. */
	static void run(Minecraft client, Step step, Consumer<String> onError) {
		Thread.ofVirtual().name("QOFL login").start(() -> {
			try {
				step.run();
			} catch (Exception e) {
				Throwable cause = e instanceof java.util.concurrent.CompletionException && e.getCause() != null ? e.getCause() : e;
				String message = cause instanceof LoginException || cause instanceof IllegalStateException ? cause.getMessage() : "Login failed: " + cause.getClass().getSimpleName();
				client.execute(() -> onError.accept(message));
			}
		});
	}

	interface Step {
		void run() throws Exception;
	}

	private static HttpResponse<String> form(String url, String body) throws IOException, InterruptedException {
		return send(HttpRequest.newBuilder(URI.create(url)).header("Content-Type", "application/x-www-form-urlencoded").POST(HttpRequest.BodyPublishers.ofString(body)));
	}

	private static HttpResponse<String> postJson(String url, String body) throws IOException, InterruptedException {
		return send(HttpRequest.newBuilder(URI.create(url)).header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)));
	}

	private static HttpResponse<String> send(HttpRequest.Builder request) throws IOException, InterruptedException {
		return HTTP.send(request.header("Accept", "application/json").timeout(Duration.ofSeconds(15)).build(), HttpResponse.BodyHandlers.ofString());
	}

	private static JsonObject ok(HttpResponse<String> response, String service) throws LoginException {
		if (response.statusCode() != 200) throw new LoginException(service + " answered with error " + response.statusCode());
		return json(response, service);
	}

	private static JsonObject json(HttpResponse<String> response, String service) throws LoginException {
		try {
			return JsonParser.parseString(response.body()).getAsJsonObject();
		} catch (JsonParseException | IllegalStateException e) {
			throw new LoginException(service + " gave an unreadable answer, error " + response.statusCode());
		}
	}

	private static String encode(String text) {
		return URLEncoder.encode(text, StandardCharsets.UTF_8);
	}
}
