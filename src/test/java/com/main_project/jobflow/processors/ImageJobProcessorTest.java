package com.main_project.jobflow.processors;

import com.main_project.jobflow.models.inputs.ImageJobInput;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ImageJobProcessorTest {

    @ParameterizedTest
    @CsvSource({
            "foto.jpg, foto.png",
            "foto.JPEG, foto.png",
            "foto.jpg.mare.jpg, foto.jpg.mare.png"
    })
    void process_replacesOnlyTheExtension(String fileName, String pngName) {
        ImageJobProcessor processor = new ImageJobProcessor(new WorkSimulator(Duration.ZERO, 0.0));

        assertThat(processor.process(input(fileName)).getDescription())
                .isEqualTo(fileName + " convertito in " + pngName);
    }

    @Test
    void process_failsWithOneOfTheKnownReasons() {
        ImageJobProcessor processor = new ImageJobProcessor(new WorkSimulator(Duration.ZERO, 1.0));

        assertThatThrownBy(() -> processor.process(input("foto.jpg")))
                .isInstanceOf(JobProcessingException.class)
                .extracting(Throwable::getMessage)
                .isIn(ImageJobProcessor.FAILURE_REASONS);
    }

    private ImageJobInput input(String fileName) {
        return ImageJobInput.builder().fileName(fileName).build();
    }
}
