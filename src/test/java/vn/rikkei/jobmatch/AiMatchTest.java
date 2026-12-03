package vn.rikkei.jobmatch;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import vn.rikkei.jobmatch.ai.LlmClient;
import vn.rikkei.jobmatch.common.BusinessException;

@SpringBootTest
@AutoConfigureMockMvc
class AiMatchTest {

    private static final String VALID_CV =
            "Sinh viên năm 2 chuyên ngành CNTT, có kinh nghiệm làm việc với Java, Spring Boot, SQL và REST API.";

    @Autowired
    private MockMvc mvc;

    @MockBean
    private LlmClient llmClient;

    @Test
    void validateDauVaoSai_khongGoiLlm() throws Exception {
        // CV chi co khoang trang
        mvc.perform(post("/api/ai/match")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cv\":\"                                                  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));

        // CV qua ngan (< 50 ky tu)
        mvc.perform(post("/api/ai/match")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cv\":\"Java Spring Boot\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));

        // limit ngoai khoang 1..5
        mvc.perform(post("/api/ai/match")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cv\":\"" + VALID_CV + "\",\"limit\":6}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));

        verifyNoInteractions(llmClient);
    }

    @Test
    void matchThanhCong_chuanHoaDuLieuVaLocJobHopLe() throws Exception {
        String llmOutput = """
                Dưới đây là kết quả phân tích:
                ```json
                {
                  "skills": [" Java ", "Spring Boot", "java", "", "SQL"],
                  "level": "senior",
                  "matches": [
                    {"jobId": 9999, "score": 99, "reason": "ID giả"},
                    {"jobId": 4, "score": 95, "reason": "Job CLOSED"},
                    {"jobId": 2, "score": 85.4, "reason": "Phù hợp React"},
                    {"jobId": 1, "score": 120, "reason": "Rất phù hợp Java"},
                    {"jobId": 1, "score": 50, "reason": "Trùng jobId 1"},
                    {"jobId": 3, "score": -5, "reason": "Ít phù hợp"}
                  ]
                }
                ```
                Chúc bạn may mắn!
                """;

        when(llmClient.getModel()).thenReturn("gemini-2.5-flash");
        when(llmClient.chatCompletion(anyString(), anyString())).thenReturn(llmOutput);

        mvc.perform(post("/api/ai/match")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cv\":\"" + VALID_CV + "\",\"limit\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.skills", contains("Java", "Spring Boot", "SQL")))
                .andExpect(jsonPath("$.level", nullValue()))
                .andExpect(jsonPath("$.model").value("gemini-2.5-flash"))
                .andExpect(jsonPath("$.matches", hasSize(2)))
                .andExpect(jsonPath("$.matches[0].jobId").value(1))
                .andExpect(jsonPath("$.matches[0].title").value("Thực tập sinh Java"))
                .andExpect(jsonPath("$.matches[0].company").value("Rikkei Soft"))
                .andExpect(jsonPath("$.matches[0].score").value(100))
                .andExpect(jsonPath("$.matches[1].jobId").value(2))
                .andExpect(jsonPath("$.matches[1].score").value(85));

        ArgumentCaptor<String> sysCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> userCaptor = ArgumentCaptor.forClass(String.class);
        verify(llmClient).chatCompletion(sysCaptor.capture(), userCaptor.capture());

        assertFalse(sysCaptor.getValue().contains(VALID_CV));
        assertTrue(userCaptor.getValue().contains(VALID_CV));
        assertTrue(userCaptor.getValue().contains("Thực tập sinh Java"));
        assertFalse(userCaptor.getValue().contains("Middle DevOps"));
    }

    @Test
    void jsonSaiLanDau_thuLaiMotLanThanhCong() throws Exception {
        String validJson = "{\"skills\":[\"Java\"],\"level\":\"fresher\",\"matches\":[{\"jobId\":1,\"score\":80,\"reason\":\"OK\"}]}";

        when(llmClient.getModel()).thenReturn("gemini-2.5-flash");
        when(llmClient.chatCompletion(anyString(), anyString()))
                .thenReturn("Không phải JSON")
                .thenReturn(validJson);

        mvc.perform(post("/api/ai/match")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cv\":\"" + VALID_CV + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.level").value("FRESHER"))
                .andExpect(jsonPath("$.matches", hasSize(1)))
                .andExpect(jsonPath("$.matches[0].jobId").value(1));

        verify(llmClient, times(2)).chatCompletion(anyString(), anyString());
    }

    @Test
    void jsonSaiHaiLan_tra502AiBadOutput() throws Exception {
        when(llmClient.chatCompletion(anyString(), anyString()))
                .thenReturn("Sai dinh dang 1")
                .thenReturn("{khong hop le}");

        mvc.perform(post("/api/ai/match")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cv\":\"" + VALID_CV + "\"}"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.status").value(502))
                .andExpect(jsonPath("$.error").value("AI_BAD_OUTPUT"));

        verify(llmClient, times(2)).chatCompletion(anyString(), anyString());
    }

    @Test
    void llmLoiKetNoiHoacTimeout_tra503AiUnavailable() throws Exception {
        when(llmClient.chatCompletion(anyString(), anyString()))
                .thenThrow(new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "AI_UNAVAILABLE", "Timeout"));

        mvc.perform(post("/api/ai/match")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cv\":\"" + VALID_CV + "\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.error").value("AI_UNAVAILABLE"));
    }
}
