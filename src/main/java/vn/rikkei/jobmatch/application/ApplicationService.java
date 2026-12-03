package vn.rikkei.jobmatch.application;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.jobmatch.common.BadRequestException;
import vn.rikkei.jobmatch.common.BusinessException;
import vn.rikkei.jobmatch.common.ResourceNotFoundException;
import vn.rikkei.jobmatch.job.Job;
import vn.rikkei.jobmatch.job.JobRepository;

@Service
@Transactional
public class ApplicationService {

    private static final Set<String> VALID_STATUSES = Set.of("SUBMITTED", "REVIEWING", "REJECTED", "HIRED");

    private final ApplicationRepository applicationRepository;
    private final JobRepository jobRepository;

    public ApplicationService(ApplicationRepository applicationRepository, JobRepository jobRepository) {
        this.applicationRepository = applicationRepository;
        this.jobRepository = jobRepository;
    }

    public ApplicationResponse apply(Long jobId, ApplyRequest req) {
        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tin tuyển dụng id=" + jobId));
        if (!"OPEN".equalsIgnoreCase(job.getStatus())) {
            throw new BusinessException(HttpStatus.CONFLICT, "JOB_CLOSED", "Tin tuyển dụng đã đóng, không thể nộp hồ sơ");
        }
        String email = req.candidateEmail().trim().toLowerCase();
        if (applicationRepository.existsByJobIdAndCandidateEmailIgnoreCase(jobId, email)) {
            throw new BusinessException(HttpStatus.CONFLICT, "ALREADY_APPLIED", "Ứng viên đã nộp hồ sơ cho tin này");
        }
        JobApplication a = new JobApplication();
        a.setJob(job);
        a.setCandidateEmail(email);
        a.setStatus("SUBMITTED");
        a.setAppliedAt(LocalDateTime.now().withNano(0));
        return ApplicationResponse.from(applicationRepository.save(a));
    }

    @Transactional(readOnly = true)
    public List<ApplicationResponse> listByJob(Long jobId, String status) {
        if (!jobRepository.existsById(jobId)) {
            throw new ResourceNotFoundException("Không tìm thấy tin tuyển dụng id=" + jobId);
        }
        List<JobApplication> list;
        if (status == null || status.isBlank()) {
            list = applicationRepository.findByJobIdOrderByAppliedAtAscIdAsc(jobId);
        } else {
            String normalized = status.trim().toUpperCase();
            if (!VALID_STATUSES.contains(normalized)) {
                throw new BadRequestException("Trạng thái không hợp lệ: " + status);
            }
            list = applicationRepository.findByJobIdAndStatusOrderByAppliedAtAscIdAsc(jobId, normalized);
        }
        return list.stream().map(ApplicationResponse::from).toList();
    }

    public ApplicationResponse updateStatus(Long id, String nextStatus) {
        JobApplication app = applicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ id=" + id));
        String current = app.getStatus();
        if (!isValidTransition(current, nextStatus)) {
            throw new BusinessException(HttpStatus.CONFLICT, "INVALID_TRANSITION",
                    "Không thể chuyển trạng thái từ " + current + " sang " + nextStatus);
        }
        app.setStatus(nextStatus);
        if ("HIRED".equals(nextStatus)) {
            app.getJob().setStatus("CLOSED");
        }
        return ApplicationResponse.from(applicationRepository.save(app));
    }

    private boolean isValidTransition(String current, String next) {
        return ("SUBMITTED".equals(current) && ("REVIEWING".equals(next) || "REJECTED".equals(next)))
                || ("REVIEWING".equals(current) && ("REJECTED".equals(next) || "HIRED".equals(next)));
    }
}
