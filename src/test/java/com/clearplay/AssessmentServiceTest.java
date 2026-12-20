package com.clearplay;

import com.clearplay.model.Models.Assessment;
import com.clearplay.model.Models.WeatherSummary;
import com.clearplay.service.AssessmentService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AssessmentServiceTest {

    private final AssessmentService service = new AssessmentService();
    private final WeatherSummary mild = new WeatherSummary(true, "", 28, 55, 17, 18, 10, "window");

    @Test
    void bandsFollowPm25Breakpoints() {
        assertThat(service.assess(25.0, mild, List.of()).band()).isEqualTo("Good");
        assertThat(service.assess(45.0, mild, List.of()).band()).isEqualTo("Satisfactory");
        assertThat(service.assess(75.0, mild, List.of()).band()).isEqualTo("Moderate");
        assertThat(service.assess(110.0, mild, List.of()).band()).isEqualTo("Poor");
        assertThat(service.assess(200.0, mild, List.of()).band()).isEqualTo("Very poor");
        assertThat(service.assess(300.0, mild, List.of()).band()).isEqualTo("Severe");
    }

    @Test
    void missingReadingIsReportedNotInvented() {
        Assessment a = service.assess(null, mild, List.of());
        assertThat(a.level()).isEqualTo("unknown");
        assertThat(a.band()).isEqualTo("No reading");
    }

    @Test
    void heavyDewIsFlaggedForBothDisciplines() {
        WeatherSummary dewy = new WeatherSummary(true, "", 26, 85, 22, 23, 5, "window");
        Assessment a = service.assess(40.0, dewy, List.of());
        assertThat(a.batting()).contains("Dew");
        assertThat(a.bowling()).contains("Dew");
    }

    @Test
    void severeSmogPostponesOutdoorPractice() {
        assertThat(service.assess(300.0, mild, List.of()).timing()).startsWith("Postpone");
    }
}
