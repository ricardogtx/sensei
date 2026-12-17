package dev.sensei.it;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.hamcrest.Matchers;

@SpringBootTest
@AutoConfigureMockMvc
class WebSecurityIT {

    static final Path DATA = TestDataDir.create();

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("sensei.data-dir", DATA::toString);
    }

    @Autowired
    MockMvc mvc;

    @Test
    void everyPageNeedsTheToken() throws Exception {
        mvc.perform(get("/").header("Host", "127.0.0.1:8080")).andExpect(status().is3xxRedirection());
    }

    @Test
    void dnsRebindingIsRefused() throws Exception {
        mvc.perform(get("/login").header("Host", "attacker.example")).andExpect(status().is(421));
    }

    @Test
    void crossSiteFormPostIsRefusedEvenWhenLoggedIn() throws Exception {
        mvc.perform(post("/courses/english/lessons").with(user("learner")).with(csrf())
                        .header("Host", "localhost").header("Origin", "http://attacker.example"))
                .andExpect(status().isForbidden());
    }

    @Test
    void postWithoutCsrfTokenIsRefused() throws Exception {
        mvc.perform(post("/courses/english/lessons").with(user("learner"))
                        .header("Host", "localhost").header("Origin", "http://localhost"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/login?expired"));
    }

    @Test
    void strictSecurityHeaders() throws Exception {
        mvc.perform(get("/login").header("Host", "localhost"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Security-Policy", Matchers.containsString("script-src 'self'")))
                .andExpect(header().string("Content-Security-Policy", Matchers.containsString("frame-ancestors 'none'")))
                .andExpect(header().string("X-Frame-Options", "DENY"));
    }

    @Test
    void homeListsCourses() throws Exception {
        mvc.perform(get("/").with(user("learner")).header("Host", "localhost"))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("English")));
    }
}
