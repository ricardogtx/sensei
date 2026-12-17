package dev.sensei.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class LocalRequestFilterTest {

    static MockHttpServletRequest post(String host, String origin) {
        MockHttpServletRequest r = new MockHttpServletRequest("POST", "/x");
        r.addHeader("Host", host);
        r.setServerPort(8080);
        if (origin != null) {
            r.addHeader("Origin", origin);
        }
        return r;
    }

    @Test
    void hostParsing() {
        assertThat(LocalRequestFilter.hostWithoutPort("localhost:8080")).isEqualTo("localhost");
        assertThat(LocalRequestFilter.hostWithoutPort("[::1]:8080")).isEqualTo("[::1]");
        assertThat(LocalRequestFilter.hostWithoutPort("evil.com")).isEqualTo("evil.com");
    }

    @Test
    void sameOriginOnlyWhenHostPortAndSchemeMatch() {
        assertThat(LocalRequestFilter.sameOrigin(post("127.0.0.1:8080", "http://127.0.0.1:8080"))).isTrue();
        assertThat(LocalRequestFilter.sameOrigin(post("127.0.0.1:8080", "http://127.0.0.1:9999"))).isFalse();
        assertThat(LocalRequestFilter.sameOrigin(post("127.0.0.1:8080", "http://evil.com:8080"))).isFalse();
        assertThat(LocalRequestFilter.sameOrigin(post("127.0.0.1:8080", "null"))).isFalse();
        assertThat(LocalRequestFilter.sameOrigin(post("127.0.0.1:8080", null))).isFalse();
    }
}
