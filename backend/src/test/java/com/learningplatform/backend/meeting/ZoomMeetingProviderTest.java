package com.learningplatform.backend.meeting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.PATCH;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withNoContent;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withUnauthorizedRequest;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** No real Zoom calls: the HTTP layer is mocked and credentials are obviously fake. */
class ZoomMeetingProviderTest {

    private static final String API = "https://api.zoom.test/v2";
    private static final String TOKEN_URL = "https://zoom.test/oauth/token";
    private static final String TOKEN_REQUEST = TOKEN_URL + "?grant_type=account_credentials&account_id=acc-1";
    private static final MeetingDetails DETAILS = new MeetingDetails("german-a1: Greetings",
            Instant.parse("2030-01-10T10:00:00Z"), 60);

    private MockRestServiceServer server;
    private ZoomMeetingProvider provider;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        provider = new ZoomMeetingProvider(builder, "acc-1", "client-1", "secret-1", "host@example.test", API,
                TOKEN_URL);
    }

    private void expectToken() {
        String basic = Base64.getEncoder().encodeToString("client-1:secret-1".getBytes(StandardCharsets.UTF_8));
        server.expect(requestTo(TOKEN_REQUEST))
                .andExpect(method(POST))
                .andExpect(header("Authorization", "Basic " + basic))
                .andRespond(withSuccess("{\"access_token\":\"tok-1\",\"expires_in\":3600}",
                        MediaType.APPLICATION_JSON));
    }

    @Test
    void createsMeetingWithTokenAndReturnsIdAndJoinUrl() {
        expectToken();
        server.expect(requestTo(API + "/users/host%40example.test/meetings"))
                .andExpect(method(POST))
                .andExpect(header("Authorization", "Bearer tok-1"))
                .andExpect(jsonPath("$.topic").value("german-a1: Greetings"))
                .andExpect(jsonPath("$.start_time").value("2030-01-10T10:00:00Z"))
                .andExpect(jsonPath("$.duration").value(60))
                .andExpect(jsonPath("$.type").value(2))
                .andRespond(withSuccess("{\"id\":123456789,\"join_url\":\"https://zoom.test/j/123456789\"}",
                        MediaType.APPLICATION_JSON));

        MeetingInfo info = provider.createMeeting(DETAILS);

        assertThat(info.externalId()).isEqualTo("123456789");
        assertThat(info.joinUrl()).isEqualTo("https://zoom.test/j/123456789");
        server.verify();
    }

    @Test
    void reusesTheCachedTokenForLaterCalls() {
        expectToken(); // exactly one token request is expected; a second would fail the test
        server.expect(requestTo(API + "/users/host%40example.test/meetings"))
                .andRespond(withSuccess("{\"id\":1,\"join_url\":\"https://zoom.test/j/1\"}",
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo(API + "/meetings/1"))
                .andExpect(method(PATCH))
                .andExpect(header("Authorization", "Bearer tok-1"))
                .andExpect(jsonPath("$.duration").value(60))
                .andRespond(withNoContent());
        server.expect(requestTo(API + "/meetings/1")).andExpect(method(DELETE)).andRespond(withNoContent());

        MeetingInfo info = provider.createMeeting(DETAILS);
        provider.updateMeeting(info.externalId(), DETAILS);
        provider.cancelMeeting(info.externalId());

        server.verify();
    }

    @Test
    void cancellingAnAlreadyDeletedMeetingIsNotAnError() {
        expectToken();
        server.expect(requestTo(API + "/meetings/9")).andExpect(method(DELETE)).andRespond(withResourceNotFound());

        provider.cancelMeeting("9");

        server.verify();
    }

    @Test
    void providerFailuresBecomeMeetingProviderExceptions() {
        // MockRestServiceServer needs every expectation declared before the first request is made.
        expectToken();
        server.expect(requestTo(API + "/users/host%40example.test/meetings")).andRespond(withServerError());
        server.expect(requestTo(API + "/meetings/5")).andExpect(method(PATCH)).andRespond(withServerError());
        server.expect(requestTo(API + "/meetings/5")).andExpect(method(DELETE)).andRespond(withServerError());

        assertThatThrownBy(() -> provider.createMeeting(DETAILS)).isInstanceOf(MeetingProviderException.class);
        assertThatThrownBy(() -> provider.updateMeeting("5", DETAILS)).isInstanceOf(MeetingProviderException.class);
        assertThatThrownBy(() -> provider.cancelMeeting("5")).isInstanceOf(MeetingProviderException.class);
        server.verify();
    }

    @Test
    void rejectedCredentialsBecomeMeetingProviderException() {
        server.expect(requestTo(TOKEN_REQUEST)).andRespond(withUnauthorizedRequest());

        assertThatThrownBy(() -> provider.createMeeting(DETAILS)).isInstanceOf(MeetingProviderException.class);
    }

    @Test
    void refusesToStartWithoutCredentials() {
        for (String[] missing : new String[][] {{"", "c", "s"}, {"a", "", "s"}, {"a", "c", ""}}) {
            assertThatThrownBy(() -> new ZoomMeetingProvider(RestClient.builder(), missing[0], missing[1],
                    missing[2], "me", API, TOKEN_URL))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("ZOOM_ACCOUNT_ID");
        }
    }
}
