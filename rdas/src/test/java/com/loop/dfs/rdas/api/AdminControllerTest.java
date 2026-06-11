package com.loop.dfs.rdas.api;

import com.loop.dfs.rdas.application.ReferenceDataRefreshService;
import com.loop.dfs.rdas.application.RefreshResult;
import com.loop.dfs.rdas.config.AdminApiKeyFilter;
import com.loop.dfs.rdas.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import static com.loop.dfs.rdas.config.AdminApiKeyFilter.HEADER;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminController.class)
@Import({SecurityConfig.class, AdminApiKeyFilter.class})
class AdminControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ReferenceDataRefreshService refreshService;

    @Test
    void refresh_withValidKey_returns200AndResult() throws Exception {
        when(refreshService.refresh()).thenReturn(RefreshResult.skipped());

        mockMvc.perform(post("/api/v1/admin/refresh")
                        .header(HEADER, "changeme-local-dev"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SKIPPED"));
    }

    @Test
    void refresh_withoutKey_returns401ProblemJson() throws Exception {
        mockMvc.perform(post("/api/v1/admin/refresh"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.type").value("urn:rdas:problem:unauthorized"));
    }

    @Test
    void refresh_withWrongKey_returns401() throws Exception {
        mockMvc.perform(post("/api/v1/admin/refresh")
                        .header(HEADER, "not-the-right-key"))
                .andExpect(status().isUnauthorized());
    }
}
