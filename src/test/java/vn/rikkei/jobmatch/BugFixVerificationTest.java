package vn.rikkei.jobmatch;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.jobmatch.application.ApplicationRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class BugFixVerificationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ApplicationRepository applicationRepository;

    @Test
    void b1_timKiemSkillTheoChuoiConKhongPhanBietHoaThuong() throws Exception {
        mvc.perform(get("/api/jobs").param("skill", "java"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].title").value("Thực tập sinh Java"))
                .andExpect(jsonPath("$.content[1].title").value("Fresher Frontend React"));

        mvc.perform(get("/api/jobs").param("skill", "SPRING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].title").value("Thực tập sinh Java"));
    }

    @Test
    void b2_chiHienThiJobOpenVaSapXepMoiNhatTruoc() throws Exception {
        mvc.perform(get("/api/jobs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.content[0].id").value(3))
                .andExpect(jsonPath("$.content[1].id").value(1))
                .andExpect(jsonPath("$.content[2].id").value(2))
                .andExpect(jsonPath("$.content[3].id").value(5));
    }

    @Test
    void b3_khongChoNopHoSoVaoJobClosedVaKhongTaoHoSoKhiLoi() throws Exception {
        long beforeCount = applicationRepository.count();

        mvc.perform(post("/api/jobs/4/applications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateEmail\":\"new.candidate@example.com\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("JOB_CLOSED"));

        assertEquals(beforeCount, applicationRepository.count());
    }

    @Test
    void b3_daNopTruocDoTra409AlreadyAppliedVaKhongTaoHoSo() throws Exception {
        long beforeCount = applicationRepository.count();

        mvc.perform(post("/api/jobs/1/applications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateEmail\":\"AN.NGUYEN@example.com\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("ALREADY_APPLIED"));

        assertEquals(beforeCount, applicationRepository.count());
    }

    @Test
    void b3_nopHoSoHopLeVaoJobOpenThanhCong() throws Exception {
        mvc.perform(post("/api/jobs/1/applications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateEmail\":\"student.new@example.com\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.jobId").value(1))
                .andExpect(jsonPath("$.candidateEmail").value("student.new@example.com"))
                .andExpect(jsonPath("$.status").value("SUBMITTED"));
    }
}
