package com.learningplatform.backend.meeting;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Zoom implementation using Zoom's Server-to-Server OAuth (account credentials grant) and the
 * meetings REST API. Active only with {@code app.meetings.provider=zoom}, and then it refuses to start
 * unless the account id, client id, and client secret are configured (environment variables
 * {@code ZOOM_ACCOUNT_ID}, {@code ZOOM_CLIENT_ID}, {@code ZOOM_CLIENT_SECRET}; optional
 * {@code ZOOM_HOST_USER}, default {@code me}). No credentials are committed or invented.
 *
 * <p>TODO: the request and response shapes follow Zoom's documented API but have <strong>not</strong>
 * been exercised against a real Zoom account (tests mock the HTTP layer). Verify with real
 * credentials in a non-production Zoom account before enabling this in production, and check the
 * Zoom app has the meeting write scopes ({@code meeting:write:meeting:admin} and friends).
 */
@Component
@ConditionalOnProperty(prefix = "app.meetings", name = "provider", havingValue = "zoom")
public class ZoomMeetingProvider implements MeetingProvider {

    private static final ParameterizedTypeReference<Map<String, Object>> MAP_TYPE = new ParameterizedTypeReference<>() {
    };
    private static final Duration TOKEN_SAFETY_MARGIN = Duration.ofSeconds(60);

    private final RestClient restClient;
    private final String accountId;
    private final String clientId;
    private final String clientSecret;
    private final String hostUser;
    private final String apiBaseUrl;
    private final String tokenUrl;

    private String accessToken;
    private Instant accessTokenExpiresAt = Instant.EPOCH;

    public ZoomMeetingProvider(RestClient.Builder restClientBuilder,
            @Value("${app.zoom.account-id:}") String accountId,
            @Value("${app.zoom.client-id:}") String clientId,
            @Value("${app.zoom.client-secret:}") String clientSecret,
            @Value("${app.zoom.host-user:me}") String hostUser,
            @Value("${app.zoom.api-base-url:https://api.zoom.us/v2}") String apiBaseUrl,
            @Value("${app.zoom.token-url:https://zoom.us/oauth/token}") String tokenUrl) {
        if (accountId.isBlank() || clientId.isBlank() || clientSecret.isBlank()) {
            throw new IllegalStateException("app.meetings.provider=zoom requires ZOOM_ACCOUNT_ID, ZOOM_CLIENT_ID, "
                    + "and ZOOM_CLIENT_SECRET to be set.");
        }
        this.restClient = restClientBuilder.build();
        this.accountId = accountId;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.hostUser = hostUser.isBlank() ? "me" : hostUser;
        this.apiBaseUrl = apiBaseUrl;
        this.tokenUrl = tokenUrl;
    }

    @Override
    public boolean isAutomatic() {
        return true;
    }

    @Override
    public MeetingInfo createMeeting(MeetingDetails details) {
        try {
            Map<String, Object> response = restClient.post()
                    .uri(apiBaseUrl + "/users/{host}/meetings", hostUser)
                    .headers(this::bearer)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(meetingBody(details, true))
                    .retrieve()
                    .body(MAP_TYPE);
            if (response == null || response.get("id") == null || response.get("join_url") == null) {
                throw new MeetingProviderException("Zoom returned an unexpected response when creating a meeting.");
            }
            return new MeetingInfo(String.valueOf(response.get("id")), String.valueOf(response.get("join_url")));
        } catch (RestClientException e) {
            throw new MeetingProviderException("Zoom could not create the meeting.", e);
        }
    }

    @Override
    public void updateMeeting(String externalId, MeetingDetails details) {
        try {
            restClient.patch()
                    .uri(apiBaseUrl + "/meetings/{id}", externalId)
                    .headers(this::bearer)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(meetingBody(details, false))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            throw new MeetingProviderException("Zoom could not update meeting " + externalId + ".", e);
        }
    }

    @Override
    public void cancelMeeting(String externalId) {
        try {
            restClient.delete()
                    .uri(apiBaseUrl + "/meetings/{id}", externalId)
                    .headers(this::bearer)
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException.NotFound e) {
            // Already deleted at Zoom: the desired end state.
        } catch (RestClientException e) {
            throw new MeetingProviderException("Zoom could not cancel meeting " + externalId + ".", e);
        }
    }

    private Map<String, Object> meetingBody(MeetingDetails details, boolean creating) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("topic", details.topic());
        body.put("start_time", details.startsAt().truncatedTo(ChronoUnit.SECONDS).toString());
        body.put("duration", details.durationMinutes());
        body.put("timezone", "UTC");
        if (creating) {
            body.put("type", 2); // scheduled meeting
        }
        return body;
    }

    private void bearer(HttpHeaders headers) {
        headers.setBearerAuth(token());
    }

    /** Fetches (and caches until shortly before expiry) a Server-to-Server OAuth access token. */
    private synchronized String token() {
        if (accessToken != null && Instant.now().isBefore(accessTokenExpiresAt.minus(TOKEN_SAFETY_MARGIN))) {
            return accessToken;
        }
        try {
            Map<String, Object> response = restClient.post()
                    .uri(tokenUrl + "?grant_type=account_credentials&account_id={accountId}", accountId)
                    .headers(h -> h.setBasicAuth(clientId, clientSecret))
                    .retrieve()
                    .body(MAP_TYPE);
            if (response == null || response.get("access_token") == null) {
                throw new MeetingProviderException("Zoom returned no access token.");
            }
            long expiresIn = response.get("expires_in") instanceof Number n ? n.longValue() : 3600L;
            accessToken = String.valueOf(response.get("access_token"));
            accessTokenExpiresAt = Instant.now().plusSeconds(expiresIn);
            return accessToken;
        } catch (RestClientException e) {
            throw new MeetingProviderException("Zoom rejected the credentials or could not issue a token.", e);
        }
    }
}
