package com.example.ssmtestapp.adapter.rest.priv.request;

import com.example.ssmtestapp.app.api.deal.DealService;
import com.example.ssmtestapp.fw.spring.SsmTestAppApplication;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.file.Files;
import java.nio.file.Paths;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ActiveProfiles("test")
@SpringBootTest(classes = SsmTestAppApplication.class)
class RequestPrivateControllerIntegrationTest {
    private static final String API_PATH = "/handler/start";

    @Autowired
    private WebApplicationContext context;

    @MockitoBean
    private DealService dealService;

    private MockMvc mockMvc;

    @BeforeEach
    void setup() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
        doNothing().when(dealService).startNewMachine(any());
    }

    @Test
    void testStart_success() throws Exception {
        mockMvc.perform(post(API_PATH)
                .header("serviceName", "sbrf")
                .contentType(MediaType.APPLICATION_JSON)
                .content(readJson("request_success.json")))
            .andExpect(status().isOk())
            .andExpect(content().json(readJson("response_success.json")));
    }

    @Test
    void testStart_failure_serviceName() throws Exception {
        mockMvc.perform(post(API_PATH)
                .header("serviceName", "abcd")
                .contentType(MediaType.APPLICATION_JSON)
                .content(readJson("request_missing_serviceName.json")))
            .andExpect(status().isBadRequest())
            .andExpect(content().json(readJson("response_validation_error_service_name.json")));
    }

    @Test
    void testStart_failure_emptyRequestDto() throws Exception {
        mockMvc.perform(post(API_PATH)
                .header("serviceName", "sbrf")
                .contentType(MediaType.APPLICATION_JSON)
                .content(""))
            .andExpect(status().isBadRequest())
            .andExpect(content().json(readJson("response_validation_error_empty.json")));
    }

    @Test
    void testStart_failure_blankRequestDto() throws Exception {
        mockMvc.perform(post(API_PATH)
                .header("serviceName", "sbrf")
                .contentType(MediaType.APPLICATION_JSON)
                .content(readJson("request_blank_fields.json")))
            .andExpect(status().isBadRequest())
            .andExpect(content().json(readJson("response_validation_error_blank.json")));
    }

    @Test
    void testStart_failure_unsupportedDealType() throws Exception {
        mockMvc.perform(post(API_PATH)
                .header("serviceName", "sbrf")
                .contentType(MediaType.APPLICATION_JSON)
                .content(readJson("request_unsupported_dealType.json")))
            .andExpect(status().isBadRequest())
            .andExpect(content().json(readJson("response_unsupported_dealType.json")));
    }

    @Test
    void testStart_failure_dbNotAvailable() throws Exception {
        Mockito.doThrow(new RuntimeException("DB not available"))
            .when(dealService).startNewMachine(any());

        mockMvc.perform(post(API_PATH)
                .header("serviceName", "sbrf")
                .contentType(MediaType.APPLICATION_JSON)
                .content(readJson("request_success.json")))
            .andExpect(status().isInternalServerError())
            .andExpect(content().json(readJson("response_db_error.json")));
    }

    // ===================================================================================================================
    // = Implementation
    // ===================================================================================================================

    private String readJson(String filename) throws Exception {
        return Files.readString(Paths.get("src/test/resources/com/example/ssmtestapp/adapter/rest/priv/request/" + filename));
    }
}
