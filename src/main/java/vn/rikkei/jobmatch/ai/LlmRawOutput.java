package vn.rikkei.jobmatch.ai;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record LlmRawOutput(
        List<String> skills,
        String level,
        List<RawMatch> matches) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RawMatch(
            Long jobId,
            Double score,
            String reason) {
    }
}
