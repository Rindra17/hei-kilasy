package hei.school;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class TimedExerciseTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private JavaMailSender mailSender;

    private ExerciseController exerciseController;
    private SubmissionController submissionController;

    @BeforeEach
    void setUp() {
        exerciseController = new ExerciseController();
        ReflectionTestUtils.setField(exerciseController, "jdbcTemplate", jdbcTemplate);
        submissionController = new SubmissionController();
        ReflectionTestUtils.setField(submissionController, "jdbcTemplate", jdbcTemplate);
        ReflectionTestUtils.setField(submissionController, "mailSender", mailSender);
    }

    @Test
    void startCreatesAndReturnsTheStudentTimer() {
        when(jdbcTemplate.queryForList("SELECT duration_minutes FROM exercise WHERE id = ?", 1L))
                .thenReturn(List.of(Map.of("duration_minutes", 30)));
        when(jdbcTemplate.queryForList("SELECT id FROM student WHERE id = ?", 2L))
                .thenReturn(List.of(Map.of("id", 2L)));
        Timestamp startedAt = Timestamp.valueOf(LocalDateTime.now());
        when(jdbcTemplate.queryForMap(
                "SELECT started_at FROM exercise_start WHERE exercise_id = ? AND student_id = ?", 1L, 2L))
                .thenReturn(Map.of("started_at", startedAt));

        ResponseEntity<?> response = exerciseController.start(1L, Map.of("studentId", 2L));

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().toString().contains("durationMinutes=30"));
    }

    @Test
    void submissionAfterDurationReturnsUnprocessableEntity() {
        Map<String, Object> exercise = new HashMap<>();
        exercise.put("deadline", null);
        exercise.put("duration_minutes", 30);
        when(jdbcTemplate.queryForList("SELECT * FROM exercise WHERE id = ?", 1L))
                .thenReturn(List.of(exercise));
        when(jdbcTemplate.queryForList("SELECT * FROM student WHERE id = ?", 2L))
                .thenReturn(List.of(Map.of("id", 2L)));
        when(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM submission WHERE exercise_id = ? AND student_id = ?", Integer.class, 1L, 2L))
                .thenReturn(0);
        when(jdbcTemplate.queryForList(
                "SELECT started_at FROM exercise_start WHERE exercise_id = ? AND student_id = ?", 1L, 2L))
                .thenReturn(List.of(Map.of("started_at", Timestamp.valueOf(LocalDateTime.now().minusMinutes(31)))));

        ResponseEntity<?> response = submissionController.submit(
                1L, Map.of("studentId", 2L, "content", "code"));

        assertEquals(422, response.getStatusCode().value());
        assertTrue(response.getBody().toString().contains("durée de l'exercice est écoulée"));
    }
}
