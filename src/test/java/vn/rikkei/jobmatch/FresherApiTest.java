package vn.rikkei.jobmatch;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.jobmatch.job.JobRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class FresherApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JobRepository jobRepository;

    @Test
    void patchStatus_hopLeVaHiredTuDongDongJob() throws Exception {
        // Application 1 dang SUBMITTED (thuoc Job 1 dang OPEN)
        mvc.perform(patch("/api/applications/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"REVIEWING\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REVIEWING"));

        mvc.perform(patch("/api/applications/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"HIRED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("HIRED"));

        assertEquals("CLOSED", jobRepository.findById(1L).orElseThrow().getStatus());
    }

    @Test
    void patchStatus_cacTruongHopLoi() throws Exception {
        // Sai quy trinh: SUBMITTED -> HIRED => 409 INVALID_TRANSITION
        mvc.perform(patch("/api/applications/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"HIRED\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("INVALID_TRANSITION"));

        // Khong tim thay ho so => 404 NOT_FOUND
        mvc.perform(patch("/api/applications/9999/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"REVIEWING\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));

        // Status khong hop le => 400 VALIDATION_FAILED
        mvc.perform(patch("/api/applications/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"UNKNOWN\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));
    }

    @Test
    void listApplicationsByJob_locSapXepVaCacTruongHopLoi() throws Exception {
        // Job 2 co 2 ho so: id=2 (REVIEWING, -50h) va id=3 (SUBMITTED, -10h)
        mvc.perform(get("/api/jobs/2/applications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].candidateEmail").value("an.nguyen@example.com"))
                .andExpect(jsonPath("$[1].candidateEmail").value("binh.tran@example.com"));

        // Loc theo status=SUBMITTED
        mvc.perform(get("/api/jobs/2/applications").param("status", "SUBMITTED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].candidateEmail").value("binh.tran@example.com"));

        // Job khong co ho so => 200 mang rong
        mvc.perform(get("/api/jobs/3/applications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // Job khong ton tai => 404 NOT_FOUND
        mvc.perform(get("/api/jobs/9999/applications"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));

        // Status khong hop le => 400 BAD_REQUEST
        mvc.perform(get("/api/jobs/2/applications").param("status", "INVALID"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"));
    }

    @Test
    void getJobStats_traVeDuBonCapDo() throws Exception {
        mvc.perform(get("/api/jobs/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.byLevel.INTERN.openJobs").value(1))
                .andExpect(jsonPath("$.byLevel.INTERN.applications").value(1))
                .andExpect(jsonPath("$.byLevel.FRESHER.openJobs").value(2))
                .andExpect(jsonPath("$.byLevel.FRESHER.applications").value(2))
                .andExpect(jsonPath("$.byLevel.JUNIOR.openJobs").value(1))
                .andExpect(jsonPath("$.byLevel.JUNIOR.applications").value(0))
                .andExpect(jsonPath("$.byLevel.MIDDLE.openJobs").value(0))
                .andExpect(jsonPath("$.byLevel.MIDDLE.applications").value(0));
    }
}
